package de.vera.next.identity.internal;

import de.vera.next.identity.AccountProvisioning;
import de.vera.next.shared.UserId;
import java.nio.CharBuffer;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * Creates accounts with a start password (contracts/modules.md). Kept in the main source set
 * without HTTP endpoint, because tests and the local seeder use it and the future account feature
 * will build on it.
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
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the component.
   *
   * @param accounts the accounts
   * @param hashing password hashing
   * @param clock time source
   */
  MongoAccountProvisioning(AccountRepository accounts, PasswordHashing hashing, Clock clock) {
    this.accounts = accounts;
    this.hashing = hashing;
    this.clock = clock;
  }

  /**
   * Creates the account.
   *
   * @param username the user name
   * @param startPassword the start password; cleared afterwards
   * @param setupDeadline end of the initial setup
   * @return the account ID
   */
  @Override
  public UserId provision(String username, char[] startPassword, Instant setupDeadline) {
    try {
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
              0));
      return id;
    } catch (DuplicateKeyException e) {
      throw new IllegalArgumentException("User name is taken", e);
    } finally {
      Arrays.fill(startPassword, '\0');
    }
  }
}
