package de.vera.next.protection.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.crypto.tink.Aead;
import com.google.crypto.tink.Configuration;
import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.TinkProtoKeysetFormat;
import com.google.crypto.tink.aead.PredefinedAeadParameters;
import com.google.crypto.tink.config.TinkConfig2026;
import de.vera.next.protection.DataProtectionException;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.security.GeneralSecurityException;

/**
 * {@link DataProtector} with Google Tink, AES-256-GCM (research R7, R20).
 *
 * <p>The organisation keyset may contain several keys after a key change: new data keys are wrapped
 * with its primary key, older data keys are unwrapped with the key they were wrapped with (FR-040).
 * Each data key is its own one-key Tink keyset, stored encrypted with the organisation keyset.
 *
 * <p>Security assumptions: the organisation keyset was validated at start (see {@link
 * ProtectionConfiguration}); no key material or content ever appears in exceptions or logs.
 */
public final class TinkDataProtector implements DataProtector {

  /** Associated data of every wrapped data key, so it cannot be confused with other keysets. */
  private static final byte[] DATA_KEY_ASSOCIATED_DATA = "vera:dataKey".getBytes(UTF_8);

  /** Tink configuration without the deprecated global registry. */
  private static final Configuration TINK = TinkConfig2026.get();

  /** AEAD of the organisation keyset, used only to wrap and unwrap data keys. */
  private final Aead organisation;

  /**
   * Creates the protector.
   *
   * @param organisationKeyset the AEAD keyset of the organisation
   * @throws DataProtectionException if the keyset cannot be used as AEAD
   */
  public TinkDataProtector(KeysetHandle organisationKeyset) {
    try {
      this.organisation = organisationKeyset.getPrimitive(TINK, Aead.class);
    } catch (GeneralSecurityException e) {
      throw new DataProtectionException("Organisation keyset is not a usable AEAD keyset", e);
    }
  }

  /**
   * Creates and wraps a new AES-256-GCM data key.
   *
   * @return the wrapped data key
   */
  @Override
  public WrappedDataKey newDataKey() {
    try {
      KeysetHandle dataKey =
          KeysetHandle.newBuilder()
              .setConfiguration(TINK)
              .addEntry(
                  KeysetHandle.generateEntryFromParameters(PredefinedAeadParameters.AES256_GCM)
                      .withRandomId()
                      .makePrimary())
              .build();
      return WrappedDataKey.of(
          TinkProtoKeysetFormat.serializeEncryptedKeyset(
              dataKey, organisation, DATA_KEY_ASSOCIATED_DATA, TINK));
    } catch (GeneralSecurityException e) {
      throw new DataProtectionException("Data key could not be created", e);
    }
  }

  /**
   * Encrypts content with the data key, bound to the context.
   *
   * @param plaintext the content
   * @param key the wrapped data key
   * @param context the context
   * @return the ciphertext
   */
  @Override
  public byte[] encrypt(byte[] plaintext, WrappedDataKey key, ProtectionContext context) {
    try {
      return unwrap(key).encrypt(plaintext, context.associatedData());
    } catch (GeneralSecurityException e) {
      throw new DataProtectionException("Encryption failed", e);
    }
  }

  /**
   * Decrypts content with the data key and checks the context.
   *
   * @param ciphertext the ciphertext
   * @param key the wrapped data key
   * @param context the context
   * @return the content
   */
  @Override
  public byte[] decrypt(byte[] ciphertext, WrappedDataKey key, ProtectionContext context) {
    try {
      return unwrap(key).decrypt(ciphertext, context.associatedData());
    } catch (GeneralSecurityException e) {
      throw new DataProtectionException("Decryption failed", e);
    }
  }

  /**
   * Unwraps a data key with the organisation keyset.
   *
   * @param key the wrapped data key
   * @return the AEAD of the data key
   * @throws GeneralSecurityException if the key was not wrapped with this organisation keyset
   */
  private Aead unwrap(WrappedDataKey key) throws GeneralSecurityException {
    return TinkProtoKeysetFormat.parseEncryptedKeyset(
            key.bytes(), organisation, DATA_KEY_ASSOCIATED_DATA, TINK)
        .getPrimitive(TINK, Aead.class);
  }
}
