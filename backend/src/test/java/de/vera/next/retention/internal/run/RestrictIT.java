package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.RetentionTestMandates;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * The restriction with the switch {@code vera.retention.restriction-enabled} on (tasks.md T052;
 * spec 004 FR-010, FR-010a, US3 scenarios 2, 4 and 5; research R14). That trusted persons treat a
 * restricted mandate as not existing is checked by {@code RestrictedMandateIT} in the web
 * application.
 */
@TestPropertySource(properties = "vera.retention.restriction-enabled=true")
class RestrictIT extends RetentionProcessTest {

  /**
   * From 1.1. X+4 the run reduces and restricts, with one deletion record each; the first run with
   * the switch is recorded once.
   */
  @Test
  @DisplayName("ab 1.1. X+4 eingeschränkt und reduziert, je ein Löschnachweis")
  void restrictsFromXPlus4() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    at(LocalDateTime.of(2033, 12, 31, 23, 30));

    RunResult before = run.execute();

    assertThat(before.restricted()).isZero();
    assertThat(before.restrictionEnabled()).isTrue();
    assertThat(find("retention_observations", "run")).containsKey("restrictionEnabledAt");
    assertThat(events()).isEqualTo(1);

    at(LocalDateTime.of(2034, 1, 1, 2, 30));
    RunResult result = run.execute();

    assertThat(result.restricted()).isEqualTo(1);
    assertThat(result.reduced()).isEqualTo(1);
    assertThat(result.pendingRestrictions()).isZero();
    Document stored = find("mandates", "m-1");
    assertThat(stored.get("retention", Document.class)).containsKeys("reducedAt", "restrictedAt");
    assertThat(stored).containsEntry("version", 7L).containsEntry("status", "ARCHIVED");
    assertThat(records())
        .extracting(record -> record.getString("kind"))
        .containsExactlyInAnyOrder("REDUCED", "RESTRICTED");
    assertThat(records())
        .allSatisfy(record -> assertThat(record).doesNotContainKeys("content", "ownerId"));
    assertThat(events()).as("nur beim ersten Lauf mit Schalter").isEqualTo(1);
    assertThat(lastRun()).containsEntry("restrictionEnabled", true);

    at(LocalDateTime.of(2034, 1, 2, 2, 30));
    RunResult again = run.execute();
    assertThat(again.restricted()).isZero();
    assertThat(again.reduced()).isZero();
  }

  /**
   * 025 FR-011: a restricted mandate counts as not existing for the trusted person, so its drafts
   * go at the restriction, also while a hold keeps its values.
   */
  @Test
  @DisplayName("025: Entwürfe werden beim Einschränken gelöscht, auch mit Löschsperre")
  void removesDraftsAtRestriction() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    hold("M-10001");
    asAdministrator(db ->
        db.getCollection("mandate_drafts")
            .insertOne(
                new Document("_id", "e-1")
                    .append("accountId", "a-1")
                    .append("targetKey", "MANDATE_EDIT/m-1/-")
                    .append("mandateId", "m-1")));
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().restricted()).isEqualTo(1);

    assertThat(find("mandate_drafts", "e-1")).isNull();
  }

  /**
   * US3 scenario 5 and edge case: a hold does not stop the restriction but keeps the values until
   * it is gone.
   */
  @Test
  @DisplayName("Löschsperre: eingeschränkt, Angaben bleiben bis zur Aufhebung")
  void heldMandateRestrictedButComplete() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    hold("M-10001");
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    RunResult result = run.execute();

    assertThat(result.restricted()).isEqualTo(1);
    assertThat(result.reduced()).isZero();
    Document stored = find("mandates", "m-1");
    assertThat(stored.get("retention", Document.class))
        .containsKey("restrictedAt")
        .doesNotContainKey("reducedAt");
    assertThat(RetentionTestMandates.decrypt(protector, stored).internalNote())
        .isEqualTo(RetentionTestMandates.INTERNAL_NOTE);

    asAdministrator(db -> db.getCollection("deletion_holds").deleteMany(new Document()));
    at(LocalDateTime.of(2034, 1, 2, 2, 30));
    assertThat(run.execute().reduced()).isEqualTo(1);
  }

  /**
   * Counts the events of the switched-on restriction.
   *
   * @return the count
   */
  private static long events() {
    return count("security_events", new Document("type", "RETENTION_RESTRICTION_ENABLED"));
  }

  /**
   * The deletion records.
   *
   * @return all records
   */
  private static List<Document> records() {
    List<Document> found = new ArrayList<>();
    asAdministrator(db -> db.getCollection("deletion_records").find().into(found));
    return found;
  }

  /**
   * The record of the last run.
   *
   * @return the run record
   */
  private static Document lastRun() {
    Document[] found = new Document[1];
    asAdministrator(db ->
        found[0] =
            db.getCollection("retention_runs").find().sort(new Document("startedAt", -1)).first());
    return found[0];
  }
}
