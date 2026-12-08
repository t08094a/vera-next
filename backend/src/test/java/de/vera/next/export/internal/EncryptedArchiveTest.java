package de.vera.next.export.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.model.FileHeader;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The encrypted archive of an export (tasks.md T005; spec 005 FR-012; research R4): written as a
 * stream, every entry AES-256 after WinZip-AES, unreadable without the password.
 */
class EncryptedArchiveTest {

  private static final char[] PASSWORD = "K7MZQ2W9R4TX8PJ3NB6VHC5D".toCharArray();

  @TempDir private Path directory;

  /**
   * Three entries come back unchanged with the password, each AES with 256 bits.
   *
   * @throws IOException if the file cannot be written
   */
  @Test
  @DisplayName("drei Einträge, je AES-256, mit Passwort unverändert lesbar")
  void entriesEncryptedWithAes256() throws IOException {
    Path file = directory.resolve("export.zip");
    Map<String, String> entries = new LinkedHashMap<>();
    entries.put("export.json", "{\"mandate\":[{\"name\":\"Müller ß\"}]}");
    entries.put("schema.json", "{\"type\":\"object\"}");
    entries.put("LIESMICH.txt", "Öffnen mit 7-Zip.");

    write(file, entries);

    try (ZipFile zip = new ZipFile(file.toFile(), PASSWORD.clone())) {
      assertThat(zip.getFileHeaders()).hasSize(3);
      for (FileHeader header : zip.getFileHeaders()) {
        assertThat(header.isEncrypted()).as(header.getFileName()).isTrue();
        assertThat(header.getEncryptionMethod()).isEqualTo(EncryptionMethod.AES);
        assertThat(header.getAesExtraDataRecord().getAesKeyStrength())
            .isEqualTo(AesKeyStrength.KEY_STRENGTH_256);
        try (InputStream in = zip.getInputStream(header)) {
          assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8))
              .isEqualTo(entries.get(header.getFileName()));
        }
      }
    }
    assertThat(new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1))
        .doesNotContain("Müller")
        .doesNotContain("mandate");
  }

  /**
   * Without or with a wrong password no entry can be read.
   *
   * @throws IOException if the file cannot be written
   */
  @Test
  @DisplayName("ohne oder mit falschem Passwort nicht lesbar")
  void unreadableWithoutPassword() throws IOException {
    Path file = directory.resolve("export.zip");
    write(file, Map.of("export.json", "{\"geheim\":true}"));

    try (ZipFile zip = new ZipFile(file.toFile())) {
      FileHeader header = zip.getFileHeaders().getFirst();
      assertThatThrownBy(() -> zip.getInputStream(header).readAllBytes())
          .isInstanceOf(ZipException.class);
    }
    try (ZipFile zip = new ZipFile(file.toFile(), "falsch".toCharArray())) {
      FileHeader header = zip.getFileHeaders().getFirst();
      assertThatThrownBy(() -> zip.getInputStream(header).readAllBytes())
          .isInstanceOf(ZipException.class);
    }
  }

  /**
   * Writes the entries through the archive of the export.
   *
   * @param file the file
   * @param entries name and content
   * @throws IOException if writing fails
   */
  private static void write(Path file, Map<String, String> entries) throws IOException {
    try (EncryptedArchive archive = EncryptedArchive.create(file, PASSWORD.clone())) {
      for (Map.Entry<String, String> entry : entries.entrySet()) {
        try (OutputStream out = archive.entry(entry.getKey())) {
          out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
        }
      }
    }
  }
}
