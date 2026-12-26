package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Integration tests of reading own mandates (tasks.md T070; US3; FR-023, FR-024, FR-045, FR-056,
 * FR-065; SC-013).
 */
class ReadMandatesIT extends MandateIntegrationTest {

  @MockitoSpyBean private SecurityEventLog events;

  /**
   * IDs of a list answer.
   *
   * @param result the result
   * @return the IDs in order
   * @throws Exception if the body cannot be read
   */
  private static List<String> ids(MvcResult result) throws Exception {
    return JsonPath.read(body(result), "$.items[*].id");
  }

  /** Scenario 1: the list has all own mandates, sorted by number, and none of others. */
  @Test
  @DisplayName("Liste enthält nur eigene Mandate, nach Nummer sortiert, ohne Bankverbindung")
  void listsOnlyOwnMandates() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String first = createMandate(a);
    String foreign = createMandate(b);
    String second = createMandate(a);

    MvcResult result = get(a, "/api/mandates");

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(ids(result)).containsExactly(first, second).doesNotContain(foreign);
    String body = body(result);
    assertThat((Integer) JsonPath.read(body, "$.totalItems")).isEqualTo(2);
    assertThat((String) JsonPath.read(body, "$.items[0].policyholderName"))
        .isEqualTo(MandateTestData.NAME);
    assertThat((String) JsonPath.read(body, "$.items[0].city")).isEqualTo("München");
    assertThat((String) JsonPath.read(body, "$.items[0].validFrom")).isEqualTo("2026-01-01");
    assertThat((String) JsonPath.read(body, "$.items[0].status")).isEqualTo("ACTIVE");
    assertThat(body).doesNotContain(MandateTestData.IBAN).doesNotContain("bankAccount");
  }

  /** The list shows active mandates by default; archived ones can be chosen (FR-023, FR-065). */
  @Test
  @DisplayName("standardmäßig aktive, archivierte wählbar; wirksamer Status")
  void activeByDefaultArchivedSelectable() throws Exception {
    TrustedPerson a = loggedIn();
    String active = createMandate(a);
    String terminated = createMandate(a);
    String archived = createMandate(a);
    String endedLastYear = createMandate(a);
    storeDirectly(terminated, termination("2026-12-31"));
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    storeDirectly(endedLastYear, termination("2025-12-31"));

    MvcResult activeList = get(a, "/api/mandates");
    MvcResult archivedList = get(a, "/api/mandates?status=ARCHIVED");

    assertThat(ids(activeList)).containsExactly(active, terminated);
    assertThat((String) JsonPath.read(body(activeList), "$.items[1].terminationEndsOn"))
        .isEqualTo("2026-12-31");
    assertThat((String) JsonPath.read(body(activeList), "$.items[1].terminationKind"))
        .isEqualTo("ORDINARY");
    assertThat(ids(archivedList)).containsExactly(archived, endedLastYear);
    List<String> statuses = JsonPath.read(body(archivedList), "$.items[*].status");
    assertThat(statuses).containsOnly("ARCHIVED");
  }

  /** Deleted mandates are never returned (data-model.md: Zustände). */
  @Test
  @DisplayName("gelöschte Mandate werden nie ausgegeben")
  void neverReturnsDeleted() throws Exception {
    TrustedPerson a = loggedIn();
    String deleted = createMandate(a);
    storeDirectly(deleted, new Document("status", "DELETED"));

    assertThat(ids(get(a, "/api/mandates"))).isEmpty();
    assertThat(ids(get(a, "/api/mandates?status=ARCHIVED"))).isEmpty();
    assertThat(get(a, "/api/mandates/" + deleted).getResponse().getStatus()).isEqualTo(404);
  }

  /** Pages of at most 100 mandates. */
  @Test
  @DisplayName("Seiten mit höchstens 100 Einträgen")
  void pages() throws Exception {
    TrustedPerson a = loggedIn();
    String first = createMandate(a);
    String second = createMandate(a);
    String third = createMandate(a);

    MvcResult firstPage = get(a, "/api/mandates?size=2");
    MvcResult secondPage = get(a, "/api/mandates?size=2&page=1");

    assertThat(ids(firstPage)).containsExactly(first, second);
    assertThat((Integer) JsonPath.read(body(firstPage), "$.totalItems")).isEqualTo(3);
    assertThat((Integer) JsonPath.read(body(firstPage), "$.size")).isEqualTo(2);
    assertThat(ids(secondPage)).containsExactly(third);
  }

  /**
   * Parameters out of range are rejected as malformed requests.
   *
   * @param query the query of the case
   */
  @ParameterizedTest
  @ValueSource(
      strings = {"size=101", "size=0", "page=-1", "page=100001", "status=DELETED", "size=x"})
  @DisplayName("unzulässige Parameter → 400")
  void rejectsBadParameters(String query) throws Exception {
    TrustedPerson a = loggedIn();

    assertThat(get(a, "/api/mandates?" + query).getResponse().getStatus()).isEqualTo(400);
  }

  /** Scenario 2: the view shows every field. */
  @Test
  @DisplayName("Ansicht zeigt alle erfassten Felder")
  void showsAllFields() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = get(a, "/api/mandates/" + id);

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    String body = body(result);
    assertThat((String) JsonPath.read(body, "$.content.policyholder.lastName"))
        .isEqualTo(MandateTestData.NAME);
    assertThat((String) JsonPath.read(body, "$.content.policyholder.contact.email"))
        .isEqualTo("erika@example.org");
    assertThat((String) JsonPath.read(body, "$.content.bankAccount.iban"))
        .isEqualTo(MandateTestData.IBAN);
    assertThat((String) JsonPath.read(body, "$.content.memberSince")).isEqualTo("2010-05-01");
    assertThat((String) JsonPath.read(body, "$.content.internalNote"))
        .isEqualTo("interne Bemerkung\nzweite Zeile");
    assertThat((String) JsonPath.read(body, "$.content.insuredSums.clearanceAndSalvageCosts"))
        .isEqualTo("99.20");
    assertThat((String) JsonPath.read(body, "$.totalSumNew")).isEqualTo("3400.00");
    assertThat((Integer) JsonPath.read(body, "$.mandateNumber")).isBetween(10000, 99999);
    assertThat((Boolean) JsonPath.read(body, "$.documentsHandoverEditable")).isTrue();
  }

  /** An ended contract of an earlier year is shown as archived without deadlines (FR-065). */
  @Test
  @DisplayName("Ansicht mit wirksamem Status archiviert und ohne Fristen")
  void viewUsesEffectiveStatus() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    storeDirectly(id, termination("2025-12-31"));

    String body = body(get(a, "/api/mandates/" + id));

    assertThat((String) JsonPath.read(body, "$.status")).isEqualTo("ARCHIVED");
    assertThat((String) JsonPath.read(body, "$.termination.endsOn")).isEqualTo("2025-12-31");
    Object deletableUntil = JsonPath.read(body, "$.deletableUntil");
    assertThat(deletableUntil).isNull();
    assertThat((Boolean) JsonPath.read(body, "$.documentsHandoverEditable")).isFalse();
  }

  /** Scenario 5: list and view reads are recorded with user and the shown mandates. */
  @Test
  @DisplayName("Lesezugriffe werden mit Benutzer und angezeigten Mandaten protokolliert")
  void recordsReads() throws Exception {
    TrustedPerson a = loggedIn();
    String first = createMandate(a);
    String second = createMandate(a);

    get(a, "/api/mandates");
    get(a, "/api/mandates/" + second);

    Document list =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "MANDATE_LIST_READ"))
            .first();
    assertThat(list).isNotNull();
    assertThat(list.get("userId")).isEqualTo(a.id().value());
    assertThat(list.getList("subjectIds", String.class)).containsExactly(first, second);
    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_READ").append("subjectIds", List.of(second))))
        .isEqualTo(2);
  }

  /** Without recorded read no data is returned (FR-045, SC-013). */
  @Test
  @DisplayName("ohne Protokolleintrag 503 und keine Mandatsdaten")
  void noDataWithoutReadEvent() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.MANDATE_READ, new IllegalStateException()))
        .when(events)
        .record(
            argThat(event ->
                event.type() == SecurityEventType.MANDATE_LIST_READ
                    || event.type() == SecurityEventType.MANDATE_READ));

    MvcResult list = get(a, "/api/mandates");
    MvcResult view = get(a, "/api/mandates/" + id);

    assertThat(list.getResponse().getStatus()).isEqualTo(503);
    assertThat(view.getResponse().getStatus()).isEqualTo(503);
    assertThat(body(list) + body(view))
        .doesNotContain("Mustermann")
        .doesNotContain("München")
        .doesNotContain(id);
  }

  /** FR-056: the 301st read within 10 minutes is rejected. */
  @Test
  @DisplayName("301. Abruf in 10 Minuten → 429")
  void limitsReads() throws Exception {
    TrustedPerson a = loggedIn();
    Instant now = clock.instant();
    long window = now.getEpochSecond() / 600;
    mongo
        .getCollection("usage_limits")
        .insertOne(
            new Document("_id", a.id() + ":MANDATE_READ:T" + window)
                .append("count", 300)
                .append("userId", a.id().value())
                .append("kind", "MANDATE_READ")
                .append("expireAt", Date.from(now.plusSeconds(3600))));

    MvcResult result = get(a, "/api/mandates");

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    assertThat(count("security_events", new Document("type", "MANDATE_LIST_READ"))).isZero();
  }

  /**
   * A stored ordinary termination.
   *
   * @param endsOn the end of the contract
   * @return the field to set
   */
  private static Document termination(String endsOn) {
    return new Document(
        "termination",
        new Document("kind", "ORDINARY")
            .append("endsOn", endsOn)
            .append("receivedOn", "2026-03-01"));
  }
}
