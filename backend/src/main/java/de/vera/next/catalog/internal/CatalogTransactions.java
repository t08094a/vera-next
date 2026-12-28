package de.vera.next.catalog.internal;

import com.mongodb.MongoException;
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
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Runs a change of the catalog: counts it against the daily limit, stores it with its history entry
 * and its security event in one transaction, or stores nothing (037 FR-014, FR-019).
 */
@Component
class CatalogTransactions {

  /** Most attempts of a transaction after write conflicts. */
  private static final int MAX_ATTEMPTS = 5;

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
    for (int attempt = 1; ; attempt++) {
      try {
        transactions.executeWithoutResult(status -> {
          limiter.consume(author.id(), UsageKind.TEMPLATE_CHANGE);
          events.recordInTransaction(event(author, now, details, change.write()));
        });
        return;
      } catch (DataAccessException | TransactionException failure) {
        if (attempt >= MAX_ATTEMPTS || !retryable(failure)) {
          throw failure;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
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
  private static SecurityEvent event(
      Author author, Instant now, Map<String, String> details, String entry) {
    return new SecurityEvent(
        now,
        SecurityEventType.POSITION_TEMPLATES_CHANGED,
        author.id(),
        sourceAddress(),
        CorrelationIds.current(),
        List.of(entry),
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

  /**
   * Whether the database asks to repeat the transaction.
   *
   * @param failure the failure
   * @return {@code true} after a write conflict
   */
  private static boolean retryable(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoException mongo
          && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
        return true;
      }
    }
    return false;
  }
}
