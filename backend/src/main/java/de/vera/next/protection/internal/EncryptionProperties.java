package de.vera.next.protection.internal;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * Where the organisation keyset comes from (FR-040, quickstart.md).
 *
 * <p>In production the secret service provides the keyset as JSON in the environment variable
 * {@code VERA_ENCRYPTION_KEYSET}. Tests may point to a file instead. Exactly one source must be
 * set.
 *
 * @param keyset the Tink keyset in JSON format
 * @param keysetLocation a resource with the Tink keyset in JSON format
 */
@ConfigurationProperties("vera.encryption")
public record EncryptionProperties(@Nullable String keyset, @Nullable Resource keysetLocation) {

  /**
   * Returns a text without the keyset, so the properties can be logged safely.
   *
   * @return a description of the configured source
   */
  @Override
  public String toString() {
    return "EncryptionProperties[keyset="
        + (keyset == null ? "absent" : "redacted")
        + ", keysetLocation="
        + keysetLocation
        + "]";
  }
}
