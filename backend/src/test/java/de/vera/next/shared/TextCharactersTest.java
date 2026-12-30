package de.vera.next.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests of the allowed characters (050 research R8). */
class TextCharactersTest {

  /** Letters, digits, punctuation, symbols and spaces of any language. */
  @Test
  @DisplayName("Buchstaben, Ziffern, Satzzeichen, Symbole und Leerzeichen sind erlaubt")
  void allowsPrintableCharacters() {
    assertThat("Größe 3 €, „Hof“ №7 – ñ 🚜".codePoints()).allMatch(TextCharacters::printable);
  }

  /** Control and format characters, line breaks and surrogates. */
  @Test
  @DisplayName("Steuer- und Formatzeichen, Zeilenumbrüche und halbe Zeichen sind es nicht")
  void refusesOthers() {
    assertThat(
            IntStream.of(0, '\t', '\n', '\r', 0x7F, 0x200B, 0x202E, 0x2028, 0xD800, 0xE000)
                .filter(TextCharacters::printable))
        .isEmpty();
  }
}
