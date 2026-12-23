package de.vera.next.trustedperson;

/**
 * Re-encryption of the details of all trusted persons and of the values of their change log with
 * new data keys, for the maintenance tool after a key change (023 FR-011, research R3).
 */
public interface TrustedPersonKeyMaintenance {

  /**
   * Re-encrypts every stored detail with a new data key and checks the result for equality.
   *
   * @return the counts of this run
   */
  Report reencryptAll();

  /**
   * Result of a run.
   *
   * @param reencrypted accounts re-encrypted
   * @param skipped accounts changed during the run; repeat the run for them
   */
  record Report(int reencrypted, int skipped) {}
}
