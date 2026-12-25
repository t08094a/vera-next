package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import com.mongodb.client.model.UpdateOptions;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.support.MongoTestSupport;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Totals at the cutoffs for the dialog that closes a version (027 US5; FR-013 to FR-015; plan
 * T-B6). The test clock stands at 2026-11-29 and the valid-from date may lie 12 months ahead, so
 * the answer covers 2026 and 2027.
 */
class ContributionFloorsIT extends ContributionTestSupport {

  /**
   * Asks for the totals of a mandate.
   *
   * @param person the trusted person
   * @param id the mandate
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult floors(TrustedPerson person, String id) throws Exception {
    return get(person, "/api/mandates/" + id + "/versions/open/contribution-floors");
  }

  /**
   * Reads the totals of an own mandate with open version.
   *
   * @param person the trusted person
   * @param id the mandate
   * @return the entries
   * @throws Exception if the request fails or is refused
   */
  private List<JsonNode> read(TrustedPerson person, String id) throws Exception {
    MvcResult result = floors(person, id);
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    return json(result).path("floors").valueStream().toList();
  }

  /**
   * A mandate with closed versions and an open one.
   *
   * @param owner the trusted person
   * @param versions the closed versions
   * @return the public ID
   * @throws Exception if a request fails
   */
  private String opened(TrustedPerson owner, TestVersion... versions) throws Exception {
    String id = contract(owner, MandateTestData.valid(), versions);
    openVersion(owner, id);
    return id;
  }

  /**
   * The body of a refusal without the correlation ID, which differs per request.
   *
   * @param result the result
   * @return the body
   * @throws Exception if the body is no JSON
   */
  private static String withoutCorrelationId(MvcResult result) throws Exception {
    ObjectNode node = (ObjectNode) json(result);
    node.remove("correlationId");
    return node.toString();
  }

  /** Beispiel B: Stand am Stichtag für jedes Jahr, in das „gültig ab“ fallen kann. */
  @Test
  @DisplayName("Stand am Stichtag für 2026 und 2027, ohne Prämiensatz und Beitrag")
  void everyPossibleYear() throws Exception {
    TrustedPerson owner = loggedIn();
    String id =
        opened(
            owner,
            new TestVersion("2026-01-01", "150000.00"),
            new TestVersion("2026-06-01", "120000.00"));

    List<JsonNode> floors = read(owner, id);

    assertThat(floors).hasSize(2);
    for (JsonNode floor : floors) {
      assertThat(floor.propertyNames())
          .containsExactlyInAnyOrder(
              "fiscalYear", "start", "end", "reductionCutoff", "sumAtCutoff");
    }
    assertThat(floors.get(0).path("fiscalYear").asString()).isEqualTo("2026");
    assertThat(floors.get(0).path("start").asString()).isEqualTo("2026-01-01");
    assertThat(floors.get(0).path("end").asString()).isEqualTo("2026-12-31");
    assertThat(floors.get(0).path("reductionCutoff").asString()).isEqualTo("2026-02-28");
    assertThat(floors.get(0).path("sumAtCutoff").asString()).isEqualTo("150000.00");
    assertThat(floors.get(1).path("fiscalYear").asString()).isEqualTo("2027");
    assertThat(floors.get(1).path("reductionCutoff").asString()).isEqualTo("2027-02-28");
    assertThat(floors.get(1).path("sumAtCutoff").asString()).isEqualTo("120000.00");
  }

  /** Neuaufnahme nach dem Stichtag: für dieses Jahr gibt es keinen Stand. */
  @Test
  @DisplayName("Neuaufnahme nach dem Stichtag: 2026 ohne Stand, 2027 mit Stand")
  void newAfterCutoff() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = opened(owner, new TestVersion("2026-05-01", "100000.00"));

    List<JsonNode> floors = read(owner, id);

    assertThat(floors.get(0).has("sumAtCutoff")).isTrue();
    assertThat(floors.get(0).path("sumAtCutoff").isNull()).isTrue();
    assertThat(floors.get(1).path("sumAtCutoff").asString()).isEqualTo("100000.00");
  }

  /** Einstellungen: Jahre ohne Stichtag fehlen, ein geänderter Stichtag gilt sofort. */
  @Test
  @DisplayName("Jahr ohne Stichtag fehlt; geänderter Stichtag und Wirtschaftsjahr gelten")
  void followsSettings() throws Exception {
    configure(administrator());
    TrustedPerson owner = loggedIn();
    String id =
        opened(
            owner,
            new TestVersion("2026-01-01", "150000.00"),
            new TestVersion("2026-03-15", "120000.00"));
    setCutoffs(
        List.of(
            new Document("month", 3)
                .append("day", 31)
                .append("validFrom", "2000-01-01")
                .append("validUntil", "2026-12-31")));

    List<JsonNode> floors = read(owner, id);
    assertThat(floors).hasSize(1);
    assertThat(floors.get(0).path("reductionCutoff").asString()).isEqualTo("2026-03-31");
    assertThat(floors.get(0).path("sumAtCutoff").asString()).isEqualTo("120000.00");

    mongo
        .getCollection("contribution_settings")
        .updateOne(new Document(), new Document("$set", new Document("fiscalYearStart", "07-01")));
    List<JsonNode> july = read(owner, id);
    assertThat(july).hasSize(1);
    assertThat(july.get(0).path("fiscalYear").asString()).isEqualTo("2026/27");
    assertThat(july.get(0).path("reductionCutoff").asString()).isEqualTo("2027-03-31");
  }

  /** Die Jahre reichen bis zum spätesten zulässigen „gültig ab“ (020 FR-019). */
  @Test
  @DisplayName("36 Monate voraus erlaubt: Stand für 2026 bis 2029")
  void untilLatestValidFrom() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = opened(owner, new TestVersion("2026-01-01", "150000.00"));
    mongo
        .getCollection("organisation")
        .updateOne(
            new Document("_id", "sum_limits"),
            new Document(
                "$set",
                new Document("versionValidFromMonths", 36)
                    .append("clearanceMaxPercent", "10")
                    .append("version", 1L)),
            new UpdateOptions().upsert(true));

    assertThat(read(owner, id).stream().map(floor -> floor.path("fiscalYear").asString()))
        .containsExactly("2026", "2027", "2028", "2029");
  }

  /** Fremd, unbekannt, gelöscht und eingeschränkt: gleiche 404 ohne Summe (FR-015). */
  @Test
  @DisplayName("fremdes, unbekanntes, gelöschtes und eingeschränktes Mandat: gleiche 404")
  void notAccessible() throws Exception {
    TrustedPerson owner = loggedIn();
    TrustedPerson other = loggedIn();
    TestVersion version = new TestVersion("2026-01-01", "150000.00");
    String foreign = opened(other, version);
    String restricted = opened(owner, version);
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));

    String deleted = opened(owner, version);
    MvcResult deletion =
        postJson(
            owner,
            "/api/mandates/" + deleted + "/deletion",
            "{\"version\":" + versionOf(owner, deleted) + ",\"confirmed\":true}");
    assertThat(deletion.getResponse().getStatus()).as(body(deletion)).isEqualTo(204);

    MvcResult unknown = floors(owner, "AAAAAAAAAAAAAAAAAAAAAA");

    assertThat(unknown.getResponse().getStatus()).isEqualTo(404);
    for (String id : List.of(foreign, deleted, restricted)) {
      MvcResult refused = floors(owner, id);
      assertThat(refused.getResponse().getStatus()).isEqualTo(404);
      assertThat(withoutCorrelationId(refused)).isEqualTo(withoutCorrelationId(unknown));
    }
  }

  /** Ohne offene Version gibt es nichts abzuschließen. */
  @Test
  @DisplayName("keine offene Version: 409 VERSION_NOT_OPEN")
  void noOpenVersion() throws Exception {
    TrustedPerson owner = loggedIn();
    String id =
        contract(owner, MandateTestData.valid(), new TestVersion("2026-01-01", "150000.00"));

    assertThat(conflict(floors(owner, id))).isEqualTo("VERSION_NOT_OPEN");
  }

  /** Jeder Abruf wird wie das Lesen des Mandats protokolliert; ohne Protokoll keine Antwort. */
  @Test
  @DisplayName("Lesezugriff protokolliert; lässt er sich nicht protokollieren, keine Antwort")
  void recorded() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = opened(owner, new TestVersion("2026-01-01", "150000.00"));
    Document reads = new Document("type", "MANDATE_READ").append("userId", owner.id().value());
    long before = count("security_events", reads);

    read(owner, id);

    assertThat(count("security_events", reads) - before).isEqualTo(1);
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      var database = client.getDatabase(MongoTestSupport.DATABASE);
      database.runCommand(
          new Document("collMod", "security_events")
              .append("validator", new Document("type", new Document("$ne", "MANDATE_READ")))
              .append("validationAction", "error"));
      try {
        MvcResult refused = floors(owner, id);
        assertThat(refused.getResponse().getStatus()).isEqualTo(503);
        assertThat(body(refused)).doesNotContain("150000");
      } finally {
        database.runCommand(
            new Document("collMod", "security_events").append("validator", new Document()));
      }
    }
  }
}
