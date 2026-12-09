package de.vera.next.banking.internal;

import de.vera.next.banking.Bank;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * One version of the bank sort code directory (007 data-model: Fassung).
 *
 * @param validFrom first day of validity
 * @param validUntil last day of validity
 * @param checksum SHA-256 of the source file
 * @param origin where it comes from
 * @param banks the banks by bank code, unmodifiable
 */
public record DirectoryVersion(
    LocalDate validFrom,
    LocalDate validUntil,
    String checksum,
    Origin origin,
    Map<String, Bank> banks) {

  /**
   * Creates the version with an unmodifiable sorted copy of the banks.
   *
   * @param validFrom first day of validity
   * @param validUntil last day of validity
   * @param checksum SHA-256 of the source file
   * @param origin where it comes from
   * @param banks the banks by bank code
   */
  public DirectoryVersion {
    banks = Collections.unmodifiableMap(new TreeMap<>(banks));
  }

  /** Where a version comes from. */
  public enum Origin {
    /** Shipped with VERA. */
    BUNDLED,
    /** Downloaded by VERA from the Bundesbank. */
    DOWNLOADED
  }

  /**
   * Tells whether this version should be used instead of another on a day (research R4): the latest
   * version already valid wins; on equal start the downloaded one.
   *
   * @param other the other version
   * @param today the day
   * @return true if this one is preferred
   */
  boolean preferredOver(DirectoryVersion other, LocalDate today) {
    boolean mine = !validFrom.isAfter(today);
    boolean theirs = !other.validFrom.isAfter(today);
    if (mine != theirs) {
      return mine;
    }
    if (!validFrom.equals(other.validFrom)) {
      return mine ? validFrom.isAfter(other.validFrom) : validFrom.isBefore(other.validFrom);
    }
    return origin == Origin.DOWNLOADED && other.origin == Origin.BUNDLED;
  }
}
