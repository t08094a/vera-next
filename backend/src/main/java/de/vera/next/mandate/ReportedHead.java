package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.math.BigDecimal;

/**
 * What a list of notices shows of a closed version (046 FR-009). {@link #toString()} names no
 * contents.
 *
 * @param mandateNumber the number of the mandate
 * @param trustedPerson the responsible trusted person of today
 * @param policyholderName the name in this version
 * @param totalSum the total insured sum of this version
 */
public record ReportedHead(
    int mandateNumber, UserId trustedPerson, String policyholderName, BigDecimal totalSum) {

  @Override
  public String toString() {
    return "ReportedHead[redacted]";
  }
}
