package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.invitation.InvitationCodes;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Format, normalization and keyed hash of invitation and setup codes (002 tasks.md T018, FR-002,
 * FR-003, data-model.md: Validierungsregeln {@code code}, research R5).
 */
class InvitationCodesTest {

  private static final byte[] KEY = new byte[32];

  private static final byte[] OTHER_KEY = new byte[32];

  static {
    OTHER_KEY[0] = 1;
  }

  private final InvitationCodes codes = new InvitationCodes(KEY);

  /** Twelve characters of the alphabet in three blocks of four. */
  @Test
  @DisplayName("12 Zeichen aus 31 in drei Viererblöcken")
  void generatesFormattedCodes() {
    for (int i = 0; i < 200; i++) {
      assertThat(codes.generate())
          .matches("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");
    }
    assertThat(InvitationCodes.ALPHABET).hasSize(31).doesNotContain("0", "O", "1", "I", "L");
  }

  /** Codes are random: no repetition in many draws. */
  @Test
  @DisplayName("keine Wiederholung in vielen Codes")
  void generatesDistinctCodes() {
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < 10_000; i++) {
      seen.add(codes.generate());
    }
    assertThat(seen).hasSize(10_000);
  }

  /** Case, hyphens and spaces between the blocks are ignored. */
  @Test
  @DisplayName("Groß-/Kleinschreibung, Bindestriche und Leerzeichen werden ignoriert")
  void normalizesInput() {
    assertThat(codes.normalize("k7qm 4xht-9wrp")).contains("K7QM4XHT9WRP");
    assertThat(codes.normalize(" K7QM-4XHT-9WRP ")).contains("K7QM4XHT9WRP");
  }

  /** Anything else is no code: wrong length, excluded characters, overlong input. */
  @Test
  @DisplayName("falsche Länge, ausgeschlossene Zeichen, überlange Eingabe: kein Code")
  void refusesInvalidInput() {
    assertThat(codes.normalize("K7QM-4XHT-9WR")).isEmpty();
    assertThat(codes.normalize("K7QM-4XHT-9WR0")).isEmpty();
    assertThat(codes.normalize("K7QM-4XHT-9WRI")).isEmpty();
    assertThat(codes.normalize("K7QM-4XHT-9WRP-")).contains("K7QM4XHT9WRP");
    assertThat(codes.normalize("x".repeat(33))).isEmpty();
    assertThat(codes.normalize("K7QM_4XHT_9WRP")).isEmpty();
  }

  /** The hash is deterministic, depends on the key and does not contain the code. */
  @Test
  @DisplayName("HMAC deterministisch, schlüsselabhängig, 32 Byte")
  void hashesWithKey() {
    byte[] first = codes.hash("K7QM4XHT9WRP");

    assertThat(first).hasSize(32).isEqualTo(codes.hash("K7QM4XHT9WRP"));
    assertThat(new InvitationCodes(OTHER_KEY).hash("K7QM4XHT9WRP")).isNotEqualTo(first);
    assertThat(codes.hash("K7QM4XHT9WRQ")).isNotEqualTo(first);
  }
}
