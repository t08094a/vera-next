package de.vera.next.contribution.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Yearly contribution of a mandate (009 FR-015; research R4).
 *
 * <p>The total insured sum is rounded up to full thousand euros and multiplied by the premium rate
 * in per mille. The result is rounded half up to cents. Only integer arithmetic is used.
 */
public final class ContributionAmount {

  /** One thousand euros. */
  private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

  /** Tenths of a cent per cent. */
  private static final long TENTHS = 10;

  /** Half a cent in tenths. */
  private static final long HALF = 5;

  /** Utility class. */
  private ContributionAmount() {}

  /**
   * Computes the contribution.
   *
   * @param totalInsuredSum the total insured sum in euros, not negative
   * @param rateMilli the premium rate in thousandths of a per mille, e.g. 600 for 0.6 ‰
   * @return the contribution in cents
   */
  public static long cents(BigDecimal totalInsuredSum, int rateMilli) {
    if (totalInsuredSum.signum() < 0 || rateMilli < 0) {
      throw new IllegalArgumentException("negative sum or rate");
    }
    long thousands = totalInsuredSum.divide(THOUSAND, 0, RoundingMode.CEILING).longValueExact();
    long tenthCents = Math.multiplyExact(thousands, (long) rateMilli);
    return tenthCents / TENTHS + (tenthCents % TENTHS >= HALF ? 1 : 0);
  }

  /**
   * Formats cents as euro amount with two decimals and a dot, as in the file.
   *
   * @param cents the amount in cents
   * @return for example {@code "74.40"}
   */
  public static String plain(long cents) {
    return BigDecimal.valueOf(cents, 2).toPlainString();
  }
}
