package de.vera.next.mandate.internal;

import java.security.SecureRandom;
import java.util.Base64;

/** Creates the random IDs of stored files and transfers. */
public final class RandomIds {

  /** Bytes of an ID: 128 random bits, so it can neither be guessed nor collide. */
  private static final int ID_BYTES = 16;

  private static final SecureRandom RANDOM = new SecureRandom();

  /** Utility class. */
  private RandomIds() {}

  /**
   * Creates a new ID.
   *
   * @return 22 characters Base64url
   */
  public static String next() {
    byte[] bytes = new byte[ID_BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
