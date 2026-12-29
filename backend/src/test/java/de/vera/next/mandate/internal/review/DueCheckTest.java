package de.vera.next.mandate.internal.review;

import static de.vera.next.mandate.internal.review.ReviewTestData.candidate;
import static de.vera.next.mandate.internal.review.ReviewTestData.harvest;
import static de.vera.next.mandate.internal.review.ReviewTestData.issue;
import static de.vera.next.mandate.internal.review.ReviewTestData.position;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.ReviewCandidate;
import de.vera.next.organisation.SumReviewRule;
import de.vera.next.reference.GrainPriceIssue;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** When a mandate is due for a review of its insured sums (040 FR-001, FR-002, research R2, R5). */
class DueCheckTest {

  /** Prices that rose by 25 percent between 2023 and 2026. */
  private static final List<GrainPriceIssue> RISEN =
      List.of(issue("2026-10", "2026-11-03", "25"), issue("2023-10", "2023-11-03", "20"));

  /**
   * Fails when a content is decrypted without need (research R5).
   *
   * @return never
   */
  private static MandateContent notRead() {
    throw new AssertionError("decrypted");
  }

  /**
   * The check without prices.
   *
   * @param years the period
   * @param today today
   * @return the check
   */
  private static DueCheck check(int years, String today) {
    return new DueCheck(new SumReviewRule(years, 1, 20), List.of(), LocalDate.parse(today));
  }

  /**
   * The day on which the period ends counts. After a review without a change the hint rests for one
   * year only, whatever the period is.
   *
   * @param closedOn day of the last closing
   * @param reviewedOn day of the last review without a change
   * @param years the period
   * @param today today
   * @param passed the passed years if the mandate is due
   */
  @ParameterizedTest
  @CsvSource({
    "2023-12-01,,3,2026-11-30,",
    "2023-12-01,,3,2026-12-01,3",
    "2024-02-29,,3,2027-02-27,",
    "2024-02-29,,3,2027-02-28,3",
    "2020-01-01,2025-12-01,3,2026-11-30,",
    "2020-01-01,2025-12-01,3,2026-12-01,1",
    "2023-12-01,2020-01-01,3,2026-11-30,",
    "2025-12-01,2025-12-01,3,2026-12-01,",
    "2023-12-01,,2,2025-12-01,2",
    "2023-12-01,,10,2026-12-01,"
  })
  @DisplayName("Frist: Grenztage, Schaltjahr, 1 Jahr nach Zurückstellen, geänderte Frist")
  void period(
      String closedOn,
      @Nullable String reviewedOn,
      int years,
      String today,
      @Nullable Integer passed) {
    ReviewCandidate mandate = candidate(closedOn, reviewedOn, DueCheckTest::notRead);

    assertThat(check(years, today).reasons(mandate))
        .isEqualTo(
            java.util.Optional.ofNullable(passed).map(after -> new ReviewReasons(after, null)));
  }

  /** Without a closed version there are no insured sums to review. */
  @Test
  @DisplayName("ohne abgeschlossene Version nie fällig")
  void withoutClosedVersion() {
    assertThat(check(1, "2099-01-01").reasons(candidate(null, "2020-01-01", DueCheckTest::notRead)))
        .isEmpty();
  }

  /** A terminated or archived mandate is never due and never decrypted. */
  @Test
  @DisplayName("gekündigt oder archiviert nie fällig, nichts entschlüsselt")
  void notRunning() {
    ReviewCandidate ended =
        new ReviewCandidate(
            "m-1",
            1,
            false,
            LocalDate.of(2020, 1, 1),
            null,
            null,
            DueCheckTest::notRead,
            DueCheckTest::notRead);

    assertThat(new DueCheck(new SumReviewRule(3, 1, 20), RISEN, LocalDate.of(2026, 11, 29)))
        .extracting(check -> check.reasons(ended))
        .isEqualTo(java.util.Optional.empty());
  }

  /** Both reasons are named together. */
  @Test
  @DisplayName("Frist und Erntewert zugleich: beide Gründe")
  void bothReasons() {
    DueCheck check = new DueCheck(new SumReviewRule(3, 1, 20), RISEN, LocalDate.of(2026, 11, 29));
    ReviewCandidate mandate =
        candidate("2023-11-10", null, () -> harvest(position(CropType.GRAIN, "1000.00")));

    assertThat(check.reasons(mandate))
        .contains(
            new ReviewReasons(
                3, new HarvestDeviation(25, YearMonth.of(2023, 10), YearMonth.of(2026, 10))));
  }

  /** Below the threshold nothing is decrypted, because no harvest value can reach it. */
  @Test
  @DisplayName("Preise unter der Schwelle: Inhalt wird nicht entschlüsselt")
  void notDecryptedBelowThreshold() {
    DueCheck check = new DueCheck(new SumReviewRule(10, 1, 26), RISEN, LocalDate.of(2026, 11, 29));

    assertThat(check.reasons(candidate("2023-11-10", null, DueCheckTest::notRead))).isEmpty();
  }

  /** A version closed on the day of a review or later replaces it. */
  @Test
  @DisplayName("Tag des Zurückstellens zählt nur bis zum nächsten Abschluss")
  void deferredOn() {
    assertThat(candidate("2023-01-01", "2026-01-01", DueCheckTest::notRead).deferredOn())
        .isEqualTo(LocalDate.of(2026, 1, 1));
    assertThat(candidate("2026-01-01", "2026-01-01", DueCheckTest::notRead).deferredOn()).isNull();
    assertThat(candidate("2026-01-02", "2026-01-01", DueCheckTest::notRead).deferredOn()).isNull();
  }
}
