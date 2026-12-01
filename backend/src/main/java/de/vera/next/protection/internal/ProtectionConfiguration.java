package de.vera.next.protection.internal;

import com.google.crypto.tink.InsecureSecretKeyAccess;
import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.TinkJsonProtoKeysetFormat;
import com.google.crypto.tink.config.TinkConfig2026;
import de.vera.next.protection.DataProtector;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

/**
 * Loads the organisation keyset and provides the {@link DataProtector} (FR-040).
 *
 * <p>Without a usable keyset the application context fails, so the application does not start. The
 * keyset is read with {@link InsecureSecretKeyAccess} because it arrives as cleartext JSON from the
 * secret service; it is kept only in memory and never logged.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EncryptionProperties.class)
public class ProtectionConfiguration {

  /** Message if none or both keyset sources are configured. */
  private static final String ONE_SOURCE =
      "Configure exactly one encryption keyset: VERA_ENCRYPTION_KEYSET or"
          + " vera.encryption.keyset-location";

  /**
   * Creates the protector from the configured keyset.
   *
   * @param properties the keyset source
   * @return the protector
   * @throws IllegalStateException if no keyset or an unusable keyset is configured
   */
  @Bean
  DataProtector dataProtector(EncryptionProperties properties) {
    return new TinkDataProtector(load(readJson(properties)));
  }

  /**
   * Reads the keyset JSON from exactly one configured source.
   *
   * @param properties the keyset source
   * @return the JSON text
   */
  private static String readJson(EncryptionProperties properties) {
    String inline = properties.keyset();
    Resource location = properties.keysetLocation();
    if (inline != null && !inline.isBlank()) {
      if (location != null) {
        throw new IllegalStateException(ONE_SOURCE);
      }
      return inline;
    }
    if (location == null) {
      throw new IllegalStateException(ONE_SOURCE);
    }
    try {
      return location.getContentAsString(StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new IllegalStateException("Encryption keyset could not be read", e);
    }
  }

  /**
   * Parses and checks the keyset.
   *
   * @param json the keyset in Tink JSON format
   * @return the keyset handle
   */
  private static KeysetHandle load(String json) {
    try {
      KeysetHandle keyset =
          TinkJsonProtoKeysetFormat.parseKeyset(
              json, TinkConfig2026.get(), InsecureSecretKeyAccess.get());
      new TinkDataProtector(keyset);
      return keyset;
    } catch (GeneralSecurityException | RuntimeException e) {
      throw new IllegalStateException("Encryption keyset is not a usable AEAD keyset", e);
    }
  }
}
