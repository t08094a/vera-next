package de.vera.next.mandate.internal.legacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Decryption of files of the old system (024 FR-004, research R1). */
class LegacyFileDecryptorTest {

  /** A file encrypted with the test key becomes a SQLite database again. */
  @Test
  @DisplayName("künstliche Datei wird zur SQLite-Datenbank")
  void decrypts() {
    byte[] encrypted = LegacyTestFiles.read("gueltig-1.vera");

    byte[] plain = LegacyTestFiles.decryptor().decrypt(encrypted);

    assertThat(new String(plain, 0, 16, StandardCharsets.ISO_8859_1))
        .isEqualTo("SQLite format 3\0");
    assertThat(plain).hasSameSizeAs(encrypted);
    // Bytes 16 to 23 of the first page stay as they are, the page size among them.
    assertThat(Arrays.copyOfRange(plain, 16, 24)).isEqualTo(Arrays.copyOfRange(encrypted, 16, 24));
    assertThat(plain[16] & 0xFF).isEqualTo(0x10);
    // Further pages are decrypted too: the last page differs from the encrypted one.
    int last = plain.length - LegacyFileDecryptor.PAGE_SIZE;
    assertThat(Arrays.copyOfRange(plain, last, plain.length))
        .isNotEqualTo(Arrays.copyOfRange(encrypted, last, encrypted.length));
  }

  /** The input is never changed. */
  @Test
  @DisplayName("Eingabe bleibt unverändert")
  void keepsInput() {
    byte[] encrypted = LegacyTestFiles.read("gueltig-2.vera");
    byte[] copy = encrypted.clone();

    LegacyTestFiles.decryptor().decrypt(encrypted);

    assertThat(encrypted).isEqualTo(copy);
  }

  /** Another key, another kind of file or a damaged length is not readable, without contents. */
  @Test
  @DisplayName("falscher Schlüssel, fremde Datei, falsche Länge → nicht lesbar")
  void rejects() {
    LegacyFileDecryptor decryptor = LegacyTestFiles.decryptor();
    byte[] valid = LegacyTestFiles.read("gueltig-1.vera");

    assertThatThrownBy(() -> decryptor.decrypt(LegacyTestFiles.read("falscher-schluessel.vera")))
        .isInstanceOf(LegacyFileUnreadableException.class)
        .hasMessage("FILE_UNREADABLE");
    assertThatThrownBy(() -> decryptor.decrypt(LegacyTestFiles.read("pdf-als.vera")))
        .isInstanceOf(LegacyFileUnreadableException.class);
    assertThatThrownBy(() -> decryptor.decrypt(Arrays.copyOf(valid, valid.length - 1)))
        .isInstanceOf(LegacyFileUnreadableException.class);
    assertThatThrownBy(() -> decryptor.decrypt(new byte[0]))
        .isInstanceOf(LegacyFileUnreadableException.class);
  }

  /** The key has exactly 16 bytes and never appears in a text of the object. */
  @Test
  @DisplayName("Schlüssel genau 16 Byte, nie in toString")
  void key() {
    byte[] key = LegacyTestFiles.TEST_KEY.getBytes(StandardCharsets.UTF_8);

    assertThat(new LegacyFileDecryptor(key).toString()).doesNotContain(LegacyTestFiles.TEST_KEY);
    assertThatThrownBy(() -> new LegacyFileDecryptor(Arrays.copyOf(key, 15)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageNotContaining("Testschluessel");
    assertThatThrownBy(() -> new LegacyFileDecryptor(Arrays.copyOf(key, 17)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
