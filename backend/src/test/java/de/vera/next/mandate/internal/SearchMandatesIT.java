package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.internal.SearchMandates.ClosedVersion;
import de.vera.next.mandate.internal.SearchMandates.Scope;
import de.vera.next.mandate.internal.SearchMandates.SearchableMandate;
import de.vera.next.mandate.internal.SearchMandates.Visitor;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;

/**
 * Reading of the mandates for the search (026 FR-007, FR-013, FR-014; research R2, R4; tasks.md
 * T011, T037).
 */
@ExtendWith(OutputCaptureExtension.class)
class SearchMandatesIT extends MandateIntegrationTest {

  @Autowired private SearchMandates search;
  @Autowired private MandateRepository mandates;
  @Autowired private MandateVersionStore versions;
  @Autowired private ContentProtection protection;

  /** Groups go on from the last number and contain every own mandate once. */
  @Test
  @DisplayName("Gruppen zu 10 nach Nummer, jedes eigene Mandat einmal, kein fremdes")
  void readsInGroups() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String own = createMandate(a);
    createMandate(b);
    MandateDocument template = mandates.findOwn(a.id(), own).orElseThrow();
    for (int i = 0; i < 12; i++) {
      copy(template, i);
    }
    Scope scope = new Scope(a.id(), false, false, clock.instant());

    // The copies carry the ciphertext of another mandate, so they cannot be read (020 FR-021).
    Collector first = new Collector(Integer.MAX_VALUE);
    Integer last = search.next(scope, 0, first);
    assertThat(first.found.size() + first.unreadable).isEqualTo(10);
    assertThat(last).isNotNull();
    Collector second = new Collector(Integer.MAX_VALUE);

    assertThat(search.next(scope, last, second)).isNull();
    assertThat(second.found.size() + second.unreadable).isEqualTo(3);
    assertThat(first.found).extracting(SearchableMandate::id).containsExactly(own);
    assertThat(second.found).isEmpty();
  }

  /** The visitor may stop before each mandate and each closed version (T037). */
  @Test
  @DisplayName("hört vor dem nächsten Mandat und vor der nächsten Version auf")
  void stopsWhenAsked() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    openVersion(person, id);
    createMandate(person);
    Scope scope = new Scope(person.id(), false, true, clock.instant());

    Collector atVersion = new Collector(1);
    assertThat(search.next(scope, 0, atVersion)).isNull();
    assertThat(atVersion.found).isEmpty();
    assertThat(atVersion.unreadable).isZero();

    Collector afterFirst = new Collector(2);
    assertThat(search.next(scope, 0, afterFirst)).isNull();
    assertThat(afterFirst.found).extracting(SearchableMandate::id).containsExactly(id);
  }

  /** The versions of a mandate are only loaded when it is its turn, so memory stays bounded. */
  @Test
  @DisplayName("lädt Versionen erst, wenn das Mandat an der Reihe ist")
  void loadsVersionsPerMandate() throws Exception {
    TrustedPerson person = loggedIn();
    openVersion(person, createClosedMandate(person));
    MandateVersionStore store = spy(versions);
    SearchMandates observed = new SearchMandates(mandates, store, protection);

    observed.next(new Scope(person.id(), false, true, clock.instant()), 0, new Collector(0));

    verify(store, never()).snapshots(any(), any());
  }

  /** A failing database ends the search instead of making mandates look unreadable. */
  @Test
  @DisplayName("Ausfall der Datenbank beendet die Suche und gilt nicht als unlesbares Mandat")
  void databaseFailureEndsSearch() throws Exception {
    TrustedPerson person = loggedIn();
    openVersion(person, createClosedMandate(person));
    MandateVersionStore store = spy(versions);
    doThrow(new DataAccessResourceFailureException("down")).when(store).snapshots(any(), any());
    SearchMandates failing = new SearchMandates(mandates, store, protection);
    Scope scope = new Scope(person.id(), false, true, clock.instant());
    Collector collector = new Collector(Integer.MAX_VALUE);

    assertThatThrownBy(() -> failing.next(scope, 0, collector))
        .isInstanceOf(DataAccessResourceFailureException.class);
    assertThat(collector.unreadable).isZero();
  }

  /** The effective status decides; restricted and deleted mandates are never read. */
  @Test
  @DisplayName("archivierte nur auf Wunsch, eingeschränkte und gelöschte nie")
  void respectsStatus() throws Exception {
    TrustedPerson person = loggedIn();
    String active = createMandate(person);
    String archived = createMandate(person);
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    String ended = createMandate(person);
    storeDirectly(
        ended,
        new Document(
            "termination", new Document("kind", "ORDINARY").append("endsOn", "2025-12-31")));
    String restricted = createMandate(person);
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    String deleted = createMandate(person);
    storeDirectly(deleted, new Document("status", "DELETED"));

    List<SearchableMandate> onlyActive = read(person, false, false).found;
    List<SearchableMandate> all = read(person, true, false).found;

    assertThat(onlyActive).extracting(SearchableMandate::id).containsExactly(active);
    assertThat(all).extracting(SearchableMandate::id).containsExactly(active, archived, ended);
    assertThat(all).extracting(SearchableMandate::archived).containsExactly(false, true, true);
    assertThat(one(person, restricted)).isEmpty();
    assertThat(one(person, deleted)).isEmpty();
  }

  /** Only the versions from the one valid today on are read unless all are asked for (R4). */
  @Test
  @DisplayName("nötige Versionen: ab der heute gültigen, auf Wunsch alle")
  void readsNeededVersions() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addGeneralPosition(person, id, 0, "deadStock", "10.00");
    closeVersion(person, id);
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "20.00");
    closeVersion(person, id);

    SearchableMandate closed = only(read(person, false, false));
    assertThat(closed.draft()).isNull();
    assertThat(closed.closed()).extracting(ClosedVersion::number).containsExactly(2);
    assertThat(closed.closed().getFirst().content().positions()).hasSize(2);

    openVersion(person, id);
    SearchableMandate open = only(read(person, false, false));
    assertThat(open.draft()).isNotNull();
    assertThat(open.closed()).extracting(ClosedVersion::number).containsExactly(2);

    SearchableMandate all = only(read(person, false, true));
    assertThat(all.closed()).extracting(ClosedVersion::number).containsExactly(2, 1);
    assertThat(all.closed().getLast().content().positions()).hasSize(1);
    assertThat(only(one(person, id).orElseThrow()).closed())
        .extracting(ClosedVersion::number)
        .containsExactly(2, 1);
  }

  /**
   * An unreadable mandate is reported and logged with its ID only; the others are read.
   *
   * @param output the captured technical log
   */
  @Test
  @DisplayName("unlesbares Mandat gemeldet, die übrigen gelesen, Protokoll nur mit ID")
  void reportsUnreadable(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    String broken = createMandate(person);
    String readable = createMandate(person);
    storeDirectly(broken, new Document("content", new Binary(new byte[64])));

    Collector result = read(person, false, false);

    assertThat(result.unreadable).isEqualTo(1);
    assertThat(result.found).extracting(SearchableMandate::id).containsExactly(readable);
    assertThat(output.getAll()).contains("position_search_mandate_unreadable mandate=" + broken);
    assertThat(one(person, broken).orElseThrow().unreadable).isEqualTo(1);
  }

  /**
   * Reads the first group of the own mandates.
   *
   * @param person the trusted person
   * @param includeArchived whether archived mandates are read too
   * @param allVersions whether all versions are read
   * @return what was read
   */
  private Collector read(TrustedPerson person, boolean includeArchived, boolean allVersions) {
    Collector collector = new Collector(Integer.MAX_VALUE);
    Scope scope = new Scope(person.id(), includeArchived, allVersions, clock.instant());
    assertThat(search.next(scope, 0, collector)).isNull();
    return collector;
  }

  /**
   * Reads one mandate with all versions.
   *
   * @param person the trusted person
   * @param id the mandate
   * @return what was read, empty if the mandate is not accessible
   */
  private Optional<Collector> one(TrustedPerson person, String id) {
    Collector collector = new Collector(Integer.MAX_VALUE);
    Scope scope = new Scope(person.id(), false, true, clock.instant());
    return search.one(scope, id, null, collector) ? Optional.of(collector) : Optional.empty();
  }

  /**
   * The only mandate that was read.
   *
   * @param collector what was read
   * @return the mandate
   */
  private static SearchableMandate only(Collector collector) {
    assertThat(collector.found).hasSize(1);
    return collector.found.getFirst();
  }

  /** Collects what is read and stops after a number of steps. */
  private static final class Collector implements Visitor {

    private final List<SearchableMandate> found = new ArrayList<>();
    private int unreadable;
    private int steps;

    /**
     * Creates the collector.
     *
     * @param steps how often reading may proceed
     */
    Collector(int steps) {
      this.steps = steps;
    }

    @Override
    public boolean proceed() {
      return steps-- > 0;
    }

    @Override
    public void visit(SearchableMandate mandate) {
      found.add(mandate);
    }

    @Override
    public void unreadable() {
      unreadable++;
    }
  }

  /**
   * Stores a copy of a mandate with another ID and number.
   *
   * @param template the mandate
   * @param index the index of the copy
   */
  private void copy(MandateDocument template, int index) {
    mandates.insert(
        new MandateDocument(
            String.format(java.util.Locale.ROOT, "%022d", index),
            90_000 + index,
            template.ownerId(),
            template.status(),
            null,
            null,
            template.pastTerminations(),
            template.dataKey(),
            0,
            UUID.randomUUID(),
            template.createdAt(),
            template.updatedAt(),
            template.content(),
            template.openVersion(),
            template.sumsReviewedOn(),
            List.of()));
  }
}
