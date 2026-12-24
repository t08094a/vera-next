package de.vera.next.mandate.internal.draft;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Encrypts the values of drafts with an own data key per draft, like the content of mandates (025
 * FR-015, research R2). The ciphertext is bound to collection and draft ID, so it cannot be moved
 * to another draft or a mandate.
 */
@Component
class DraftProtection {

  /** Data type in the protection context. */
  static final String DATA_TYPE = DraftStore.COLLECTION;

  /** Kind of the label in the protection context, separate from the values. */
  static final String LABEL = DraftStore.COLLECTION + ".label";

  /** Most bytes of the values before encryption (FR-010): below the 64 KB of a request. */
  static final int MAX_PLAINTEXT_BYTES = 32 * 1024;

  /** JSON of the values; independent of the web settings. */
  private static final ObjectMapper JSON = JsonMapper.builder().build();

  /** Type of the values. */
  private static final TypeReference<LinkedHashMap<String, Object>> VALUES =
      new TypeReference<>() {};

  private final DataProtector protector;

  /**
   * Creates the component.
   *
   * @param protector encryption of the protection module
   */
  DraftProtection(DataProtector protector) {
    this.protector = protector;
  }

  /**
   * Creates the data key of a new draft.
   *
   * @return the wrapped key
   */
  WrappedDataKey newDataKey() {
    return protector.newDataKey();
  }

  /**
   * Encrypts checked values.
   *
   * @param values the values
   * @param key the data key of the draft
   * @param draftId the draft ID
   * @return the ciphertext
   * @throws ValidationFailedException field {@code values} with {@code DRAFT_TOO_LARGE}
   */
  byte[] encrypt(Map<String, Object> values, WrappedDataKey key, String draftId) {
    byte[] plaintext = JSON.writeValueAsBytes(values);
    if (plaintext.length > MAX_PLAINTEXT_BYTES) {
      throw new ValidationFailedException(List.of(new FieldError("values", "DRAFT_TOO_LARGE")));
    }
    return protector.encrypt(plaintext, key, new ProtectionContext(DATA_TYPE, draftId));
  }

  /**
   * Decrypts the values.
   *
   * @param draft the stored draft
   * @return the values
   */
  Map<String, Object> decrypt(DraftDocument draft) {
    byte[] plaintext =
        protector.decrypt(
            draft.values(), draft.dataKey(), new ProtectionContext(DATA_TYPE, draft.id()));
    return JSON.readValue(plaintext, VALUES);
  }

  /**
   * Encrypts the label shown for a new mandate.
   *
   * @param label the name
   * @param key the data key of the draft
   * @param draftId the draft ID
   * @return the ciphertext
   */
  byte[] encryptLabel(String label, WrappedDataKey key, String draftId) {
    return protector.encrypt(
        label.getBytes(StandardCharsets.UTF_8), key, new ProtectionContext(LABEL, draftId));
  }

  /**
   * Decrypts the label.
   *
   * @param label the ciphertext
   * @param key the data key of the draft
   * @param draftId the draft ID
   * @return the name
   */
  String decryptLabel(byte[] label, WrappedDataKey key, String draftId) {
    return new String(
        protector.decrypt(label, key, new ProtectionContext(LABEL, draftId)),
        StandardCharsets.UTF_8);
  }

  /**
   * Encrypts a draft again with a new data key, for the key maintenance.
   *
   * @param draft the stored draft
   * @return the draft with new key and ciphertexts
   */
  DraftDocument reencrypt(DraftDocument draft) {
    WrappedDataKey newKey = protector.newDataKey();
    Map<String, Object> values = decrypt(draft);
    byte[] label =
        draft.hasLabel()
            ? encryptLabel(
                decryptLabel(draft.label(), draft.dataKey(), draft.id()), newKey, draft.id())
            : new byte[0];
    return new DraftDocument(
        draft.id(),
        draft.accountId(),
        draft.target(),
        draft.baseVersion(),
        draft.state(),
        newKey,
        encrypt(values, newKey, draft.id()),
        label,
        draft.createdAt(),
        draft.savedAt(),
        draft.boundAt());
  }
}
