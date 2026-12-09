package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.mongodb.MongoException;
import de.vera.next.identity.AccountRole;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.bson.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Changes the roles of an active account so that it keeps at least one role and the instance at
 * least one active administrator (002 FR-023, research R17).
 *
 * <p>Every change runs in a transaction that also increases the counter document {@code admins} in
 * {@code invitation_counter} (002 data-model.md: invitation_counter._id,
 * invitation_counter.version). Two concurrent changes therefore conflict instead of both removing
 * the last administrators. Security assumption: the caller has checked who may change roles; this
 * class only guards the invariants.
 */
@Component
public class RoleChanges {

  /** Collection of the counter documents (002 data-model.md: invitation_counter). */
  public static final String COUNTER_COLLECTION = "invitation_counter";

  /** Attempts of a transaction that conflicts with a concurrent one. */
  private static final int MAX_ATTEMPTS = 5;

  /** Counter document of the administrators. */
  public static final String ADMINS_COUNTER = "admins";

  private final MongoTemplate mongo;
  private final TransactionTemplate transactions;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param transactionManager transactions of MongoDB
   */
  RoleChanges(MongoTemplate mongo, PlatformTransactionManager transactionManager) {
    this.mongo = mongo;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  /** Result of a role change. */
  public enum Result {
    /** The roles were set. */
    CHANGED,
    /** The roles were already the requested ones. */
    UNCHANGED,
    /** The account is not active (or does not exist). */
    NOT_ACTIVE,
    /** The account would keep no role. */
    NO_ROLE,
    /** No active administrator would remain. */
    LAST_ADMINISTRATOR
  }

  /** Called inside the transaction after the roles were changed, to record the change. */
  @FunctionalInterface
  public interface Listener {

    /**
     * Records a change; an exception rolls the change back (002 FR-021).
     *
     * @param before the roles before
     * @param after the roles after
     */
    void changed(Set<AccountRole> before, Set<AccountRole> after);
  }

  /**
   * Sets the roles of an active account.
   *
   * @param account the account
   * @param roles the complete new set of roles
   * @return the result; nothing is changed unless {@link Result#CHANGED}
   */
  public Result set(UserId account, Set<AccountRole> roles) {
    return set(account, roles, (before, after) -> {});
  }

  /**
   * Sets the roles of an active account and records the change in the same transaction, so a change
   * without its record and a record without change are both impossible (002 FR-021).
   *
   * @param account the account
   * @param roles the complete new set of roles
   * @param listener records the change; only called if the roles changed
   * @return the result; nothing is changed unless {@link Result#CHANGED}
   */
  public Result set(UserId account, Set<AccountRole> roles, Listener listener) {
    if (roles.isEmpty()) {
      return Result.NO_ROLE;
    }
    return change(account, before -> roles, listener);
  }

  /**
   * Changes the roles of an active account from the roles read inside the transaction, so a
   * concurrent change between the caller's check and this change cannot be overwritten with roles
   * the caller did not mean to set (005 FR-018: the own account changes only the role „Export“).
   *
   * @param account the account
   * @param change computes the complete new set of roles from the stored ones
   * @param listener records the change; only called if the roles changed
   * @return the result; nothing is changed unless {@link Result#CHANGED}
   */
  public Result change(UserId account, UnaryOperator<Set<AccountRole>> change, Listener listener) {
    for (int attempt = 1; ; attempt++) {
      try {
        return setOnce(account, change, listener);
      } catch (DataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS || !retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * Tells whether a failure is a write conflict of concurrent transactions that may be retried.
   *
   * @param failure the failure
   * @return true if MongoDB labelled it as transient
   */
  public static boolean retryable(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoException mongo
          && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
        return true;
      }
    }
    return false;
  }

  /**
   * One attempt of {@link #change(UserId, UnaryOperator, Listener)}.
   *
   * @param account the account
   * @param change computes the new roles from the stored ones
   * @param listener records the change
   * @return the result
   */
  private Result setOnce(
      UserId account, UnaryOperator<Set<AccountRole>> change, Listener listener) {
    Result result =
        transactions.execute(status -> {
          lockAdministrators();
          Document current =
              mongo.findOne(
                  Query.query(
                      where("_id")
                          .is(account.value())
                          .and("status")
                          .is(AccountStatus.ACTIVE.name())
                          .and("lock")
                          .exists(false)),
                  Document.class,
                  AccountRepository.COLLECTION);
          if (current == null) {
            return Result.NOT_ACTIVE;
          }
          Set<AccountRole> before = roles(current);
          Set<AccountRole> stored = EnumSet.noneOf(AccountRole.class);
          stored.addAll(before);
          Set<AccountRole> roles = EnumSet.noneOf(AccountRole.class);
          roles.addAll(change.apply(stored));
          if (roles.isEmpty()) {
            return Result.NO_ROLE;
          }
          if (before.equals(roles)) {
            return Result.UNCHANGED;
          }
          if (before.contains(AccountRole.ADMINISTRATOR)
              && !roles.contains(AccountRole.ADMINISTRATOR)
              && activeAdministrators() <= 1) {
            return Result.LAST_ADMINISTRATOR;
          }
          mongo.updateFirst(
              Query.query(where("_id").is(account.value())),
              new Update().set("roles", roles.stream().map(Enum::name).sorted().toList()),
              AccountRepository.COLLECTION);
          listener.changed(before, roles);
          return Result.CHANGED;
        });
    return result == null ? Result.NOT_ACTIVE : result;
  }

  /**
   * Counts the capable administrators: approved, not locked and not waiting for a reset (003
   * FR-008, research R7).
   *
   * @return the number of active, unlocked accounts with the role of an administrator
   */
  public long activeAdministrators() {
    return mongo.count(
        Query.query(
            where("status")
                .is(AccountStatus.ACTIVE.name())
                .and("lock")
                .exists(false)
                .and("roles")
                .is(AccountRole.ADMINISTRATOR.name())),
        AccountRepository.COLLECTION);
  }

  /**
   * Increases the counter of the administrators inside the running transaction, so concurrent
   * changes of administrators conflict.
   */
  public void lockAdministrators() {
    mongo.findAndModify(
        Query.query(where("_id").is(ADMINS_COUNTER)),
        new Update().inc("version", 1),
        FindAndModifyOptions.options().upsert(true),
        Document.class,
        COUNTER_COLLECTION);
  }

  /**
   * Reads the stored roles.
   *
   * @param account the stored account
   * @return the roles
   */
  private static Set<AccountRole> roles(Document account) {
    Set<AccountRole> roles = EnumSet.noneOf(AccountRole.class);
    for (String name : account.getList("roles", String.class, java.util.List.of())) {
      roles.add(AccountRole.valueOf(name));
    }
    return roles;
  }
}
