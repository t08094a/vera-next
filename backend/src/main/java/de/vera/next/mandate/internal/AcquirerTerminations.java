package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.PolicyholderChange.Reason;
import de.vera.next.organisation.AcquirerTerminationRules;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The period in which the acquirer of a farm can terminate the insurance extraordinarily (042
 * FR-011, FR-018; § 96 Abs. 2 VVG). Only the last change of the policyholder counts, even while its
 * version is open; after a succession there is none.
 */
@Component
public class AcquirerTerminations {

  private final AcquirerTerminationRules rules;
  private final ContentProtection protection;

  /**
   * Creates the component.
   *
   * @param rules the length of the period set by administrators
   * @param protection the encryption
   */
  AcquirerTerminations(AcquirerTerminationRules rules, ContentProtection protection) {
    this.rules = rules;
    this.protection = protection;
  }

  /**
   * The days on which a termination by the acquirer can be received, both included.
   *
   * @param from the day of the transfer
   * @param until the last day of the period
   * @param changeVersion the version of the change of the policyholder
   */
  public record Period(LocalDate from, LocalDate until, int changeVersion) {

    /**
     * Whether a day is in the period.
     *
     * @param day the day
     * @return true from the first to the last day
     */
    boolean contains(LocalDate day) {
      return !day.isBefore(from) && !day.isAfter(until);
    }
  }

  /**
   * The period of a mandate.
   *
   * @param content the content of the mandate
   * @return the period, or null if the last change was no transfer of the farm
   */
  public @Nullable Period period(MandateContent content) {
    PolicyholderChange change = content.lastPolicyholderChange();
    if (change == null || change.reason() != Reason.FARM_TRANSFER) {
      return null;
    }
    LocalDate start = change.periodStart();
    // The same day of the month, else the last day of a shorter month (§ 188 Abs. 2, 3 BGB).
    return new Period(
        change.effectiveOn(), start.plusMonths(rules.months(start)), change.versionNumber());
  }

  /**
   * The period of a stored mandate, decrypted only if the kind needs it.
   *
   * @param mandate the stored mandate
   * @param kind the kind of termination
   * @return the period, or null for another kind or without transfer of the farm
   */
  @Nullable Period periodFor(MandateDocument mandate, Termination.Kind kind) {
    return kind.byAcquirer() ? period(protection.decrypt(mandate).content()) : null;
  }

  /**
   * Whether a termination can still rest on the last change; since the termination was revoked, the
   * change may have been withdrawn or replaced, or another acquirer may have followed (042 FR-016).
   *
   * @param content the content of the mandate
   * @param termination the termination
   * @return true for other kinds, and for the same change with the receipt within its period
   */
  public boolean stillFounded(MandateContent content, Termination termination) {
    if (!termination.kind().byAcquirer()) {
      return true;
    }
    Period period = period(content);
    LocalDate receivedOn = termination.receivedOn();
    Integer changeVersion = termination.changeVersion();
    return period != null
        && receivedOn != null
        && changeVersion != null
        && changeVersion == period.changeVersion()
        && period.contains(receivedOn);
  }

  /**
   * Whether the termination that counts was given by the acquirer; then the last change is fixed
   * (042 FR-016).
   *
   * @param mandate the stored mandate
   * @return true for a termination by the acquirer
   */
  static boolean terminated(MandateDocument mandate) {
    Termination termination = mandate.termination();
    return termination != null && termination.kind().byAcquirer();
  }
}
