package de.vera.next.shared;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Random IDs of stored documents: 128 bits as 22 characters Base64url, so they can neither be
 * guessed nor collide.
 */
public final class RandomIds {

  /** Bytes of an ID. */
  private static final int BYTES = 16;

  /** The form of an ID. */
  private static final Pattern FORM = Pattern.compile("[A-Za-z0-9_-]{22}");

  private static final SecureRandom RANDOM = new SecureRandom();

  /** Not instantiable. */
  private RandomIds() {}

  /**
   * Creates an ID.
   *
   * @return 22 characters Base64url
   */
  public static String create() {
    byte[] bytes = new byte[BYTES];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /**
   * Whether a text has the form of an ID.
   *
   * @param text the text
   * @return {@code true} if it has
   */
  public static boolean wellFormed(String text) {
    return FORM.matcher(text).matches();
  }
}
