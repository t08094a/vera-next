package de.vera.next.banking.internal.notice;

import de.vera.next.banking.internal.DirectoryVersion;
import de.vera.next.banking.internal.notice.DirectoryChanges.Change;
import de.vera.next.banking.internal.notice.DirectoryChanges.Field;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Notices to all administrators about conspicuous changes of the bank sort code directory (007
 * FR-017, risk R-20): a downloaded version that changes name, place or BIC of a known bank code,
 * and every refused version except when the Bundesbank was only unreachable. Each administrator
 * sees a notice until they confirm it. VERA sends no mail; the notice is shown in the
 * administration, like the one after a change of the organisation (R-19).
 *
 * <p>Notices expire after {@value #KEPT_DAYS} days by a TTL index; per administrator one small
 * document holds the time of the newest confirmed notice.
 */
@Component
@ConditionalOnWebApplication
public class BankDirectoryNotices implements SmartLifecycle {

  /** Collection of the notices. */
  public static final String NOTICES = "bank_directory_notices";

  /** Collection of the confirmations, one document per administrator. */
  public static final String REVIEWS = "bank_directory_reviews";

  /** Days a notice is kept and shown: one quarter, the cycle of the Bundesbank. */
  static final int KEPT_DAYS = 100;

  /** Largest number of notices returned at once. */
  public static final int SHOWN = 10;

  /** Reason of a refusal that is no notice: the Bundesbank was not reachable. */
  static final String UNREACHABLE = "UNREACHABLE";

  private static final String CREATED_AT = "createdAt";
  private static final String KIND = "kind";
  private static final String REASON = "reason";
  private static final String CONFIRMED_UP_TO = "confirmedUpTo";

  private final MongoTemplate mongo;
  private final Clock clock;
  private volatile boolean running;

  /**
   * Creates the store.
   *
   * @param mongo database access
   * @param clock time source
   */
  BankDirectoryNotices(MongoTemplate mongo, Clock clock) {
    this.mongo = mongo;
    this.clock = clock;
  }

  /**
   * Adds a notice for a stored version that changes known bank codes; nothing without changes.
   *
   * @param version the stored version
   * @param changes its changes against the version known before
   */
  public void changed(DirectoryVersion version, DirectoryChanges changes) {
    if (changes.count() == 0) {
      return;
    }
    List<Document> listed = new ArrayList<>(changes.first().size());
    for (Change change : changes.first()) {
      listed.add(
          new Document("bankCode", change.bankCode())
              .append("field", change.field().name())
              .append("before", change.before())
              .append("after", change.after()));
    }
    insert(
        newNotice(Kind.CHANGED)
            .append("validFrom", version.validFrom().toString())
            .append("validUntil", version.validUntil().toString())
            .append("changedCount", changes.count())
            .append("changes", listed));
  }

  /**
   * Adds a notice for a refused version. A refusal because the Bundesbank was unreachable is no
   * notice; the same refusal as the newest notice only counts up.
   *
   * @param reason the name of the reason
   */
  public void rejected(String reason) {
    if (UNREACHABLE.equals(reason)) {
      return;
    }
    Document newest =
        mongo.findOne(
            new Query().with(Sort.by(Sort.Direction.DESC, CREATED_AT)).limit(1),
            Document.class,
            NOTICES);
    if (newest != null
        && Kind.REJECTED.name().equals(newest.getString(KIND))
        && reason.equals(newest.getString(REASON))) {
      mongo.updateFirst(
          Query.query(Criteria.where("_id").is(newest.getObjectId("_id"))),
          new Update().inc("occurrences", 1).set("lastOccurredAt", Date.from(clock.instant())),
          NOTICES);
      return;
    }
    insert(newNotice(Kind.REJECTED).append(REASON, reason));
  }

  /**
   * Returns the notices an administrator has not confirmed yet, newest first.
   *
   * @param administrator the administrator
   * @return at most {@value #SHOWN} notices
   */
  public List<Notice> pending(UserId administrator) {
    Instant oldest = clock.instant().minus(Duration.ofDays(KEPT_DAYS));
    Document review = mongo.findById(administrator.value().toString(), Document.class, REVIEWS);
    Date confirmed = review == null ? null : review.getDate(CONFIRMED_UP_TO);
    Instant after =
        confirmed == null || confirmed.toInstant().isBefore(oldest)
            ? oldest
            : confirmed.toInstant();
    Query query =
        Query.query(Criteria.where(CREATED_AT).gt(Date.from(after)))
            .with(Sort.by(Sort.Direction.DESC, CREATED_AT))
            .limit(SHOWN);
    return mongo.find(query, Document.class, NOTICES).stream().map(Notice::of).toList();
  }

  /**
   * Records that an administrator confirmed all notices up to one; a confirmation never goes back.
   *
   * @param administrator the administrator
   * @param upTo the newest notice they saw
   * @return false if the notice does not exist (expired or unknown)
   */
  public boolean confirm(UserId administrator, ObjectId upTo) {
    Document notice = mongo.findById(upTo, Document.class, NOTICES);
    if (notice == null) {
      return false;
    }
    mongo.upsert(
        Query.query(Criteria.where("_id").is(administrator.value().toString())),
        new Update()
            .max(CONFIRMED_UP_TO, notice.getDate(CREATED_AT))
            .set("confirmedAt", Date.from(clock.instant())),
        REVIEWS);
    return true;
  }

  /**
   * Starts a notice of a kind.
   *
   * @param kind the kind
   * @return the document
   */
  private Document newNotice(Kind kind) {
    Instant now = clock.instant();
    return new Document(KIND, kind.name())
        .append(CREATED_AT, Date.from(now))
        .append("lastOccurredAt", Date.from(now))
        .append("occurrences", 1)
        .append("expiresAt", Date.from(now.plus(Duration.ofDays(KEPT_DAYS))));
  }

  /**
   * Stores a notice.
   *
   * @param notice the notice
   */
  private void insert(Document notice) {
    mongo.getCollection(NOTICES).insertOne(notice);
  }

  /** Creates the indexes; idempotent. */
  @Override
  public void start() {
    mongo
        .indexOps(NOTICES)
        .createIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo.indexOps(NOTICES).createIndex(new Index().on(CREATED_AT, Sort.Direction.DESC));
    running = true;
  }

  /** Nothing to stop. */
  @Override
  public void stop() {
    running = false;
  }

  /**
   * Tells whether the indexes were created.
   *
   * @return {@code true} after start
   */
  @Override
  public boolean isRunning() {
    return running;
  }

  /** Kind of a notice. */
  public enum Kind {
    /** A stored version changes known bank codes. */
    CHANGED,
    /** A version was refused. */
    REJECTED
  }

  /**
   * One notice as read.
   *
   * @param id the ID
   * @param kind the kind
   * @param createdAt when it arose
   * @param lastOccurredAt the last repetition of the same refusal
   * @param occurrences how often the refusal happened, 1 for a change
   * @param reason the reason of a refusal, otherwise {@code null}
   * @param validFrom first day of validity of a changing version, otherwise {@code null}
   * @param validUntil last day of validity of a changing version, otherwise {@code null}
   * @param changedCount number of changed fields, otherwise {@code null}
   * @param changes the first changes, empty for a refusal
   */
  public record Notice(
      ObjectId id,
      Kind kind,
      Instant createdAt,
      Instant lastOccurredAt,
      int occurrences,
      @Nullable String reason,
      @Nullable LocalDate validFrom,
      @Nullable LocalDate validUntil,
      @Nullable Integer changedCount,
      List<Change> changes) {

    /**
     * Reads a notice.
     *
     * @param document the stored document
     * @return the notice
     */
    static Notice of(Document document) {
      List<Change> changes = new ArrayList<>();
      for (Document change : document.getList("changes", Document.class, List.of())) {
        changes.add(
            new Change(
                change.getString("bankCode"),
                Field.valueOf(change.getString("field")),
                change.getString("before"),
                change.getString("after")));
      }
      return new Notice(
          document.getObjectId("_id"),
          Kind.valueOf(document.getString(KIND)),
          document.getDate(CREATED_AT).toInstant(),
          document.getDate("lastOccurredAt").toInstant(),
          document.get("occurrences", Number.class).intValue(),
          document.getString(REASON),
          date(document.getString("validFrom")),
          date(document.getString("validUntil")),
          document.getInteger("changedCount"),
          List.copyOf(changes));
    }

    /**
     * Reads an optional ISO date.
     *
     * @param text the text or {@code null}
     * @return the date or {@code null}
     */
    private static @Nullable LocalDate date(@Nullable String text) {
      return Optional.ofNullable(text).map(LocalDate::parse).orElse(null);
    }
  }
}
