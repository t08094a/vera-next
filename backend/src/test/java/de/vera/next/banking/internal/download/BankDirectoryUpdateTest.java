package de.vera.next.banking.internal.download;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.banking.internal.ActiveBankDirectory;
import de.vera.next.banking.internal.BankDirectoryVersions;
import de.vera.next.banking.internal.BankingProperties;
import de.vera.next.banking.internal.DirectoryVersion;
import de.vera.next.banking.internal.TestRecords;
import de.vera.next.banking.internal.notice.BankDirectoryNotices;
import de.vera.next.banking.internal.notice.DirectoryChanges;
import de.vera.next.banking.internal.notice.DirectoryChanges.Change;
import de.vera.next.banking.internal.notice.DirectoryChanges.Field;
import de.vera.next.shared.DownloadMonitor;
import de.vera.next.support.TestClock;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** The daily download against a local server (007 T036, T038, FR-013 to FR-016, SC-005). */
class BankDirectoryUpdateTest {

  private static final String FILE =
      "/resource/blob/602633/0123456789abcdef0123456789abcdef/"
          + "472B63F073F071307366337C94F8C870/blz-neu-txt-data.txt";

  private final LocalServer server = new LocalServer();
  private final BankDirectoryVersions versions = mock(BankDirectoryVersions.class);
  private final SecurityEventLog events = mock(SecurityEventLog.class);
  private final BankDirectoryNotices notices = mock(BankDirectoryNotices.class);
  private final DownloadMonitor downloads = mock(DownloadMonitor.class);
  private final List<DirectoryVersion> stored = new ArrayList<>();
  private TestClock clock;
  private ActiveBankDirectory directory;
  private BankDirectoryUpdate update;

  /** Prepares each test. */
  @BeforeEach
  void setUp() {
    clock = TestClock.atBerlinTime(LocalDateTime.of(2027, 2, 20, 5, 30));
    when(versions.all()).thenAnswer(call -> List.copyOf(stored));
    when(versions.insert(any(), anyString(), any(Instant.class)))
        .thenAnswer(call -> {
          stored.add(call.getArgument(0));
          return true;
        });
    directory =
        new ActiveBankDirectory(
            new BankingProperties(false, server.at("/page"), "banking/test-blz"), versions, clock);
    update =
        new BankDirectoryUpdate(
            server.origin(),
            server.at("/page"),
            versions,
            directory,
            events,
            notices,
            downloads,
            clock);
  }

  /** Stops the local server. */
  @AfterEach
  void stop() {
    server.close();
  }

  /**
   * Serves the page with one link.
   *
   * @param href the link
   * @param validity the validity text
   */
  private void page(String href, String validity) {
    server.serve(
        "/page",
        BundesbankPageTest.page(href, "Bankleitzahlendateien gültig vom " + validity)
            .getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Returns the recorded events.
   *
   * @return the events
   */
  private List<SecurityEvent> recorded() {
    ArgumentCaptor<SecurityEvent> captor = ArgumentCaptor.forClass(SecurityEvent.class);
    verify(events, org.mockito.Mockito.atLeast(0)).record(captor.capture());
    return captor.getAllValues();
  }

  /** Neue Fassung wird gespeichert, Ereignis ohne Inhalte, Gebrauch erst ab Beginn. */
  @Test
  @DisplayName("neue Fassung wird gespeichert, Ereignis ohne Inhalte, Gebrauch erst ab Beginn")
  void storesNewVersion() {
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, TestRecords.plausibleFile(3_100));

    assertThat(update.run()).isEqualTo(1);
    verify(downloads)
        .finished(DownloadMonitor.Source.BANK_DIRECTORY, DownloadMonitor.Outcome.ADOPTED);

    assertThat(stored).hasSize(1);
    SecurityEvent event = recorded().getFirst();
    assertThat(event.type()).isEqualTo(SecurityEventType.BANK_DIRECTORY_UPDATED);
    assertThat(event.details())
        .containsEntry("actor", "SYSTEM")
        .containsEntry("count", "3106")
        .containsEntry("from", "20270308")
        .containsEntry("to", "20270606")
        .containsEntry("sha256", stored.getFirst().checksum());
    verify(versions).removeOld();
    assertThat(directory.current().validFrom()).isEqualTo(java.time.LocalDate.of(2026, 12, 7));

    clock.setBerlinTime(LocalDateTime.of(2027, 3, 8, 0, 0));
    directory.refresh();
    assertThat(directory.current().validFrom()).isEqualTo(java.time.LocalDate.of(2027, 3, 8));
  }

  /** Bekannte Fassung wird nicht erneut geladen, kein Ereignis. */
  @Test
  @DisplayName("bekannte Fassung wird nicht erneut geladen, kein Ereignis")
  void skipsKnownVersion() {
    page(FILE, "07.12.2026 bis 07.03.2027");

    assertThat(update.run()).isZero();

    assertThat(server.requests()).hasSize(1);
    assertThat(recorded()).isEmpty();
    verify(downloads)
        .finished(DownloadMonitor.Source.BANK_DIRECTORY, DownloadMonitor.Outcome.UNCHANGED);
  }

  /** Zweiter Lauf übernimmt nichts mehr; andere Instanz zuerst → kein Ereignis. */
  @Test
  @DisplayName("zweiter Lauf übernimmt nichts mehr; andere Instanz zuerst → kein Ereignis")
  void storesOnlyOnce() {
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, TestRecords.plausibleFile(3_100));
    assertThat(update.run()).isEqualTo(1);
    assertThat(update.run()).isZero();

    when(versions.insert(any(), anyString(), any(Instant.class))).thenReturn(false);
    stored.clear();
    assertThat(update.run()).isZero();
    assertThat(recorded()).hasSize(1);
  }

  /** Fehlerhafte Datei: Ereignis mit Grund, nichts gespeichert. */
  @Test
  @DisplayName("fehlerhafte Datei: Ereignis mit Grund, nichts gespeichert")
  void rejectsInvalidFile() {
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, "<script>".getBytes(StandardCharsets.ISO_8859_1));

    assertThat(update.run()).isZero();

    verify(versions, never()).insert(any(), anyString(), any(Instant.class));
    SecurityEvent event = recorded().getFirst();
    assertThat(event.type()).isEqualTo(SecurityEventType.BANK_DIRECTORY_REJECTED);
    assertThat(event.details()).containsEntry("reason", "INVALID_FILE");
    verify(downloads)
        .finished(DownloadMonitor.Source.BANK_DIRECTORY, DownloadMonitor.Outcome.REJECTED);
    verifyNoMoreInteractions(downloads);
  }

  /** Unplausible Fassung und fremder Link werden mit Grund abgelehnt. */
  @Test
  @DisplayName("unplausible Fassung und fremder Link werden mit Grund abgelehnt")
  void rejectsImplausibleAndForeign() {
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, TestRecords.plausibleFile(10));
    update.run();
    page("https://evil.example" + FILE, "08.03.2027 bis 06.06.2027");
    update.run();
    server.serve("/page", new byte[0]);
    update.run();

    assertThat(recorded())
        .extracting(e -> e.details().get("reason"))
        .containsExactly("TOO_FEW_BANKS", "PAGE_CHANGED", "PAGE_CHANGED");
    assertThat(stored).isEmpty();
  }

  /** Seite nicht erreichbar: Ereignis UNREACHABLE. */
  @Test
  @DisplayName("Seite nicht erreichbar: Ereignis UNREACHABLE")
  void reportsUnreachable() {
    update.run();

    assertThat(recorded())
        .extracting(e -> e.details().get("reason"))
        .containsExactly("UNREACHABLE");
    verify(downloads)
        .finished(DownloadMonitor.Source.BANK_DIRECTORY, DownloadMonitor.Outcome.UNREACHABLE);
    verifyNoMoreInteractions(downloads);
  }

  /** An offered older version is one refusal, not also a run without news (035 FR-002). */
  @Test
  @DisplayName("ältere Fassung: genau ein Ergebnis im Monitoring, abgelehnt")
  void countsOlderVersionOnce() {
    page(FILE, "01.12.2026 bis 07.03.2027");

    assertThat(update.run()).isZero();

    assertThat(recorded())
        .extracting(e -> e.details().get("reason"))
        .containsExactly("OLDER_THAN_IN_USE");
    verify(downloads)
        .finished(DownloadMonitor.Source.BANK_DIRECTORY, DownloadMonitor.Outcome.REJECTED);
    verifyNoMoreInteractions(downloads);
  }

  /** A problem after a stored version is the one result of the run; the version stays. */
  @Test
  @DisplayName("eine Fassung übernommen, die nächste nicht erreichbar: genau ein Ergebnis")
  void countsPartialRunOnce() {
    String next = FILE.replace("blz-neu", "blz-folgend");
    server.serve(
        "/page",
        (BundesbankPageTest.page(FILE, "Bankleitzahlendateien gültig vom 08.03.2027 bis 06.06.2027")
                + BundesbankPageTest.page(
                    next, "Bankleitzahlendateien gültig vom 07.06.2027 bis 05.09.2027"))
            .getBytes(StandardCharsets.UTF_8));
    server.serve(FILE, TestRecords.plausibleFile(3_100));

    assertThat(update.run()).isEqualTo(1);

    assertThat(stored).hasSize(1);
    verify(versions).removeOld();
    verify(downloads)
        .finished(DownloadMonitor.Source.BANK_DIRECTORY, DownloadMonitor.Outcome.UNREACHABLE);
    verifyNoMoreInteractions(downloads);
  }

  /** Fassung ohne geänderte bekannte Einträge: Hinweis ohne Änderungen (R-20). */
  @Test
  @DisplayName("Fassung ohne geänderte bekannte Einträge: Hinweis ohne Änderungen")
  void noNoticeWithoutChanges() {
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, TestRecords.plausibleFile(3_100));

    update.run();

    ArgumentCaptor<DirectoryChanges> changes = ArgumentCaptor.forClass(DirectoryChanges.class);
    verify(notices).changed(any(), changes.capture());
    assertThat(changes.getValue().count()).isZero();
  }

  /** Fassung mit geänderter BIC einer bekannten Bank wird übernommen und gemeldet (R-20). */
  @Test
  @DisplayName("geänderte BIC einer bekannten Bank: übernommen und als Hinweis gemeldet")
  void noticeForChangedBank() {
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, fileWithForgedBic());

    assertThat(update.run()).isEqualTo(1);

    ArgumentCaptor<DirectoryVersion> version = ArgumentCaptor.forClass(DirectoryVersion.class);
    ArgumentCaptor<DirectoryChanges> changes = ArgumentCaptor.forClass(DirectoryChanges.class);
    verify(notices).changed(version.capture(), changes.capture());
    assertThat(version.getValue().validFrom()).isEqualTo(java.time.LocalDate.of(2027, 3, 8));
    assertThat(changes.getValue().first())
        .containsExactly(new Change("10000000", Field.BIC, "MARKDEF1100", "EVILDEFFXXX"));
  }

  /** Fehler beim Speichern des Hinweises verhindert die Übernahme nicht. */
  @Test
  @DisplayName("Fehler beim Speichern des Hinweises verhindert die Übernahme nicht")
  void noticeFailureKeepsUpdate() {
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, fileWithForgedBic());
    doThrow(new IllegalStateException("database")).when(notices).changed(any(), any());

    assertThat(update.run()).isEqualTo(1);
    assertThat(stored).hasSize(1);
  }

  /** Jede Ablehnung geht mit Grund an die Hinweise, auch UNREACHABLE (dort ausgefiltert). */
  @Test
  @DisplayName("Ablehnungen gehen mit Grund an die Hinweise")
  void rejectionsReachNotices() {
    update.run();
    page(FILE, "08.03.2027 bis 06.06.2027");
    server.serve(FILE, TestRecords.plausibleFile(10));
    doThrow(new IllegalStateException("database")).when(notices).rejected("TOO_FEW_BANKS");
    update.run();

    verify(notices).rejected("UNREACHABLE");
    verify(notices).rejected("TOO_FEW_BANKS");
    assertThat(recorded()).hasSize(2);
  }

  /**
   * Builds a plausible file in which the Bundesbank Berlin has another BIC.
   *
   * @return the bytes
   */
  private static byte[] fileWithForgedBic() {
    String text = new String(TestRecords.plausibleFile(3_100), StandardCharsets.ISO_8859_1);
    return text.replace("MARKDEF1100", "EVILDEFFXXX").getBytes(StandardCharsets.ISO_8859_1);
  }

  /** Seitenadresse außerhalb des erlaubten Ursprungs verhindert den Start. */
  @Test
  @DisplayName("Seitenadresse außerhalb des erlaubten Ursprungs verhindert den Start")
  void refusesForeignPageUrl() {
    assertThatThrownBy(() ->
            new BankDirectoryUpdate(
                BankDirectoryUpdate.BUNDESBANK,
                URI.create("https://evil.example/page"),
                versions,
                directory,
                events,
                notices,
                downloads,
                clock))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() ->
            new BankDirectoryUpdate(
                BankDirectoryUpdate.BUNDESBANK,
                URI.create("http://www.bundesbank.de/page"),
                versions,
                directory,
                events,
                notices,
                downloads,
                clock))
        .isInstanceOf(IllegalStateException.class);
  }
}
