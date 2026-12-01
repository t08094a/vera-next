package de.vera.next.protection;

/**
 * Application-side encryption of mandate content and change log values (FR-030, FR-036, R7, R20).
 *
 * <p>Every mandate gets its own data key, wrapped with the key of the organisation. Content is
 * encrypted with the data key and bound to its {@link ProtectionContext}, so a ciphertext cannot be
 * read under another data type or document ID. Removing a data key makes all values encrypted with
 * it unreadable (FR-067).
 *
 * <p>Security assumptions: the organisation keyset is kept outside the database (environment or
 * secret service) and is the same for all trusted persons of the instance (FR-040). All methods
 * fail with {@link DataProtectionException}; messages never contain keys or content.
 */
public interface DataProtector {

  /**
   * Creates a new random data key, wrapped with the current primary key of the organisation.
   *
   * @return the wrapped data key, to be stored next to the data it protects
   */
  WrappedDataKey newDataKey();

  /**
   * Encrypts content with a data key.
   *
   * @param plaintext the content
   * @param key the wrapped data key of the document
   * @param context data type and document ID the ciphertext is bound to
   * @return the ciphertext
   */
  byte[] encrypt(byte[] plaintext, WrappedDataKey key, ProtectionContext context);

  /**
   * Decrypts content.
   *
   * @param ciphertext the ciphertext
   * @param key the wrapped data key of the document
   * @param context data type and document ID used when encrypting
   * @return the content
   * @throws DataProtectionException if the key, the context or the ciphertext does not match
   */
  byte[] decrypt(byte[] ciphertext, WrappedDataKey key, ProtectionContext context);
}
