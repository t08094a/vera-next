package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Stores due archivings (FR-065, research R18): at start and every hour.
 *
 * <p>The effective status already treats a terminated mandate as archived from 1 January after the
 * end of its contract, also if this run fails or is late; the run only makes the stored status
 * follow. Each mandate is changed in its own transaction with the change log entry {@code ARCHIVED}
 * by "System", and only if its version is unchanged. So the run may happen on several instances at
 * the same time without double entries, and it never overwrites a concurrent change.
 */
@Component
@ConditionalOnProperty(name = "vera.archiving.enabled", matchIfMissing = true)
public class ArchivingJob {

  private static final Logger LOG = LoggerFactory.getLogger(ArchivingJob.class);

  private final MongoTemplate mongo;
  private final MandateRepository mandates;
  private final ChangeLog changeLog;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the job.
   *
   * @param mongo the template
   * @param mandates the repository
   * @param changeLog the change log
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  ArchivingJob(
      MongoTemplate mongo,
      MandateRepository mandates,
      ChangeLog changeLog,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.mongo = mongo;
    this.mandates = mandates;
    this.changeLog = changeLog;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /** Runs once the application is ready, so missed turns of the year are caught up at once. */
  @EventListener(ApplicationReadyEvent.class)
  void atStart() {
    run();
  }

  /** Runs every hour, a few minutes after the full hour. */
  @Scheduled(cron = "0 5 * * * *", zone = "Europe/Berlin")
  void hourly() {
    run();
  }

  /**
   * Archives every active mandate whose contract ended before the current year.
   *
   * @return the number of mandates archived by this run
   */
  public int run() {
    Instant now = clock.instant();
    String firstDayOfYear = EffectiveStatus.firstDayOfYear(now).toString();
    List<Document> due =
        mongo.find(
            Query.query(
                where("status")
                    .is(MandateStatus.ACTIVE.name())
                    .and("termination.endsOn")
                    .lt(firstDayOfYear)),
            Document.class,
            MandateRepository.COLLECTION);
    int archived = 0;
    for (Document found : due) {
      if (archive(MandateDocument.fromBson(found), now)) {
        archived++;
      }
    }
    if (archived > 0) {
      LOG.info("mandates_archived count={}", archived);
    }
    return archived;
  }

  /**
   * Archives one mandate if nobody changed it in between.
   *
   * @param current the mandate as found
   * @param now the time of the run
   * @return true if this run archived it
   */
  private boolean archive(MandateDocument current, Instant now) {
    try {
      Boolean done =
          transactions.execute(status -> {
            MandateDocument next =
                new MandateDocument(
                    current.id(),
                    current.mandateNumber(),
                    current.ownerId(),
                    MandateStatus.ARCHIVED,
                    current.documentsHandedOverOn(),
                    current.termination(),
                    current.dataKey(),
                    current.version() + 1,
                    current.creationRequestId(),
                    current.createdAt(),
                    now,
                    current.content(),
                    current.openVersion());
            if (!mandates.replaceIfCurrent(next, current.version())) {
              return false;
            }
            changeLog.record(
                new ChangeRecord(
                    ChangeActor.system(),
                    "MANDATE",
                    current.id(),
                    ChangeAction.ARCHIVED,
                    List.of(
                        new FieldChange(
                            "status", MandateStatus.ACTIVE.name(), MandateStatus.ARCHIVED.name())),
                    current.dataKey(),
                    Map.of(),
                    now));
            return true;
          });
      return Boolean.TRUE.equals(done);
    } catch (DataAccessException concurrent) {
      // Another instance archived or changed it at the same time; the next run sees the result.
      LOG.debug("mandate_archiving_skipped cause={}", concurrent.getClass().getSimpleName());
      return false;
    }
  }
}
