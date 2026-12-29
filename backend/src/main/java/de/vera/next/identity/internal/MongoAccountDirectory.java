package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.identity.AccountDirectory;
import de.vera.next.identity.AccountRole;
import de.vera.next.identity.DirectoryAccount;
import de.vera.next.shared.UserId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Directory of accounts for an export (005 FR-007; contracts/modules.md, identity). Reads only ID,
 * user name and nothing else; never factors, states or notes.
 */
@Component
class MongoAccountDirectory implements AccountDirectory {

  /** States of approved accounts that may hold mandates; locks are a separate field. */
  private static final List<String> APPROVED =
      List.of(AccountStatus.ACTIVE.name(), AccountStatus.RESET_PENDING.name());

  /** The lock of an account; missing without one. */
  private static final String LOCK = "lock";

  private final MongoTemplate mongo;

  /**
   * Creates the directory.
   *
   * @param mongo database access
   */
  MongoAccountDirectory(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Returns the approved accounts with the role trusted person, also locked ones.
   *
   * @return ID and user name, ordered by user name
   */
  @Override
  public List<DirectoryAccount> trustedPersons() {
    Query query =
        Query.query(where("roles").is(AccountRole.TRUSTED_PERSON.name()).and("status").in(APPROVED))
            .with(Sort.by("username"));
    query.fields().include("_id", "username");
    return mongo.find(query, Document.class, AccountRepository.COLLECTION).stream()
        .map(account ->
            new DirectoryAccount(
                UserId.of(account.get("_id", UUID.class)), account.getString("username")))
        .toList();
  }

  /**
   * Returns the user names of accounts.
   *
   * @param ids the accounts
   * @return user name per known account
   */
  @Override
  public Map<UserId, String> usernames(Set<UserId> ids) {
    Query query = Query.query(where("_id").in(ids.stream().map(UserId::value).toList()));
    query.fields().include("_id", "username");
    Map<UserId, String> names = new LinkedHashMap<>();
    for (Document account : mongo.find(query, Document.class, AccountRepository.COLLECTION)) {
      names.put(UserId.of(account.get("_id", UUID.class)), account.getString("username"));
    }
    return names;
  }

  /**
   * Returns the active accounts with the role trusted person and without a lock.
   *
   * @return their IDs
   */
  @Override
  public Set<UserId> availableTrustedPersons() {
    return ids(
        where("roles")
            .is(AccountRole.TRUSTED_PERSON.name())
            .and("status")
            .is(AccountStatus.ACTIVE.name())
            .and(LOCK)
            .isNull());
  }

  /**
   * Returns the locked accounts.
   *
   * @return their IDs
   */
  @Override
  public Set<UserId> lockedAccounts() {
    return ids(where(LOCK).ne(null));
  }

  /**
   * Tells whether an account is locked.
   *
   * @param id the account
   * @return whether it exists and has a lock
   */
  @Override
  public boolean locked(UserId id) {
    return mongo.exists(
        Query.query(where("_id").is(id.value()).and(LOCK).ne(null)), AccountRepository.COLLECTION);
  }

  /**
   * Reads the IDs of accounts and nothing else.
   *
   * @param selected which accounts
   * @return the IDs
   */
  private Set<UserId> ids(Criteria selected) {
    Query query = Query.query(selected);
    query.fields().include("_id");
    return mongo.find(query, Document.class, AccountRepository.COLLECTION).stream()
        .map(account -> UserId.of(account.get("_id", UUID.class)))
        .collect(Collectors.toUnmodifiableSet());
  }
}
