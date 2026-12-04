package de.vera.next.identity.internal.registration;

import de.vera.next.identity.internal.AccountRepository;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * User names assigned by the system (002 FR-011, research R11): {@code vp-} and 8 characters of
 * {@code a–z} and {@code 2–9} without {@code l} and {@code o} (about 40 bits), not derived from a
 * name and not chosen by the person.
 */
@Component
class UsernameGenerator {

  /** Characters of the random part. */
  static final String ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789";

  private static final String PREFIX = "vp-";

  private static final int LENGTH = 8;

  private final AccountRepository accounts;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the generator.
   *
   * @param accounts the accounts, to avoid names in use
   */
  UsernameGenerator(AccountRepository accounts) {
    this.accounts = accounts;
  }

  /**
   * Returns a user name that no account has.
   *
   * @return the user name
   */
  String next() {
    while (true) {
      StringBuilder name = new StringBuilder(PREFIX);
      for (int i = 0; i < LENGTH; i++) {
        name.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
      }
      if (accounts.findByUsername(name.toString()) == null) {
        return name.toString();
      }
    }
  }
}
