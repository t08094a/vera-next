package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Selection of due mandates for the retention run (tasks.md T015, spec 004 FR-002 to FR-004,
 * FR-010a, FR-012, research R3).
 */
class MandateRetentionFindDueIT extends MandateIntegrationTest {

  private static final LocalDate TODAY = LocalDate.of(2041, 1, 1);

  @Autowired private MandateRetention retention;

  /** Mandates in all relevant states, stored directly. */
  @BeforeEach
  void mandates() {
    MongoTestSupport.resetDatabase();
    {
      var mandates = mongo.getCollection("mandates");
      mandates.insertOne(archived("erase", 10001, "2030-12-31"));
      mandates.insertOne(archived("notYet", 10002, "2031-01-01"));
      mandates.insertOne(archived("reduce", 10003, "2036-06-15"));
      mandates.insertOne(
          archived("reduced", 10004, "2036-06-15")
              .append(
                  "retention",
                  new Document("reducedAt", Date.from(Instant.parse("2040-01-01T02:00:00Z")))));
      mandates.insertOne(archived("young", 10005, "2038-01-01"));
      mandates.insertOne(
          new Document("_id", "active")
              .append("mandateNumber", 10006)
              .append("status", "ACTIVE")
              .append("ownerId", java.util.UUID.randomUUID())
              .append("creationRequestId", java.util.UUID.randomUUID())
              .append("version", 0L)
              .append("termination", new Document("endsOn", "2020-12-31")));
      mandates.insertOne(deleted("residue", 10007, "2037-06-01T10:00:00Z"));
      mandates.insertOne(deleted("residueYoung", 10008, "2038-06-01T10:00:00Z"));
      mandates.insertOne(deleted("erased", 10009, "2030-06-01T10:00:00Z").append("erased", true));
    }
  }

  /**
   * Removes the mandates: the active one is incomplete, and the archiving job of the next
   * application start would fail on it.
   */
  @AfterEach
  void removeMandates() {
    MongoTestSupport.resetDatabase();
  }

  /** Am 1.1.2041: Ende 2030 vollständig, Ende 2031 bis 2037 reduzieren, Ende 2038 nichts. */
  @Test
  @DisplayName(
      "am 1.1.2041: Ende 2030 vollständig, Ende 2031 bis 2037 reduzieren, Ende 2038 nichts")
  void findsDueMandatesWithoutContent() {
    assertThat(retention.findDue(TODAY, false))
        .containsExactly(
            new DueMandate("erase", 10001, 4L, DueRule.ERASE),
            new DueMandate("notYet", 10002, 4L, DueRule.REDUCE),
            new DueMandate("reduce", 10003, 4L, DueRule.REDUCE),
            new DueMandate("residue", 10007, 4L, DueRule.ERASE_RESIDUE));
  }

  /** Mit eingeschalteter Einschränkung auch RESTRICT, auch für bereits reduzierte. */
  @Test
  @DisplayName("mit eingeschalteter Einschränkung auch RESTRICT, auch für bereits reduzierte")
  void restrictionOnlyWhenEnabled() {
    assertThat(retention.findDue(TODAY, true))
        .extracting(DueMandate::mandateId, DueMandate::rule)
        .contains(
            org.assertj.core.groups.Tuple.tuple("reduce", DueRule.RESTRICT),
            org.assertj.core.groups.Tuple.tuple("reduced", DueRule.RESTRICT))
        .doesNotContain(org.assertj.core.groups.Tuple.tuple("erase", DueRule.RESTRICT));
  }

  /**
   * An archived mandate.
   *
   * @param id the ID
   * @param number the number
   * @param endsOn the end of the contract
   * @return the document
   */
  private static Document archived(String id, int number, String endsOn) {
    return new Document("_id", id)
        .append("mandateNumber", number)
        .append("status", "ARCHIVED")
        .append("ownerId", java.util.UUID.randomUUID())
        .append("creationRequestId", java.util.UUID.randomUUID())
        .append("version", 4L)
        .append("content", "ciphertext")
        .append("termination", new Document("kind", "ORDINARY").append("endsOn", endsOn));
  }

  /**
   * A mandate deleted as erroneous or after an objection.
   *
   * @param id the ID
   * @param number the number
   * @param deletedAt the deletion time
   * @return the document
   */
  private static Document deleted(String id, int number, String deletedAt) {
    return new Document("_id", id)
        .append("mandateNumber", number)
        .append("status", "DELETED")
        .append("ownerId", java.util.UUID.randomUUID())
        .append("creationRequestId", java.util.UUID.randomUUID())
        .append("version", 4L)
        .append("deletedAt", Date.from(Instant.parse(deletedAt)));
  }
}
