package de.vera.next.question;

/**
 * Re-encryption of all questions to the office with new data keys, for the maintenance tool after a
 * key change (050 FR-017).
 */
public interface QuestionKeyMaintenance {

  /**
   * Re-encrypts subject and texts of every question and checks the result for equality.
   *
   * @return the counts of this run
   */
  Report reencryptAll();

  /**
   * Result of a run.
   *
   * @param reencrypted questions re-encrypted
   * @param skipped questions changed during the run or unreadable; repeat the run for them
   */
  record Report(int reencrypted, int skipped) {}
}
