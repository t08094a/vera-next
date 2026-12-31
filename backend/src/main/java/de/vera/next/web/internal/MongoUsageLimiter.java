package de.vera.next.web.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.RequestOrigin;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimitExceededException;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Usage limits in MongoDB collection {@code usage_limits} (FR-056, data-model.md, research R17).
 *
 * <p>One counter per user, kind and time window, increased atomically. Inside a transaction the
 * increase belongs to the business change and disappears with its rollback, so only effective
 * changes count. A rejected use rolls back its own increase together with the surrounding
 * transaction. Counters expire through a TTL index one day after their window.
 */
@Component
class MongoUsageLimiter implements UsageLimiter {

  /** Collection of the counters. */
  static final String COLLECTION = "usage_limits";

  /** Calendar of the daily limits. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Window of the read limit. */
  private static final Duration READ_WINDOW = Duration.ofMinutes(10);

  /** Time a counter stays after its window, so that a late request still finds it. */
  private static final Duration RETENTION = Duration.ofDays(1);

  /** Manual creations per calendar day (data-model.md: usage_limits). */
  private static final int CREATIONS_PER_DAY = 10;

  /** Changes, terminations, exclusions, revocations, deletions and objections per day. */
  private static final int CHANGES_PER_DAY = 20;

  /** Invitation codes per administrator and calendar day; revoked ones count (002 FR-007). */
  private static final int INVITATIONS_PER_DAY = 10;

  /**
   * Reset codes per administrator and calendar day; replaced and revoked ones count (003 FR-015).
   */
  private static final int RESET_CODES_PER_DAY = 10;

  /** Locks per administrator and calendar day (003 FR-015). */
  private static final int LOCKS_PER_DAY = 10;

  /** Exports per person and calendar day (005 FR-015). */
  private static final int EXPORTS_PER_DAY = 10;

  /**
   * Changes of positions per day and person (010 FR-001): enough to enter the inventory of a large
   * farm on one day, few enough to stop a runaway script.
   */
  private static final int POSITION_CHANGES_PER_DAY = 500;

  /** Photo uploads per day and person (010 FR-022). */
  private static final int PHOTO_UPLOADS_PER_DAY = 200;

  /** Checks, samples with a file and storages of logos per hour (022 FR-012); fixed. */
  private static final int LOGO_UPLOADS_PER_HOUR = 60;

  /** Window of the logo uploads and of the storages of the own details. */
  private static final Duration LOGO_WINDOW = Duration.ofHours(1);

  /**
   * Storages of the own details of a trusted person per hour (023 FR-010); fixed, so that a taken
   * over session cannot flood the history.
   */
  private static final int DETAILS_SAVES_PER_HOUR = 60;

  /** Previews and imports of files of the old system per hour and account (024 FR-012). */
  private static final int LEGACY_IMPORTS_PER_HOUR = 30;

  /**
   * Saved drafts per hour and account (025 FR-010): a form saves about two seconds after the last
   * input, so a busy hour stays well below; fixed, a technical protection limit.
   */
  private static final int DRAFT_SAVES_PER_HOUR = 1200;

  /**
   * Searches for positions per 10 minutes (026 FR-017): each reads many mandates, so they count
   * apart from the reads; fixed, a technical protection limit.
   */
  private static final int SEARCHES_PER_WINDOW = 60;

  /**
   * Stored, replaced and removed letters per day (030 FR-025): enough to add letters in bulk;
   * fixed, a technical protection limit.
   */
  private static final int LETTER_CHANGES_PER_DAY = 100;

  /**
   * Stored and removed signed documents per day (044 FR-036), counted apart from the letters;
   * fixed, a technical protection limit.
   */
  private static final int SIGNED_DOCUMENT_CHANGES_PER_DAY = 100;

  /**
   * Changes of the catalog of position templates per day and administrator (037 FR-019): enough to
   * enter a whole catalog by hand; fixed, a technical protection limit.
   */
  private static final int TEMPLATE_CHANGES_PER_DAY = 500;

  /**
   * Published texts of the annexes per day and administrator (041 FR-013): enough to correct every
   * annex several times; every publication stays forever. Fixed, a technical protection limit.
   */
  private static final int ANNEX_TEXTS_PER_DAY = 50;

  /** Storages of the own profiles for printing and PDF per hour (036 FR-033); fixed. */
  private static final int OUTPUT_PROFILE_SAVES_PER_HOUR = 60;

  /** Opened mandates per 10 minutes. */
  private static final int READS_PER_WINDOW = 300;

  /**
   * Lists of the own mandates per 10 minutes (028 FR-018), apart from the opened mandates; fixed, a
   * technical protection limit.
   */
  private static final int LISTS_PER_WINDOW = 300;

  /**
   * Reads of the office per 10 minutes (046 FR-017): the menu reads the number of new notices with
   * every page; fixed, a technical protection limit.
   */
  private static final int OFFICE_READS_PER_WINDOW = 600;

  /** Changes of notices per day and person (046 FR-017); fixed, a technical protection limit. */
  private static final int OFFICE_CHANGES_PER_DAY = 500;

  /** Answers to queries per day and trusted person (046 FR-017); fixed, likewise. */
  private static final int QUERY_ANSWERS_PER_DAY = 100;

  /** Checks of certificates per 10 minutes (047 FR-017); fixed, a technical protection limit. */
  private static final int CERTIFICATE_CHECKS_PER_WINDOW = 300;

  /**
   * Codes that do not match per 10 minutes (047 FR-017): room for typing errors, too few to guess;
   * fixed, a technical protection limit.
   */
  private static final int FAILED_CERTIFICATE_CHECKS_PER_WINDOW = 20;

  /** Proposals for templates per day and trusted person (048 FR-003); fixed, likewise. */
  private static final int TEMPLATE_PROPOSALS_PER_DAY = 50;

  /**
   * Evaluations per 10 minutes (048 FR-024): each decrypts every running mandate; fixed, a
   * technical protection limit.
   */
  private static final int EVALUATIONS_PER_WINDOW = 60;

  /**
   * Offered and decided transfers of mandates per day (049 FR-021): each may name 1,000 mandates;
   * fixed, a technical protection limit.
   */
  private static final int TRANSFER_CHANGES_PER_DAY = 50;

  /** Reads of transfers per 10 minutes (049 FR-021); fixed, a technical protection limit. */
  private static final int TRANSFER_READS_PER_WINDOW = 300;

  /** Questions to the office per person and calendar day (050 data-model.md). */
  private static final int QUESTIONS_PER_DAY = 20;

  /** Entries to own questions and closings per person and calendar day (050 data-model.md). */
  private static final int QUESTION_REPLIES_PER_DAY = 100;

  /** Reads of the own questions per person and window (050 data-model.md). */
  private static final int QUESTION_READS_PER_WINDOW = 300;

  private static final Logger LOG = LoggerFactory.getLogger(MongoUsageLimiter.class);

  private final MongoTemplate mongo;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the limiter.
   *
   * @param mongo database access
   * @param events log of security events
   * @param clock time source
   */
  MongoUsageLimiter(MongoTemplate mongo, SecurityEventLog events, Clock clock) {
    this.mongo = mongo;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Counts one use and rejects it beyond the limit.
   *
   * @param user the trusted person
   * @param kind the kind of use
   * @return the time the use was counted at
   */
  @Override
  public Instant consume(UserId user, UsageKind kind) {
    Instant now = clock.instant();
    Window window = window(kind, now);
    Document counter =
        mongo.findAndModify(
            Query.query(where("_id").is(user + ":" + kind + ":" + window.key())),
            new Update()
                .inc("count", 1)
                .setOnInsert("userId", user.value())
                .setOnInsert("kind", kind.name())
                .setOnInsert("expireAt", Date.from(window.end().plus(RETENTION))),
            FindAndModifyOptions.options().upsert(true).returnNew(true),
            Document.class,
            COLLECTION);
    if (counter == null || counter.get("count", Number.class).intValue() > limit(kind)) {
      exceeded(user, now);
      throw new UsageLimitExceededException(kind);
    }
    return now;
  }

  /**
   * Gives back one use in the window it was counted in.
   *
   * @param user the trusted person
   * @param kind the kind of use
   * @param countedAt the time of the use
   */
  @Override
  public void release(UserId user, UsageKind kind, Instant countedAt) {
    Window window = window(kind, countedAt);
    mongo.updateFirst(
        Query.query(where("_id").is(user + ":" + kind + ":" + window.key()).and("count").gt(0)),
        new Update().inc("count", -1),
        COLLECTION);
  }

  /**
   * Checks the counter of the current window without changing it.
   *
   * @param user the trusted person
   * @param kind the kind of use
   */
  @Override
  public void requireAvailable(UserId user, UsageKind kind) {
    Instant now = clock.instant();
    Window window = window(kind, now);
    Document counter =
        mongo.findOne(
            Query.query(where("_id").is(user + ":" + kind + ":" + window.key())),
            Document.class,
            COLLECTION);
    if (counter != null && counter.get("count", Number.class).intValue() >= limit(kind)) {
      exceeded(user, now);
      throw new UsageLimitExceededException(kind);
    }
  }

  /**
   * Returns the limit of a kind of use.
   *
   * @param kind the kind of use
   * @return the number of allowed uses per window
   */
  private static int limit(UsageKind kind) {
    return switch (kind) {
      case MANDATE_CREATE -> CREATIONS_PER_DAY;
      case MANDATE_CHANGE -> CHANGES_PER_DAY;
      case MANDATE_READ -> READS_PER_WINDOW;
      case INVITATION_CREATE -> INVITATIONS_PER_DAY;
      case RESET_CODE_CREATE -> RESET_CODES_PER_DAY;
      case ACCOUNT_LOCK -> LOCKS_PER_DAY;
      case EXPORT -> EXPORTS_PER_DAY;
      case POSITION_CHANGE -> POSITION_CHANGES_PER_DAY;
      case PHOTO_UPLOAD -> PHOTO_UPLOADS_PER_DAY;
      case LOGO_UPLOAD -> LOGO_UPLOADS_PER_HOUR;
      case TRUSTED_PERSON_DETAILS_SAVE -> DETAILS_SAVES_PER_HOUR;
      case LEGACY_IMPORT -> LEGACY_IMPORTS_PER_HOUR;
      case DRAFT_SAVE -> DRAFT_SAVES_PER_HOUR;
      case POSITION_SEARCH -> SEARCHES_PER_WINDOW;
      case LETTER_CHANGE -> LETTER_CHANGES_PER_DAY;
      case SIGNED_DOCUMENT_CHANGE -> SIGNED_DOCUMENT_CHANGES_PER_DAY;
      case MANDATE_LIST -> LISTS_PER_WINDOW;
      case TEMPLATE_CHANGE -> TEMPLATE_CHANGES_PER_DAY;
      case ANNEX_TEXT_PUBLISH -> ANNEX_TEXTS_PER_DAY;
      case OUTPUT_PROFILES_SAVE -> OUTPUT_PROFILE_SAVES_PER_HOUR;
      case OFFICE_READ -> OFFICE_READS_PER_WINDOW;
      case OFFICE_CHANGE -> OFFICE_CHANGES_PER_DAY;
      case QUERY_ANSWER -> QUERY_ANSWERS_PER_DAY;
      case CERTIFICATE_CHECK -> CERTIFICATE_CHECKS_PER_WINDOW;
      case CERTIFICATE_CHECK_FAILED -> FAILED_CERTIFICATE_CHECKS_PER_WINDOW;
      case TEMPLATE_PROPOSAL -> TEMPLATE_PROPOSALS_PER_DAY;
      case OTHER_POSITIONS_READ -> EVALUATIONS_PER_WINDOW;
      case TRANSFER_CHANGE -> TRANSFER_CHANGES_PER_DAY;
      case TRANSFER_READ -> TRANSFER_READS_PER_WINDOW;
      case QUESTION_ASK -> QUESTIONS_PER_DAY;
      case QUESTION_REPLY -> QUESTION_REPLIES_PER_DAY;
      case QUESTION_READ -> QUESTION_READS_PER_WINDOW;
    };
  }

  /** Creates the TTL index on the expiry time at start. */
  @EventListener(ApplicationReadyEvent.class)
  void createIndexes() {
    mongo
        .indexOps(COLLECTION)
        .createIndex(new Index().on("expireAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
  }

  /**
   * Records the exceeded limit; a failure to record does not let the use through.
   *
   * @param user the trusted person
   * @param now time of the rejection
   */
  private void exceeded(UserId user, Instant now) {
    try {
      events.record(
          new SecurityEvent(
              now,
              SecurityEventType.USAGE_LIMIT_EXCEEDED,
              user,
              RequestOrigin.sourceAddress(),
              CorrelationIds.current(),
              List.of(),
              null));
    } catch (SecurityEventNotRecordedException e) {
      LOG.warn("usage_limit_event_not_recorded correlationId={}", CorrelationIds.current());
    }
  }

  /**
   * Determines the time window of a use.
   *
   * @param kind the kind of use
   * @param now the current time
   * @return key and end of the window
   */
  private static Window window(UsageKind kind, Instant now) {
    if (kind == UsageKind.MANDATE_READ
        || kind == UsageKind.POSITION_SEARCH
        || kind == UsageKind.MANDATE_LIST
        || kind == UsageKind.OFFICE_READ
        || kind == UsageKind.TRANSFER_READ
        || kind == UsageKind.QUESTION_READ
        || kind == UsageKind.CERTIFICATE_CHECK
        || kind == UsageKind.CERTIFICATE_CHECK_FAILED
        || kind == UsageKind.OTHER_POSITIONS_READ) {
      long index = now.getEpochSecond() / READ_WINDOW.toSeconds();
      return new Window("T" + index, Instant.ofEpochSecond((index + 1) * READ_WINDOW.toSeconds()));
    }
    if (kind == UsageKind.LOGO_UPLOAD
        || kind == UsageKind.TRUSTED_PERSON_DETAILS_SAVE
        || kind == UsageKind.LEGACY_IMPORT
        || kind == UsageKind.DRAFT_SAVE
        || kind == UsageKind.OUTPUT_PROFILES_SAVE) {
      long index = now.getEpochSecond() / LOGO_WINDOW.toSeconds();
      return new Window("H" + index, Instant.ofEpochSecond((index + 1) * LOGO_WINDOW.toSeconds()));
    }
    LocalDate day = LocalDate.ofInstant(now, BERLIN);
    return new Window(day.toString(), day.plusDays(1).atStartOfDay(BERLIN).toInstant());
  }

  /**
   * A time window of a limit.
   *
   * @param key part of the counter ID
   * @param end first instant after the window
   */
  private record Window(String key, Instant end) {}
}
