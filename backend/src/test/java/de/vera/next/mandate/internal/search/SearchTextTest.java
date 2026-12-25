package de.vera.next.mandate.internal.search;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.search.SearchText.Word;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Normalization and words of a search term (026 FR-003 to FR-005, tasks.md T004). */
class SearchTextTest {

  /**
   * Both spellings give the same text.
   *
   * @param one a spelling
   * @param other another spelling
   */
  @ParameterizedTest
  @CsvSource({
    "TRAKTOR, traktor",
    "Mähdrescher, maehdrescher",
    "MÄHDRESCHER, Maehdrescher",
    "Güllefass, GUELLEFASS",
    "Öltank, oeltank",
    "Straße, STRASSE",
    "Citroën, citroen",
    "Café, cafe",
    "Ｆｅｎｄｔ, fendt"
  })
  @DisplayName("Schreibweisen gelten als gleich")
  void sameSpelling(String one, String other) {
    assertThat(SearchText.normalize(one)).isEqualTo(SearchText.normalize(other));
  }

  /** An umlaut typed as letter and combining mark equals the single character. */
  @Test
  @DisplayName("zerlegter Umlaut wie der einzelne")
  void decomposedUmlaut() {
    assertThat(SearchText.normalize("Ma\u0308hwerk")).isEqualTo("maehwerk");
  }

  /** Separators do not matter in identifiers. */
  @Test
  @DisplayName("Kennung ohne Leerzeichen, Bindestrich, Punkt und Schrägstrich")
  void compactsIdentifiers() {
    assertThat(SearchText.compact(SearchText.normalize("NEA-AB 12.3/4"))).isEqualTo("neaab1234");
  }

  /** Words are split at spaces; parts without letter or digit do not count. */
  @Test
  @DisplayName("Wörter; Teile nur aus Trennzeichen entfallen")
  void splitsWords() {
    assertThat(SearchText.words("  NEA - AB  123 "))
        .extracting(Word::text)
        .containsExactly("nea", "ab", "123");
    assertThat(SearchText.words(" - / . ")).isEmpty();
  }

  /**
   * Special characters are ordinary ones.
   *
   * @param term a term with a special character
   */
  @ParameterizedTest
  @ValueSource(strings = {"f*t", "f%t", "f.*t", "f(t", "f\\t", "f[a-z]t", "f?t", "$f"})
  @DisplayName("Sonderzeichen wirken nicht als Platzhalter")
  void specialCharactersAreOrdinary(String term) {
    Word word = SearchText.words(term).getFirst();

    assertThat(word.in("fendt")).isFalse();
    assertThat(word.in("x" + term + "x")).isTrue();
  }

  /** A word never shows itself, because it is part of the term. */
  @Test
  @DisplayName("toString ohne Inhalt")
  void hidesWord() {
    assertThat(SearchText.words("geheim")).isEqualTo(List.of(new Word("geheim", "geheim")));
    assertThat(SearchText.words("geheim").toString()).doesNotContain("geheim");
  }
}
