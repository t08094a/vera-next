package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.OpenVersion;
import de.vera.next.mandate.internal.PolicyholderChange;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A change of the policyholder (contracts/openapi.yaml: PolicyholderChange). Of the previous
 * policyholder only the name and whether a direct debit mandate is stored are answered, not
 * address, contact or bank account (042 plan T-W3).
 *
 * @param versionNumber the version it belongs to
 * @param reason transfer of the farm or succession
 * @param effectiveOn the day of the transfer or of the death
 * @param knownOn the day the acquirer learned of the insurance
 * @param closed whether the version is closed; until then the previous policyholder counts
 * @param documentsHandedOverOn the handover to the new policyholder, set by the closing
 * @param previousPolicyholder the name of the previous policyholder
 * @param previousDirectDebit whether a direct debit mandate of the previous one is stored
 */
public record PolicyholderChangeResponse(
    int versionNumber,
    String reason,
    LocalDate effectiveOn,
    @Nullable LocalDate knownOn,
    boolean closed,
    @Nullable LocalDate documentsHandedOverOn,
    String previousPolicyholder,
    boolean previousDirectDebit) {

  /**
   * Converts the changes of a mandate.
   *
   * @param view the mandate
   * @return the answers, oldest first
   */
  static List<PolicyholderChangeResponse> of(MandateView view) {
    OpenVersion open = view.document().openVersion();
    return view.stored().content().policyholderChanges().stream()
        .map(change -> of(change, open))
        .toList();
  }

  /**
   * Converts one change.
   *
   * @param change the change
   * @param open the open version, or null
   * @return the answer
   */
  private static PolicyholderChangeResponse of(
      PolicyholderChange change, @Nullable OpenVersion open) {
    return new PolicyholderChangeResponse(
        change.versionNumber(),
        change.reason().name(),
        change.effectiveOn(),
        change.knownOn(),
        change.closed(open),
        change.documentsHandedOverOn(),
        change.previous().policyholder().displayName(),
        change.previous().directDebit());
  }

  /**
   * Names the change without personal values.
   *
   * @return the version only
   */
  @Override
  public String toString() {
    return "PolicyholderChangeResponse[version=" + versionNumber + "]";
  }
}
