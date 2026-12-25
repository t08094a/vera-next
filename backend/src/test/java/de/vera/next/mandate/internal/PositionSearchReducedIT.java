package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.support.MongoTestSupport;
import java.util.Date;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Search in a mandate that the retention run has reduced (026 FR-007, edge case; 004 FR-003;
 * tasks.md T038). The run itself uses another database role, so the test stores its result.
 */
class PositionSearchReducedIT extends MandateIntegrationTest {

  @Autowired private MandateRepository mandates;
  @Autowired private MandateVersionStore versions;
  @Autowired private ContentProtection protection;

  /** Title and plate stay, description and remarks are gone, also in earlier versions. */
  @Test
  @DisplayName("reduziertes Mandat: nur in den noch vorhandenen Angaben gefunden, auch Versionen")
  void findsOnlyWhatIsLeft() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    MvcResult added =
        postJson(
            person,
            "/api/mandates/" + id + "/positions",
            "{\"version\":0,\"position\":{\"kind\":\"VEHICLE\",\"insuredSum\":\"deadStock\","
                + "\"title\":\"Schlepper\",\"amount\":\"100.00\",\"quantity\":\"1\","
                + "\"description\":\"Beschreibwort\",\"internalNote\":\"Internwort\","
                + "\"publicNote\":\"Externwort\","
                + "\"vehicle\":{\"registrationPlate\":\"NEA-AB 123\"}}}");
    assertThat(added.getResponse().getStatus()).as(body(added)).isEqualTo(200);
    String positionId = JsonPath.read(body(added), "$.positions[0].id");
    closeVersion(person, id);
    openVersion(person, id);
    removePosition(person, id, positionId, versionOf(person, id));
    closeVersion(person, id);
    storeDirectly(id, new Document("status", "ARCHIVED"));
    for (String term : new String[] {"beschreibwort", "internwort", "externwort", "neaab123"}) {
      assertThat(total(person, term)).as(term).isEqualTo(1);
    }

    reduce(person, id);

    assertThat(total(person, "neaab123")).isEqualTo(1);
    assertThat(total(person, "schlepper")).isEqualTo(1);
    for (String term : new String[] {"beschreibwort", "internwort", "externwort"}) {
      assertThat(total(person, term)).as(term).isZero();
    }
  }

  /**
   * Counts the hits in archived mandates and all versions.
   *
   * @param person the trusted person
   * @param term the term
   * @return the number of hits of a complete search
   * @throws Exception if the request fails
   */
  private int total(TrustedPerson person, String term) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/position-search",
            "{\"query\":\""
                + term
                + "\",\"includeArchived\":true,\"includeEarlierVersions\":true}");
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat((Boolean) JsonPath.read(body(result), "$.complete")).isTrue();
    return JsonPath.read(body(result), "$.total");
  }

  /**
   * Stores a mandate and its versions as the retention run leaves them.
   *
   * @param person the owner
   * @param id the mandate
   */
  private void reduce(TrustedPerson person, String id) {
    MandateDocument mandate = mandates.findOwn(person.id(), id).orElseThrow();
    Date now = Date.from(clock.instant());
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      MongoDatabase database = client.getDatabase(MongoTestSupport.DATABASE);
      database
          .getCollection(MandateRepository.COLLECTION)
          .updateOne(
              new Document("_id", id),
              new Document(
                  "$set",
                  new Document(
                          "content",
                          new Binary(
                              protection.encrypt(
                                  reduced(protection.decryptStored(mandate)),
                                  mandate.dataKey(),
                                  id)))
                      .append(RetentionMarks.REDUCED_AT, now)));
      for (MandateVersion version : versions.all(id)) {
        StoredContent content = protection.decryptVersionStored(version, mandate.dataKey());
        database
            .getCollection(MandateVersionStore.COLLECTION)
            .updateOne(
                new Document("_id", version.id()),
                new Document(
                    "$set",
                    new Document(
                            "content",
                            new Binary(
                                protection.encryptVersion(
                                    reduced(content), mandate.dataKey(), id, version.number())))
                        .append("reducedAt", now)));
      }
    }
  }

  /**
   * Removes the values without retention duty, like the retention run.
   *
   * @param stored the content
   * @return the reduced content
   */
  private static StoredContent reduced(StoredContent stored) {
    return new StoredContent(
        MandateRetentionService.withoutNotMandatory(stored.content()), stored.totals());
  }
}
