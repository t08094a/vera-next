package de.vera.next.banking.internal.download;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.banking.internal.BankDirectoryParser;
import de.vera.next.banking.internal.DirectoryVersion;
import de.vera.next.banking.internal.DirectoryVersion.Origin;
import de.vera.next.banking.internal.TestRecords;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Plausibility of a downloaded version (007 T037, FR-014). */
class PlausibilityTest {

  private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 7);
  private static final LocalDate MARCH = LocalDate.of(2027, 3, 8);

  /**
   * A version with the test banks and further banks.
   *
   * @param validFrom start
   * @param validUntil end
   * @param further number of further banks
   * @return the version
   */
  static DirectoryVersion version(LocalDate validFrom, LocalDate validUntil, int further) {
    var parsed = BankDirectoryParser.parse(TestRecords.plausibleFile(further));
    return new DirectoryVersion(
        validFrom, validUntil, parsed.checksum(), Origin.DOWNLOADED, parsed.banks());
  }

  private static final DirectoryVersion NEWEST = version(DECEMBER, MARCH.minusDays(1), 3_100);

  /** Reguläre Quartalsfassung ist plausibel. */
  @Test
  @DisplayName("reguläre Quartalsfassung ist plausibel")
  void acceptsRegularVersion() {
    assertThat(Plausibility.check(version(MARCH, LocalDate.of(2027, 6, 6), 3_100), NEWEST))
        .isEmpty();
  }

  /** Jede Verletzung hat ihren eigenen Grund. */
  @Test
  @DisplayName("jede Verletzung hat ihren eigenen Grund")
  void namesEachViolation() {
    assertThat(Plausibility.check(version(LocalDate.of(2026, 9, 7), DECEMBER, 3_100), NEWEST))
        .contains(RejectionReason.OLDER_THAN_IN_USE);
    assertThat(
            Plausibility.check(
                version(LocalDate.of(2027, 3, 9), LocalDate.of(2027, 6, 6), 3_100), NEWEST))
        .contains(RejectionReason.UNUSUAL_VALIDITY_START);
    assertThat(
            Plausibility.check(
                version(LocalDate.of(2027, 4, 5), LocalDate.of(2027, 7, 4), 3_100), NEWEST))
        .contains(RejectionReason.UNUSUAL_VALIDITY_START);
    assertThat(Plausibility.check(version(MARCH, LocalDate.of(2027, 4, 8), 3_100), NEWEST))
        .contains(RejectionReason.UNUSUAL_VALIDITY_LENGTH);
    assertThat(Plausibility.check(version(MARCH, LocalDate.of(2027, 7, 8), 3_100), NEWEST))
        .contains(RejectionReason.UNUSUAL_VALIDITY_LENGTH);
    assertThat(Plausibility.check(version(MARCH, LocalDate.of(2027, 6, 6), 2_900), NEWEST))
        .contains(RejectionReason.TOO_FEW_BANKS);
  }

  /** Bis 5 % Wegfall erlaubt, darüber abgelehnt. */
  @Test
  @DisplayName("bis 5 % Wegfall erlaubt, darüber abgelehnt")
  void limitsRemovedBanks() {
    DirectoryVersion big = version(DECEMBER, MARCH.minusDays(1), 4_000);

    assertThat(Plausibility.check(version(MARCH, LocalDate.of(2027, 6, 6), 3_806), big)).isEmpty();
    assertThat(Plausibility.check(version(MARCH, LocalDate.of(2027, 6, 6), 3_700), big))
        .contains(RejectionReason.TOO_MANY_REMOVED);
  }
}
