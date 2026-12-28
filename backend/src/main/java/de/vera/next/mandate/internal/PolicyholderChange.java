package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.Address;
import de.vera.next.mandate.internal.MandateContent.BankAccount;
import de.vera.next.mandate.internal.MandateContent.Policyholder;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A change of the policyholder (042 data-model.md: Wechsel), part of the encrypted content of the
 * mandate. It belongs to one version of the insurance certificate and keeps the data of the
 * previous policyholder as they were when it was first saved.
 *
 * @param versionNumber the number of the version it belongs to, from 2
 * @param reason why the insurance passed on
 * @param effectiveOn the day of the transfer or of the death
 * @param knownOn the day the acquirer learned of the insurance, only for a farm transfer
 * @param documentsHandedOverOn the handover to the new policyholder, set by the closing
 * @param previous the data of the previous policyholder
 */
public record PolicyholderChange(
    int versionNumber,
    Reason reason,
    LocalDate effectiveOn,
    @Nullable LocalDate knownOn,
    @Nullable LocalDate documentsHandedOverOn,
    Holder previous) {

  /** Why the insurance passed on (contracts/openapi.yaml: PolicyholderChangeReason). */
  public enum Reason {
    /** Transfer of the farm; the acquirer can terminate extraordinarily (§ 96 Abs. 2 VVG). */
    FARM_TRANSFER,
    /** Succession; the heirs can only terminate ordinarily. */
    INHERITANCE
  }

  /**
   * The first day of the period in which the acquirer can terminate (042 FR-011).
   *
   * @return the day the acquirer learned of the insurance, else the day of the transfer
   */
  public LocalDate periodStart() {
    return knownOn == null ? effectiveOn : knownOn;
  }

  /**
   * Whether its version is closed; until then the previous policyholder counts (042 FR-006).
   *
   * @param open the open version of the mandate, or null
   * @return true if closed
   */
  public boolean closed(@Nullable OpenVersion open) {
    return open == null || open.number() != versionNumber;
  }

  /**
   * The same change with a handover.
   *
   * @param handover the handover to the new policyholder, or null
   * @return the copy
   */
  PolicyholderChange withHandover(@Nullable LocalDate handover) {
    return new PolicyholderChange(versionNumber, reason, effectiveOn, knownOn, handover, previous);
  }

  /**
   * The same change with other data of the previous policyholder.
   *
   * @param holder the data
   * @return the copy
   */
  PolicyholderChange withPrevious(Holder holder) {
    return new PolicyholderChange(
        versionNumber, reason, effectiveOn, knownOn, documentsHandedOverOn, holder);
  }

  /**
   * Hides all values.
   *
   * @return the number of the version only
   */
  @Override
  public String toString() {
    return "PolicyholderChange[version=" + versionNumber + "]";
  }

  /**
   * Everything of a mandate that belongs to the policyholder and changes with them (042 FR-006).
   *
   * @param policyholder name and contact
   * @param address the address
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account, exactly with {@code directDebit}
   */
  public record Holder(
      Policyholder policyholder,
      Address address,
      boolean directDebit,
      @Nullable BankAccount bankAccount) {

    /**
     * Checks the bank account rule (001 FR-070).
     *
     * @throws IllegalArgumentException if bank account and direct debit do not match
     */
    public Holder {
      if (directDebit != (bankAccount != null)) {
        throw new IllegalArgumentException("Bank account exactly with direct debit (FR-070)");
      }
    }

    /**
     * The same person after the revocation of the direct debit authorisation.
     *
     * @return the copy without bank account
     */
    Holder withoutDirectDebit() {
      return new Holder(policyholder, address, false, null);
    }

    /**
     * The same person without contact data (004 FR-003).
     *
     * @return the copy
     */
    Holder withoutContact() {
      return new Holder(policyholder.withContact(null), address, directDebit, bankAccount);
    }

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Holder[redacted]";
    }
  }
}
