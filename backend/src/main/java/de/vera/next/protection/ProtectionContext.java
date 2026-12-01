package de.vera.next.protection;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * What a ciphertext belongs to: data type and document ID. Used as associated data, so a ciphertext
 * copied into another document or field cannot be decrypted (threat T12).
 *
 * @param dataType kind of protected data, for example {@code mandate} or {@code change_log}
 * @param documentId ID of the document that holds the ciphertext
 */
public record ProtectionContext(String dataType, String documentId) {

  /** Separates the parts of the associated data; not allowed in the parts themselves. */
  private static final char SEPARATOR = '\u0000';

  /**
   * Checks that both parts are present and unambiguous.
   *
   * @param dataType kind of protected data
   * @param documentId ID of the document
   */
  public ProtectionContext {
    requirePart("dataType", dataType);
    requirePart("documentId", documentId);
  }

  /**
   * Returns the associated data for the AEAD cipher.
   *
   * @return {@code vera:<dataType>\0<documentId>} in UTF-8
   */
  public byte[] associatedData() {
    return ("vera:" + dataType + SEPARATOR + documentId).getBytes(UTF_8);
  }

  /**
   * Rejects empty parts and parts containing the separator.
   *
   * @param name name of the part, for the message
   * @param value the value
   */
  private static void requirePart(String name, String value) {
    if (value.isBlank() || value.indexOf(SEPARATOR) >= 0) {
      throw new IllegalArgumentException(name + " must be non-empty and contain no NUL character");
    }
  }
}
