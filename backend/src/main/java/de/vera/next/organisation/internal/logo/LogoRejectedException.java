package de.vera.next.organisation.internal.logo;

/**
 * A logo was refused (022 FR-002). The code names the reason; content, position in the file and
 * parser messages are never part of it (FR-002, FR-011).
 */
public final class LogoRejectedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Larger than the maximum size (FR-008). */
  public static final String TOO_LARGE = "TOO_LARGE";

  /** Neither PNG nor SVG by content. */
  public static final String UNSUPPORTED_TYPE = "UNSUPPORTED_TYPE";

  /** An SVG with content outside the positive list (FR-003). */
  public static final String FORBIDDEN_CONTENT = "FORBIDDEN_CONTENT";

  /** An SVG with text elements (FR-003, Jochen 2026-12-22). */
  public static final String TEXT_NOT_ALLOWED = "TEXT_NOT_ALLOWED";

  /** Damaged, unreadable or with sizes outside 16 to 5,000 (FR-006). */
  public static final String UNREADABLE = "UNREADABLE";

  private final String code;

  /**
   * Creates the refusal.
   *
   * @param code one of the codes of this class
   */
  public LogoRejectedException(String code) {
    super("logo rejected: " + code);
    this.code = code;
  }

  /**
   * Returns the reason.
   *
   * @return the code
   */
  public String code() {
    return code;
  }
}
