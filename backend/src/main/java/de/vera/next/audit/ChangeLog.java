package de.vera.next.audit;

/**
 * Change log of all business changes (FR-033 to FR-036).
 *
 * <p>Entries are written in the transaction of the business change; if writing fails, the change is
 * rolled back too (FR-034). The application can only add and read entries (research R9).
 */
public interface ChangeLog {

  /**
   * Adds an entry. Values are encrypted with the data key of the record.
   *
   * @param record the entry
   * @throws org.springframework.transaction.IllegalTransactionStateException if no transaction is
   *     active
   */
  void record(ChangeRecord record);
}
