package de.vera.next.contribution.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Records of the created files, without contents (009 FR-018, FR-021; research R6). They serve the
 * warning before a second file for the same fiscal year and are removed after {@link #LIFETIME}.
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
      boolean repeatConfirmed) {}

  /**
   * Lists the runs of a fiscal year, newest first.
   *
   * @param year the fiscal year
   * @return the runs
   */
  public List<Run> of(FiscalYear year) {
    List<Run> runs = new ArrayList<>();
    for (Document document :
        mongo.find(
            Query.query(where("fiscalYearStart").is(year.start().toString()))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")),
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
              document.getBoolean("repeatConfirmed", false)));
    }
    return runs;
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
            .append("expiresAt", Date.from(run.createdAt().plus(LIFETIME))),
        ContributionCollections.RUNS);
  }
}
