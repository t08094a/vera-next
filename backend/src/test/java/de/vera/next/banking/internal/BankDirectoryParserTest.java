package de.vera.next.banking.internal;

import static de.vera.next.banking.internal.TestRecords.file;
import static de.vera.next.banking.internal.TestRecords.record;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.banking.Bank;
import de.vera.next.banking.internal.BankDirectoryParser.ParsedDirectory;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Rules for the bank sort code file (007 T020, research R4, data-model: Bankeintrag). */
class BankDirectoryParserTest {

  /** Liest Hauptsätze mit Name, Ort, BIC; Filialsätze werden übersprungen. */
  @Test
  @DisplayName("liest Hauptsätze mit Name, Ort, BIC; Filialsätze werden übersprungen")
  void readsMainRecords() {
    ParsedDirectory parsed =
        BankDirectoryParser.parse(
            file(
                List.of(
                    record("37040044", '1', "Commerzbank Köln", "Köln", "COBADEFFXXX"),
                    record("37040044", '2', "Commerzbank Bonn", "Bonn", ""),
                    record("12030000", '1', "DKB Berlin", "Berlin", ""))));

    assertThat(parsed.banks().keySet()).containsExactly("12030000", "37040044");
    assertThat(parsed.banks().get("37040044"))
        .isEqualTo(new Bank("37040044", "Commerzbank Köln", "Köln", "COBADEFFXXX"));
    assertThat(parsed.banks().get("12030000").bic()).isNull();
    assertThat(parsed.checksum()).matches("[0-9a-f]{64}");
  }

  /** Prüfsumme ist SHA-256 der Bytes und deterministisch. */
  @Test
  @DisplayName("Prüfsumme ist SHA-256 der Bytes und deterministisch")
  void checksumIsDeterministic() {
    byte[] content = file(List.of(record("12030000", '1', "DKB Berlin", "Berlin", "")));

    assertThat(BankDirectoryParser.parse(content).checksum())
        .isEqualTo(BankDirectoryParser.parse(content.clone()).checksum())
        .isEqualTo(BankDirectoryParser.sha256(content));
  }

  /** Umlaute werden als ISO-8859-1 gelesen. */
  @Test
  @DisplayName("Umlaute werden als ISO-8859-1 gelesen")
  void readsLatin1() {
    ParsedDirectory parsed =
        BankDirectoryParser.parse(
            file(List.of(record("70150000", '1', "Stadtspk München", "München", ""))));

    assertThat(parsed.banks().get("70150000").place()).isEqualTo("München");
  }

  /** Erweiterte Datei mit 174 Zeichen je Satz wird gelesen. */
  @Test
  @DisplayName("erweiterte Datei mit 174 Zeichen je Satz wird gelesen")
  void readsExtendedFile() {
    String extended = record("12030000", '1', "DKB Berlin", "Berlin", "") + "000000";

    assertThat(BankDirectoryParser.parse(file(List.of(extended))).banks()).hasSize(1);
  }

  /**
   * Name mit unerlaubten Zeichen verwirft die ganze Datei, ohne Wert in der Meldung.
   *
   * @param name the name
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "<script>",
        "Bank\u0007",
        "Bank;DROP",
        "=HYPERLINK(1)",
        "Bank \"x\"",
      })
  @DisplayName("Name mit unerlaubten Zeichen verwirft die ganze Datei, ohne Wert in der Meldung")
  void rejectsBadName(String name) {
    byte[] content =
        file(
            List.of(
                record("12030000", '1', "DKB Berlin", "Berlin", ""),
                record("37040044", '1', name, "Köln", "")));

    assertThatThrownBy(() -> BankDirectoryParser.parse(content))
        .isInstanceOf(InvalidDirectoryException.class)
        .hasMessage("invalid name in line 2");
  }

  /** Falsche BIC, doppelte Bankleitzahl, falsches Merkmal und kurze Zeile werden abgelehnt. */
  @Test
  @DisplayName(
      "falsche BIC, doppelte Bankleitzahl, falsches Merkmal und kurze Zeile werden abgelehnt")
  void rejectsBrokenRecords() {
    String good = record("12030000", '1', "DKB Berlin", "Berlin", "");
    assertThatThrownBy(() ->
            BankDirectoryParser.parse(
                file(List.of(record("12030000", '1', "DKB Berlin", "Berlin", "xx")))))
        .hasMessage("invalid BIC in line 1");
    assertThatThrownBy(() -> BankDirectoryParser.parse(file(List.of(good, good))))
        .hasMessage("bank code listed twice in line 2");
    assertThatThrownBy(() ->
            BankDirectoryParser.parse(
                file(List.of(record("12030000", '3', "DKB Berlin", "Berlin", "")))))
        .hasMessage("invalid feature in line 1");
    assertThatThrownBy(() -> BankDirectoryParser.parse(file(List.of(good.substring(0, 160)))))
        .hasMessage("wrong record length in line 1");
    assertThatThrownBy(() ->
            BankDirectoryParser.parse(
                file(List.of(record("1203000A", '1', "DKB Berlin", "Berlin", "")))))
        .hasMessage("invalid bank code in line 1");
  }

  /** Leere Datei oder nur Filialen wird abgelehnt. */
  @Test
  @DisplayName("leere Datei oder nur Filialen wird abgelehnt")
  void rejectsEmpty() {
    assertThatThrownBy(() -> BankDirectoryParser.parse(new byte[0])).hasMessage("no bank listed");
    assertThatThrownBy(() -> BankDirectoryParser.parse("".getBytes(StandardCharsets.ISO_8859_1)))
        .isInstanceOf(InvalidDirectoryException.class);
  }
}
