package de.vera.next.mandate.internal;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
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

  /** Kind of protected data of the snapshot of a closed version (020 FR-021). */
  static final String VERSION_CONTENT = "mandate_versions.content";

  /** Kind of protected data of the PDF of a closed version (021 FR-015). */
  static final String VERSION_DOCUMENT = "mandate_version_documents.content";

  /** Kind of protected data of the summary of a closed version (020 FR-021). */
  static final String VERSION_SUMMARY = "mandate_versions.summary";

  /**
   * Largest content of a mandate in bytes before encryption (024, Jochen 2026-12-23): a document of
   * MongoDB holds at most 16 MB, and a version stores its content together with the summary of its
   * changes, so each part stays well below half of it. A fixed technical limit, not a setting.
   */
  static final int MAX_CONTENT_BYTES = 7 * 1024 * 1024;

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
        storable(JSON.writeValueAsBytes(content)),
        key,
        new ProtectionContext(DATA_TYPE, mandateId));
  }

  /**
   * Checks that content can be stored, without encrypting it (024).
   *
   * @param content the content
   * @throws ValidationFailedException field {@code positions} with {@code CONTENT_TOO_LARGE}
   */
  void requireStorable(StoredContent content) {
    storable(JSON.writeValueAsBytes(content));
  }

  /**
   * Refuses content above {@link #MAX_CONTENT_BYTES} with a field error instead of letting the
   * database fail; nothing is stored then.
   *
   * @param plaintext the serialized content
   * @return the same bytes
   * @throws ValidationFailedException field {@code positions} with {@code CONTENT_TOO_LARGE}
   */
  private static byte[] storable(byte[] plaintext) {
    if (plaintext.length > MAX_CONTENT_BYTES) {
      throw new ValidationFailedException(
          List.of(new FieldError("positions", "CONTENT_TOO_LARGE")));
    }
    return plaintext;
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

  /**
   * Encrypts the snapshot of a closed version, bound to mandate and number (020 FR-021).
   *
   * @param content the snapshot
   * @param key the data key of the mandate
   * @param mandateId the mandate ID
   * @param number the version number
   * @return the ciphertext
   */
  byte[] encryptVersion(StoredContent content, WrappedDataKey key, String mandateId, int number) {
    return protector.encrypt(
        storable(JSON.writeValueAsBytes(content)),
        key,
        versionContext(VERSION_CONTENT, mandateId, number));
  }

  /**
   * Decrypts the snapshot of a closed version; a snapshot of another mandate or number is rejected
   * by the cipher (020 FR-021).
   *
   * @param version the stored version
   * @param key the data key of the mandate
   * @return the snapshot with the sums 1 to 4 computed from its positions
   */
  StoredContent decryptVersion(MandateVersion version, WrappedDataKey key) {
    return decryptVersion(version.content(), key, version.mandateId(), version.number());
  }

  /**
   * Decrypts the snapshot of a closed version read without its other fields (026).
   *
   * @param content the ciphertext
   * @param key the data key of the mandate
   * @param mandateId the mandate ID
   * @param number the version number
   * @return the snapshot with the sums 1 to 4 computed from its positions
   */
  StoredContent decryptVersion(byte[] content, WrappedDataKey key, String mandateId, int number) {
    byte[] plaintext =
        protector.decrypt(content, key, versionContext(VERSION_CONTENT, mandateId, number));
    return JSON.readValue(plaintext, StoredContent.class).withSumsFromPositions();
  }

  /**
   * Decrypts the snapshot of a closed version exactly as stored, for the reduction of the retention
   * run (004): computing the sums on read stores nothing.
   *
   * @param version the stored version
   * @param key the data key of the mandate
   * @return the snapshot as stored
   */
  StoredContent decryptVersionStored(MandateVersion version, WrappedDataKey key) {
    byte[] plaintext =
        protector.decrypt(
            version.content(),
            key,
            versionContext(VERSION_CONTENT, version.mandateId(), version.number()));
    return JSON.readValue(plaintext, StoredContent.class);
  }

  /**
   * Encrypts the summary of a closed version, bound to mandate and number (020 FR-021).
   *
   * @param summary the summary
   * @param key the data key of the mandate
   * @param mandateId the mandate ID
   * @param number the version number
   * @return the ciphertext
   */
  byte[] encryptSummary(VersionSummary summary, WrappedDataKey key, String mandateId, int number) {
    return protector.encrypt(
        JSON.writeValueAsBytes(summary), key, versionContext(VERSION_SUMMARY, mandateId, number));
  }

  /**
   * Decrypts the summary of a closed version (020 FR-021).
   *
   * @param version the stored version
   * @param key the data key of the mandate
   * @return the summary
   */
  VersionSummary decryptSummary(MandateVersion version, WrappedDataKey key) {
    byte[] plaintext =
        protector.decrypt(
            version.summary(),
            key,
            versionContext(VERSION_SUMMARY, version.mandateId(), version.number()));
    return JSON.readValue(plaintext, VersionSummary.class);
  }

  /**
   * Encrypts the PDF of a closed version, bound to mandate and number (021 FR-015).
   *
   * @param pdf the document
   * @param key the data key of the mandate
   * @param mandateId the mandate ID
   * @param number the version number
   * @return the ciphertext
   */
  byte[] encryptDocument(byte[] pdf, WrappedDataKey key, String mandateId, int number) {
    return protector.encrypt(pdf, key, versionContext(VERSION_DOCUMENT, mandateId, number));
  }

  /**
   * Decrypts the PDF of a closed version; a document of another mandate or number is rejected.
   *
   * @param ciphertext the stored ciphertext
   * @param key the data key of the mandate
   * @param mandateId the mandate ID
   * @param number the version number
   * @return the document
   */
  byte[] decryptDocument(byte[] ciphertext, WrappedDataKey key, String mandateId, int number) {
    return protector.decrypt(ciphertext, key, versionContext(VERSION_DOCUMENT, mandateId, number));
  }

  /**
   * Re-encrypts a ciphertext of a version with a new data key, for the key maintenance.
   *
   * @param ciphertext the ciphertext
   * @param dataType {@link #VERSION_CONTENT} or {@link #VERSION_SUMMARY}
   * @param mandateId the mandate ID
   * @param number the version number
   * @param oldKey the old data key
   * @param newKey the new data key
   * @return the new ciphertext
   */
  @SuppressWarnings("TooManyParameters") // the parts of one re-encryption
  byte[] reencryptVersion(
      byte[] ciphertext,
      String dataType,
      String mandateId,
      int number,
      WrappedDataKey oldKey,
      WrappedDataKey newKey) {
    ProtectionContext context = versionContext(dataType, mandateId, number);
    return protector.encrypt(protector.decrypt(ciphertext, oldKey, context), newKey, context);
  }

  /**
   * The associated data of a version: kind, mandate and number.
   *
   * @param dataType the kind of protected data
   * @param mandateId the mandate ID
   * @param number the version number
   * @return the context
   */
  private static ProtectionContext versionContext(String dataType, String mandateId, int number) {
    return new ProtectionContext(dataType, mandateId + "/" + number);
  }
}
