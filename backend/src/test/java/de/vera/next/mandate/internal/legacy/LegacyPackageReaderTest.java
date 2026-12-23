package de.vera.next.mandate.internal.legacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reading packages and single files of the old system (024 FR-004, FR-012, research R3). */
class LegacyPackageReaderTest {

  private final LegacyPackageReader reader = new LegacyPackageReader();

  /**
   * Files and skipped names of one read.
   *
   * @param entries the files
   * @param skipped the skipped names
   */
  private record Read(List<LegacyPackageReader.Entry> entries, List<String> skipped) {}

  /**
   * Reads an upload.
   *
   * @param upload the bytes
   * @param name the name of the upload
   * @return files and skipped names
   */
  private Read read(byte[] upload, String name) {
    List<LegacyPackageReader.Entry> entries = new ArrayList<>();
    List<String> skipped = reader.read(upload, name, entries::add);
    return new Read(entries, skipped);
  }

  /** The package of the old system: only *.vera files, other entries named, one after another. */
  @Test
  @DisplayName("Paket: nur .vera-Einträge, andere genannt")
  void readsPackage() {
    Read read = read(LegacyTestFiles.read("paket.zip"), "paket.zip");

    assertThat(read.entries())
        .extracting(LegacyPackageReader.Entry::name)
        .containsExactly(
            "Backup VERA Test/gueltig-1.vera",
            "Backup VERA Test/gueltig-2.vera",
            "Backup VERA Test/gueltig-3.vera",
            "Backup VERA Test/beschaedigt.vera",
            "Backup VERA Test/ohne-ausdruck.vera",
            "Backup VERA Test/ohne-nummer.vera");
    assertThat(read.skipped()).containsExactly("Backup VERA Test/vera.pref");
    LegacyPackageReader.Entry first = read.entries().getFirst();
    assertThat(first.content()).isEqualTo(LegacyTestFiles.read("gueltig-1.vera"));
    assertThat(first.id()).hasSize(64).matches("[0-9a-f]{64}");
    assertThat(first.error()).isNull();
  }

  /** A single file is a package with exactly one entry; the kind is recognised by content. */
  @Test
  @DisplayName("einzelne Datei, Art am Inhalt erkannt")
  void singleFile() {
    byte[] file = LegacyTestFiles.read("gueltig-1.vera");

    Read read = read(file, "irgendwas.zip");

    assertThat(read.entries())
        .singleElement()
        .satisfies(entry -> {
          assertThat(entry.name()).isEqualTo("irgendwas.zip");
          assertThat(entry.content()).isEqualTo(file);
          assertThat(entry.id()).isEqualTo(LegacyPackageReader.sha256(file));
        });
    assertThat(read.skipped()).isEmpty();
  }

  /** Entries with paths outside the package are skipped and named, the valid one is read. */
  @Test
  @DisplayName("Pfadangriff: ../, absolut, Laufwerk werden übersprungen")
  void paths() {
    Read read = read(LegacyTestFiles.read("pfad.zip"), "pfad.zip");

    assertThat(read.entries())
        .extracting(LegacyPackageReader.Entry::name)
        .containsExactly("ordner/gueltig-3.vera");
    assertThat(read.skipped())
        .containsExactly(
            "../boese.vera", "/absolut.vera", "C:/laufwerk.vera", "a/../../zurueck.vera");
  }

  /** A ZIP bomb whose header lies about its size stops while reading (threat T-A1). */
  @Test
  @DisplayName("ZIP-Bombe stoppt beim Lesen")
  void bomb() {
    byte[] bomb = LegacyTestFiles.read("zip-bombe.zip");

    org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(
        Duration.ofSeconds(5),
        () ->
            assertThatThrownBy(() -> read(bomb, "zip-bombe.zip"))
                .isInstanceOf(LegacyPackageRejectedException.class)
                .hasMessage("SUSPICIOUS_RATIO"));
  }

  /** An entry that unpacks to far more than it is packed rejects the package. */
  @Test
  @DisplayName("Verhältnis über 100 lehnt das Paket ab")
  void ratio() {
    assertThatThrownBy(() -> read(LegacyTestFiles.read("verhaeltnis.zip"), "v.zip"))
        .isInstanceOf(LegacyPackageRejectedException.class)
        .hasMessage("SUSPICIOUS_RATIO");
  }

  /** More than 500 entries reject the package. */
  @Test
  @DisplayName("mehr als 500 Einträge")
  void tooManyEntries() {
    assertThatThrownBy(() -> read(LegacyTestFiles.read("viele-eintraege.zip"), "v.zip"))
        .isInstanceOf(LegacyPackageRejectedException.class)
        .hasMessage("TOO_MANY_ENTRIES");
  }

  /** A *.vera above 2 MB is an error of its entry; the others are read. */
  @Test
  @DisplayName("Datei über 2 MB ist ein Fehler dieses Eintrags")
  void tooLargeFile() throws IOException {
    byte[] large = random(LegacyPackageReader.MAX_FILE_BYTES + 1);
    byte[] zip =
        zip(
            List.of("gross.vera", "klein.vera"),
            List.of(large, LegacyTestFiles.read("gueltig-2.vera")));

    Read read = read(zip, "p.zip");

    assertThat(read.entries())
        .extracting(LegacyPackageReader.Entry::error)
        .containsExactly("TOO_LARGE", null);
    assertThat(read.entries().getFirst().content()).isNull();
    assertThat(read.entries().getLast().content()).isNotNull();
  }

  /**
   * More unpacked bytes in total than allowed reject the package, counted while reading; the test
   * lowers the 200 MB of production to 10 MB.
   */
  @Test
  @DisplayName("entpackt mehr als die Gesamtgrenze")
  void tooLargeUnpacked() throws IOException {
    assertThat(LegacyPackageReader.MAX_UNPACKED_BYTES).isEqualTo(200L * 1024 * 1024);
    byte[] part = random(1024 * 1024);
    List<String> names = new ArrayList<>();
    List<byte[]> contents = new ArrayList<>();
    for (int i = 0; i < 11; i++) {
      names.add(i + ".bin");
      contents.add(part);
    }
    LegacyPackageReader small = new LegacyPackageReader(10L * 1024 * 1024);

    assertThatThrownBy(() -> small.read(zip(names, contents), "p.zip", entry -> {}))
        .isInstanceOf(LegacyPackageRejectedException.class)
        .hasMessage("TOO_LARGE_UNPACKED");
  }

  /** A package without *.vera, a damaged ZIP and identical files. */
  @Test
  @DisplayName("ohne .vera, beschädigtes ZIP, doppelte Datei")
  void packageErrors() throws IOException {
    byte[] onlyOther = zip(List.of("vera.pref"), List.of(new byte[] {1}));
    assertThatThrownBy(() -> read(onlyOther, "p.zip"))
        .isInstanceOf(LegacyPackageRejectedException.class)
        .hasMessage("NO_VERA_FILES");

    byte[] damaged = LegacyTestFiles.read("paket.zip").clone();
    for (int i = 40; i < 400; i++) {
      damaged[i] = (byte) 0xFF;
    }
    assertThatThrownBy(() -> read(damaged, "p.zip"))
        .isInstanceOf(LegacyPackageRejectedException.class)
        .hasMessage("NOT_A_ZIP");

    byte[] file = LegacyTestFiles.read("gueltig-2.vera");
    Read twice = read(zip(List.of("a.vera", "b.vera"), List.of(file, file)), "p.zip");
    assertThat(twice.entries())
        .extracting(LegacyPackageReader.Entry::name)
        .containsExactly("a.vera");
    assertThat(twice.skipped()).containsExactly("b.vera");
  }

  /** Names are cut to 255 characters for the display. */
  @Test
  @DisplayName("lange Namen werden gekürzt")
  void longNames() throws IOException {
    String name = "x".repeat(300) + ".vera";
    Read read = read(zip(List.of(name), List.of(LegacyTestFiles.read("gueltig-2.vera"))), "p.zip");

    assertThat(read.entries().getFirst().name()).hasSize(255);
  }

  /**
   * Random, incompressible bytes.
   *
   * @param length the length
   * @return the bytes
   */
  private static byte[] random(int length) {
    byte[] bytes = new byte[length];
    new java.util.Random(24).nextBytes(bytes);
    return bytes;
  }

  /**
   * A ZIP file with the given entries.
   *
   * @param names the names
   * @param contents the contents
   * @return the package
   */
  private static byte[] zip(List<String> names, List<byte[]> contents) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(out)) {
      for (int i = 0; i < names.size(); i++) {
        zip.putNextEntry(new ZipEntry(names.get(i)));
        zip.write(contents.get(i));
        zip.closeEntry();
      }
    }
    return out.toByteArray();
  }

  /** Entries compare by content and never show it or their name in a text. */
  @Test
  @DisplayName("Einträge vergleichen den Inhalt, Text ohne Inhalt und Namen")
  void entryValue() {
    LegacyPackageReader.Entry a =
        new LegacyPackageReader.Entry("i", "geheim.vera", new byte[] {1}, null);
    LegacyPackageReader.Entry b =
        new LegacyPackageReader.Entry("i", "geheim.vera", new byte[] {1}, null);
    LegacyPackageReader.Entry c =
        new LegacyPackageReader.Entry("i", "geheim.vera", null, "TOO_LARGE");

    assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isNotEqualTo(c);
    assertThat(a.toString()).doesNotContain("geheim").contains("bytes=1");
    assertThat(c.toString()).contains("TOO_LARGE");
  }
}
