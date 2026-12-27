package de.vera.next.contribution.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Records of the created files, without contents (009 FR-018, FR-021; research R6; 027 FR-012).
 * They serve the warning before a further file for the same or an overlapping fiscal year (034) and
 * are removed after {@link #LIFETIME}.
 */
@ConditionalOnWebApplication
@Component
public class ContributionRuns {

  /** Lifetime of a record. */
  static final Duration LIFETIME = Duration.ofDays(3 * 366);

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  ContributionRuns(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * A created file.
   *
   * @param id the ID of the run
   * @param fiscalYearStart first day of the fiscal year
   * @param formatVersion the format version
   * @param dueDate the due date
   * @param createdAt time of creation
   * @param createdByName user name of the creator
   * @param debitCount number of debits
   * @param debitCents sum of the debits in cents
   * @param listCount number of mandates on the list
   * @param perMille the premium rate
   * @param sha256 checksum of the file
   * @param repeatConfirmed whether the warning was confirmed
   * @param referenceDate the day whose state counted, or {@code null} for a file from before 027,
   *     when the day of creation counted
   * @param cutoffDate the cutoff for reductions, or {@code null} for a file from before 027
   * @param raisedCount number of mandates with a higher contribution basis, or {@code null}
   * @param archivedCount number of mandates archived at the time of creation, or {@code null}
   */
  public record Run(
      String id,
      LocalDate fiscalYearStart,
      FormatVersion formatVersion,
      LocalDate dueDate,
      Instant createdAt,
      String createdByName,
      int debitCount,
      long debitCents,
      int listCount,
      String perMille,
      String sha256,
      boolean repeatConfirmed,
      @Nullable LocalDate referenceDate,
      @Nullable LocalDate cutoffDate,
      @Nullable Integer raisedCount,
      @Nullable Integer archivedCount) {}

  /**
   * Lists the runs of exactly this fiscal year, newest first.
   *
   * @param year the fiscal year
   * @return the runs whose fiscal year has the same first day
   */
  public List<Run> of(FiscalYear year) {
    return find(where("fiscalYearStart").is(year.start().toString()));
  }

  /**
   * Lists the runs whose fiscal year shares at least one day with the given one, newest first (034
   * FR-001). They differ from {@link #of} after a change of the first day of the fiscal year.
   *
   * <p>Every fiscal year has twelve months, so the first days suffice: an overlapping year starts
   * after the first day of the year before and not after the last day of the given year.
   *
   * @param year the fiscal year
   * @return the runs, including those of exactly this year
   */
  public List<Run> overlapping(FiscalYear year) {
    return find(
        where("fiscalYearStart").gt(year.previous().start().toString()).lte(year.end().toString()));
  }

  /**
   * Reads runs, newest first.
   *
   * @param criteria which runs
   * @return the runs
   */
  private List<Run> find(Criteria criteria) {
    List<Run> runs = new ArrayList<>();
    for (Document document :
        mongo.find(
            Query.query(criteria).with(Sort.by(Sort.Direction.DESC, "createdAt")),
            Document.class,
            ContributionCollections.RUNS)) {
      runs.add(
          new Run(
              document.getString("_id"),
              LocalDate.parse(document.getString("fiscalYearStart")),
              FormatVersion.byCode(document.getString("formatVersion")).orElseThrow(),
              LocalDate.parse(document.getString("dueDate")),
              document.getDate("createdAt").toInstant(),
              document.getString("createdByName"),
              document.get("debitCount", Number.class).intValue(),
              document.get("debitCents", Number.class).longValue(),
              document.get("listCount", Number.class).intValue(),
              document.getString("perMille"),
              document.getString("sha256"),
              document.getBoolean("repeatConfirmed", false),
              day(document.getString("referenceDate")),
              day(document.getString("cutoffDate")),
              document.getInteger("raisedCount"),
              document.getInteger("archivedCount")));
    }
    return runs;
  }

  /**
   * Reads a day that files from before 027 do not have.
   *
   * @param text the stored day, or {@code null}
   * @return the day, or {@code null}
   */
  private static @Nullable LocalDate day(@Nullable String text) {
    return text == null ? null : LocalDate.parse(text);
  }

  /**
   * Stores a run.
   *
   * @param run the run
   * @param createdBy the account ID of the creator
   */
  public void add(Run run, String createdBy) {
    mongo.insert(
        new Document("_id", run.id())
            .append("fiscalYearStart", run.fiscalYearStart().toString())
            .append("formatVersion", run.formatVersion().code())
            .append("dueDate", run.dueDate().toString())
            .append("createdAt", Date.from(run.createdAt()))
            .append("createdBy", createdBy)
            .append("createdByName", run.createdByName())
            .append("debitCount", run.debitCount())
            .append("debitCents", run.debitCents())
            .append("listCount", run.listCount())
            .append("perMille", run.perMille())
            .append("sha256", run.sha256())
            .append("repeatConfirmed", run.repeatConfirmed())
            .append("referenceDate", Objects.toString(run.referenceDate(), null))
            .append("cutoffDate", Objects.toString(run.cutoffDate(), null))
            .append("raisedCount", run.raisedCount())
            .append("archivedCount", run.archivedCount())
            .append("expiresAt", Date.from(run.createdAt().plus(LIFETIME))),
        ContributionCollections.RUNS);
  }
}
