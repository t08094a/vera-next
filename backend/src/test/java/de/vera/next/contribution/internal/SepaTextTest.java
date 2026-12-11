package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** SEPA basic character set (009 FR-022, research R3). */
class SepaTextTest {

  /** Umlaute und ß werden ausgeschrieben, Akzente entfernt. */
  @Test
  @DisplayName("Umlaute und ß werden ausgeschrieben, Akzente entfernt")
  void writesOutUmlauts() {
    assertThat(SepaText.of("Jürgen Größ-Äöü", 70)).isEqualTo("Juergen Groess-Aeoeue");
    assertThat(SepaText.of("René Ølund", 70)).isEqualTo("Rene lund");
  }

  /** Unzulässige Zeichen werden Leerzeichen, mehrere Leerzeichen eines. */
  @Test
  @DisplayName("Unzulässige Zeichen werden Leerzeichen, mehrere Leerzeichen eines")
  void replacesOthers() {
    assertThat(SepaText.of("A & B <x>  \"C\";", 70)).isEqualTo("A B x C");
    assertThat(SepaText.of("Hof/Meier (GbR), Nr.1: ok? +'-", 70))
        .isEqualTo("Hof/Meier (GbR), Nr.1: ok? +'-");
  }

  /** zu lange Texte werden gekürzt. */
  @Test
  @DisplayName("zu lange Texte werden gekürzt")
  void cuts() {
    assertThat(SepaText.of("a".repeat(69) + " b", 70)).isEqualTo("a".repeat(69));
    assertThat(SepaText.of("x".repeat(80), 70)).hasSize(70);
  }

  /** erkennt unveränderte Texte. */
  @Test
  @DisplayName("erkennt unveränderte Texte")
  void unchanged() {
    assertThat(SepaText.unchanged("Max Mustermann", 70)).isTrue();
    assertThat(SepaText.unchanged("Max Müller", 70)).isFalse();
  }
}
