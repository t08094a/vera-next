package de.vera.next.audit;

/**
 * Retention of the change log (spec 004 FR-003, FR-006, FR-012; contracts/modules.md), used only by
 * the module {@code mandate} on behalf of the retention run, with the database role {@code
 * veraRetention}. Runs inside the transaction of the caller (MANDATORY).
 */
public interface ChangeLogRetention {

  /**
   * Removes all entries of a subject, as part of the complete deletion of a mandate or of the
   * residue of an erroneous or objected mandate.
   *
   * @param subjectId the mandate ID
   * @return the number of removed entries
   */
  int removeAll(String subjectId);
}
