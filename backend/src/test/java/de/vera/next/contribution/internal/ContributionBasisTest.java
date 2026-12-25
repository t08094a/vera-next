package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Contribution basis of a mandate (027 FR-002, FR-003, FR-005; SC-002). */
class ContributionBasisTest {

  /** 0.6 per mille, as in the examples of the spec. */
  private static final int MILLI = 600;

  /**
   * Der höhere Stand zählt, bis zum Beitrag gerechnet.
   *
   * @param total the total on the reference day
   * @param atCutoff the total at the cutoff, or empty
   * @param sum the expected basis
   * @param raised whether the basis is higher than the total
   * @param cents the expected contribution
   */
  @ParameterizedTest(name = "Bezugstag {0}, Stichtag {1}: {2}, Beitrag {4} Cent")
  @DisplayName("der höhere Stand zählt; ohne Stand am Stichtag nur der am Bezugstag")
  @CsvSource({
    "160000.00, 150000.00, 160000.00, false, 9600",
    "120000.00, 150000.00, 150000.00, true, 9000",
    "250000.00, 100000.00, 250000.00, false, 15000",
    "120000.00, , 120000.00, false, 7200",
    "150000.00, 150000.00, 150000.00, false, 9000",
    "149999.99, 150000.00, 150000.00, true, 9000",
    "0.00, 150000.00, 150000.00, true, 9000",
    "0.00, 0.00, 0.00, false, 0",
    "0.00, , 0.00, false, 0"
  })
  void takesTheHigherState(
      BigDecimal total, @Nullable BigDecimal atCutoff, BigDecimal sum, boolean raised, long cents) {
    ContributionBasis basis = ContributionBasis.of(total, atCutoff);

    assertThat(basis.sum()).isEqualTo(sum);
    assertThat(basis.raised()).isEqualTo(raised);
    assertThat(ContributionAmount.cents(basis.sum(), MILLI)).isEqualTo(cents);
  }

  /** Gleicher Betrag mit anderer Zahl der Nachkommastellen gilt nicht als höher. */
  @org.junit.jupiter.api.Test
  @DisplayName("gleicher Betrag in anderer Schreibweise weicht nicht ab")
  void comparesByValue() {
    assertThat(ContributionBasis.of(new BigDecimal("100.0"), new BigDecimal("100.00")).raised())
        .isFalse();
  }
}
