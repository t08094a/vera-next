package de.vera.next.protection;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.aead.PredefinedAeadParameters;
import com.google.crypto.tink.config.TinkConfig2026;
import de.vera.next.protection.internal.TinkDataProtector;
import java.security.GeneralSecurityException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests of the application-side encryption (tasks.md T018, FR-030, FR-040, R7, R20). */
class DataProtectorTest {

  private static final byte[] CONTENT =
      "Muster, Bankverbindung DE02120300000000202051".getBytes(UTF_8);
  private static final ProtectionContext MANDATE_A = new ProtectionContext("mandate", "A");

  /** Encrypted content can be read again with the same data key and context. */
  @Test
  @DisplayName("Verschlüsseln und Entschlüsseln mit Datenschlüssel und Kontext")
  void roundTrips() throws GeneralSecurityException {
    DataProtector protector = protector(newKeyset());
    WrappedDataKey key = protector.newDataKey();

    byte[] ciphertext = protector.encrypt(CONTENT, key, MANDATE_A);

    assertThat(ciphertext).isNotEqualTo(CONTENT);
    assertThat(new String(ciphertext, UTF_8)).doesNotContain("DE02120300000000202051");
    assertThat(protector.decrypt(ciphertext, key, MANDATE_A)).isEqualTo(CONTENT);
  }

  /** A ciphertext moved to another document cannot be read (threat T12). */
  @Test
  @DisplayName("vertauschte Dokument-ID scheitert")
  void bindsToDocumentId() throws GeneralSecurityException {
    DataProtector protector = protector(newKeyset());
    WrappedDataKey key = protector.newDataKey();
    byte[] ciphertext = protector.encrypt(CONTENT, key, MANDATE_A);

    assertThatThrownBy(
            () -> protector.decrypt(ciphertext, key, new ProtectionContext("mandate", "B")))
        .isInstanceOf(DataProtectionException.class);
  }

  /** A ciphertext of one data type cannot be read as another (threat T12). */
  @Test
  @DisplayName("vertauschter Datentyp scheitert")
  void bindsToDataType() throws GeneralSecurityException {
    DataProtector protector = protector(newKeyset());
    WrappedDataKey key = protector.newDataKey();
    byte[] ciphertext = protector.encrypt(CONTENT, key, MANDATE_A);

    assertThatThrownBy(
            () -> protector.decrypt(ciphertext, key, new ProtectionContext("change_log", "A")))
        .isInstanceOf(DataProtectionException.class);
  }

  /** Each call creates a new data key, so deleting one key affects only its mandate (R20). */
  @Test
  @DisplayName("jeder Datenschlüssel ist neu, fremder Datenschlüssel liest nichts")
  void newDataKeyPerCall() throws GeneralSecurityException {
    DataProtector protector = protector(newKeyset());
    WrappedDataKey first = protector.newDataKey();
    WrappedDataKey second = protector.newDataKey();
    byte[] ciphertext = protector.encrypt(CONTENT, first, MANDATE_A);

    assertThat(first).isNotEqualTo(second);
    assertThatThrownBy(() -> protector.decrypt(ciphertext, second, MANDATE_A))
        .isInstanceOf(DataProtectionException.class);
  }

  /** A data key is protected by the organisation key; another organisation cannot use it. */
  @Test
  @DisplayName("Datenschlüssel ist mit dem Schlüssel der Organisation verschlüsselt")
  void dataKeyIsWrappedByOrganisationKey() throws GeneralSecurityException {
    DataProtector organisation = protector(newKeyset());
    DataProtector otherOrganisation = protector(newKeyset());
    WrappedDataKey key = organisation.newDataKey();
    byte[] ciphertext = organisation.encrypt(CONTENT, key, MANDATE_A);

    assertThatThrownBy(() -> otherOrganisation.decrypt(ciphertext, key, MANDATE_A))
        .isInstanceOf(DataProtectionException.class);
    assertThatThrownBy(() -> otherOrganisation.encrypt(CONTENT, key, MANDATE_A))
        .isInstanceOf(DataProtectionException.class);
  }

  /** After a key change new data keys use the new key; existing data stays readable (FR-040). */
  @Test
  @DisplayName("nach Schlüsselwechsel neu geschrieben, Altes weiter lesbar")
  void rotatesOrganisationKey() throws GeneralSecurityException {
    KeysetHandle oldKeyset = newKeyset();
    DataProtector before = protector(oldKeyset);
    WrappedDataKey oldKey = before.newDataKey();
    byte[] oldCiphertext = before.encrypt(CONTENT, oldKey, MANDATE_A);

    KeysetHandle rotated =
        KeysetHandle.newBuilder(oldKeyset)
            .setConfiguration(TinkConfig2026.get())
            .addEntry(
                KeysetHandle.generateEntryFromParameters(PredefinedAeadParameters.AES256_GCM)
                    .withRandomId()
                    .makePrimary())
            .build();
    DataProtector after = protector(rotated);
    WrappedDataKey newKey = after.newDataKey();

    assertThat(after.decrypt(oldCiphertext, oldKey, MANDATE_A)).isEqualTo(CONTENT);
    assertThatThrownBy(() -> before.encrypt(CONTENT, newKey, MANDATE_A))
        .as("new data keys are wrapped with the new primary key")
        .isInstanceOf(DataProtectionException.class);
  }

  /** Neither the data key nor the context reveal content in logs (research R11). */
  @Test
  @DisplayName("toString() ohne Schlüssel und Inhalte")
  void toStringRevealsNoSecrets() throws GeneralSecurityException {
    WrappedDataKey key = protector(newKeyset()).newDataKey();

    assertThat(key.toString()).isEqualTo("WrappedDataKey[redacted]");
    assertThat(key.bytes()).isNotEmpty();
  }

  /** The wrapped key cannot be changed through the returned bytes. */
  @Test
  @DisplayName("Datenschlüssel ist unveränderlich")
  void wrappedKeyIsImmutable() throws GeneralSecurityException {
    WrappedDataKey key = protector(newKeyset()).newDataKey();
    byte[] copy = key.bytes();
    copy[0] ^= 1;

    assertThat(key.bytes()).isNotEqualTo(copy);
    assertThat(WrappedDataKey.of(key.bytes())).isEqualTo(key);
  }

  /** Context values that could be confused with each other are rejected. */
  @Test
  @DisplayName("Kontext ohne leere Werte und Trennzeichen")
  void rejectsAmbiguousContext() {
    assertThatThrownBy(() -> new ProtectionContext("", "A"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new ProtectionContext("mandate", "A\u0000B"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /**
   * Creates a fresh organisation keyset.
   *
   * @return a keyset with one AES-256-GCM key
   * @throws GeneralSecurityException if Tink fails
   */
  private static KeysetHandle newKeyset() throws GeneralSecurityException {
    return KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM, TinkConfig2026.get());
  }

  /**
   * Creates the protector under test.
   *
   * @param keyset the organisation keyset
   * @return the protector
   */
  private static DataProtector protector(KeysetHandle keyset) {
    return new TinkDataProtector(keyset);
  }
}
