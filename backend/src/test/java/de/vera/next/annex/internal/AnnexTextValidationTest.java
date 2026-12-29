package de.vera.next.annex.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.internal.AnnexBody.PlainText;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules for the text of an annex (041 FR-012, plan T-A5, T-A10). */
class AnnexTextValidationTest {

  /** Umlauts, typographic characters and markup stay as entered; blanks at both ends go. */
  @Test
  @DisplayName("Text bleibt wie eingegeben, nur Leerraum am Rand entfällt")
  void valid() {
    assertThat(text("\n  # Größe – „ä“ €\n\n- Punkt\n___\n<b>x</b> \n"))
        .isEqualTo("# Größe – „ä“ €\n\n- Punkt\n___\n<b>x</b>");
  }

  /**
   * An empty text is refused.
   *
   * @param text the text
   */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", " ", "\n \n", "\u00a0"})
  @DisplayName("leer: REQUIRED")
  void required(@Nullable String text) {
    assertThat(errors(text)).containsExactly(new FieldError("text", "REQUIRED"));
  }

  /** The limits count after the blanks at both ends are gone. */
  @Test
  @DisplayName("höchstens 20.000 Zeichen und 1.000 Zeilen")
  void limits() {
    String longest = "x".repeat(20_000);
    assertThat(text(longest + "\n\n")).isEqualTo(longest);
    assertThat(errors(longest + "x")).containsExactly(new FieldError("text", "TOO_LONG"));

    String mostLines = "x\n".repeat(999) + "x";
    assertThat(text(mostLines)).isEqualTo(mostLines);
    assertThat(errors("x\n" + mostLines)).containsExactly(new FieldError("text", "TOO_MANY_LINES"));
  }

  /**
   * Characters that cannot be printed, are invisible or change the direction are refused, also at
   * both ends, where they would vanish silently.
   *
   * @param character the character
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "\t",
        "\r",
        "\u0000",
        "\u0081",
        "\u00ad",
        "\u200b",
        "\u202e",
        "\u2028",
        "\ufeff",
        "Ł",
        "→",
        "\ud83d\ude00",
        "\ud83d"
      })
  @DisplayName("nicht druckbare und unsichtbare Zeichen: INVALID_CHARACTERS")
  void invalidCharacters(String character) {
    FieldError expected = new FieldError("text", "INVALID_CHARACTERS");
    assertThat(errors("a" + character + "b")).containsExactly(expected);
    assertThat(errors("a" + character)).containsExactly(expected);
  }

  /** The version read before is required and not negative. */
  @Test
  @DisplayName("Fassung: vorhanden und ab 0; Fehler beider Felder zusammen")
  void version() {
    assertThat(AnnexBodyValidation.forPublishing(AnnexKind.PRIVACY_NOTICE, 0L, "x", null))
        .isEqualTo(new PlainText("x"));
    assertThat(errors(null, "x")).containsExactly(new FieldError("version", "REQUIRED"));
    assertThat(errors(-1L, ""))
        .containsExactly(
            new FieldError("version", "OUT_OF_RANGE"), new FieldError("text", "REQUIRED"));
  }

  /**
   * Checks a text for a sample.
   *
   * @param text the text
   * @return the checked text
   */
  private static String text(String text) {
    return ((PlainText) AnnexBodyValidation.forSample(AnnexKind.PRIVACY_NOTICE, text, null)).text();
  }

  /**
   * The errors of a text.
   *
   * @param text the text
   * @return the errors
   */
  private static List<FieldError> errors(@Nullable String text) {
    return errors(0L, text);
  }

  /**
   * The errors of a publication.
   *
   * @param version the version
   * @param text the text
   * @return the errors
   */
  private static List<FieldError> errors(@Nullable Long version, @Nullable String text) {
    return catchThrowableOfType(
            ValidationFailedException.class,
            () -> AnnexBodyValidation.forPublishing(AnnexKind.PRIVACY_NOTICE, version, text, null))
        .errors();
  }
}
