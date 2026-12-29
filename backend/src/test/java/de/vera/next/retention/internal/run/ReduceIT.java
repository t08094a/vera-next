package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateRetention;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.RetentionTestMandates;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Deletion of the values without retention duty from 1.1. X+4 (tasks.md T051; spec 004 FR-003,
 * FR-019, US3 scenarios 1, 3 and 5; research R5). In the package of the run, because it needs the
 * context of the retention process.
 */
class ReduceIT extends RetentionProcessTest {

  @Autowired private MandateRetention mandates;
  @Autowired private PlatformTransactionManager transactionManager;

  /**
   * Before 1.1. X+4 nothing changes; afterwards contact data, notes, membership, VAT statement and
   * handover are gone from content and change log values, the rest stays, with a deletion record
   * and without change log entry.
   */
  @Test
  @DisplayName("ab 1.1. X+4 nicht pflichtige Angaben aus Inhalt und Protokoll entfernt")
  void reducesFromXPlus4() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    at(LocalDateTime.of(2033, 12, 31, 23, 30));

    assertThat(run.execute().reduced()).isZero();
    assertThat(content("m-1").policyholder().contact()).isNotNull();
    assertThat(RetentionTestMandates.changeReduced(content("m-1"))).isFalse();

    at(LocalDateTime.of(2034, 1, 1, 2, 30));
    RunResult result = run.execute();

    assertThat(result.reduced()).isEqualTo(1);
    assertThat(result.restricted()).isZero();
    assertThat(result.pendingRestrictions()).as("Einschränkung steht aus (FR-010a)").isEqualTo(1);
    assertThat(result.restrictionEnabled()).isFalse();
    Document stored = find("mandates", "m-1");
    assertThat(stored)
        .doesNotContainKey("documentsHandedOverOn")
        .containsEntry("version", 6L)
        .containsEntry("status", "ARCHIVED");
    assertThat(stored.get("retention", Document.class))
        .containsKey("reducedAt")
        .doesNotContainKey("restrictedAt");
    MandateContent content = content("m-1");
    assertThat(content.policyholder().contact()).isNull();
    assertThat(content.memberSince()).isNull();
    assertThat(content.publicNote()).isNull();
    assertThat(content.internalNote()).isNull();
    // „optierend“ says whether the sums are netto or brutto and stays with them (018 FR-009).
    assertThat(content.vatDeductible()).isTrue();
    assertThat(content.policyholder().displayName()).isEqualTo(RetentionTestMandates.NAME);
    assertThat(content.bankAccount().iban()).isEqualTo(RetentionTestMandates.IBAN);
    assertThat(content.address().city()).isEqualTo("München");
    assertThat(RetentionTestMandates.changeReduced(content)).as("042: Wechsel gekürzt").isTrue();
    assertThat(content.validFrom()).hasToString("2020-01-01");
    assertThat(content.insuredSums().precautionaryCover()).isEqualByComparingTo("100");
    // The reduction keeps the stored sums and totals; computing them on read stores nothing (017).
    var raw = RetentionTestMandates.storedJson(protector, stored);
    assertThat(raw.at("/content/insuredSums/harvestValue").decimalValue())
        .isEqualByComparingTo("100");
    assertThat(raw.at("/totals/totalSumNew").decimalValue()).isEqualByComparingTo("900");
    assertThat(raw.at("/totals/totalSumPrevious").decimalValue()).isEqualByComparingTo("0");

    assertThat(count("change_log", new Document("subjectId", "m-1")))
        .as("kein neuer Eintrag im Änderungsprotokoll")
        .isEqualTo(2);
    Document entry =
        find("change_log", new Document("subjectId", "m-1").append("changes", exists()));
    assertThat(RetentionTestMandates.changeLogValues(protector, stored, entry))
        .contains(RetentionTestMandates.NAME)
        .doesNotContain(RetentionTestMandates.PHONE)
        .doesNotContain("089 1");
    assertThat(entry.getList("fields", String.class))
        .containsExactlyInAnyOrder("policyholder.contact.phone", "policyholder.lastName");
    assertThat(records())
        .singleElement()
        .satisfies(record ->
            assertThat(record)
                .containsEntry("mandateNumber", 10001)
                .containsEntry("kind", "REDUCED")
                .containsEntry("rule", "X_PLUS_4"));

    at(LocalDateTime.of(2034, 1, 2, 2, 30));
    assertThat(run.execute().reduced()).as("nicht noch einmal").isZero();
  }

  /** 039 FR-013: both dates and the reason of a correction go with the date; the entry stays. */
  @Test
  @DisplayName("039: Berichtigung der Aushändigung verliert Daten und Begründung")
  void reducesCorrection() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    asAdministrator(db ->
        db.getCollection("change_log")
            .insertOne(
                RetentionTestMandates.changeLogEntry(
                        protector,
                        find("mandates", "m-1"),
                        java.util.Map.of(
                            "documentsHandedOverOn",
                            List.of("2026-11-20", "2026-11-21"),
                            "documentsHandoverReason",
                            List.of("", "Tippfehler")))
                    .append("action", "HANDOVER_CORRECTED")));
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().reduced()).isEqualTo(1);

    Document entry =
        find("change_log", new Document("subjectId", "m-1").append("action", "HANDOVER_CORRECTED"));
    assertThat(entry.getList("fields", String.class))
        .containsExactlyInAnyOrder("documentsHandedOverOn", "documentsHandoverReason");
    if (entry.containsKey("changes")) {
      assertThat(RetentionTestMandates.changeLogValues(protector, find("mandates", "m-1"), entry))
          .doesNotContain("2026-11-2")
          .doesNotContain("Tippfehler");
    }
  }

  /** 040 FR-015: day and note of a review go, at the mandate and in the entry; the entry stays. */
  @Test
  @DisplayName("040: Überprüfung der Summen verliert Tag und Vermerk")
  void reducesReview() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    asAdministrator(db -> {
      db.getCollection("mandates")
          .updateOne(
              new Document("_id", "m-1"),
              new Document("$set", new Document("sumsReviewedOn", "2028-03-04")));
      db.getCollection("change_log")
          .insertOne(
              RetentionTestMandates.changeLogEntry(
                      protector,
                      find("mandates", "m-1"),
                      java.util.Map.of(
                          "sumsReviewedOn", List.of("", "2028-03-04"),
                          "sumsReviewNote", List.of("", "Besprochen")))
                  .append("action", "SUMS_REVIEWED"));
    });
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().reduced()).isEqualTo(1);

    assertThat(find("mandates", "m-1")).doesNotContainKey("sumsReviewedOn");
    Document entry =
        find("change_log", new Document("subjectId", "m-1").append("action", "SUMS_REVIEWED"));
    assertThat(entry.getList("fields", String.class))
        .containsExactlyInAnyOrder("sumsReviewedOn", "sumsReviewNote");
    if (entry.containsKey("changes")) {
      assertThat(RetentionTestMandates.changeLogValues(protector, find("mandates", "m-1"), entry))
          .doesNotContain("2028-03-04")
          .doesNotContain("Besprochen");
    }
  }

  /** Snapshots and summaries of closed versions are reduced with the mandate (020 FR-014). */
  @Test
  @DisplayName("020: Versionen werden mit gekürzt: Schnappschuss und Zusammenfassung")
  void reducesVersions() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    Document version = RetentionTestMandates.closedVersion(protector, find("mandates", "m-1"));
    asAdministrator(db -> {
      db.getCollection("mandate_versions").insertOne(version);
      db.getCollection("mandate_version_documents")
          .insertOne(new Document("_id", "d-1").append("mandateId", "m-1").append("number", 1));
    });
    assertThat(
            RetentionTestMandates.versionSummaryFields(protector, find("mandates", "m-1"), version))
        .contains("publicNote");

    at(LocalDateTime.of(2034, 1, 1, 2, 30));
    assertThat(run.execute().reduced()).isEqualTo(1);

    Document mandate = find("mandates", "m-1");
    Document reduced = find("mandate_versions", version.getString("_id"));
    assertThat(reduced).containsKey("reducedAt");
    // 021 FR-015: the PDF of the version is a contract document and stays until X+11.
    assertThat(find("mandate_version_documents", "d-1")).isNotNull();
    MandateContent snapshot = RetentionTestMandates.versionContent(protector, mandate, reduced);
    assertThat(snapshot.policyholder().contact()).isNull();
    assertThat(snapshot.publicNote()).isNull();
    assertThat(snapshot.internalNote()).isNull();
    assertThat(RetentionTestMandates.changeReduced(snapshot)).as("042: Wechsel gekürzt").isTrue();
    assertThat(snapshot.policyholder().displayName()).isEqualTo(RetentionTestMandates.NAME);
    assertThat(RetentionTestMandates.versionSummaryFields(protector, mandate, reduced))
        .doesNotContain("publicNote")
        .contains("policyholder.company", "policyholder.firstName", "policyholder.lastName");
  }

  /** 025 FR-011: the drafts of a mandate go at its reduction; those of other mandates stay. */
  @Test
  @DisplayName("025: Entwürfe werden beim Reduzieren gelöscht")
  void removesDrafts() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    archived("m-2", 10002, "2031-12-31");
    asAdministrator(db ->
        db.getCollection("mandate_drafts")
            .insertMany(
                java.util.List.of(
                    new Document("_id", "e-1")
                        .append("accountId", "a-1")
                        .append("targetKey", "MANDATE_EDIT/m-1/-")
                        .append("mandateId", "m-1"),
                    new Document("_id", "e-2")
                        .append("accountId", "a-1")
                        .append("targetKey", "MANDATE_EDIT/m-2/-")
                        .append("mandateId", "m-2"))));
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().reduced()).isEqualTo(1);

    assertThat(find("mandate_drafts", "e-1")).isNull();
    assertThat(find("mandate_drafts", "e-2")).isNotNull();
  }

  /** 046 FR-024: the queries of the office go at the reduction; those of other mandates stay. */
  @Test
  @DisplayName("046: Rückfragen der Geschäftsstelle werden beim Reduzieren gelöscht")
  void removesQueries() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    archived("m-2", 10002, "2031-12-31");
    asAdministrator(db ->
        db.getCollection("mandate_queries")
            .insertMany(
                java.util.List.of(
                    new Document("_id", "q-1").append("mandateId", "m-1").append("noticeId", "n-1"),
                    new Document("_id", "q-2")
                        .append("mandateId", "m-2")
                        .append("noticeId", "n-2"))));
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().reduced()).isEqualTo(1);

    assertThat(find("mandate_queries", "q-1")).isNull();
    assertThat(find("mandate_queries", "q-2")).isNotNull();
  }

  /** US3 scenario 5: a hold keeps all values; after it is gone the next run reduces. */
  @Test
  @DisplayName("Löschsperre: nichts entfernt; ohne Sperre beim nächsten Lauf")
  void heldMandateKeepsValues() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    hold("M-10001");
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    RunResult held = run.execute();

    assertThat(held.reduced()).isZero();
    assertThat(held.deferredByHold()).isEqualTo(1);
    assertThat(content("m-1").internalNote()).isEqualTo(RetentionTestMandates.INTERNAL_NOTE);

    asAdministrator(db -> db.getCollection("deletion_holds").deleteMany(new Document()));
    at(LocalDateTime.of(2034, 1, 2, 2, 30));
    assertThat(run.execute().reduced()).isEqualTo(1);
    assertThat(content("m-1").internalNote()).isNull();
  }

  /** FR-005a: reductions count for the approval of the first run. */
  @Test
  @DisplayName("zählt für die Freigabe des ersten Laufs")
  void countsForApproval() {
    archived("m-1", 10001, "2030-12-31");
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_APPROVAL);

    Document approval = find("retention_approvals", new Document("status", "PENDING"));
    assertThat(approval.get("counts", Document.class))
        .containsEntry("mandates", 1)
        .containsEntry("reduce", 1);
    assertThat(content("m-1").internalNote()).isEqualTo(RetentionTestMandates.INTERNAL_NOTE);
  }

  /** A changed mandate is left alone. */
  @Test
  @DisplayName("veraltete Version: nichts geändert")
  void staleVersion() {
    archived("m-1", 10001, "2030-12-31");
    Instant now = Instant.parse("2034-01-01T01:30:00Z");

    Boolean changed =
        new TransactionTemplate(transactionManager)
            .execute(status -> mandates.reduce("m-1", 4L, now));

    assertThat(changed).isFalse();
    assertThat(find("mandates", "m-1")).containsKey("documentsHandedOverOn");
    assertThat(content("m-1").internalNote()).isEqualTo(RetentionTestMandates.INTERNAL_NOTE);
  }

  /**
   * The decrypted content of a mandate.
   *
   * @param id the mandate
   * @return the content
   */
  private MandateContent content(String id) {
    return RetentionTestMandates.decrypt(protector, find("mandates", id));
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
   * Finds one document by filter as administrator.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the document
   */
  private static Document find(String collection, Document filter) {
    Document[] found = new Document[1];
    asAdministrator(db -> found[0] = db.getCollection(collection).find(filter).first());
    assertThat(found[0]).isNotNull();
    return found[0];
  }

  /**
   * The filter "field exists".
   *
   * @return the filter
   */
  private static Document exists() {
    return new Document("$exists", true);
  }
}
