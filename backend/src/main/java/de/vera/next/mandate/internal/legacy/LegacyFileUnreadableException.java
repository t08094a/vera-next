package de.vera.next.mandate.internal.legacy;

/**
 * A file of the old system could not be decrypted or read as a database (024 FR-004). The message
 * is only the reason as constant, never contents.
 */
public class LegacyFileUnreadableException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Reason of every file that cannot be decrypted or read. */
  public static final String FILE_UNREADABLE = "FILE_UNREADABLE";

  /** Creates the exception with the reason {@value #FILE_UNREADABLE}. */
  public LegacyFileUnreadableException() {
    super(FILE_UNREADABLE, null, false, false);
  }
}
