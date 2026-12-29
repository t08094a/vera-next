package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.mongodb.client.MongoClient;
import de.vera.next.mandate.CollectionPeriod;
import de.vera.next.mandate.ContributionMandates;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.RunningMandate;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.protection.DataProtector;
import de.vera.next.support.MongoTestSupport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Mandates and sums of a contribution collection for a reference day (027 FR-002 to FR-004, FR-020,
 * FR-022; data-model.md: Auswahl für Bezugstag T; plan T-B1, T-B8). The clock stands at 2026-11-29.
 */
class ContributionMandatesIT extends MandateIntegrationTest {

  private static final LocalDate LAST_YEAR_END = LocalDate.of(2025, 12, 31);

  private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

  private static final LocalDate CUTOFF = LocalDate.of(2026, 2, 28);

  @Autowired private ContributionMandates mandates;
  @Autowired private DataProtector protector;

  /** Aktive und archivierte zählen, eingeschränkte, reduzierte und gelöschte nie. */
  @Test
  @DisplayName("aktive und archivierte zählen, eingeschränkte, reduzierte und gelöschte nie")
  void selectsByStatus() throws Exception {
    TrustedPerson owner = loggedIn();
    int active = number(mandate(owner));
    String archived = mandate(owner);
    storeDirectly(
        archived, new Document("status", "ARCHIVED").append("termination", endingOn("2025-12-31")));
    String deleted = mandate(owner);
    storeDirectly(deleted, new Document("status", "DELETED"));
    String restricted = mandate(owner);
    storeDirectly(restricted, archivedWithMark("restrictedAt"));
    String reduced = mandate(owner);
    storeDirectly(reduced, archivedWithMark("reducedAt"));

    List<RunningMandate> running = running(LAST_YEAR_END, null);

    assertThat(running)
        .extracting(RunningMandate::mandateNumber)
        .containsExactly(active, number(archived));
    assertThat(running).extracting(RunningMandate::archived).containsExactly(false, true);
  }

  /** Der Vertrag darf am Bezugstag enden, aber nicht davor; auch wenn das Archiv noch aussteht. */
  @Test
  @DisplayName("Vertragsende am Bezugstag oder später zählt, davor nicht")
  void selectsByEndOfContract() throws Exception {
    TrustedPerson owner = loggedIn();
    String endsBefore = mandate(owner);
    storeDirectly(endsBefore, new Document("termination", endingOn("2025-12-30")));
    String endsOn = mandate(owner);
    storeDirectly(endsOn, new Document("termination", endingOn("2025-12-31")));
    String endsAfter = mandate(owner);
    storeDirectly(endsAfter, new Document("termination", endingOn("2026-06-30")));

    assertThat(running(LAST_YEAR_END, null))
        .extracting(RunningMandate::mandateNumber)
        .containsExactly(number(endsOn), number(endsAfter));
    assertThat(running(LAST_YEAR_END, null))
        .extracting(RunningMandate::archived)
        .containsExactly(true, false);
    assertThat(running(TODAY, null)).isEmpty();
  }

  /** Es zählt die abgeschlossene Version des Bezugstags; ohne sie gab es keinen Vertrag. */
  @Test
  @DisplayName("nur mit abgeschlossener Version bis zum Bezugstag, offene Versionen zählen nie")
  void selectsByVersion() throws Exception {
    TrustedPerson owner = loggedIn();
    createMandate(owner);
    String later = createClosedMandate(owner);
    versions(later, new TestVersion("2026-01-01", "5000.00"));
    String changed = createClosedMandate(owner);
    versions(
        changed,
        new TestVersion("2025-03-01", "7000.00"),
        new TestVersion("2026-01-01", "9000.00"));
    openVersion(owner, changed);

    assertThat(running(LAST_YEAR_END, null))
        .extracting(RunningMandate::mandateNumber, RunningMandate::totalInsuredSum)
        .containsExactly(tuple(number(changed), new BigDecimal("7000.00")));
    assertThat(running(TODAY, null))
        .extracting(RunningMandate::totalInsuredSum)
        .containsExactly(new BigDecimal("5000.00"), new BigDecimal("9000.00"));
  }

  /** Beide Stände kommen aus den Versionen; ohne Stand am Stichtag bleibt er leer. */
  @Test
  @DisplayName("Stand am Stichtag aus der Version dieses Tages, sonst leer")
  void sumAtCutoff() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = createClosedMandate(owner);
    versions(
        id, new TestVersion("2026-01-01", "150000.00"), new TestVersion("2026-05-01", "120000.00"));

    RunningMandate both = only(running(TODAY, CUTOFF));
    assertThat(both.totalInsuredSum()).isEqualByComparingTo("120000.00");
    assertThat(both.sumAtCutoff()).isEqualByComparingTo("150000.00");
    assertThat(only(running(TODAY, LocalDate.of(2026, 5, 1))).sumAtCutoff())
        .isEqualByComparingTo("120000.00");
    assertThat(only(running(TODAY, null)).sumAtCutoff()).isNull();
    // The cutoff is after the reference day (FR-003).
    assertThat(only(running(LocalDate.of(2026, 2, 27), CUTOFF)).sumAtCutoff()).isNull();
    // The insurance starts after the cutoff (FR-003).
    assertThat(only(running(TODAY, LAST_YEAR_END)).sumAtCutoff()).isNull();
  }

  /** Eine in der Datenbank veränderte Klartextsumme ändert den Beitrag nicht (plan T-B1). */
  @Test
  @DisplayName("veränderte Klartextsumme an der Version bleibt ohne Wirkung")
  void ignoresPlainTotals() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = createClosedMandate(owner);
    versions(
        id, new TestVersion("2026-01-01", "150000.00"), new TestVersion("2026-05-01", "120000.00"));
    change(
        "mandate_versions",
        new Document("mandateId", id),
        new Document("totalSumNew", new Decimal128(new BigDecimal("1.00"))));

    RunningMandate mandate = only(running(TODAY, CUTOFF));

    assertThat(mandate.totalInsuredSum()).isEqualByComparingTo("120000.00");
    assertThat(mandate.sumAtCutoff()).isEqualByComparingTo("150000.00");
  }

  /** Ein nicht lesbares Mandat bricht ab, statt zu fehlen (FR-022). */
  @Test
  @DisplayName("nicht lesbares Mandat oder nicht lesbare Version bricht ab")
  void unreadableEndsReading() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = mandate(owner);
    Binary broken = new Binary(new byte[64]);
    Document stored = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(stored).isNotNull();

    storeDirectly(id, new Document("content", broken));
    assertThatThrownBy(() -> running(TODAY, CUTOFF)).isInstanceOf(RuntimeException.class);

    storeDirectly(id, new Document("content", stored.get("content")));
    assertThat(running(TODAY, CUTOFF)).hasSize(1);
    change("mandate_versions", new Document("mandateId", id), new Document("content", broken));
    assertThatThrownBy(() -> running(TODAY, CUTOFF)).isInstanceOf(RuntimeException.class);
  }

  /** Einzugsermächtigung und Anschrift zählen in der aktuellen Fassung, der Name am Bezugstag. */
  @Test
  @DisplayName("aktuelle Bankverbindung; toString nennt nur die Mandatsnummer")
  void currentMasterData() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = mandate(owner);

    RunningMandate mandate = only(running(TODAY, CUTOFF));

    assertThat(mandate.directDebit()).isTrue();
    assertThat(mandate.iban()).isEqualTo(MandateTestData.IBAN);
    assertThat(mandate).hasToString("RunningMandate[" + number(id) + "]");
  }

  /**
   * Creates a mandate that has applied since 2025.
   *
   * @param owner the trusted person
   * @return the public ID
   * @throws Exception if a request fails
   */
  private String mandate(TrustedPerson owner) throws Exception {
    String id = createClosedMandate(owner);
    versions(id, new TestVersion("2025-01-01", "10000.00"));
    return id;
  }

  /**
   * Replaces the closed versions of a mandate.
   *
   * @param id the mandate
   * @param versions the versions
   */
  private void versions(String id, TestVersion... versions) {
    VersionedTestMandates.replaceVersions(mongo, protector, id, versions);
  }

  /**
   * Changes documents with full rights, as an attacker in the database could.
   *
   * @param collection the collection
   * @param filter the documents
   * @param set the fields to set
   */
  private static void change(String collection, Document filter, Document set) {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection(collection)
          .updateMany(filter, new Document("$set", set));
    }
  }

  /**
   * Reads the running mandates.
   *
   * @param referenceDate the reference day
   * @param cutoff the cutoff, or {@code null}
   * @return the mandates in their order
   */
  private List<RunningMandate> running(LocalDate referenceDate, @Nullable LocalDate cutoff) {
    List<RunningMandate> found = new ArrayList<>();
    mandates.forEachRunning(
        new CollectionPeriod(
            referenceDate,
            cutoff,
            referenceDate.withDayOfYear(1),
            referenceDate.with(TemporalAdjusters.lastDayOfYear())),
        found::add);
    return found;
  }

  /**
   * The only mandate that was read.
   *
   * @param running the mandates
   * @return the mandate
   */
  private static RunningMandate only(List<RunningMandate> running) {
    assertThat(running).hasSize(1);
    return running.getFirst();
  }

  /**
   * Reads the mandate number.
   *
   * @param id the public ID
   * @return the number
   */
  private int number(String id) {
    Document stored = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(stored).isNotNull();
    return stored.getInteger("mandateNumber");
  }

  /**
   * An ordinary termination.
   *
   * @param day the last day of the contract
   * @return the stored form
   */
  private static Document endingOn(String day) {
    return new Document("kind", "ORDINARY")
        .append("endsOn", day)
        .append("receivedOn", "2025-06-01");
  }

  /**
   * An archived mandate with a mark of the retention run.
   *
   * @param mark the field of the mark
   * @return the fields to set
   */
  private Document archivedWithMark(String mark) {
    return new Document("status", "ARCHIVED")
        .append("termination", endingOn("2025-12-31"))
        .append("retention", new Document(mark, Date.from(clock.instant())));
  }
}
