package de.vera.next.identity.internal.invitation;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.mongodb.MongoException;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.springframework.context.SmartLifecycle;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Codes in MongoDB collection {@code invitations} (002 and 003 data-model.md: invitations).
 *
 * <p>Reset codes (003) share the collection and the unique hash, but are never found by the account
 * creation, and an account has at most one open reset code (partial unique index).
 *
 * <p>Only the keyed hash of a code is stored ({@code codeHash}), never its value. Status changes
 * are conditional updates from {@code OPEN}, so a code is used, revoked or expired at most once.
 * Ended codes keep no note and are removed by a TTL index 2 years after their end ({@code
 * retainUntil}, FR-005). The application never removes codes.
 */
@Repository
public class InvitationRepository implements SmartLifecycle {

  /** Collection of the codes. */
  public static final String COLLECTION = "invitations";

  /** Counter document of the open invitation codes (002 data-model.md: invitation_counter). */
  static final String OPEN_COUNTER = "open";

  /** ID of the counter document of open reset codes (003 data-model.md: invitation_counter). */
  static final String OPEN_RESETS_COUNTER = "open_resets";

  /** Attempts of a transaction that conflicts with a concurrent one. */
  private static final int MAX_ATTEMPTS = 5;

  /** Retention of ended codes: 2 years (FR-005). */
  static final long RETENTION_DAYS = 730;

  private final MongoTemplate mongo;
  private final TransactionTemplate transactions;
  private volatile boolean running;

  /**
   * Creates the repository.
   *
   * @param mongo database access
   * @param transactionManager transactions of MongoDB
   */
  InvitationRepository(MongoTemplate mongo, PlatformTransactionManager transactionManager) {
    this.mongo = mongo;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  /** Creates the indexes at start: unique hash, open codes by expiry, TTL of ended codes. */
  @Override
  public void start() {
    mongo.indexOps(COLLECTION).createIndex(new Index().on("codeHash", Sort.Direction.ASC).unique());
    mongo
        .indexOps(COLLECTION)
        .createIndex(
            new Index().on("status", Sort.Direction.ASC).on("expiresAt", Sort.Direction.ASC));
    mongo
        .indexOps(COLLECTION)
        .createIndex(new Index().on("retainUntil", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo.indexOps(COLLECTION).createIndex(new Index().on("accountId", Sort.Direction.ASC));
    // Feature 003: at most one open reset code per account (data-model.md 003).
    mongo
        .indexOps(COLLECTION)
        .createIndex(
            new Index()
                .on("accountId", Sort.Direction.ASC)
                .unique()
                .named("open_reset_per_account")
                .partial(
                    PartialIndexFilter.of(
                        where("kind")
                            .is(InvitationKind.RESET.name())
                            .and("status")
                            .is(InvitationStatus.OPEN.name()))));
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
   * @return true after start
   */
  @Override
  public boolean isRunning() {
    return running;
  }

  /**
   * Stores a new invitation code if fewer than the given number of invitation codes are open,
   * without a security event (seeding and tests).
   *
   * @param invitation the new code
   * @param codeHash the keyed hash of its value
   * @param maxOpen the largest allowed number of open invitation codes
   * @return true if stored, false if the limit is reached
   */
  public boolean createIfFewerThan(Invitation invitation, byte[] codeHash, int maxOpen) {
    return createIfFewerThan(invitation, codeHash, maxOpen, () -> {});
  }

  /**
   * Stores a new invitation code if fewer than the given number of invitation codes are open. The
   * count and the insertion run in one transaction that also changes the counter document {@code
   * open}, so concurrent creations conflict instead of exceeding the limit (research R10).
   *
   * @param invitation the new code
   * @param codeHash the keyed hash of its value
   * @param maxOpen the largest allowed number of open invitation codes
   * @param inTransaction runs in the same transaction after the insertion, for the security event;
   *     an exception rolls the insertion back
   * @return true if stored, false if the limit is reached
   */
  public boolean createIfFewerThan(
      Invitation invitation, byte[] codeHash, int maxOpen, Runnable inTransaction) {
    for (int attempt = 1; ; attempt++) {
      try {
        return createOnce(invitation, codeHash, maxOpen, inTransaction);
      } catch (DataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS || !retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * One attempt of {@link #createIfFewerThan(Invitation, byte[], int, Runnable)}.
   *
   * @param invitation the new code
   * @param codeHash the keyed hash of its value
   * @param maxOpen the largest allowed number of open invitation codes
   * @param inTransaction runs after the insertion
   * @return true if stored, false if the limit is reached
   */
  private boolean createOnce(
      Invitation invitation, byte[] codeHash, int maxOpen, Runnable inTransaction) {
    Boolean created =
        transactions.execute(status -> {
          lock(OPEN_COUNTER);
          long open =
              mongo.count(
                  Query.query(
                      where("kind")
                          .is(InvitationKind.INVITATION.name())
                          .and("status")
                          .is(InvitationStatus.OPEN.name())
                          .and("expiresAt")
                          .gt(Date.from(invitation.createdAt()))),
                  COLLECTION);
          if (open >= maxOpen) {
            return false;
          }
          mongo.insert(document(invitation, codeHash), COLLECTION);
          inTransaction.run();
          return true;
        });
    return Boolean.TRUE.equals(created);
  }

  /**
   * Tells whether a failure is a write conflict of concurrent transactions that may be retried.
   *
   * @param failure the failure
   * @return true if MongoDB labelled it as transient
   */
  static boolean retryable(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoException mongo
          && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Stores a new setup code and revokes all open setup codes before it (FR-026).
   *
   * @param invitation the new setup code
   * @param codeHash the keyed hash of its value
   * @param inTransaction runs first in the same transaction, for the check and the security event;
   *     an exception rolls everything back
   */
  public void replaceSetupCode(Invitation invitation, byte[] codeHash, Runnable inTransaction) {
    // Right after the start of a new instance the web application creates collections and indexes;
    // the first transaction can lose against it with a transient write conflict, also at commit.
    for (int attempt = 1; ; attempt++) {
      try {
        replaceSetupCodeOnce(invitation, codeHash, inTransaction);
        return;
      } catch (DataAccessException | TransactionException conflict) {
        if (attempt >= MAX_ATTEMPTS || !retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * One attempt of {@link #replaceSetupCode(Invitation, byte[], Runnable)}.
   *
   * @param invitation the new setup code
   * @param codeHash the keyed hash of its value
   * @param inTransaction the check and the security event
   */
  private void replaceSetupCodeOnce(
      Invitation invitation, byte[] codeHash, Runnable inTransaction) {
    transactions.executeWithoutResult(status -> {
      inTransaction.run();
      Instant now = invitation.createdAt();
      mongo.updateMulti(
          Query.query(
              where("kind")
                  .is(InvitationKind.SETUP.name())
                  .and("status")
                  .is(InvitationStatus.OPEN.name())),
          ended(InvitationStatus.REVOKED, now).set("revokedAt", Date.from(now)),
          COLLECTION);
      mongo.insert(document(invitation, codeHash), COLLECTION);
    });
  }

  /**
   * Finds an invitation or setup code that is open and not expired; reset codes are never found
   * here, so the account creation cannot use them (003 FR-010).
   *
   * @param codeHash the keyed hash of the entered code
   * @param now the current time
   * @return the code, or empty
   */
  public Optional<Invitation> findValid(byte[] codeHash, Instant now) {
    Document document =
        mongo.findOne(
            Query.query(
                where("codeHash")
                    .is(new Binary(codeHash))
                    .and("kind")
                    .ne(InvitationKind.RESET.name())
                    .and("status")
                    .is(InvitationStatus.OPEN.name())
                    .and("expiresAt")
                    .gt(Date.from(now))),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(document).map(InvitationRepository::invitation);
  }

  /**
   * Finds a reset code that is open and not expired (003 FR-012); the caller checks its account.
   *
   * @param codeHash the keyed hash of the entered code
   * @param now the current time
   * @return the reset code, or empty
   */
  public Optional<Invitation> findValidReset(byte[] codeHash, Instant now) {
    Document document =
        mongo.findOne(
            Query.query(
                where("codeHash")
                    .is(new Binary(codeHash))
                    .and("kind")
                    .is(InvitationKind.RESET.name())
                    .and("status")
                    .is(InvitationStatus.OPEN.name())
                    .and("expiresAt")
                    .gt(Date.from(now))),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(document).map(InvitationRepository::invitation);
  }

  /**
   * Finds the current reset code of an account: the newest one that is open or expired; replaced,
   * revoked and used codes do not count (003 FR-004, research R11).
   *
   * @param accountId the account
   * @return the code, or empty
   */
  public Optional<Invitation> findCurrentReset(UserId accountId) {
    return Optional.ofNullable(
            mongo.findOne(
                Query.query(
                        where("accountId")
                            .is(accountId.value())
                            .and("kind")
                            .is(InvitationKind.RESET.name())
                            .and("status")
                            .in(InvitationStatus.OPEN.name(), InvitationStatus.EXPIRED.name()))
                    .with(Sort.by(Sort.Direction.DESC, "createdAt")),
                Document.class,
                COLLECTION))
        .map(InvitationRepository::invitation);
  }

  /**
   * Finds a code by ID.
   *
   * @param id the ID
   * @return the code, or empty
   */
  public Optional<Invitation> findById(UUID id) {
    return Optional.ofNullable(mongo.findById(id, Document.class, COLLECTION))
        .map(InvitationRepository::invitation);
  }

  /**
   * Finds the code an account was created with; reset codes of the account are not considered.
   *
   * @param accountId the account
   * @return the code, or empty
   */
  public Optional<Invitation> findByAccount(UserId accountId) {
    return Optional.ofNullable(
            mongo.findOne(
                Query.query(
                    where("accountId")
                        .is(accountId.value())
                        .and("kind")
                        .ne(InvitationKind.RESET.name())),
                Document.class,
                COLLECTION))
        .map(InvitationRepository::invitation);
  }

  /**
   * Lists the open, not expired invitation codes, newest first (FR-006).
   *
   * @param now the current time
   * @return the codes
   */
  public List<Invitation> listOpen(Instant now) {
    return mongo
        .find(
            Query.query(
                    where("kind")
                        .is(InvitationKind.INVITATION.name())
                        .and("status")
                        .is(InvitationStatus.OPEN.name())
                        .and("expiresAt")
                        .gt(Date.from(now)))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")),
            Document.class,
            COLLECTION)
        .stream()
        .map(InvitationRepository::invitation)
        .toList();
  }

  /**
   * Revokes an open invitation code and removes its note (FR-004, FR-005).
   *
   * @param id the ID
   * @param by the administrator
   * @param now the current time
   * @return true if the code was open
   */
  public boolean revoke(UUID id, UserId by, Instant now) {
    return mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(id)
                        .and("kind")
                        .is(InvitationKind.INVITATION.name())
                        .and("status")
                        .is(InvitationStatus.OPEN.name())),
                ended(InvitationStatus.REVOKED, now)
                    .set("revokedAt", Date.from(now))
                    .set("revokedBy", by.value()),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Marks a valid code as used by the given account; part of the transaction that completes the
   * account creation (FR-012). The note stays until the decision about the account (FR-004).
   *
   * @param id the ID
   * @param accountId the new account
   * @param now the current time
   * @return true if the code was still open and not expired
   */
  public boolean markUsed(UUID id, UserId accountId, Instant now) {
    return mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(id)
                        .and("status")
                        .is(InvitationStatus.OPEN.name())
                        .and("expiresAt")
                        .gt(Date.from(now))),
                new Update()
                    .set("status", InvitationStatus.USED.name())
                    .set("usedAt", Date.from(now))
                    .set("accountId", accountId.value())
                    .set("retainUntil", Date.from(now.plus(RETENTION_DAYS, ChronoUnit.DAYS))),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Revokes all open setup codes, when the first administrator exists (FR-027).
   *
   * @param now the current time
   */
  public void revokeOpenSetupCodes(Instant now) {
    mongo.updateMulti(
        Query.query(
            where("kind")
                .is(InvitationKind.SETUP.name())
                .and("status")
                .is(InvitationStatus.OPEN.name())),
        ended(InvitationStatus.REVOKED, now).set("revokedAt", Date.from(now)),
        COLLECTION);
  }

  /**
   * Removes the note of the code an account was created with, after the decision (FR-004).
   *
   * @param accountId the account
   */
  public void clearNote(UserId accountId) {
    mongo.updateFirst(
        Query.query(where("accountId").is(accountId.value())),
        new Update().unset("note"),
        COLLECTION);
  }

  /**
   * Marks all open codes whose validity has ended as expired, one at a time.
   *
   * @param now the current time
   * @return the IDs of the codes this call expired
   */
  public List<UUID> expireDue(Instant now) {
    List<UUID> expired = new ArrayList<>();
    while (true) {
      Document document =
          mongo.findAndModify(
              Query.query(
                  where("status")
                      .is(InvitationStatus.OPEN.name())
                      .and("kind")
                      .ne(InvitationKind.RESET.name())
                      .and("expiresAt")
                      .lte(Date.from(now))),
              ended(InvitationStatus.EXPIRED, now),
              FindAndModifyOptions.options().returnNew(false),
              Document.class,
              COLLECTION);
      if (document == null) {
        return expired;
      }
      expired.add(document.get("_id", UUID.class));
    }
  }

  /**
   * Increases the counter document {@code open_resets} inside the running transaction, so
   * concurrent changes of open reset codes conflict (003 data-model.md: invitation_counter).
   */
  public void lockOpenResets() {
    lock(OPEN_RESETS_COUNTER);
  }

  /**
   * Counts the open, not expired reset codes of the instance (003 FR-010).
   *
   * @param now the current time
   * @return the number
   */
  public long countOpenResets(Instant now) {
    return mongo.count(
        Query.query(
            where("kind")
                .is(InvitationKind.RESET.name())
                .and("status")
                .is(InvitationStatus.OPEN.name())
                .and("expiresAt")
                .gt(Date.from(now))),
        COLLECTION);
  }

  /**
   * Stores a new reset code inside the running transaction.
   *
   * @param invitation the reset code
   * @param codeHash the keyed hash of its value
   */
  public void insertReset(Invitation invitation, byte[] codeHash) {
    mongo.insert(document(invitation, codeHash), COLLECTION);
  }

  /**
   * Replaces the open reset code of an account inside the running transaction: status {@code
   * REPLACED} with time and retention (003 FR-010, data-model.md: invitations).
   *
   * @param accountId the account
   * @param now the current time
   * @return the replaced code, or empty if none was open
   */
  public Optional<Invitation> replaceOpenReset(UserId accountId, Instant now) {
    Document document =
        mongo.findAndModify(
            openResetOf(accountId),
            ended(InvitationStatus.REPLACED, now).set("replacedAt", Date.from(now)),
            FindAndModifyOptions.options().returnNew(true),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(document).map(InvitationRepository::invitation);
  }

  /**
   * Revokes the current reset code of an account inside the running transaction: an open code
   * becomes {@code REVOKED}; an expired one stays as it is (003 FR-010, data-model.md:
   * invitations).
   *
   * @param accountId the account
   * @param by the administrator, or null for the operator
   * @param now the current time
   * @return the revoked or expired code, or empty if there is none
   */
  public Optional<Invitation> revokeCurrentReset(
      UserId accountId, @Nullable UserId by, Instant now) {
    Update update = ended(InvitationStatus.REVOKED, now).set("revokedAt", Date.from(now));
    if (by != null) {
      update.set("revokedBy", by.value());
    }
    Document revoked =
        mongo.findAndModify(
            openResetOf(accountId),
            update,
            FindAndModifyOptions.options().returnNew(true),
            Document.class,
            COLLECTION);
    return revoked == null ? findCurrentReset(accountId) : Optional.of(invitation(revoked));
  }

  /**
   * Marks one open reset code whose validity has ended as expired, inside the running transaction
   * (003 research R4).
   *
   * @param now the current time
   * @return the expired code, or empty if none is due
   */
  public Optional<Invitation> expireOneReset(Instant now) {
    Document document =
        mongo.findAndModify(
            Query.query(
                where("kind")
                    .is(InvitationKind.RESET.name())
                    .and("status")
                    .is(InvitationStatus.OPEN.name())
                    .and("expiresAt")
                    .lte(Date.from(now))),
            ended(InvitationStatus.EXPIRED, now),
            FindAndModifyOptions.options().returnNew(true),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(document).map(InvitationRepository::invitation);
  }

  /**
   * The filter of the open reset code of an account, expired or not.
   *
   * @param accountId the account
   * @return the query
   */
  private static Query openResetOf(UserId accountId) {
    return Query.query(
        where("accountId")
            .is(accountId.value())
            .and("kind")
            .is(InvitationKind.RESET.name())
            .and("status")
            .is(InvitationStatus.OPEN.name()));
  }

  /**
   * Increases a counter document inside the running transaction.
   *
   * @param counter the ID of the counter document
   */
  private void lock(String counter) {
    mongo.findAndModify(
        Query.query(where("_id").is(counter)),
        new Update().inc("version", 1),
        FindAndModifyOptions.options().upsert(true),
        Document.class,
        RoleChanges.COUNTER_COLLECTION);
  }

  /**
   * The change into an end state: status, no note, retention of 2 years.
   *
   * @param status the end state
   * @param now the current time
   * @return the update
   */
  private static Update ended(InvitationStatus status, Instant now) {
    return new Update()
        .set("status", status.name())
        .unset("note")
        .set("retainUntil", Date.from(now.plus(RETENTION_DAYS, ChronoUnit.DAYS)));
  }

  /**
   * Builds the stored document.
   *
   * @param invitation the code
   * @param codeHash its keyed hash
   * @return the document
   */
  private static Document document(Invitation invitation, byte[] codeHash) {
    Document document =
        new Document("_id", invitation.id())
            .append("kind", invitation.kind().name())
            .append("codeHash", new Binary(codeHash))
            .append("status", invitation.status().name())
            .append("createdAt", Date.from(invitation.createdAt()))
            .append(
                "createdBy",
                invitation.createdBy() == null ? "OPERATOR" : invitation.createdBy().value())
            .append("expiresAt", Date.from(invitation.expiresAt()));
    if (invitation.note() != null) {
      document.append("note", invitation.note());
    }
    if (invitation.accountId() != null) {
      document.append("accountId", invitation.accountId().value());
    }
    return document;
  }

  /**
   * Converts a stored document.
   *
   * @param document the document
   * @return the code
   */
  private static Invitation invitation(Document document) {
    Object createdBy = document.get("createdBy");
    Object accountId = document.get("accountId");
    Date replacedAt = document.getDate("replacedAt");
    return new Invitation(
        document.get("_id", UUID.class),
        InvitationKind.valueOf(document.getString("kind")),
        document.getString("note"),
        InvitationStatus.valueOf(document.getString("status")),
        createdBy instanceof UUID uuid ? UserId.of(uuid) : null,
        document.getDate("createdAt").toInstant(),
        document.getDate("expiresAt").toInstant(),
        accountId instanceof UUID uuid ? UserId.of(uuid) : null,
        replacedAt == null ? null : replacedAt.toInstant());
  }
}
