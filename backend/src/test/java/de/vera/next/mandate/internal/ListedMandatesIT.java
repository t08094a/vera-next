package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.internal.list.ListDirection;
import de.vera.next.mandate.internal.list.ListSort;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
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

/** Reading of the mandates for the list (028 FR-005, FR-014, FR-015; research R2; T023). */
@ExtendWith(OutputCaptureExtension.class)
class ListedMandatesIT extends MandateIntegrationTest {

  @Autowired private ListedMandates listed;
  @Autowired private MandateRepository mandates;
  @Autowired private ContentProtection protection;

  /**
   * Reads the mandates of a status.
   *
   * @param person the trusted person
   * @param status the status
   * @return the IDs in order
   */
  private List<String> ids(TrustedPerson person, ListedStatus status) {
    return listed.read(person.id(), status, clock.instant()).entries().stream()
        .map(ListEntry::id)
        .toList();
  }

  /**
   * A stored termination.
   *
   * @param kind the kind
   * @param endsOn the end of the contract
   * @return the field to set
   */
  private static Document termination(String kind, String endsOn) {
    return new Document("termination", new Document("kind", kind).append("endsOn", endsOn));
  }

  /** Every line of the table „Status“ in data-model.md. */
  @Test
  @DisplayName("jeder Status enthält genau seine Mandate, nie eingeschränkte, gelöschte, fremde")
  void statuses() throws Exception {
    TrustedPerson person = loggedIn();
    createMandate(loggedIn());
    String running = createMandate(person);
    String terminated = createMandate(person);
    storeDirectly(terminated, termination("ORDINARY", "2026-12-31"));
    String endedLastYear = createMandate(person);
    storeDirectly(endedLastYear, termination("ORDINARY", "2025-12-31"));
    String archived = createMandate(person);
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    String excluded = createMandate(person);
    storeDirectly(excluded, termination("NON_PAYMENT", "2026-03-15").append("status", "ARCHIVED"));
    String restricted = createMandate(person);
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    storeDirectly(createMandate(person), new Document("status", "DELETED"));

    assertThat(ids(person, ListedStatus.RUNNING)).containsExactly(running, terminated);
    assertThat(ids(person, ListedStatus.TERMINATED)).containsExactly(terminated);
    assertThat(ids(person, ListedStatus.ARCHIVED))
        .containsExactly(endedLastYear, archived, excluded);
    assertThat(ids(person, ListedStatus.ALL))
        .containsExactly(running, terminated, endedLastYear, archived, excluded);
  }

  /** Groups of 50 go on from the last number; an exactly full group is followed by an empty one. */
  @Test
  @DisplayName("Gruppen zu 50 nach Nummer, jedes Mandat einmal")
  void readsInGroups() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument template = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    StoredContent content = protection.decrypt(template);
    for (int i = 0; i < 99; i++) {
      copy(template, content, i);
    }

    ListedMandates.Result result = listed.read(person.id(), ListedStatus.RUNNING, clock.instant());

    assertThat(result.unreadable()).isZero();
    assertThat(result.entries()).hasSize(100).doesNotHaveDuplicates();
    assertThat(result.entries())
        .extracting(ListEntry::mandateNumber)
        .isSorted()
        .startsWith(template.mandateNumber());
  }

  /**
   * An unreadable mandate is counted and logged with its ID only; the others are read.
   *
   * @param output the captured technical log
   */
  @Test
  @DisplayName("unlesbares Mandat gezählt, die übrigen gelesen, Protokoll nur mit Kennung")
  void countsUnreadable(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    String broken = createMandate(person);
    String readable = createMandate(person);
    storeDirectly(broken, new Document("content", new Binary(new byte[64])));

    ListedMandates.Result result = listed.read(person.id(), ListedStatus.RUNNING, clock.instant());

    assertThat(result.unreadable()).isEqualTo(1);
    assertThat(result.entries()).extracting(ListEntry::id).containsExactly(readable);
    assertThat(output.getAll()).contains("mandate_list_mandate_unreadable mandate=" + broken);
  }

  /** A failing database ends the request instead of making mandates look unreadable. */
  @Test
  @DisplayName("Ausfall der Datenbank beendet den Abruf und gilt nicht als unlesbares Mandat")
  void databaseFailureEndsRequest() throws Exception {
    TrustedPerson person = loggedIn();
    createMandate(person);
    ContentProtection failing = spy(protection);
    doThrow(new DataAccessResourceFailureException("down")).when(failing).decrypt(any());
    ListedMandates reading = new ListedMandates(mandates, failing);

    assertThatThrownBy(() -> reading.read(person.id(), ListedStatus.RUNNING, clock.instant()))
        .isInstanceOf(DataAccessResourceFailureException.class);
  }

  /**
   * Stores a readable copy of a mandate with another ID and number.
   *
   * @param template the mandate
   * @param content its content
   * @param index the index of the copy
   */
  private void copy(MandateDocument template, StoredContent content, int index) {
    String id = String.format(Locale.ROOT, "%022d", index);
    mandates.insert(
        new MandateDocument(
            id,
            90_000 + index,
            template.ownerId(),
            template.status(),
            null,
            null,
            List.of(),
            template.dataKey(),
            0,
            UUID.randomUUID(),
            template.createdAt(),
            template.updatedAt(),
            protection.encrypt(content, template.dataKey(), id),
            null,
            null,
            List.of()));
  }

  /**
   * Every order shows every mandate exactly once, also with equal values: here only the numbers
   * differ (SC-004).
   */
  @Test
  @DisplayName("120 Mandate: in jeder Sortierung über alle Seiten jedes genau einmal")
  void everyOrderShowsEveryMandateOnce() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument template = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    StoredContent content = protection.decrypt(template);
    for (int i = 0; i < 119; i++) {
      copy(template, content, i);
    }

    for (ListSort sort : ListSort.values()) {
      for (ListDirection direction : ListDirection.values()) {
        List<Integer> numbers = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
          String json =
              "{\"sort\":\"%s\",\"direction\":\"%s\",\"page\":%d}".formatted(sort, direction, page);
          List<Integer> shown = JsonPath.read(body(list(person, json)), "$.items[*].mandateNumber");
          assertThat(shown).as(json).hasSize(page < 2 ? 50 : 20);
          numbers.addAll(shown);
        }
        assertThat(numbers).as("%s %s", sort, direction).hasSize(120).doesNotHaveDuplicates();
      }
    }
  }
}
