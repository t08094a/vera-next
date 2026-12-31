package de.vera.next.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests of the random IDs (050 research R8). */
class RandomIdsTest {

  /** Every new ID differs and has the form that is accepted. */
  @Test
  @DisplayName("neue Kennungen sind verschieden und wohlgeformt")
  void createsWellFormedIds() {
    String id = RandomIds.create();

    assertThat(id).hasSize(22).isNotEqualTo(RandomIds.create());
    assertThat(RandomIds.wellFormed(id)).isTrue();
  }

  /** Other lengths and characters are refused. */
  @Test
  @DisplayName("andere Längen und Zeichen sind keine Kennung")
  void refusesOtherForms() {
    for (String text :
        List.of("", "A".repeat(21), "A".repeat(23), "A".repeat(21) + "=", "A".repeat(21) + "\n")) {
      assertThat(RandomIds.wellFormed(text)).as(text).isFalse();
    }
  }
}
