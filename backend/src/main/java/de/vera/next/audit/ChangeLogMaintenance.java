package de.vera.next.audit;

import de.vera.next.protection.WrappedDataKey;

/**
 * Re-encryption of the values of the change log after a compromised key (FR-046; research R7), used
 * only by the maintenance tool with its own database role.
 *
 * <p>The entries themselves stay; only the encrypted values are replaced by the same values under a
 * new data key. Each entry is checked for equality before it is replaced.
 */
public interface ChangeLogMaintenance {

  /**
   * Re-encrypts the values of all entries of one subject; runs inside the transaction of the caller
   * (MANDATORY).
   *
   * @param subjectId the mandate ID
   * @param from the data key the values are encrypted with
   * @param to the new data key
   * @return the number of re-encrypted entries
   * @throws IllegalStateException if a value differs after re-encryption
   */
  int reencryptValues(String subjectId, WrappedDataKey from, WrappedDataKey to);
}
