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
  void insert(Account account) {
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
   * Replaces the password of an active account (FR-049).
   *
   * @param id the account
   * @param passwordHash the Argon2id hash of the new password
   * @return true if changed, false if the account is not active
   */
  boolean changePassword(UserId id, String passwordHash) {
    return changed(
        mongo.updateFirst(
            Query.query(where("_id").is(id.value()).and("status").is(AccountStatus.ACTIVE.name())),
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
        registrationEnd == null ? null : registrationEnd.toInstant());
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
