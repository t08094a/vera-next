package de.vera.next.mandate;

/**
 * Re-encryption of all mandates after a compromised key (FR-046; research R7, R20), used only by
 * the maintenance tool with its own database role, never over HTTP.
 *
 * <p>Before the run the operator adds a new primary key to the keyset of the organisation; the
 * compromised one stays only to read the old data. The run gives every mandate a new data key
 * wrapped with the new primary key and encrypts its content and the values of its change log
 * entries again. Contents are checked for equality; nothing is changed in content. Afterwards the
 * operator removes the compromised key from the keyset.
 */
public interface MandateKeyMaintenance {

  /**
   * Re-encrypts every mandate that is not deleted, each in its own transaction.
   *
   * @return the numbers of the run
   */
  Report reencryptAll();

  /**
   * Numbers of a run.
   *
   * @param mandates mandates re-encrypted
   * @param changeLogEntries change log entries re-encrypted
   * @param drafts drafts of the mandate forms re-encrypted (025 FR-015)
   * @param skipped mandates and drafts changed during the run and to be repeated
   */
  record Report(int mandates, int changeLogEntries, int drafts, int skipped) {}
}
