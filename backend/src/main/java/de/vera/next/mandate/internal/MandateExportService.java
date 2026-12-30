package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.ChangeLogEntryValues;
import de.vera.next.audit.ChangeLogExport;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.ExportKind;
import de.vera.next.mandate.ExportScope;
import de.vera.next.mandate.ExportedChange;
import de.vera.next.mandate.ExportedMandate;
import de.vera.next.mandate.ExportedVersion;
import de.vera.next.mandate.MandateExport;
import de.vera.next.mandate.PositionTemplates;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.bson.Document;
import org.springframework.beans.factory.ObjectProvider;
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

  private static final java.time.ZoneId BERLIN = java.time.ZoneId.of("Europe/Berlin");

  private final MongoTemplate mongo;
  private final ContentProtection protection;
  private final ChangeLogExport changeLog;
  private final MandateVersions versions;
  private final MandateVersionStore versionStore;
  private final ObjectProvider<PositionTemplates> templates;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param protection decryption of the content
   * @param changeLog the change log with values
   * @param versions the effective state of the versions (020 FR-018)
   * @param versionStore the closed versions (020 FR-015)
   * @param templates the catalog of templates, for their titles (037)
   * @param clock time source
   */
  MandateExportService(
      MongoTemplate mongo,
      ContentProtection protection,
      ChangeLogExport changeLog,
      MandateVersions versions,
      MandateVersionStore versionStore,
      ObjectProvider<PositionTemplates> templates,
      Clock clock) {
    this.mongo = mongo;
    this.protection = protection;
    this.changeLog = changeLog;
    this.versions = versions;
    this.versionStore = versionStore;
    this.templates = templates;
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
    Instant until = until(scope, now);
    LocalDate today = LocalDate.ofInstant(now, BERLIN);
    try (Stream<Document> documents =
        mongo.stream(query, Document.class, MandateRepository.COLLECTION)) {
      documents.forEach(document -> {
        MandateDocument mandate = MandateDocument.fromBson(document);
        StoredContent current = protection.decrypt(mandate);
        // The insurance certificate that applies on the day of the export (020 FR-018); without
        // one the mandate is no existing contract and is left out of the export for the tax
        // office, while the full export keeps it as draft (FR-015).
        Optional<StoredContent> effective = versions.effective(mandate, current, today);
        if (effective.isEmpty() && kind != ExportKind.FULL) {
          return;
        }
        // A draft is only a mandate whose version 1 was never closed; a closed version that
        // applies later is exported with its certificate.
        Optional<StoredContent> closed =
            effective.isPresent() ? effective : versions.latestState(mandate, current);
        StoredContent stored = closed.orElse(current);
        if (inScope(scope, stored.content(), mandate.termination())) {
          ExportedMandate base =
              exported(mandate, stored, kind, now, history(mandate, kind, until));
          sink.accept(
              new ExportedMandate(
                  base.mandateNumber(),
                  base.status(),
                  base.restricted(),
                  base.reduced(),
                  base.values(),
                  base.owner(),
                  base.history(),
                  closed.isEmpty(),
                  exportedVersions(mandate, kind, until)));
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
   * @param history the changes of the fields of the kind
   * @return the record
   */
  private ExportedMandate exported(
      MandateDocument mandate,
      StoredContent stored,
      ExportKind kind,
      Instant now,
      List<ExportedChange> history) {
    Map<String, String> values = new LinkedHashMap<>();
    stored
        .content()
        .values()
        .forEach((field, value) -> {
          if (kind == ExportKind.FULL || mandatory(field)) {
            values.put(field, value);
          }
        });
    nameTemplates(stored.content(), kind, values);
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
    LocalDate reviewed = mandate.sumsReviewedOn();
    if (kind == ExportKind.FULL && reviewed != null) {
      values.put(MandateDocument.SUMS_REVIEWED_ON, reviewed.toString());
    }
    RetentionMarks marks = mandate.retention();
    return new ExportedMandate(
        mandate.mandateNumber(),
        status(mandate, now),
        marks != null && marks.restrictedAt() != null,
        marks != null && marks.reducedAt() != null,
        values,
        kind == ExportKind.FULL ? mandate.ownerId() : null,
        history);
  }

  /**
   * Replaces the IDs of templates by their titles of today under {@code positions.<id>.template}
   * (037 research R4): an ID says nothing outside VERA. Only a full export has them, and it also
   * names the templates that free positions were assigned to later (048 FR-021).
   *
   * @param content the content
   * @param kind the kind of the export
   * @param values the exported values, changed in place
   */
  private void nameTemplates(MandateContent content, ExportKind kind, Map<String, String> values) {
    Map<String, String> used = new LinkedHashMap<>();
    Map<String, String> free = new LinkedHashMap<>();
    for (Position position : content.positions()) {
      String prefix = "positions." + position.id() + ".template";
      String templateId = values.remove(prefix + "Id");
      if (templateId != null) {
        used.put(prefix, templateId);
      } else if (kind == ExportKind.FULL) {
        free.put(position.id(), prefix);
      }
    }
    PositionTemplates catalog = templates.getIfAvailable();
    if (catalog != null && !free.isEmpty()) {
      catalog
          .assigned(free.keySet())
          .forEach((positionId, templateId) -> used.put(free.get(positionId), templateId));
    }
    if (used.isEmpty() || catalog == null) {
      return;
    }
    Map<String, String> titles = catalog.titles(Set.copyOf(used.values()));
    used.forEach((field, templateId) -> {
      String title = titles.get(templateId);
      if (title != null) {
        values.put(field, title);
      }
    });
  }

  /**
   * The last time of the history: the end of the last day of a period, otherwise the time of the
   * export (research R7, R8).
   *
   * @param scope the scope
   * @param now the time of the export
   * @return the time
   */
  private static Instant until(ExportScope scope, Instant now) {
    LocalDate to = scope.to();
    if (scope.type() != ExportScope.Type.PERIOD || to == null) {
      return now;
    }
    Instant endOfPeriod = to.plusDays(1).atStartOfDay(BERLIN).toInstant().minusNanos(1);
    return endOfPeriod.isBefore(now) ? endOfPeriod : now;
  }

  /**
   * The changes of a mandate, only of the fields of the kind (FR-006).
   *
   * @param mandate the stored mandate
   * @param kind the kind of export
   * @param until the last time to include
   * @return the changes, oldest first
   */
  private List<ExportedChange> history(MandateDocument mandate, ExportKind kind, Instant until) {
    List<ExportedChange> history = new java.util.ArrayList<>();
    for (ChangeLogEntryValues entry : changeLog.entries(mandate.id(), mandate.dataKey(), until)) {
      for (FieldChange change : entry.changes()) {
        if (kind == ExportKind.FULL || mandatory(change.field())) {
          history.add(
              new ExportedChange(
                  entry.occurredAt(),
                  entry.action().name(),
                  change.field(),
                  change.oldValue(),
                  change.newValue()));
        }
      }
    }
    return history;
  }

  /**
   * The closed versions of a mandate with their summaries, only fields of the kind (020 FR-015).
   *
   * @param mandate the stored mandate
   * @param kind the kind of export
   * @param until the last time to include, as for the history (research R7, R8)
   * @return the versions closed until then, oldest first
   */
  private List<ExportedVersion> exportedVersions(
      MandateDocument mandate, ExportKind kind, Instant until) {
    List<ExportedVersion> exported = new java.util.ArrayList<>();
    for (MandateVersion version : versionStore.all(mandate.id())) {
      if (version.closedAt().isAfter(until)) {
        continue;
      }
      VersionSummary summary = protection.decryptSummary(version, mandate.dataKey());
      List<ExportedVersion.Entry> entries = new java.util.ArrayList<>();
      for (VersionSummary.ItemChange position : summary.positions()) {
        String prefix = "positions." + position.id() + ".";
        boolean titleKept = kind == ExportKind.FULL || mandatory(prefix + "title");
        String title = titleKept ? position.title() : null;
        for (VersionSummary.FieldChange field : position.fields()) {
          String path = prefix + ("group".equals(field.field()) ? "groupId" : field.field());
          if (kind == ExportKind.FULL || mandatory(path)) {
            entries.add(
                new ExportedVersion.Entry(
                    "POSITION",
                    position.id(),
                    position.change().name(),
                    title,
                    field.field(),
                    field.before(),
                    field.after()));
          }
        }
      }
      for (VersionSummary.NamedChange group : summary.groups()) {
        entries.add(named("GROUP", group));
      }
      for (VersionSummary.NamedChange building : summary.buildings()) {
        entries.add(named("BUILDING", building));
      }
      for (VersionSummary.FieldChange value : summary.values()) {
        if (kind == ExportKind.FULL || mandatory(value.field())) {
          entries.add(
              new ExportedVersion.Entry(
                  "VALUE",
                  null,
                  VersionSummary.Change.CHANGED.name(),
                  null,
                  value.field(),
                  value.before(),
                  value.after()));
        }
      }
      LiftedVersion lifted = mandate.lifted(version.number());
      exported.add(
          new ExportedVersion(
              version.number(),
              version.validFrom(),
              version.closedAt(),
              // Totals and kind from the encrypted summary, bound to mandate and number (FR-021).
              VersionKind.of(version.number(), summary.totals().before(), summary.totals().after())
                  .name(),
              MandateContent.plain(summary.totals().after()),
              MandateContent.plain(summary.totals().before()),
              entries,
              lifted == null ? null : lifted.liftedAt(),
              lifted == null ? null : lifted.reason().name()));
    }
    return exported;
  }

  /**
   * An entry of a group, room or building; names have retention duty (004).
   *
   * @param element {@code GROUP} or {@code BUILDING}
   * @param change the change
   * @return the entry
   */
  private static ExportedVersion.Entry named(String element, VersionSummary.NamedChange change) {
    return new ExportedVersion.Entry(
        element,
        change.id(),
        change.change().name(),
        change.name(),
        "name",
        change.before(),
        change.after());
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
