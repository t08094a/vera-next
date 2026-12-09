package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.ExportKind;
import de.vera.next.mandate.ExportScope;
import de.vera.next.mandate.ExportedChange;
import de.vera.next.mandate.ExportedMandate;
import de.vera.next.mandate.MandateExport;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Reading of mandates for an export (005 FR-003 to FR-007, FR-021, FR-022; research R6, R7).
 *
 * <p>Decrypts each mandate here and hands out only the fields of the kind of export, chosen by
 * {@link RetentionFields}: mandatory fields for a tax audit, every stored field for a full export.
 * Mandates with status {@code DELETED} (completely deleted, erroneous, objected) are never read.
 * Each mandate is read once as a whole, so every record shows one consistent state (research R8).
 */
@Service
class MandateExportService implements MandateExport {

  /** Key of the total insured sum in {@link ExportedMandate#values()}. */
  static final String TOTAL = "insuredSums.total";

  /** Mandates read per round trip (research R10). */
  private static final int BATCH = 100;

  private final MongoTemplate mongo;
  private final ContentProtection protection;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param protection decryption of the content
   * @param clock time source
   */
  MandateExportService(MongoTemplate mongo, ContentProtection protection, Clock clock) {
    this.mongo = mongo;
    this.protection = protection;
    this.clock = clock;
  }

  /**
   * Hands the mandates of a scope to the sink, ordered by mandate number.
   *
   * @param scope the scope
   * @param kind the kind of export
   * @param sink receives each mandate
   */
  @Override
  public void forEach(ExportScope scope, ExportKind kind, Consumer<ExportedMandate> sink) {
    if (kind == ExportKind.FULL && scope.type() != ExportScope.Type.ALL) {
      throw new IllegalArgumentException("a full export covers all mandates");
    }
    Criteria criteria =
        where("status").in(MandateStatus.ACTIVE.name(), MandateStatus.ARCHIVED.name());
    UserId owner = scope.owner();
    if (owner != null) {
      criteria = criteria.and("ownerId").is(owner.value());
    }
    Query query = Query.query(criteria).with(Sort.by("mandateNumber")).cursorBatchSize(BATCH);
    Instant now = clock.instant();
    try (Stream<Document> documents =
        mongo.stream(query, Document.class, MandateRepository.COLLECTION)) {
      documents.forEach(document -> {
        MandateDocument mandate = MandateDocument.fromBson(document);
        StoredContent stored = protection.decrypt(mandate);
        if (inScope(scope, stored.content(), mandate.termination())) {
          sink.accept(exported(mandate, stored, kind, now));
        }
      });
    }
  }

  /**
   * Tells whether a mandate belongs to the scope; a period needs at least one day of validity in it
   * (research R7).
   *
   * @param scope the scope
   * @param content the decrypted content
   * @param termination the termination, or null
   * @return whether the mandate is in the scope
   */
  private static boolean inScope(
      ExportScope scope,
      MandateContent content,
      @org.jspecify.annotations.Nullable Termination termination) {
    LocalDate from = scope.from();
    LocalDate to = scope.to();
    if (scope.type() != ExportScope.Type.PERIOD || from == null || to == null) {
      return true;
    }
    boolean startedInTime = !content.validFrom().isAfter(to);
    boolean notEndedBefore = termination == null || !termination.endsOn().isBefore(from);
    return startedInTime && notEndedBefore;
  }

  /**
   * Builds the record of a mandate with the fields of the kind.
   *
   * @param mandate the stored mandate
   * @param stored the decrypted content with its totals
   * @param kind the kind of export
   * @param now the time of the export
   * @return the record
   */
  private static ExportedMandate exported(
      MandateDocument mandate, StoredContent stored, ExportKind kind, Instant now) {
    Map<String, String> values = new LinkedHashMap<>();
    stored
        .content()
        .values()
        .forEach((field, value) -> {
          if (kind == ExportKind.FULL || mandatory(field)) {
            values.put(field, value);
          }
        });
    values.put(TOTAL, stored.totals().totalSumNew().toPlainString());
    Termination termination = mandate.termination();
    if (termination != null) {
      values.put("termination.kind", termination.kind().name());
      values.put("termination.endsOn", termination.endsOn().toString());
      if (termination.receivedOn() != null) {
        values.put("termination.receivedOn", termination.receivedOn().toString());
      }
    }
    LocalDate handover = mandate.documentsHandedOverOn();
    if (kind == ExportKind.FULL && handover != null) {
      values.put("documentsHandedOverOn", handover.toString());
    }
    RetentionMarks marks = mandate.retention();
    return new ExportedMandate(
        mandate.mandateNumber(),
        status(mandate, now),
        marks != null && marks.restrictedAt() != null,
        marks != null && marks.reducedAt() != null,
        values,
        kind == ExportKind.FULL ? mandate.ownerId() : null,
        List.<ExportedChange>of());
  }

  /**
   * Tells whether a field has retention duty; unknown fields never leave for a tax audit.
   *
   * @param field the field path
   * @return whether mandatory
   */
  private static boolean mandatory(String field) {
    return RetentionFields.of(field).orElse(null) == RetentionFields.Kind.MANDATORY;
  }

  /**
   * The status for the export: archived, terminated (active with a termination) or active. A
   * restricted mandate keeps its status here; the restriction is a separate mark.
   *
   * @param mandate the stored mandate
   * @param now the time of the export
   * @return {@code ARCHIVED}, {@code TERMINATED} or {@code ACTIVE}
   */
  private static String status(MandateDocument mandate, Instant now) {
    Termination termination = mandate.termination();
    boolean endedLastYear =
        termination != null && termination.endsOn().isBefore(EffectiveStatus.firstDayOfYear(now));
    if (mandate.status() == MandateStatus.ARCHIVED || endedLastYear) {
      return MandateStatus.ARCHIVED.name();
    }
    return termination == null ? MandateStatus.ACTIVE.name() : "TERMINATED";
  }
}
