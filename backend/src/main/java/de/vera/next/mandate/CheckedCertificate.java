package de.vera.next.mandate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * The main data of a closed version whose check code is genuine, to be compared with the printed
 * certificate (047 FR-009, FR-010). {@link #toString()} names no contents.
 *
 * @param mandateId the mandate, only for the security event
 * @param mandateNumber the mandate number
 * @param versionNumber the number of the version
 * @param policyholderName the name in this version
 * @param totalSum the total insured sum of this version
 * @param positionCount the number of its positions
 * @param validFrom from when it applies
 * @param closedAt when it was closed
 * @param currentVersion the newest version that counts, or {@code null} if none does
 * @param liftedAt when this version was lifted (045), or {@code null}
 * @param contractEndsOn the end of the contract after a termination, or {@code null}
 */
public record CheckedCertificate(
    String mandateId,
    int mandateNumber,
    int versionNumber,
    String policyholderName,
    BigDecimal totalSum,
    int positionCount,
    LocalDate validFrom,
    Instant closedAt,
    @Nullable Integer currentVersion,
    @Nullable Instant liftedAt,
    @Nullable LocalDate contractEndsOn) {

  @Override
  public String toString() {
    return "CheckedCertificate[redacted]";
  }
}
