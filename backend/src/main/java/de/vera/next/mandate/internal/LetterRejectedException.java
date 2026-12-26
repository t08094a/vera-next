package de.vera.next.mandate.internal;

/** A file that is not accepted as letter, with the reason as code (030 contracts/api.md). */
final class LetterRejectedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * The reason: {@code SIZE}, {@code FORMAT}, {@code UNREADABLE}, {@code DIMENSIONS}, {@code
   * PAGES}, {@code PASSWORD} or {@code ACTIVE_CONTENT}.
   */
  private final String code;

  /**
   * Creates the exception.
   *
   * @param code the reason
   */
  LetterRejectedException(String code) {
    super("Letter rejected: " + code);
    this.code = code;
  }

  /**
   * Returns the reason.
   *
   * @return the code
   */
  String code() {
    return code;
  }
}
