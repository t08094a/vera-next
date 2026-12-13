package de.vera.next.audit;

import de.vera.next.protection.WrappedDataKey;
import java.util.function.Predicate;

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

  /**
   * Removes the changes of the given fields from the values of all entries of a subject and
   * encrypts the rest again with the same key, checked for equality; an entry without remaining
   * change loses its values. Actor, time, action and field names stay (FR-003, 001 FR-067).
   *
   * @param subjectId the mandate ID
   * @param fields tells the field paths without retention duty; a predicate, because positions have
   *     field paths with their ID (spec 010 FR-031)
   * @param key the data key of the mandate
   * @return the number of changed entries
   */
  int stripValues(String subjectId, Predicate<String> fields, WrappedDataKey key);
}
