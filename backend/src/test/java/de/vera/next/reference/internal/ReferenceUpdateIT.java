package de.vera.next.reference.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.reference.internal.ReferenceStore.Outcome;
import de.vera.next.reference.internal.ReferenceStore.Source;
import de.vera.next.reference.internal.ReferenceStore.Status;
import de.vera.next.reference.internal.genesis.Culture;
import de.vera.next.reference.internal.genesis.GenesisFixture;
import de.vera.next.reference.internal.lfl.PriceTelegram.Row;
import de.vera.next.reference.internal.lfl.TelegramPdf;
import de.vera.next.shared.DownloadMonitor;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.TestClock;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;

/**
 * Monthly fetch of the reference values against a local server (014 T030, FR-013 to FR-021,
 * research R6 to R9).
 */
class ReferenceUpdateIT extends MandateIntegrationTest {

  private static final String PAGE = "/iba/agrarmarkt/356221/index.php";

  private static final String NOVEMBER_PDF =
      "/mam/cms07/iba/dateien/lfl-preistelegramm_2026-11.pdf";

  private static final String OCTOBER_PDF = "/mam/cms07/iba/dateien/lfl-preistelegramm_2026-10.pdf";

  private static final String TABLEFILE = "/genesisWS/rest/2020/data/tablefile";

  @Autowired private ReferenceStore store;

  private final LocalServer server = new LocalServer();
  private final SecurityEventLog events = mock(SecurityEventLog.class);
  private final DownloadMonitor downloads = mock(DownloadMonitor.class);
  private final TestClock time = TestClock.atBerlinTime(LocalDateTime.of(2026, 12, 3, 6, 15));

  /** Starts each test without reference values. */
  @BeforeEach
  void empty() {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      MongoDatabase database = client.getDatabase(mongo.getDb().getName());
      for (String name :
          List.of(ReferenceStore.YIELDS, ReferenceStore.PRICE_ISSUES, ReferenceStore.STATUS)) {
        database.getCollection(name).deleteMany(new Document());
      }
    }
  }

  /** Stops the server. */
  @AfterEach
  void stop() {
    server.close();
  }

  /**
   * A fetch with both sources switched on.
   *
   * @param token the GENESIS token
   * @return the fetch
   */
  private ReferenceUpdate update(String token) {
    return update(token, true, true);
  }

  /**
   * A fetch.
   *
   * @param token the GENESIS token
   * @param yields switch for yields
   * @param prices switch for prices
   * @return the fetch
   */
  private ReferenceUpdate update(String token, boolean yields, boolean prices) {
    return new ReferenceUpdate(
        server.origin(),
        server.origin(),
        new ReferenceProperties(token, yields, prices, server.at(PAGE), server.origin()),
        store,
        events,
        downloads,
        time);
  }

  /**
   * Serves the overview page with one issue.
   *
   * @param path the path of the PDF
   * @param month the month of the link text
   */
  private void page(String path, String month) {
    server.serve(
        PAGE,
        200,
        ("<ul><li><a href=\"" + path + "\">LfL Preistelegramm " + month + "</a></li></ul>")
            .getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Returns the recorded security events.
   *
   * @param count how many are expected
   * @return the events
   */
  private List<SecurityEvent> recorded(int count) {
    ArgumentCaptor<SecurityEvent> captor = ArgumentCaptor.forClass(SecurityEvent.class);
    verify(events, times(count)).record(captor.capture());
    return captor.getAllValues();
  }

  /** Übernahme der neuesten Ausgabe; danach im Monat nichts mehr fällig. */
  @Test
  @DisplayName("Übernahme der neuesten Ausgabe; danach im Monat nichts mehr fällig")
  void adoptsIssue() {
    page(NOVEMBER_PDF, "November 2026");
    server.serve(NOVEMBER_PDF, 200, TelegramPdf.pdf(TelegramPdf.lines("November 2026", "19,0"), 1));
    ReferenceUpdate update = update("");

    assertThat(update.fetchPrices()).isEqualTo(Outcome.ADOPTED);
    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_PRICES, DownloadMonitor.Outcome.ADOPTED);

    assertThat(store.newestIssue()).isNotNull();
    assertThat(store.newestIssue().month()).isEqualTo(YearMonth.of(2026, 11));
    assertThat(store.newestIssue().prices()).containsEntry(Row.WHEAT_BREAD, new BigDecimal("19.0"));
    Document stored = mongo.getCollection(ReferenceStore.PRICE_ISSUES).find().first();
    assertThat(stored.getString("sourceUrl")).endsWith(NOVEMBER_PDF);
    assertThat(stored.getString("sha256")).matches("[0-9a-f]{64}");
    Status status = store.status(Source.PRICES);
    assertThat(status.lastOutcome()).isEqualTo(Outcome.ADOPTED);
    assertThat(status.lastAdoptedAt()).isEqualTo(time.instant());
    SecurityEvent event = recorded(1).getFirst();
    assertThat(event.type()).isEqualTo(SecurityEventType.REFERENCE_VALUES_ADOPTED);
    assertThat(event.details())
        .containsEntry(SecurityEvent.DETAIL_KIND, "PRICES")
        .containsEntry(SecurityEvent.DETAIL_COUNT, "6")
        .containsEntry(SecurityEvent.DETAIL_CHECKSUM, stored.getString("sha256"));

    int before = server.requests().size();
    assertThat(update.fetchPrices()).isNull();
    assertThat(server.requests()).hasSize(before);
  }

  /** Dieselbe Ausgabe im Folgemonat: UNCHANGED ohne Laden des PDFs. */
  @Test
  @DisplayName("Dieselbe Ausgabe im Folgemonat: UNCHANGED ohne Laden des PDFs")
  void unchanged() {
    page(NOVEMBER_PDF, "November 2026");
    server.serve(NOVEMBER_PDF, 200, TelegramPdf.pdf(TelegramPdf.lines("November 2026", "19,0"), 1));
    update("").fetchPrices();
    time.setBerlinTime(LocalDateTime.of(2027, 1, 3, 6, 15));
    int before = server.requests().size();

    assertThat(update("").fetchPrices()).isEqualTo(Outcome.UNCHANGED);
    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_PRICES, DownloadMonitor.Outcome.UNCHANGED);

    assertThat(server.requests()).hasSize(before + 1);
    assertThat(store.issues(10)).hasSize(1);
  }

  /** Fehlende Zeile: Ablehnung mit Grund, Ereignis, bisherige Werte bleiben. */
  @Test
  @DisplayName("Fehlende Zeile: Ablehnung mit Grund, Ereignis, bisherige Werte bleiben")
  void rejectsAndKeeps() {
    page(OCTOBER_PDF, "Oktober 2026");
    time.setBerlinTime(LocalDateTime.of(2026, 11, 3, 6, 15));
    server.serve(OCTOBER_PDF, 200, TelegramPdf.pdf(TelegramPdf.lines("Oktober 2026", "19,0"), 1));
    update("").fetchPrices();

    time.setBerlinTime(LocalDateTime.of(2026, 12, 3, 6, 15));
    page(NOVEMBER_PDF, "November 2026");
    List<String> lines = new ArrayList<>(TelegramPdf.lines("November 2026", "19,0"));
    lines.removeIf(line -> line.startsWith("Raps"));
    server.serve(NOVEMBER_PDF, 200, TelegramPdf.pdf(lines, 1));

    assertThat(update("").fetchPrices()).isEqualTo(Outcome.REJECTED);
    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_PRICES, DownloadMonitor.Outcome.REJECTED);

    assertThat(store.newestIssue().month()).isEqualTo(YearMonth.of(2026, 10));
    Status status = store.status(Source.PRICES);
    assertThat(status.lastOutcome()).isEqualTo(Outcome.REJECTED);
    assertThat(status.lastRejection().reason()).isEqualTo(RejectionReason.ROW_MISSING);
    assertThat(status.lastRejection().detail()).isEqualTo("RAPESEED");
    SecurityEvent event = recorded(2).get(1);
    assertThat(event.type()).isEqualTo(SecurityEventType.REFERENCE_VALUES_REJECTED);
    assertThat(event.details()).containsEntry(SecurityEvent.DETAIL_REASON, "ROW_MISSING");

    page(NOVEMBER_PDF, "November 2026");
    server.serve(NOVEMBER_PDF, 404, new byte[0]);
    time.setBerlinTime(LocalDateTime.of(2026, 12, 4, 6, 15));
    assertThat(update("").fetchPrices()).isEqualTo(Outcome.UNREACHABLE);
    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_PRICES, DownloadMonitor.Outcome.UNREACHABLE);
    assertThat(store.status(Source.PRICES).lastRejection()).isNotNull();

    server.serve(NOVEMBER_PDF, 200, TelegramPdf.pdf(TelegramPdf.lines("November 2026", "19,0"), 1));
    time.setBerlinTime(LocalDateTime.of(2026, 12, 5, 6, 15));
    assertThat(update("").fetchPrices()).isEqualTo(Outcome.ADOPTED);
    assertThat(store.status(Source.PRICES).lastRejection()).isNull();
  }

  /** Ältere Ausgabe als die übernommene: OLDER_THAN_CURRENT. */
  @Test
  @DisplayName("Ältere Ausgabe als die übernommene: OLDER_THAN_CURRENT")
  void older() {
    page(NOVEMBER_PDF, "November 2026");
    server.serve(NOVEMBER_PDF, 200, TelegramPdf.pdf(TelegramPdf.lines("November 2026", "19,0"), 1));
    update("").fetchPrices();
    time.setBerlinTime(LocalDateTime.of(2027, 1, 3, 6, 15));
    page(OCTOBER_PDF, "Oktober 2026");

    assertThat(update("").fetchPrices()).isEqualTo(Outcome.REJECTED);

    assertThat(store.status(Source.PRICES).lastRejection().reason())
        .isEqualTo(RejectionReason.OLDER_THAN_CURRENT);
  }

  /** Schalter aus: kein Abruf, kein Stand; ohne Token NOT_CONFIGURED. */
  @Test
  @DisplayName("Schalter aus: kein Abruf, kein Stand; ohne Token NOT_CONFIGURED")
  void switchedOff() {
    assertThat(update("token", false, false).fetchPrices()).isNull();
    assertThat(update("token", false, false).fetchYields()).isNull();
    assertThat(server.requests()).isEmpty();
    assertThat(store.status(Source.PRICES)).isNull();
    verifyNoInteractions(downloads);

    assertThat(update("", true, false).fetchYields()).isEqualTo(Outcome.NOT_CONFIGURED);
    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_YIELDS, DownloadMonitor.Outcome.NOT_CONFIGURED);
    assertThat(server.requests()).isEmpty();
    assertThat(store.status(Source.YIELDS).lastOutcome()).isEqualTo(Outcome.NOT_CONFIGURED);
    verify(events, never()).record(any());
  }

  /** Erträge: Token nur im Header, Übernahme, im Folgemonat UNCHANGED, Ablehnung. */
  @Test
  @DisplayName("Erträge: Token nur im Header, Übernahme, im Folgemonat UNCHANGED, Ablehnung")
  void yields() {
    server.serve(TABLEFILE, 200, GenesisFixture.table("69,9"));

    assertThat(update("abcdefghijklmnopqrstuvwxyz012345").fetchYields()).isEqualTo(Outcome.ADOPTED);
    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_YIELDS, DownloadMonitor.Outcome.ADOPTED);

    assertThat(server.requests().getFirst().get("Username"))
        .containsExactly("abcdefghijklmnopqrstuvwxyz012345");
    assertThat(store.yields())
        .extracting(ReferenceStore.StoredYield::culture)
        .containsExactly(Culture.GRAIN, Culture.POTATOES, Culture.SUGAR_BEET, Culture.SILAGE_MAIZE);
    assertThat(store.yields().getFirst().yieldPerHectare()).isEqualByComparingTo("69.9");
    assertThat(update("abcdefghijklmnopqrstuvwxyz012345").fetchYields()).isNull();

    time.setBerlinTime(LocalDateTime.of(2027, 1, 3, 6, 15));
    assertThat(update("abcdefghijklmnopqrstuvwxyz012345").fetchYields())
        .isEqualTo(Outcome.UNCHANGED);

    time.setBerlinTime(LocalDateTime.of(2027, 2, 3, 6, 15));
    server.serve(TABLEFILE, 200, GenesisFixture.table("690,0"));
    assertThat(update("abcdefghijklmnopqrstuvwxyz012345").fetchYields())
        .isEqualTo(Outcome.REJECTED);
    assertThat(store.yields().getFirst().yieldPerHectare()).isEqualByComparingTo("69.9");
    assertThat(store.status(Source.YIELDS).lastRejection().reason())
        .isEqualTo(RejectionReason.IMPLAUSIBLE);

    time.setBerlinTime(LocalDateTime.of(2027, 2, 4, 6, 15));
    server.serve(TABLEFILE, 401, new byte[0]);
    assertThat(update("abcdefghijklmnopqrstuvwxyz012345").fetchYields())
        .isEqualTo(Outcome.UNREACHABLE);
  }

  /** A failure on our side is not counted as an unreachable source (035 FR-002). */
  @Test
  @DisplayName("Abbruch durch die Datenbank: im Monitoring failed, nicht unreachable")
  void countsOwnFailureSeparately() {
    server.serve(TABLEFILE, 200, GenesisFixture.table("69,9"));
    page(NOVEMBER_PDF, "November 2026");
    server.serve(NOVEMBER_PDF, 200, TelegramPdf.pdf(TelegramPdf.lines("November 2026", "19,0"), 1));
    ReferenceStore broken = spy(store);
    doThrow(new DataAccessResourceFailureException("down"))
        .when(broken)
        .replaceYields(any(), any());
    doThrow(new DataAccessResourceFailureException("down"))
        .when(broken)
        .insertIssue(any(), any(), any(), any());
    ReferenceUpdate update =
        new ReferenceUpdate(
            server.origin(),
            server.origin(),
            new ReferenceProperties(
                "abcdefghijklmnopqrstuvwxyz012345", true, true, server.at(PAGE), server.origin()),
            broken,
            events,
            downloads,
            time);

    update.fetchYields();
    update.fetchPrices();

    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_YIELDS, DownloadMonitor.Outcome.FAILED);
    verify(downloads)
        .finished(DownloadMonitor.Source.REFERENCE_PRICES, DownloadMonitor.Outcome.FAILED);
    verifyNoMoreInteractions(downloads);
  }
}
