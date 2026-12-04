package de.vera.next.audit;

/**
 * Log of security events (FR-037, FR-045).
 *
 * <p>Each event is written on its own, outside any business transaction, so rejections and failures
 * stay recorded when the business change is rolled back. It is also written as a structured log
 * line for the separate log system (FR-061, research R17).
 */
public interface SecurityEventLog {

  /**
   * Records an event.
   *
   * @param event the event
   * @throws SecurityEventNotRecordedException if the event could not be stored; callers decide
   *     whether to refuse the action (for example a successful login, FR-037)
   */
  void record(SecurityEvent event);

  /**
   * Records an event as part of the running transaction: it is stored only if the transaction
   * commits, so a change and its event are kept or rolled back together (002 FR-021). The log line
   * is written after the commit.
   *
   * @param event the event
   * @throws SecurityEventNotRecordedException if the event could not be stored; the transaction is
   *     then rolled back
   * @throws org.springframework.transaction.IllegalTransactionStateException if no transaction runs
   */
  void recordInTransaction(SecurityEvent event);
}
