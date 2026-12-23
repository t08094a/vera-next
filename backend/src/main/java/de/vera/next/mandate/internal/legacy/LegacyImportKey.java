package de.vera.next.mandate.internal.legacy;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The key of the old system from the configuration of the operator (024 FR-001, research R1):
 * {@code vera.legacy-import.key}, environment {@code VERA_LEGACY_IMPORT_KEY}. It never appears in a
 * log, an error or a text of an object; without key there is no import.
 */
@Component
public class LegacyImportKey {

  private final Optional<LegacyFileDecryptor> decryptor;

  /**
   * Reads the key.
   *
   * @param key the configured key, empty without import
   * @throws IllegalStateException if a key is set but does not have 16 bytes; the message names no
   *     key, so the application does not start with a wrong key
   */
  LegacyImportKey(@Value("${vera.legacy-import.key:}") String key) {
    if (key.isEmpty()) {
      this.decryptor = Optional.empty();
      return;
    }
    byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
    if (bytes.length != LegacyFileDecryptor.KEY_LENGTH) {
      throw new IllegalStateException(
          "VERA_LEGACY_IMPORT_KEY must have exactly 16 characters (024 FR-001)");
    }
    this.decryptor = Optional.of(new LegacyFileDecryptor(bytes));
    java.util.Arrays.fill(bytes, (byte) 0);
  }

  /**
   * The decryptor with the key, if one is configured.
   *
   * @return the decryptor
   */
  public Optional<LegacyFileDecryptor> decryptor() {
    return decryptor;
  }

  /**
   * Names the class only, never the key.
   *
   * @return a text without key
   */
  @Override
  public String toString() {
    return "LegacyImportKey";
  }
}
