package de.vera.next.mandate.internal;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import org.springframework.stereotype.Component;
import tools.jackson.core.StreamWriteFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Encrypts and decrypts the content of a mandate with its data key (FR-030, research R20).
 *
 * <p>The ciphertext is bound to collection and mandate ID, so it cannot be moved to another
 * mandate. Amounts are written as plain decimal numbers and read back as exact decimals.
 */
@Component
class ContentProtection {

  /** Data type in the protection context. */
  static final String DATA_TYPE = "mandates";

  /** JSON of the stored content; independent of the web settings. */
  private static final ObjectMapper JSON =
      JsonMapper.builder().enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN).build();

  private final DataProtector protector;

  /**
   * Creates the component.
   *
   * @param protector encryption of the protection module
   */
  ContentProtection(DataProtector protector) {
    this.protector = protector;
  }

  /**
   * Creates the data key of a new mandate.
   *
   * @return the wrapped key
   */
  WrappedDataKey newDataKey() {
    return protector.newDataKey();
  }

  /**
   * Encrypts the content.
   *
   * @param content the plaintext
   * @param key the data key of the mandate
   * @param mandateId the mandate ID
   * @return the ciphertext
   */
  byte[] encrypt(StoredContent content, WrappedDataKey key, String mandateId) {
    return protector.encrypt(
        JSON.writeValueAsBytes(content), key, new ProtectionContext(DATA_TYPE, mandateId));
  }

  /**
   * Decrypts the content, with the sums 1 to 4 computed from its positions (spec 017 FR-006,
   * research R2); see {@link StoredContent#withSumsFromPositions()}.
   *
   * @param mandate the stored mandate
   * @return the plaintext as it is shown, changed and exported
   */
  StoredContent decrypt(MandateDocument mandate) {
    return decryptStored(mandate).withSumsFromPositions();
  }

  /**
   * Decrypts the content exactly as stored, without computing the sums 1 to 4 from the positions.
   * Only for code that writes the content back unchanged in its sums, such as the reduction of the
   * retention run (004): computing on read stores nothing (spec 017, research R2).
   *
   * @param mandate the stored mandate
   * @return the plaintext as stored
   */
  StoredContent decryptStored(MandateDocument mandate) {
    byte[] plaintext =
        protector.decrypt(
            mandate.content(), mandate.dataKey(), new ProtectionContext(DATA_TYPE, mandate.id()));
    return JSON.readValue(plaintext, StoredContent.class);
  }

  /**
   * Decrypts the stored content to its JSON bytes, for the key maintenance.
   *
   * @param mandate the stored mandate
   * @return the plaintext bytes
   */
  byte[] decryptRaw(MandateDocument mandate) {
    return decryptRaw(mandate.content(), mandate.dataKey(), mandate.id());
  }

  /**
   * Decrypts content bytes.
   *
   * @param ciphertext the ciphertext
   * @param key the data key
   * @param mandateId the mandate ID
   * @return the plaintext bytes
   */
  byte[] decryptRaw(byte[] ciphertext, WrappedDataKey key, String mandateId) {
    return protector.decrypt(ciphertext, key, new ProtectionContext(DATA_TYPE, mandateId));
  }

  /**
   * Encrypts content bytes unchanged, for the key maintenance.
   *
   * @param plaintext the plaintext bytes
   * @param key the new data key
   * @param mandateId the mandate ID
   * @return the ciphertext
   */
  byte[] encryptRaw(byte[] plaintext, WrappedDataKey key, String mandateId) {
    return protector.encrypt(plaintext, key, new ProtectionContext(DATA_TYPE, mandateId));
  }
}
