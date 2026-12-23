package de.vera.next.trustedperson.internal;

/**
 * A change of the bank account was refused because both factors were not confirmed again within the
 * last 5 minutes (023 FR-006). Answered with 403 {@code REAUTHENTICATION_REQUIRED}.
 */
public final class ReauthenticationRequiredException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Creates the exception without message. */
  public ReauthenticationRequiredException() {
    super(null, null, false, false);
  }
}
