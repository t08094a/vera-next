package de.vera.next.banking.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.banking.Bank;
import java.time.DayOfWeek;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The directory shipped with VERA passes the same rules as a download (007 FR-016, T028). */
class ShippedBankDirectoryTest {

  /** Ausgelieferte Bundesbank-Datei wird vollständig gelesen und ist plausibel. */
  @Test
  @DisplayName("ausgelieferte Bundesbank-Datei wird vollständig gelesen und ist plausibel")
  void shippedDirectoryIsValid() {
    DirectoryVersion shipped = BundledBankDirectory.load("banking/blz");

    assertThat(shipped.banks()).hasSizeGreaterThan(3_000);
    assertThat(shipped.validFrom().getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
    assertThat(ChronoUnit.DAYS.between(shipped.validFrom(), shipped.validUntil()))
        .isBetween(80L, 100L);
    assertThat(shipped.banks().get("37040044"))
        .isEqualTo(new Bank("37040044", "Commerzbank Köln", "Köln", "COBADEFFXXX"));
  }
}
