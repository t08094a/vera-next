package de.vera.next.banking.internal;

/**
 * A bank sort code file or its download breaks a rule (007 FR-014, research R4, R12). The message
 * names the rule and at most a line number, never content of the file.
 */
public class InvalidDirectoryException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message the broken rule
   */
  public InvalidDirectoryException(String message) {
    super(message);
  }

  /**
   * Creates the exception with a cause.
   *
   * @param message the broken rule
   * @param cause the cause
   */
  public InvalidDirectoryException(String message, Throwable cause) {
    super(message, cause);
  }
}
