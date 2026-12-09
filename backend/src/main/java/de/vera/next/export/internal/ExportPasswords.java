package de.vera.next.export.internal;

import java.security.SecureRandom;

/**
 * Passwords of export files (005 FR-012; research R4): 24 characters from an alphabet without
 * easily confused characters ({@code 0/O}, {@code 1/I/L}), about 120 bits. Shown once, never stored
 * and never logged.
 */
final class ExportPasswords {

  /** Characters of a password: digits 2–9 and capital letters without I and O. */
  static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

  /** Length of a password. */
  static final int LENGTH = 24;

  private static final SecureRandom RANDOM = new SecureRandom();

  /** Not instantiable. */
  private ExportPasswords() {}

  /**
   * Draws a new password.
   *
   * @return the password; the caller clears it after use
   */
  static char[] next() {
    char[] password = new char[LENGTH];
    for (int i = 0; i < LENGTH; i++) {
      password[i] = ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length()));
    }
    return password;
  }
}
