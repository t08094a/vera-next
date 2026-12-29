package de.vera.next.mandate.internal.review;

import de.vera.next.reference.Grain;
import de.vera.next.reference.GrainPriceIssue;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * How the prices for grain have changed since a day (040 FR-003, research R4).
 *
 * @param before month of the prices known on that day
 * @param now month of the newest prices
 * @param grainFactor mean of the ratios of the kinds of grain in both issues, for „Getreide“
 * @param feedFactor ratio of the price of feed barley, for „Futterzukauf“
 */
record PriceChange(YearMonth before, YearMonth now, BigDecimal grainFactor, BigDecimal feedFactor) {

  /** Decimal places of a deviation before it is compared, so exactly 20 % is reached. */
  static final int SCALE = 6;

  /**
   * Compares the prices known on a day with the newest ones.
   *
   * @param issues the adopted issues
   * @param day the day of the last review
   * @return the change; empty without prices known on that day or without newer ones
   */
  static Optional<PriceChange> since(List<GrainPriceIssue> issues, LocalDate day) {
    Comparator<GrainPriceIssue> byMonth = Comparator.comparing(GrainPriceIssue::month);
    Optional<GrainPriceIssue> known =
        issues.stream().filter(issue -> !issue.adoptedOn().isAfter(day)).max(byMonth);
    Optional<GrainPriceIssue> newest = issues.stream().max(byMonth);
    if (known.isEmpty() || known.equals(newest)) {
      return Optional.empty();
    }
    return newest.map(latest -> between(known.get(), latest));
  }

  /**
   * Whether the harvest value of any mandate can deviate this much. It is a sum of parts that
   * change by one of the factors or not at all.
   *
   * @param percent the threshold in percent
   * @return true if one of the factors deviates at least by the threshold
   */
  boolean canReach(int percent) {
    return reaches(grainFactor.subtract(BigDecimal.ONE), percent)
        || reaches(feedFactor.subtract(BigDecimal.ONE), percent);
  }

  /**
   * Whether a deviation reaches a threshold, up or down.
   *
   * @param deviation the deviation as fraction, 0.2 for 20 percent
   * @param percent the threshold in percent
   * @return true if it does
   */
  static boolean reaches(BigDecimal deviation, int percent) {
    BigDecimal rounded = deviation.abs().setScale(SCALE, RoundingMode.HALF_UP);
    return rounded.movePointRight(2).compareTo(BigDecimal.valueOf(percent)) >= 0;
  }

  /**
   * Compares two issues.
   *
   * @param before the earlier issue
   * @param now the later issue
   * @return the change
   */
  private static PriceChange between(GrainPriceIssue before, GrainPriceIssue now) {
    List<BigDecimal> ratios =
        before.prices().keySet().stream()
            .flatMap(grain -> ratio(before, now, grain).stream())
            .toList();
    BigDecimal mean =
        ratios.isEmpty()
            ? BigDecimal.ONE
            : ratios.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(ratios.size()), MathContext.DECIMAL64);
    return new PriceChange(
        before.month(),
        now.month(),
        mean,
        ratio(before, now, Grain.FEED_BARLEY).orElse(BigDecimal.ONE));
  }

  /**
   * The ratio of the prices of one kind of grain.
   *
   * @param before the earlier issue
   * @param now the later issue
   * @param grain the kind of grain
   * @return the ratio, empty if one of the issues has no price for it
   */
  private static Optional<BigDecimal> ratio(
      GrainPriceIssue before, GrainPriceIssue now, Grain grain) {
    BigDecimal old = before.prices().get(grain);
    BigDecimal current = now.prices().get(grain);
    if (old == null || current == null || old.signum() <= 0) {
      return Optional.empty();
    }
    return Optional.of(current.divide(old, MathContext.DECIMAL64));
  }
}
