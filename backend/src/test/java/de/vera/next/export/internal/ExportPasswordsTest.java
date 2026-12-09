package de.vera.next.export.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Passwords of export files (005 tasks.md T027; research R4). */
class ExportPasswordsTest {

  /** 24 characters from the alphabet without easily confused characters. */
  @Test
  @DisplayName("24 Zeichen aus dem Alphabet ohne 0, 1, I, O")
  void lengthAndAlphabet() {
    String password = new String(ExportPasswords.next());

    assertThat(password).hasSize(24).matches("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{24}");
    assertThat(ExportPasswords.ALPHABET).hasSize(32).doesNotContain("0", "1", "I", "O");
  }

  /** No repetition in 10,000 draws. */
  @Test
  @DisplayName("keine Wiederholung in 10.000 Ziehungen")
  void noRepetition() {
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < 10_000; i++) {
      seen.add(new String(ExportPasswords.next()));
    }

    assertThat(seen).hasSize(10_000);
  }
}
