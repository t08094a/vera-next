package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.ChangeLogRetention;
import de.vera.next.mandate.DueMandate;
import de.vera.next.mandate.DueRule;
import de.vera.next.mandate.MandateRetention;
import de.vera.next.mandate.internal.draft.DraftStore;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementation of {@link MandateRetention} (spec 004; research R3 to R7).
 *
 * <p>Due dates are computed from the stored end of the contract and the deletion time ({@link
 * DueDates}); only archived mandates and residues of deleted ones are candidates (FR-004).
 */
@Component
class MandateRetentionService implements MandateRetention {

  private static final String STATUS = "status";
  private static final String ENDS_ON = "termination.endsOn";
  private static final String VERSION = "version";
  private static final String NUMBER = "mandateNumber";

  /** Fields a tombstone loses: everything except number, status, mark, version and request ID. */
  private static final List<String> TOMBSTONE_REMOVES =
      List.of(
          "ownerId",
          "content",
          "dataKey",
          "termination",
          "pastTerminations",
          "documentsHandedOverOn",
          MandateDocument.SUMS_REVIEWED_ON,
          MandateRepository.DOCUMENTS_REVISION,
          MandateDocument.LIFTED_VERSIONS,
          RetentionMarks.FIELD,
          MandateRepository.QUERY_ASKED_AT,
          "createdAt",
          "updatedAt",
          "deletedAt");

  private final MongoTemplate mongo;
  private final ChangeLogRetention changeLog;
  private final ContentProtection protection;
  private final MandatePhotoStore photos;
  private final MandateVersionStore versions;
  private final MandateVersionDocumentStore documents;
  private final MandateLetterStore letters;
  private final SignedDocumentStore signedDocuments;
  private final DraftStore drafts;
  private final MandateQueryStore queries;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param changeLog retention of change log entries
   * @param protection encryption of the content
   * @param photos the photos of the positions (spec 010 FR-031)
   * @param versions the closed versions, reduced and erased with the mandate (spec 020 FR-014)
   * @param documents the stored PDFs of the versions, erased with the mandate (spec 021 FR-015)
   * @param letters the letters of the terminations, erased with the mandate (spec 030 FR-030)
   * @param signedDocuments the signed documents, removed by kind and with the mandate (spec 044
   *     FR-040, FR-041)
   * @param drafts the drafts of the mandate forms, removed with the mandate (spec 025 FR-011)
   * @param queries the queries of the office, removed at the reduction (spec 046 FR-024)
   */
  MandateRetentionService(
      MongoTemplate mongo,
      ChangeLogRetention changeLog,
      ContentProtection protection,
      MandatePhotoStore photos,
      MandateVersionStore versions,
      MandateVersionDocumentStore documents,
      MandateLetterStore letters,
      SignedDocumentStore signedDocuments,
      DraftStore drafts,
      MandateQueryStore queries) {
    this.mongo = mongo;
    this.changeLog = changeLog;
    this.protection = protection;
    this.photos = photos;
    this.versions = versions;
    this.documents = documents;
    this.letters = letters;
    this.signedDocuments = signedDocuments;
    this.drafts = drafts;
    this.queries = queries;
  }

  @Override
  public List<DueMandate> findDue(LocalDate today, boolean restrictionEnabled) {
    List<DueMandate> due = new ArrayList<>();
    String eraseCutoff = DueDates.eraseCutoff(today).toString();
    String reduceCutoff = DueDates.reduceCutoff(today).toString();
    for (Document mandate :
        find(
            where(STATUS).is(MandateStatus.ARCHIVED.name()).and(ENDS_ON).lt(reduceCutoff),
            ENDS_ON,
            RetentionMarks.FIELD)) {
      String endsOn = mandate.get("termination", Document.class).getString("endsOn");
      if (endsOn.compareTo(eraseCutoff) < 0) {
        due.add(dueMandate(mandate, DueRule.ERASE));
        continue;
      }
      Document marks = mandate.get(RetentionMarks.FIELD, Document.class);
      if (marks == null || !marks.containsKey("reducedAt")) {
        due.add(dueMandate(mandate, DueRule.REDUCE));
      }
      if (restrictionEnabled && (marks == null || !marks.containsKey("restrictedAt"))) {
        due.add(dueMandate(mandate, DueRule.RESTRICT));
      }
    }
    Instant residueCutoff = DueDates.residueCutoff(today);
    for (Document mandate :
        find(
            where(STATUS)
                .is(MandateStatus.DELETED.name())
                .and("deletedAt")
                .lt(Date.from(residueCutoff))
                .and("erased")
                .exists(false))) {
      due.add(dueMandate(mandate, DueRule.ERASE_RESIDUE));
    }
    due.sort(
        java.util.Comparator.comparingInt(DueMandate::mandateNumber)
            .thenComparing(DueMandate::rule));
    return due;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean reduce(String mandateId, long version, Instant now) {
    Query selection =
        archived(mandateId, version).addCriteria(where(RetentionMarks.REDUCED_AT).exists(false));
    Document found = mongo.findOne(selection, Document.class, MandateRepository.COLLECTION);
    if (found == null) {
      return false;
    }
    MandateDocument mandate = MandateDocument.fromBson(found);
    // Reduce the content as stored: the sums computed on read must not be written here (017 R2).
    StoredContent stored = protection.decryptStored(mandate);
    StoredContent reduced =
        new StoredContent(withoutNotMandatory(stored.content()), stored.totals());
    byte[] ciphertext = protection.encrypt(reduced, mandate.dataKey(), mandateId);
    if (!reduced.equals(protection.decryptStored(withContent(mandate, ciphertext)))) {
      throw new IllegalStateException("Mandate content differs after re-encryption");
    }
    Update update =
        new Update()
            .set("content", new Binary(ciphertext))
            .unset("documentsHandedOverOn")
            .unset(MandateDocument.SUMS_REVIEWED_ON)
            .set(RetentionMarks.REDUCED_AT, Date.from(now))
            .inc(VERSION, 1L);
    if (mongo.updateFirst(selection, update, MandateRepository.COLLECTION).getModifiedCount()
        != 1) {
      return false;
    }
    changeLog.stripValues(mandateId, RetentionFields::isNotMandatory, mandate.dataKey());
    photos.removeAllOf(mandateId);
    reduceVersions(mandate, now);
    // 044 FR-040: only certificate and SEPA mandate have the retention duty of the mandate.
    signedDocuments.removeAllOf(mandateId, SignedDocumentKind.removedAtReduction());
    // 025 FR-011: drafts hold values without retention duty and go at the reduction.
    drafts.removeAllOf(mandateId);
    // 046 FR-024: so do the queries of the office and their answers.
    queries.removeAllOf(mandateId);
    return true;
  }

  /**
   * Deletes the values without retention duty from the snapshots and summaries of all closed
   * versions (020 FR-014): the snapshot is reduced like the content, entries of the summary for
   * such fields are removed.
   *
   * @param mandate the mandate
   * @param now the time of the reduction
   */
  private void reduceVersions(MandateDocument mandate, Instant now) {
    for (MandateVersion version : versions.all(mandate.id())) {
      if (version.reducedAt() != null) {
        continue;
      }
      StoredContent stored = protection.decryptVersionStored(version, mandate.dataKey());
      StoredContent reduced =
          new StoredContent(withoutNotMandatory(stored.content()), stored.totals());
      VersionSummary summary = protection.decryptSummary(version, mandate.dataKey());
      versions.storeReduced(
          version,
          protection.encryptVersion(reduced, mandate.dataKey(), mandate.id(), version.number()),
          protection.encryptSummary(
              withoutNotMandatory(summary), mandate.dataKey(), mandate.id(), version.number()),
          now);
    }
  }

  /**
   * A summary without entries of fields without retention duty (020 FR-014).
   *
   * @param summary the summary
   * @return the reduced summary
   */
  static VersionSummary withoutNotMandatory(VersionSummary summary) {
    List<VersionSummary.ItemChange> positions =
        summary.positions().stream()
            .map(change ->
                new VersionSummary.ItemChange(
                    change.id(),
                    change.change(),
                    change.title(),
                    change.fields().stream()
                        .filter(field ->
                            !RetentionFields.isNotMandatory(
                                "positions." + change.id() + "." + field.field()))
                        .toList()))
            .toList();
    List<VersionSummary.FieldChange> values =
        summary.values().stream()
            .filter(value -> !RetentionFields.isNotMandatory(value.field()))
            .toList();
    return new VersionSummary(
        positions, summary.groups(), summary.buildings(), values, summary.totals());
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean restrict(String mandateId, long version, Instant now) {
    Query selection =
        archived(mandateId, version).addCriteria(where(RetentionMarks.RESTRICTED_AT).exists(false));
    boolean restricted =
        mongo
                .updateFirst(
                    selection,
                    new Update().set(RetentionMarks.RESTRICTED_AT, Date.from(now)).inc(VERSION, 1L),
                    MandateRepository.COLLECTION)
                .getModifiedCount()
            == 1;
    if (restricted) {
      // 025 FR-011: a restricted mandate counts as not existing; its drafts go.
      drafts.removeAllOf(mandateId);
      queries.removeAllOf(mandateId);
    }
    return restricted;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean erase(String mandateId, long version, Instant now) {
    return toTombstone(archived(mandateId, version), mandateId);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean eraseResidue(String mandateId, long version, Instant now) {
    return toTombstone(
        Query.query(
            where("_id")
                .is(mandateId)
                .and(VERSION)
                .is(version)
                .and(STATUS)
                .is(MandateStatus.DELETED.name())
                .and("erased")
                .exists(false)),
        mandateId);
  }

  /**
   * Selects an archived mandate with the expected version.
   *
   * @param mandateId the mandate
   * @param version the expected version
   * @return the query
   */
  private static Query archived(String mandateId, long version) {
    return Query.query(
        where("_id")
            .is(mandateId)
            .and(VERSION)
            .is(version)
            .and(STATUS)
            .is(MandateStatus.ARCHIVED.name()));
  }

  /**
   * The content without the values without retention duty (data-model.md: Feldklassen).
   *
   * @param content the content
   * @return the reduced content
   */
  static MandateContent withoutNotMandatory(MandateContent content) {
    return new MandateContent(
        content.policyholder().withContact(null),
        content.address(),
        content.directDebit(),
        content.bankAccount(),
        content.validFrom(),
        null,
        null,
        null,
        // „optierend“ says whether the sums are netto or brutto and stays with them (018 FR-009).
        content.vatDeductible(),
        content.insuredSums(),
        content.positions().stream().map(MandateRetentionService::withoutNotMandatory).toList(),
        content.groups().stream()
            .map(group ->
                new PositionGroup(
                    group.id(),
                    group.insuredSum(),
                    group.kind(),
                    group.name(),
                    null,
                    group.createdAt(),
                    group.buildingId()))
            .toList(),
        content.buildings(),
        // „gewerblich“ decides about the depreciation of single items, like the sums (019 FR-016).
        content.commercialOperation(),
        content.policyholderChanges().stream()
            .map(change ->
                change.withHandover(null).withPrevious(change.previous().withoutContact()))
            .toList());
  }

  /**
   * A position without the values that have no retention duty (spec 010 FR-031).
   *
   * @param position the position
   * @return the position with kind, sum, title, amount, quantity, vehicle and machine details,
   *     measure, harvest value inputs, group and single item details only (019 FR-016)
   */
  private static Position withoutNotMandatory(Position position) {
    return new Position(
        position.id(),
        position.kind(),
        position.insuredSum(),
        position.title(),
        position.amount(),
        position.quantity(),
        null,
        null,
        null,
        null,
        null,
        position.vehicle(),
        position.machine(),
        position.measure(),
        position.harvest(),
        position.createdAt(),
        position.groupId(),
        position.singleItem());
  }

  /**
   * The mandate with another ciphertext, to check the re-encryption.
   *
   * @param mandate the mandate
   * @param ciphertext the new ciphertext
   * @return the copy
   */
  private static MandateDocument withContent(MandateDocument mandate, byte[] ciphertext) {
    return new MandateDocument(
        mandate.id(),
        mandate.mandateNumber(),
        mandate.ownerId(),
        mandate.status(),
        mandate.documentsHandedOverOn(),
        mandate.termination(),
        mandate.pastTerminations(),
        mandate.dataKey(),
        mandate.version(),
        mandate.creationRequestId(),
        mandate.createdAt(),
        mandate.updatedAt(),
        ciphertext,
        mandate.retention(),
        mandate.openVersion(),
        mandate.sumsReviewedOn(),
        mandate.liftedVersions());
  }

  /**
   * Turns the selected mandate into a tombstone and removes its change log, in the running
   * transaction. The random creation request ID stays: it refers to no person, and the unique index
   * with the responsible person would otherwise admit only one tombstone.
   *
   * @param selection the mandate with the expected version and state
   * @param mandateId the mandate
   * @return whether the mandate was changed
   */
  private boolean toTombstone(Query selection, String mandateId) {
    Update update =
        new Update().set(STATUS, MandateStatus.DELETED.name()).set("erased", true).inc(VERSION, 1L);
    TOMBSTONE_REMOVES.forEach(update::unset);
    if (mongo.updateFirst(selection, update, MandateRepository.COLLECTION).getModifiedCount()
        != 1) {
      return false;
    }
    changeLog.removeAll(mandateId);
    photos.removeAllOf(mandateId);
    versions.removeAllOf(mandateId);
    // 021 FR-015: the stored PDFs stay at the reduction and go with the mandate.
    documents.removeAllOf(mandateId);
    // 030 FR-030: the letters prove the end of the contract; they stay at the reduction as well.
    letters.removeAllOf(mandateId);
    signedDocuments.removeAllOf(mandateId);
    drafts.removeAllOf(mandateId);
    queries.removeAllOf(mandateId);
    return true;
  }

  /**
   * Reads the identifying fields of the matching mandates, never their content.
   *
   * @param criteria the selection
   * @param extraFields further fields without content
   * @return the documents
   */
  private List<Document> find(
      org.springframework.data.mongodb.core.query.Criteria criteria, String... extraFields) {
    Query query = Query.query(criteria).with(Sort.by(NUMBER));
    query.fields().include("_id", NUMBER, VERSION);
    for (String field : extraFields) {
      query.fields().include(field);
    }
    return mongo.find(query, Document.class, MandateRepository.COLLECTION);
  }

  /**
   * Builds the due entry.
   *
   * @param mandate the identifying fields
   * @param rule the rule
   * @return the entry
   */
  private static DueMandate dueMandate(Document mandate, DueRule rule) {
    return new DueMandate(
        mandate.getString("_id"),
        mandate.getInteger(NUMBER),
        mandate.get(VERSION, Number.class).longValue(),
        rule);
  }
}
