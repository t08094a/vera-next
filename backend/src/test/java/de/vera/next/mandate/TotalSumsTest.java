package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.TotalSums;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the totals kept by the system (tasks.md T059; data-model.md: Regel Gesamtsummen; FR-018,
 * FR-019, SC-010).
 */
class TotalSumsTest {

  /**
   * Nine sums.
   *
   * @param values the amounts
   * @return the sums
   */
  private static InsuredSums sums(String... values) {
    BigDecimal[] v = new BigDecimal[values.length];
    for (int i = 0; i < values.length; i++) {
      v[i] = new BigDecimal(values[i]).setScale(2);
    }
    return new InsuredSums(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8]);
  }

  /** At creation the new total is the exact sum and the previous total is 0. */
  @Test
  @DisplayName("Anlage: neu = Summe der neun Beträge, alt = 0,00")
  void creation() {
    TotalSums totals =
        TotalSums.forCreation(sums("0.10", "0.20", "1", "2", "3", "4", "5", "6", "7"));

    assertThat(totals.totalSumNew()).isEqualTo(new BigDecimal("28.30"));
    assertThat(totals.totalSumPrevious()).isEqualTo(new BigDecimal("0.00"));
  }

  /** The largest sums are added without loss (SC-010). */
  @Test
  @DisplayName("größte Beträge ohne Rundungsfehler")
  void largestSums() {
    String max = "999999999.99";

    TotalSums totals = TotalSums.forCreation(sums(max, max, max, max, max, max, max, max, max));

    assertThat(totals.totalSumNew()).isEqualTo(new BigDecimal("8999999999.91"));
  }

  /** A change of the total moves the old total to the previous one (FR-019). */
  @Test
  @DisplayName("Änderung der Summe: alt = bisheriges neu")
  void changedTotal() {
    TotalSums before = TotalSums.forCreation(sums("100", "0", "0", "0", "0", "0", "0", "0", "0"));

    TotalSums after = before.afterChange(sums("100", "50", "0", "0", "0", "0", "0", "0", "0"));

    assertThat(after.totalSumNew()).isEqualTo(new BigDecimal("150.00"));
    assertThat(after.totalSumPrevious()).isEqualTo(new BigDecimal("100.00"));
  }

  /** A change that keeps the total leaves both totals unchanged. */
  @Test
  @DisplayName("gleiche Summe trotz geänderter Beträge: beide unverändert")
  void sameTotal() {
    TotalSums before =
        TotalSums.forCreation(sums("100", "0", "0", "0", "0", "0", "0", "0", "0"))
            .afterChange(sums("120", "0", "0", "0", "0", "0", "0", "0", "0"));

    TotalSums after = before.afterChange(sums("60", "60", "0", "0", "0", "0", "0", "0", "0"));

    assertThat(after).isEqualTo(before);
    assertThat(after.totalSumPrevious()).isEqualTo(new BigDecimal("100.00"));
  }
}
