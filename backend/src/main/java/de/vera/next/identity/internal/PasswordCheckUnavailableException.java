package de.vera.next.identity.internal;

import org.jspecify.annotations.Nullable;

/** The check for compromised passwords was not possible; no password is set (FR-006). */
public final class PasswordCheckUnavailableException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message what failed, without the password
   * @param cause the original failure, if any
   */
  public PasswordCheckUnavailableException(String message, @Nullable Throwable cause) {
    super(message, cause);
  }
}
