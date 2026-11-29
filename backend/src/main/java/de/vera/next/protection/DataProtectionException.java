package de.vera.next.protection;

/**
 * Encryption or decryption failed: wrong key, wrong context, damaged ciphertext or a keyset that
 * cannot be used. The message never contains keys or content (research R11).
 */
public final class DataProtectionException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message a description without secrets
   * @param cause the original exception
   */
  public DataProtectionException(String message, Throwable cause) {
    super(message, cause);
  }
}
