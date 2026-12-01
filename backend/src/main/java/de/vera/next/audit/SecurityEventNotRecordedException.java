package de.vera.next.audit;

/**
 * A security event could not be stored. Depending on the action the caller refuses it (login,
 * changes of the access, read access to mandates) or lets the rejection stand (FR-037, FR-045).
 */
public final class SecurityEventNotRecordedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param type the event type that was not stored
   * @param cause the storage failure
   */
  public SecurityEventNotRecordedException(SecurityEventType type, Throwable cause) {
    super("Security event not recorded: " + type, cause);
  }
}
