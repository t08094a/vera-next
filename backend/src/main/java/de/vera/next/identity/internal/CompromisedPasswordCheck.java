package de.vera.next.identity.internal;

/**
 * Check whether a password appears in lists of compromised passwords (FR-006, research R4).
 *
 * <p>Production: range query at Have I Been Pwned ({@link PwnedPasswordRangeCheck}). Local and in
 * tests: a small list without network access, never part of the production artifact.
 */
public interface CompromisedPasswordCheck {

  /**
   * Checks a password.
   *
   * @param password the password exactly as entered
   * @return true if the password is known to be compromised
   * @throws PasswordCheckUnavailableException if the check is not possible; then the password must
   *     not be accepted
   */
  boolean isCompromised(String password);
}
