package de.vera.next.catalog.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Runs a change of the catalog: counts it against the daily limit, stores it with its history entry
 * and its security event in one transaction, or stores nothing (037 FR-014, FR-019).
 */
@Component
class CatalogTransactions {

  private final TransactionTemplate transactions;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;

  /**
   * Creates the component.
   *
   * @param transactionManager transactions of MongoDB
   * @param limiter the daily limit
   * @param events the security events
   */
  CatalogTransactions(
      PlatformTransactionManager transactionManager,
      UsageLimiter limiter,
      SecurityEventLog events) {
    this.transactions = new TransactionTemplate(transactionManager);
    this.limiter = limiter;
    this.events = events;
  }

  /** One change of the catalog inside a transaction. */
  @FunctionalInterface
  interface Change {

    /**
     * Writes the templates and the history entry.
     *
     * @return the ID of the history entry
     */
    String write();
  }

  /**
   * Runs a change; repeats it after a write conflict with a concurrent one.
   *
   * @param author the administrator
   * @param now time of the change
   * @param details plain details of the security event, never titles
   * @param change the change
   */
  void run(Author author, Instant now, Map<String, String> details, Change change) {
    TransactionRetries.run(() ->
        transactions.executeWithoutResult(status -> {
          limiter.consume(author.id(), UsageKind.TEMPLATE_CHANGE);
          events.recordInTransaction(changed(author, now, details, change.write()));
        }));
  }

  /**
   * Records a further change made in the same transaction as {@link #run}, for example a template
   * created for an assignment (048 FR-022).
   *
   * @param author who changes the catalog
   * @param now time of the change
   * @param details plain details of the security event, never titles
   * @param entry the ID of the history entry
   */
  void alsoRecord(Author author, Instant now, Map<String, String> details, String entry) {
    events.recordInTransaction(changed(author, now, details, entry));
  }

  /**
   * The security event of a change.
   *
   * @param author the administrator
   * @param now time of the change
   * @param details plain details
   * @param entry the ID of the history entry
   * @return the event
   */
  private static SecurityEvent changed(
      Author author, Instant now, Map<String, String> details, String entry) {
    return event(
        author, now, SecurityEventType.POSITION_TEMPLATES_CHANGED, details, List.of(entry));
  }

  /**
   * A security event of the current request.
   *
   * @param author who acts
   * @param now the time
   * @param type what is done
   * @param details plain details, never titles
   * @param subjects the affected IDs
   * @return the event
   */
  static SecurityEvent event(
      Author author,
      Instant now,
      SecurityEventType type,
      Map<String, String> details,
      List<String> subjects) {
    return new SecurityEvent(
        now,
        type,
        author.id(),
        sourceAddress(),
        CorrelationIds.current(),
        subjects,
        null,
        details,
        null);
  }

  /**
   * The client address of the current request.
   *
   * @return the address, or {@code null} outside a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}
