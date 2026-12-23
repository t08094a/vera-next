package de.vera.next.mandate.internal.legacy;

/**
 * A package of the old system was rejected as a whole (024 FR-012): nothing of it is imported. The
 * message is only the reason as constant, never a name or content.
 */
public class LegacyPackageRejectedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param reason {@code TOO_MANY_ENTRIES}, {@code TOO_LARGE_UNPACKED}, {@code SUSPICIOUS_RATIO},
   *     {@code NOT_A_ZIP} or {@code NO_VERA_FILES}
   */
  public LegacyPackageRejectedException(String reason) {
    super(reason, null, false, false);
  }

  /**
   * The reason.
   *
   * @return the reason as constant
   */
  public String reason() {
    return String.valueOf(getMessage());
  }
}
