package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.AccountProvisioning;
import de.vera.next.identity.AccountRole;
import de.vera.next.shared.UserId;
import java.nio.CharBuffer;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * Creates accounts with a start password and changes roles as the operator (contracts/modules.md;
 * 002 FR-023). Kept in the main source set without HTTP endpoint, because tests and the local
 * seeder use it and the future account feature will build on it.
 */
@Component
class MongoAccountProvisioning implements AccountProvisioning {

  /** User names of data-model.md: accounts.username. */
  private static final Pattern USERNAME = Pattern.compile("[a-z0-9._-]{3,64}");

  /** Longest allowed setup period (FR-005). */
  private static final Duration MAX_SETUP = Duration.ofDays(7);

  /** 16 bytes are 128 bits. */
  private static final int HANDLE_BYTES = 16;

  private final AccountRepository accounts;
  private final PasswordHashing hashing;
  private final RoleChanges roleChanges;
  private final SecurityEventLog events;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the component.
   *
   * @param accounts the accounts
   * @param hashing password hashing
   * @param roleChanges guarded changes of roles
   * @param events log of security events
   * @param clock time source
   */
  MongoAccountProvisioning(
      AccountRepository accounts,
      PasswordHashing hashing,
      RoleChanges roleChanges,
      SecurityEventLog events,
      Clock clock) {
    this.accounts = accounts;
    this.hashing = hashing;
    this.roleChanges = roleChanges;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Grants a role as the operator.
   *
   * @param username the user name
   * @param role the role
   */
  @Override
  public void grantRole(String username, AccountRole role) {
    Account account = active(username);
    Set<AccountRole> roles = EnumSet.noneOf(AccountRole.class);
    roles.addAll(account.roles());
    roles.add(role);
    change(account, roles);
  }

  /**
   * Takes a role as the operator.
   *
   * @param username the user name
   * @param role the role
   */
  @Override
  public void revokeRole(String username, AccountRole role) {
    Account account = active(username);
    Set<AccountRole> roles = EnumSet.noneOf(AccountRole.class);
    roles.addAll(account.roles());
    roles.remove(role);
    if (roles.isEmpty() && role == AccountRole.ADMINISTRATOR) {
      // An administrator without other role keeps the role of a trusted person (code review of
      // 2026-12-04, finding 7); the change is recorded as two events.
      roles.add(AccountRole.TRUSTED_PERSON);
    }
    change(account, roles);
  }

  /**
   * Finds an active account.
   *
   * @param username the user name
   * @return the account
   * @throws IllegalStateException if there is no active account with this name
   */
  private Account active(String username) {
    Account account = accounts.findByUsername(username);
    if (account == null || account.status() != AccountStatus.ACTIVE) {
      throw new IllegalStateException("No active account with this user name");
    }
    return account;
  }

  /**
   * Sets the roles and records every granted and taken role in the same transaction; the change is
   * refused if it cannot be recorded (002 FR-021).
   *
   * @param account the account
   * @param roles the new roles
   * @throws IllegalStateException if the invariants of the roles would break
   */
  private void change(Account account, Set<AccountRole> roles) {
    if (roles.isEmpty()) {
      throw new IllegalStateException("An account keeps at least one role");
    }
    if (account.roles().contains(AccountRole.ADMINISTRATOR)
        && !roles.contains(AccountRole.ADMINISTRATOR)
        && roleChanges.activeAdministrators() <= 1) {
      throw new IllegalStateException("The last administrator keeps the role");
    }
    RoleChanges.Result result =
        roleChanges.set(
            account.id(),
            roles,
            (before, after) -> {
              for (AccountRole granted : RoleDiff.added(before, after)) {
                record(account, SecurityEventType.ROLE_GRANTED, granted);
              }
              for (AccountRole taken : RoleDiff.added(after, before)) {
                record(account, SecurityEventType.ROLE_REVOKED, taken);
              }
            });
    if (result != RoleChanges.Result.CHANGED && result != RoleChanges.Result.UNCHANGED) {
      throw new IllegalStateException("Roles not changed: " + result);
    }
  }

  /**
   * Records a role change of the operator.
   *
   * @param account the account
   * @param type the event type
   * @param role the granted or taken role
   */
  private void record(Account account, SecurityEventType type, AccountRole role) {
    events.recordInTransaction(
        new SecurityEvent(
            clock.instant(),
            type,
            account.id(),
            null,
            null,
            List.of(account.id().value().toString()),
            null,
            Map.of(SecurityEvent.DETAIL_ACTOR, "OPERATOR", SecurityEvent.DETAIL_ROLE, role.name()),
            null));
  }

  /**
   * Creates the account.
   *
   * @param username the user name
   * @param startPassword the start password; cleared afterwards
   * @param setupDeadline end of the initial setup
   * @param roles the roles of the account, at least one
   * @return the account ID
   */
  @Override
  public UserId provision(
      String username, char[] startPassword, Instant setupDeadline, Set<AccountRole> roles) {
    try {
      if (roles.isEmpty()) {
        throw new IllegalArgumentException("An account needs at least one role");
      }
      if (!USERNAME.matcher(username).matches()) {
        throw new IllegalArgumentException("User name must match [a-z0-9._-]{3,64}");
      }
      Instant now = clock.instant();
      if (!setupDeadline.isAfter(now) || setupDeadline.isAfter(now.plus(MAX_SETUP))) {
        throw new IllegalArgumentException("Setup deadline must be within 7 days");
      }
      if (startPassword.length < PasswordPolicy.MIN_LENGTH) {
        throw new IllegalArgumentException("Start password too short");
      }
      byte[] handle = new byte[HANDLE_BYTES];
      random.nextBytes(handle);
      UserId id = UserId.random();
      accounts.insert(
          new Account(
              id,
              username,
              AccountStatus.PENDING_PASSWORD,
              hashing.hash(CharBuffer.wrap(startPassword)),
              setupDeadline,
              handle,
              false,
              null,
              0,
              roles,
              null));
      return id;
    } catch (DuplicateKeyException e) {
      throw new IllegalArgumentException("User name is taken", e);
    } finally {
      Arrays.fill(startPassword, '\0');
    }
  }
}
