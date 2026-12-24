package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.mongodb.client.result.UpdateResult;
import de.vera.next.identity.AccountRole;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

/**
 * Accounts in MongoDB collection {@code accounts} (data-model.md: accounts).
 *
 * <p>Status changes are conditional updates on the expected previous status, so two concurrent
 * requests cannot skip or repeat a step. Accounts are never deleted (research R9).
 */
@Repository
public class AccountRepository {

  /** Collection of the accounts. */
  static final String COLLECTION = "accounts";

  private final MongoTemplate mongo;

  /**
   * Creates the repository.
   *
   * @param mongo database access
   */
  AccountRepository(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores a new account.
   *
   * @param account the account
   */
  public void insert(Account account) {
    Document document =
        new Document("_id", account.id().value())
            .append("username", account.username())
            .append("roles", account.roles().stream().map(Enum::name).sorted().toList())
            .append("status", account.status().name())
            .append("passwordHash", account.passwordHash())
            .append("webAuthnUserHandle", new Binary(account.webAuthnUserHandle()))
            .append("failedSinceLastLogin", 0);
    if (account.setupDeadline() != null) {
      document.append("setupDeadline", Date.from(account.setupDeadline()));
    }
    if (account.registrationExpiresAt() != null) {
      document.append("registrationExpiresAt", Date.from(account.registrationExpiresAt()));
    }
    mongo.insert(document, COLLECTION);
  }

  /**
   * Finds an account by ID.
   *
   * @param id the account ID
   * @return the account, or null
   */
  public @Nullable Account findById(UserId id) {
    return one(where("_id").is(id.value()));
  }

  /**
   * Finds an account by user name.
   *
   * @param username the user name
   * @return the account, or null
   */
  public @Nullable Account findByUsername(String username) {
    return one(where("username").is(username));
  }

  /**
   * Finds an account by WebAuthn user handle.
   *
   * @param handle the handle
   * @return the account, or null
   */
  public @Nullable Account findByWebAuthnUserHandle(byte[] handle) {
    return one(where("webAuthnUserHandle").is(new Binary(handle)));
  }

  /**
   * Replaces the start password and moves the account to {@code PENDING_MFA}.
   *
   * @param id the account ID
   * @param passwordHash hash of the own password
   * @return true if the account was still waiting for its own password
   */
  boolean setOwnPassword(UserId id, String passwordHash) {
    return changed(
        mongo.updateFirst(
            Query.query(
                where("_id")
                    .is(id.value())
                    .and("status")
                    .is(AccountStatus.PENDING_PASSWORD.name())),
            new Update()
                .set("passwordHash", passwordHash)
                .set("status", AccountStatus.PENDING_MFA.name()),
            COLLECTION));
  }

  /**
   * Replaces the password of an active account or of one waiting for approval (FR-049; 002 FR-014).
   *
   * @param id the account
   * @param passwordHash the Argon2id hash of the new password
   * @return true if changed, false if the account is neither active nor waiting for approval
   */
  boolean changePassword(UserId id, String passwordHash) {
    return changed(
        mongo.updateFirst(
            Query.query(
                where("_id")
                    .is(id.value())
                    .and("status")
                    .in(AccountStatus.ACTIVE.name(), AccountStatus.PENDING_APPROVAL.name())),
            new Update().set("passwordHash", passwordHash),
            COLLECTION));
  }

  /**
   * Replaces the stored recovery codes.
   *
   * @param id the account ID
   * @param salt the salt
   * @param hashes the hashes of the new codes
   */
  void replaceRecoveryCodes(UserId id, byte[] salt, List<byte[]> hashes) {
    mongo.updateFirst(
        Query.query(where("_id").is(id.value())),
        new Update()
            .set(
                "recoveryCodes",
                new Document("salt", new Binary(salt))
                    .append("hashes", hashes.stream().map(Binary::new).toList())),
        COLLECTION);
  }

  /**
   * Reads salt and hashes of the recovery codes.
   *
   * @param id the account ID
   * @return the stored codes, or null if none are stored
   */
  RecoveryCodes.@Nullable Stored recoveryCodes(UserId id) {
    Document account =
        mongo.findOne(Query.query(where("_id").is(id.value())), Document.class, COLLECTION);
    Document codes = account == null ? null : account.get("recoveryCodes", Document.class);
    if (codes == null) {
      return null;
    }
    List<byte[]> hashes =
        codes.getList("hashes", Binary.class).stream().map(Binary::getData).toList();
    return new RecoveryCodes.Stored(codes.get("salt", Binary.class).getData(), hashes);
  }

  /**
   * Removes one recovery code atomically, so it can be used only once (FR-003).
   *
   * @param id the account ID
   * @param hash hash of the used code
   * @return true if the code was still stored
   */
  boolean consumeRecoveryCode(UserId id, byte[] hash) {
    return changed(
        mongo.updateFirst(
            Query.query(
                where("_id").is(id.value()).and("recoveryCodes.hashes").is(new Binary(hash))),
            new Update().pull("recoveryCodes.hashes", new Binary(hash)),
            COLLECTION));
  }

  /**
   * Puts a removed recovery code back after a refused login, if the codes were not renewed since.
   *
   * @param id the account ID
   * @param salt salt of the codes the hash belongs to
   * @param hash hash of the code
   */
  void restoreRecoveryCode(UserId id, byte[] salt, byte[] hash) {
    mongo.updateFirst(
        Query.query(where("_id").is(id.value()).and("recoveryCodes.salt").is(new Binary(salt))),
        new Update().addToSet("recoveryCodes.hashes", new Binary(hash)),
        COLLECTION);
  }

  /**
   * Completes the initial setup.
   *
   * @param id the account ID
   * @return true if the account was in {@code PENDING_MFA}
   */
  boolean activate(UserId id) {
    return changed(
        mongo.updateFirst(
            Query.query(
                where("_id").is(id.value()).and("status").is(AccountStatus.PENDING_MFA.name())),
            new Update().set("status", AccountStatus.ACTIVE.name()).unset("setupDeadline"),
            COLLECTION));
  }

  /**
   * Moves the end of a running account creation and of its passkeys (002 FR-012).
   *
   * @param id the provisional record
   * @param until the new end
   */
  public void extendRegistration(UserId id, Instant until) {
    Account account = findById(id);
    if (account == null || account.status() != AccountStatus.REGISTERING) {
      return;
    }
    mongo.updateFirst(
        Query.query(where("_id").is(id.value()).and("status").is(AccountStatus.REGISTERING.name())),
        new Update().set("registrationExpiresAt", Date.from(until)),
        COLLECTION);
    mongo.updateMulti(
        Query.query(
            where("userHandle")
                .is(new Binary(account.webAuthnUserHandle()))
                .and("pendingUntil")
                .exists(true)),
        new Update().set("pendingUntil", Date.from(until)),
        "passkeys");
  }

  /**
   * Completes an account creation inside the running transaction: the provisional record becomes an
   * account with the given status and roles, its passkeys stay (002 FR-012, FR-013, FR-027).
   *
   * @param id the provisional record
   * @param invitationId the used code
   * @param status {@code PENDING_APPROVAL}, or {@code ACTIVE} for the first administrator
   * @param roles the roles of the account
   * @param now the current time
   * @return true if the record was still running
   */
  public boolean completeRegistration(
      UserId id,
      java.util.UUID invitationId,
      AccountStatus status,
      Set<AccountRole> roles,
      Instant now) {
    Account account = findById(id);
    boolean changed =
        changed(
            mongo.updateFirst(
                Query.query(
                    where("_id")
                        .is(id.value())
                        .and("status")
                        .is(AccountStatus.REGISTERING.name())
                        .and("registrationExpiresAt")
                        .gt(Date.from(now))),
                new Update()
                    .set("status", status.name())
                    .set("roles", roles.stream().map(Enum::name).sorted().toList())
                    .set("registeredAt", Date.from(now))
                    .set("invitationId", invitationId)
                    .unset("registrationExpiresAt"),
                COLLECTION));
    if (changed && account != null) {
      mongo.updateMulti(
          Query.query(where("userHandle").is(new Binary(account.webAuthnUserHandle()))),
          new Update().unset("pendingUntil"),
          "passkeys");
    }
    return changed;
  }

  /**
   * Ends a running account creation at once: removes password, recovery codes and passkeys and lets
   * the database remove the rest by its TTL index (002 FR-012, research R4; the application never
   * removes accounts).
   *
   * @param id the provisional record
   * @param now the current time
   */
  public void abandonRegistration(UserId id, Instant now) {
    Account account = findById(id);
    if (account == null || account.status() != AccountStatus.REGISTERING) {
      return;
    }
    mongo.remove(
        Query.query(where("userHandle").is(new Binary(account.webAuthnUserHandle()))), "passkeys");
    mongo.updateFirst(
        Query.query(where("_id").is(id.value()).and("status").is(AccountStatus.REGISTERING.name())),
        new Update()
            .unset("passwordHash")
            .unset("recoveryCodes")
            .set("registrationExpiresAt", Date.from(now)),
        COLLECTION);
  }

  /**
   * Puts an approved account into the status {@code RESET_PENDING} when a reset code is created, in
   * the running transaction; a running reset of an earlier code ends (003 FR-011, research R3). Old
   * factors stay stored but lead to no session.
   *
   * @param id the account
   * @return true if the account is approved ({@code ACTIVE} or {@code RESET_PENDING})
   */
  public boolean startReset(UserId id) {
    Account account = findById(id);
    boolean changed =
        mongo
                .updateFirst(
                    Query.query(
                        where("_id")
                            .is(id.value())
                            .and("status")
                            .in(AccountStatus.ACTIVE.name(), AccountStatus.RESET_PENDING.name())),
                    new Update().set("status", AccountStatus.RESET_PENDING.name()).unset("reset"),
                    COLLECTION)
                .getMatchedCount()
            == 1;
    if (changed && account != null) {
      removePendingPasskeys(account);
    }
    return changed;
  }

  /**
   * Returns an account waiting for a reset to its old factors when its reset code is revoked, in
   * the running transaction (003 FR-010, research R3).
   *
   * @param id the account
   * @return true if the account was waiting for a reset
   */
  public boolean revokeReset(UserId id) {
    Account account = findById(id);
    boolean changed =
        changed(
            mongo.updateFirst(
                Query.query(
                    where("_id")
                        .is(id.value())
                        .and("status")
                        .is(AccountStatus.RESET_PENDING.name())),
                new Update().set("status", AccountStatus.ACTIVE.name()).unset("reset"),
                COLLECTION));
    if (changed && account != null) {
      removePendingPasskeys(account);
    }
    return changed;
  }

  /**
   * Stores the new password of a running reset; its old password stays until the completion (003
   * research R6). An earlier running reset of the account and its passkeys end.
   *
   * @param id the account
   * @param passwordHash hash of the new password
   * @param expiresAt end of the reset
   * @return true if the account waits for a reset and is not locked
   */
  public boolean beginResetPassword(UserId id, String passwordHash, Instant expiresAt) {
    Account account = findById(id);
    if (account == null) {
      return false;
    }
    removePendingPasskeys(account);
    return changed(
        mongo.updateFirst(
            Query.query(
                where("_id")
                    .is(id.value())
                    .and("status")
                    .is(AccountStatus.RESET_PENDING.name())
                    .and("lock")
                    .exists(false)),
            new Update()
                .set(
                    "reset",
                    new Document("pendingPasswordHash", passwordHash)
                        .append("expiresAt", Date.from(expiresAt))),
            COLLECTION));
  }

  /**
   * Stores the new recovery codes of a running reset; the old ones stay until the completion.
   *
   * @param id the account
   * @param salt the salt
   * @param hashes the hashes of the new codes
   * @return true if a reset runs
   */
  public boolean setResetRecoveryCodes(UserId id, byte[] salt, List<byte[]> hashes) {
    return changed(
        mongo.updateFirst(
            Query.query(where("_id").is(id.value()).and("reset").exists(true)),
            new Update()
                .set(
                    "reset.recoveryCodes",
                    new Document("salt", new Binary(salt))
                        .append("hashes", hashes.stream().map(Binary::new).toList())),
            COLLECTION));
  }

  /**
   * Moves the end of a running reset and of its passkeys (003 data-model.md: accounts.reset).
   *
   * @param id the account
   * @param until the new end
   */
  public void extendReset(UserId id, Instant until) {
    Account account = findById(id);
    if (account == null || account.reset() == null) {
      return;
    }
    mongo.updateFirst(
        Query.query(where("_id").is(id.value()).and("reset").exists(true)),
        new Update().set("reset.expiresAt", Date.from(until)),
        COLLECTION);
    mongo.updateMulti(
        Query.query(
            where("userHandle")
                .is(new Binary(account.webAuthnUserHandle()))
                .and("pendingUntil")
                .exists(true)),
        new Update().set("pendingUntil", Date.from(until)),
        "passkeys");
  }

  /**
   * Ends a running reset without completion: the new password, recovery codes and passkeys are
   * removed; the account stays {@code RESET_PENDING} and its code stays valid (003 research R6).
   *
   * @param id the account
   */
  public void clearReset(UserId id) {
    Account account = findById(id);
    if (account == null) {
      return;
    }
    mongo.updateFirst(
        Query.query(where("_id").is(id.value())), new Update().unset("reset"), COLLECTION);
    removePendingPasskeys(account);
  }

  /**
   * Removes the notice of an unlock after its acknowledgement (003 FR-009, research R9).
   *
   * @param id the account
   */
  public void acknowledgeUnlockNotice(UserId id) {
    mongo.updateFirst(
        Query.query(where("_id").is(id.value())),
        new Update().unset("unlockNoticePending"),
        COLLECTION);
  }

  /**
   * Ends the running resets whose end has passed (003 data-model.md: accounts.reset).
   *
   * @param now the current time
   * @return the number of ended resets
   */
  public int clearExpiredResets(Instant now) {
    List<Document> due =
        mongo.find(
            Query.query(where("reset.expiresAt").lte(Date.from(now))), Document.class, COLLECTION);
    for (Document document : due) {
      clearReset(account(document).id());
    }
    return due.size();
  }

  /**
   * Completes a reset in the running transaction: the new password and recovery codes replace the
   * old ones, the old passkeys are removed and the new ones kept, the account becomes {@code
   * ACTIVE} (003 FR-013, research R3, R6).
   *
   * @param id the account
   * @param now the current time
   * @return true if the reset was running with password and recovery codes
   */
  public boolean completeReset(UserId id, Instant now) {
    Document document =
        mongo.findOne(Query.query(where("_id").is(id.value())), Document.class, COLLECTION);
    Document reset = document == null ? null : document.get("reset", Document.class);
    if (document == null || reset == null || !reset.containsKey("recoveryCodes")) {
      return false;
    }
    Account account = account(document);
    boolean changed =
        changed(
            mongo.updateFirst(
                Query.query(
                    where("_id")
                        .is(id.value())
                        .and("status")
                        .is(AccountStatus.RESET_PENDING.name())
                        .and("lock")
                        .exists(false)
                        .and("reset.expiresAt")
                        .gt(Date.from(now))),
                new Update()
                    .set("passwordHash", reset.getString("pendingPasswordHash"))
                    .set("recoveryCodes", reset.get("recoveryCodes", Document.class))
                    .set("status", AccountStatus.ACTIVE.name())
                    .set("lastResetAt", Date.from(now))
                    .unset("reset"),
                COLLECTION));
    if (changed) {
      Binary handle = new Binary(account.webAuthnUserHandle());
      mongo.remove(
          Query.query(where("userHandle").is(handle).and("pendingUntil").exists(false)),
          "passkeys");
      mongo.updateMulti(
          Query.query(where("userHandle").is(handle)),
          new Update().unset("pendingUntil"),
          "passkeys");
    }
    return changed;
  }

  /**
   * Tells whether an account has a passkey of its running account creation or reset.
   *
   * @param account the account
   * @return true if a passkey with {@code pendingUntil} exists
   */
  public boolean hasPendingPasskey(Account account) {
    return mongo.exists(
        Query.query(
            where("userHandle")
                .is(new Binary(account.webAuthnUserHandle()))
                .and("pendingUntil")
                .exists(true)),
        "passkeys");
  }

  /**
   * Removes the passkeys of a running reset of an account (003 data-model.md: passkeys).
   *
   * @param account the account
   */
  private void removePendingPasskeys(Account account) {
    if (account.status() == AccountStatus.REGISTERING) {
      return;
    }
    mongo.remove(
        Query.query(
            where("userHandle")
                .is(new Binary(account.webAuthnUserHandle()))
                .and("pendingUntil")
                .exists(true)),
        "passkeys");
  }

  /**
   * An account waiting for approval (002 FR-015).
   *
   * @param id the account
   * @param username its user name
   * @param registeredAt end of its account creation
   */
  public record PendingEntry(UserId id, String username, Instant registeredAt) {}

  /**
   * Lists the accounts waiting for approval, oldest first.
   *
   * @return the accounts
   */
  public List<PendingEntry> listPending() {
    return mongo
        .find(
            Query.query(where("status").is(AccountStatus.PENDING_APPROVAL.name()))
                .with(Sort.by(Sort.Direction.ASC, "registeredAt")),
            Document.class,
            COLLECTION)
        .stream()
        .map(document ->
            new PendingEntry(
                UserId.of(document.get("_id", UUID.class)),
                document.getString("username"),
                document.getDate("registeredAt").toInstant()))
        .toList();
  }

  /**
   * Lists the accounts of the overview: approved and waiting for a reset, locked or not (003
   * FR-004, research R11).
   *
   * @return the accounts, by user name
   */
  public List<Account> listManaged() {
    return mongo
        .find(
            Query.query(
                    where("status")
                        .in(AccountStatus.ACTIVE.name(), AccountStatus.RESET_PENDING.name()))
                .with(Sort.by(Sort.Direction.ASC, "username")),
            Document.class,
            COLLECTION)
        .stream()
        .map(AccountRepository::account)
        .toList();
  }

  /**
   * Lists the accounts that waited for approval at least until the given time (002 FR-018).
   *
   * @param registeredUntil latest end of the account creation
   * @return the accounts
   */
  public List<PendingEntry> listPendingSince(Instant registeredUntil) {
    return listPending().stream()
        .filter(entry -> !entry.registeredAt().isAfter(registeredUntil))
        .toList();
  }

  /**
   * Approves a pending account (002 FR-016).
   *
   * @param id the account
   * @param by the administrator
   * @param now the current time
   * @return true if the account was still pending
   */
  public boolean approve(UserId id, UserId by, Instant now) {
    return changed(
        mongo.updateFirst(
            Query.query(
                where("_id")
                    .is(id.value())
                    .and("status")
                    .is(AccountStatus.PENDING_APPROVAL.name())),
            new Update()
                .set("status", AccountStatus.ACTIVE.name())
                .set("approvedAt", Date.from(now))
                .set("approvedBy", by.value()),
            COLLECTION));
  }

  /**
   * Rejects a pending account and removes its access data at once (002 FR-017).
   *
   * @param id the account
   * @param by the administrator, or null for the automatic rejection
   * @param now the current time
   * @param purgeAt time from which only the blocked user name remains
   * @return true if the account was still pending
   */
  public boolean reject(UserId id, @Nullable UserId by, Instant now, Instant purgeAt) {
    Account account = findById(id);
    boolean changed =
        changed(
            mongo.updateFirst(
                Query.query(
                    where("_id")
                        .is(id.value())
                        .and("status")
                        .is(AccountStatus.PENDING_APPROVAL.name())),
                new Update()
                    .set("status", AccountStatus.REJECTED.name())
                    .set("rejectedAt", Date.from(now))
                    .set("rejectedBy", by == null ? "SYSTEM" : by.value())
                    .set("purgeAt", Date.from(purgeAt))
                    .unset("passwordHash")
                    .unset("recoveryCodes"),
                COLLECTION));
    if (changed && account != null) {
      mongo.remove(
          Query.query(where("userHandle").is(new Binary(account.webAuthnUserHandle()))),
          "passkeys");
    }
    return changed;
  }

  /**
   * Removes everything but the blocked user name of rejected accounts after one month (002 FR-017).
   * The random WebAuthn handle stays, because the unique index needs it; it has no personal
   * reference.
   *
   * @param now the current time
   * @return the number of purged accounts
   */
  public long purgeRejected(Instant now) {
    Update purge = new Update();
    for (String field :
        List.of(
            "passwordHash",
            "recoveryCodes",
            "roles",
            "registeredAt",
            "invitationId",
            "rejectedAt",
            "rejectedBy",
            "purgeAt",
            "approvedAt",
            "approvedBy",
            "lastLoginAt",
            "failedSinceLastLogin",
            "setupDeadline")) {
      purge.unset(field);
    }
    return mongo
        .updateMulti(
            Query.query(
                where("status")
                    .is(AccountStatus.REJECTED.name())
                    .and("purgeAt")
                    .lte(Date.from(now))),
            purge,
            COLLECTION)
        .getModifiedCount();
  }

  /**
   * Records an explicit logout, so the next login can tell whether the previous session ended by
   * expiry (025 FR-005, research R5).
   *
   * @param id the account ID
   * @param now time of the logout
   */
  void recordLogout(UserId id, Instant now) {
    mongo.updateFirst(
        Query.query(where("_id").is(id.value())),
        new Update().set("lastLogoutAt", Date.from(now)),
        COLLECTION);
  }

  /**
   * Time of the last explicit logout (025 research R5).
   *
   * @param id the account ID
   * @return the time, or null if the account never logged out
   */
  @Nullable Instant lastLogoutAt(UserId id) {
    Query query = Query.query(where("_id").is(id.value()));
    query.fields().include("lastLogoutAt");
    Document found = mongo.findOne(query, Document.class, COLLECTION);
    Date at = found == null ? null : found.getDate("lastLogoutAt");
    return at == null ? null : at.toInstant();
  }

  /**
   * Records a complete login for the hint after the next login (FR-053).
   *
   * @param id the account ID
   * @param now time of the login
   */
  void recordLogin(UserId id, Instant now) {
    mongo.updateFirst(
        Query.query(where("_id").is(id.value())),
        new Update().set("lastLoginAt", Date.from(now)).set("failedSinceLastLogin", 0),
        COLLECTION);
  }

  /**
   * Counts a failed attempt for the hint after the next login (FR-053).
   *
   * @param id the account ID
   */
  void countFailure(UserId id) {
    mongo.updateFirst(
        Query.query(where("_id").is(id.value())),
        new Update().inc("failedSinceLastLogin", 1),
        COLLECTION);
  }

  /**
   * Reads one account.
   *
   * @param criteria the filter
   * @return the account, or null
   */
  private @Nullable Account one(Criteria criteria) {
    Document document = mongo.findOne(Query.query(criteria), Document.class, COLLECTION);
    return document == null ? null : account(document);
  }

  /**
   * Converts a stored document.
   *
   * @param document the document
   * @return the account
   */
  private static Account account(Document document) {
    Date deadline = document.getDate("setupDeadline");
    Date lastLogin = document.getDate("lastLoginAt");
    Date registrationEnd = document.getDate("registrationExpiresAt");
    Integer failed = document.getInteger("failedSinceLastLogin");
    Binary handle = document.get("webAuthnUserHandle", Binary.class);
    return new Account(
        UserId.of(document.get("_id", UUID.class)),
        document.getString("username"),
        AccountStatus.valueOf(document.getString("status")),
        Objects.requireNonNullElse(document.getString("passwordHash"), ""),
        deadline == null ? null : deadline.toInstant(),
        handle == null ? new byte[0] : handle.getData(),
        document.get("recoveryCodes") != null,
        lastLogin == null ? null : lastLogin.toInstant(),
        failed == null ? 0 : failed,
        roles(document),
        registrationEnd == null ? null : registrationEnd.toInstant(),
        lock(document.get("lock", Document.class)),
        reset(document.get("reset", Document.class)),
        lockPeriod(document.get("lastLock", Document.class)),
        Boolean.TRUE.equals(document.getBoolean("unlockNoticePending")),
        instant(document.getDate("lastResetAt")));
  }

  /**
   * Reads the lock of an account (003 data-model.md: accounts.lock).
   *
   * @param lock the stored sub-document, or null
   * @return the lock, or null if the account is not locked
   */
  private static @Nullable AccountLock lock(@Nullable Document lock) {
    if (lock == null) {
      return null;
    }
    return new AccountLock(
        lock.getDate("lockedAt").toInstant(), lock.getString("lockedBy"), lock.getString("note"));
  }

  /**
   * Reads a running reset (003 data-model.md: accounts.reset).
   *
   * @param reset the stored sub-document, or null
   * @return the reset, or null
   */
  private static @Nullable PendingReset reset(@Nullable Document reset) {
    if (reset == null) {
      return null;
    }
    return new PendingReset(
        reset.getString("pendingPasswordHash"),
        reset.getDate("expiresAt").toInstant(),
        reset.containsKey("recoveryCodes"));
  }

  /**
   * Reads the last ended lock (003 data-model.md: accounts.lastLock).
   *
   * @param period the stored sub-document, or null
   * @return the period, or null
   */
  private static @Nullable LockPeriod lockPeriod(@Nullable Document period) {
    if (period == null) {
      return null;
    }
    return new LockPeriod(
        period.getDate("lockedAt").toInstant(), period.getDate("unlockedAt").toInstant());
  }

  /**
   * Converts a stored date.
   *
   * @param date the date, or null
   * @return the instant, or null
   */
  private static @Nullable Instant instant(@Nullable Date date) {
    return date == null ? null : date.toInstant();
  }

  /**
   * Reads the roles; documents from before feature 002 still carry the single field {@code role}
   * until {@link IdentityIndexes} has migrated them.
   *
   * @param document the stored account
   * @return the roles
   */
  private static Set<AccountRole> roles(Document document) {
    List<String> names = document.getList("roles", String.class);
    if (names == null) {
      String single = document.getString("role");
      names = single == null ? List.of() : List.of(single);
    }
    Set<AccountRole> roles = EnumSet.noneOf(AccountRole.class);
    for (String name : names) {
      roles.add(AccountRole.valueOf(name));
    }
    return roles;
  }

  /**
   * Tells whether an update matched a document.
   *
   * @param result the update result
   * @return true if one document was changed
   */
  private static boolean changed(UpdateResult result) {
    return result.getModifiedCount() == 1;
  }
}
