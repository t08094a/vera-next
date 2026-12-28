package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.PolicyholderChange.Holder;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Who pays the contribution of a mandate whose policyholder changed (042 FR-013, FR-014, FR-017;
 * research R3, R4). The one place that decides it, so that name, address, bank account and mandate
 * reference of a direct debit always belong to the same person (SC-003).
 */
final class PolicyholderChanges {

  /** Utility class. */
  private PolicyholderChanges() {}

  /**
   * Whether a change of the policyholder was closed; then no objection is possible any more (042
   * FR-009).
   *
   * @param content the content
   * @param open the open version, or null
   * @return true from the first closed change
   */
  static boolean anyClosed(MandateContent content, @Nullable OpenVersion open) {
    return content.policyholderChanges().stream().anyMatch(change -> change.closed(open));
  }

  /**
   * The policyholder who pays a fiscal year.
   *
   * @param position the position among the policyholders of the mandate, 1 for the first
   * @param data address and bank account; the name is the one of the version
   * @param firstVersion the first version of this policyholder
   * @param lastVersion the last version of this policyholder, {@link Integer#MAX_VALUE} for the
   *     current one
   */
  record Payer(int position, Holder data, int firstVersion, int lastVersion) {

    /**
     * The reference of the SEPA direct debit mandate; every policyholder signs an own one.
     *
     * @param mandateNumber the mandate number
     * @return the mandate number, from the second policyholder with their position
     */
    String mandateReference(int mandateNumber) {
      return position == 1 ? Integer.toString(mandateNumber) : mandateNumber + "-" + position;
    }

    /**
     * The version whose name counts: the given one if it belongs to this policyholder, else the
     * nearest one that does.
     *
     * @param number the version that applies on the reference day
     * @param latest the last closed version
     * @return the number of a closed version of this policyholder
     */
    int versionOfName(int number, int latest) {
      return Math.clamp(number, firstVersion, Math.min(lastVersion, latest));
    }

    /**
     * Hides all values.
     *
     * @return the position only
     */
    @Override
    public String toString() {
      return "Payer[" + position + "]";
    }
  }

  /**
   * Finds the payer: the policyholder after all closed changes with a transfer until the end of the
   * year. After a termination by the acquirer the previous policyholder keeps paying.
   *
   * @param content the current content
   * @param open the open version, or null
   * @param yearEnd the last day of the fiscal year
   * @param termination the termination that counts, or null
   * @return the payer
   */
  static Payer payer(
      MandateContent content,
      @Nullable OpenVersion open,
      LocalDate yearEnd,
      @Nullable Termination termination) {
    List<PolicyholderChange> changes = content.policyholderChanges();
    boolean acquirerTerminated = termination != null && termination.kind().byAcquirer();
    int firstVersion = 1;
    for (int index = 0; index < changes.size(); index++) {
      PolicyholderChange change = changes.get(index);
      boolean last = index == changes.size() - 1;
      if (!change.closed(open)
          || change.effectiveOn().isAfter(yearEnd)
          || (last && acquirerTerminated)) {
        return new Payer(index + 1, change.previous(), firstVersion, change.versionNumber() - 1);
      }
      firstVersion = change.versionNumber();
    }
    return new Payer(changes.size() + 1, content.holder(), firstVersion, Integer.MAX_VALUE);
  }
}
