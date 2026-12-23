package de.vera.next.mandate.internal.legacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Reading SQLite databases of the old system in memory (024 FR-004, research R2). */
class SqliteReaderTest {

  /**
   * Decrypts an artificial file.
   *
   * @param name the file name
   * @return the database
   */
  private static byte[] plain(String name) {
    return LegacyTestFiles.decryptor().decrypt(LegacyTestFiles.read(name));
  }

  /** The tables of the old system are read with their columns. */
  @Test
  @DisplayName("liest client, data, sums und print mit Spalten")
  void readsTables() {
    SqliteReader reader = new SqliteReader(plain("gueltig-1.vera"));

    List<SqliteReader.Row> client = reader.table("client");
    assertThat(client).hasSize(1);
    assertThat(client.getFirst().text("nachname")).isEqualTo("Hof Testmann");
    assertThat(client.getFirst().text("mandatnr")).isEqualTo("90001");
    assertThat(client.getFirst().text("netto")).isNull();

    List<SqliteReader.Row> data = reader.table("data");
    assertThat(data).hasSize(18);
    assertThat(data.getFirst().text("articleID")).isEqualTo("1010001000010");
    assertThat(data.getFirst().integer("value")).isEqualTo(112_000L);
    assertThat(data.getFirst().text("attribut1")).isEqualTo("70");
    assertThat(data).extracting(row -> row.text("articleID")).contains("2121302130010#2", "");

    assertThat(reader.table("sums"))
        .singleElement()
        .satisfies(row -> assertThat(row.text("sumFeuerwehrkosten")).isEqualTo("5.000"));
    assertThat(reader.table("print"))
        .extracting(row -> row.text("GueltigAb"))
        .containsExactly("01.01.2025", "08.07.2026");
  }

  /** A table without rows is empty; an unknown table is not readable. */
  @Test
  @DisplayName("leere Tabelle und fehlende Tabelle")
  void emptyAndMissing() {
    SqliteReader reader = new SqliteReader(plain("ohne-ausdruck.vera"));

    assertThat(reader.table("print")).isEmpty();
    assertThatThrownBy(() -> reader.table("unbekannt"))
        .isInstanceOf(LegacyFileUnreadableException.class);
  }

  /** Several rows in client are read; the mapper decides about them. */
  @Test
  @DisplayName("zwei Zeilen in client")
  void twoClients() {
    assertThat(new SqliteReader(plain("zwei-mandate.vera")).table("client")).hasSize(2);
  }

  /**
   * Manipulated files end as not readable, quickly and without endless loop: a cycle, a chain of
   * pages deeper than any real file, a row beyond the end of its page (threat T-A3).
   *
   * @param name the attack file
   */
  @ParameterizedTest
  @ValueSource(strings = {"sqlite-zyklus.vera", "sqlite-tiefe.vera", "sqlite-laenge.vera"})
  @DisplayName("manipulierte Datenbanken → nicht lesbar ohne Endlosschleife")
  void attacks(String name) {
    byte[] plain = plain(name);
    String table = name.equals("sqlite-laenge.vera") ? "client" : "data";

    org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(
        Duration.ofSeconds(2),
        () ->
            assertThatThrownBy(() -> new SqliteReader(plain).table(table))
                .isInstanceOf(LegacyFileUnreadableException.class));
  }

  /** Damaged headers: page size, encoding other than UTF-8, too short, too large. */
  @Test
  @DisplayName("Kopf: Seitengröße, Kodierung, Länge")
  void header() {
    byte[] valid = plain("gueltig-2.vera");

    byte[] utf16 = valid.clone();
    utf16[59] = 2;
    assertThatThrownBy(() -> new SqliteReader(utf16).table("client"))
        .isInstanceOf(LegacyFileUnreadableException.class);

    byte[] pageSize = valid.clone();
    pageSize[16] = 0x03;
    pageSize[17] = 0x00;
    assertThatThrownBy(() -> new SqliteReader(pageSize))
        .isInstanceOf(LegacyFileUnreadableException.class);

    assertThatThrownBy(() -> new SqliteReader(Arrays.copyOf(valid, 50)))
        .isInstanceOf(LegacyFileUnreadableException.class);
    assertThatThrownBy(() -> new SqliteReader(new byte[SqliteReader.MAX_BYTES + 4096]))
        .isInstanceOf(LegacyFileUnreadableException.class);
  }

  /** Long texts on overflow pages are read whole, umlauts as UTF-8. */
  @Test
  @DisplayName("Überlaufseiten und Umlaute")
  void overflow() {
    SqliteReader reader = new SqliteReader(plain("lange-notizen.vera"));

    String notes = reader.table("client").getFirst().text("notizen");
    assertThat(notes).hasSize(9000).startsWith("Überlauf ").endsWith("Ende");
  }

  /** A table on several levels of the B-tree, read in the order of the rows. */
  @Test
  @DisplayName("mehrstufiger B-Baum mit 2100 Zeilen")
  void interiorPages() {
    List<SqliteReader.Row> rows = new SqliteReader(plain("viele-zeilen.vera")).table("data");

    assertThat(rows).hasSize(2100);
    assertThat(rows).allSatisfy(row -> assertThat(row.integer("value")).isEqualTo(1L));
  }

  /** Values of other types: floating point, missing columns, unknown columns. */
  @Test
  @DisplayName("Gleitkommazahl, fehlende und unbekannte Spalten")
  void otherValues() {
    SqliteReader reader = new SqliteReader(plain("varianten.vera"));
    SqliteReader.Row cows =
        reader.table("data").stream()
            .filter(row -> "3030003000030".equals(row.text("articleID")))
            .findFirst()
            .orElseThrow();

    assertThat(cows.integer("value")).isEqualTo(250L);
    assertThat(cows.text("value")).isEqualTo("250");
    assertThat(cows.text("unbekannt")).isNull();
    assertThat(cows.integer("attribut1")).isNull();
    assertThat(reader.table("client").getFirst().integer("netto")).isEqualTo(1L);
    assertThat(
            SqliteReader.columns("CREATE TABLE t (\"a\" TEXT, [b] INT, `c`, d, PRIMARY KEY (a))"))
        .containsExactly("a", "b", "c", "d");
  }
}
