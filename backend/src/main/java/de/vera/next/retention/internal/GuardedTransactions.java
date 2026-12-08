package de.vera.next.retention.internal;

import com.mongodb.MongoException;
import de.vera.next.shared.TransactionRetries;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transactions of the retention module that touch the guard (research R5a). Two of them conflict on
 * purpose; the loser is repeated with a growing random pause and then reads the new state. A
 * conflict reported only at commit is repeated as well, if MongoDB labels it as transient. A
 * duplicate key is never repeated.
 */
public final class GuardedTransactions {

  /** Attempts before a conflict is passed on. */
  static final int MAX_ATTEMPTS = 5;

  private final TransactionTemplate template;

  /**
   * Creates the helper.
   *
   * @param transactionManager the MongoDB transaction manager
   */
  public GuardedTransactions(PlatformTransactionManager transactionManager) {
    this.template = new TransactionTemplate(transactionManager);
  }

  /**
   * Runs a step in its own transaction and repeats it after write conflicts.
   *
   * @param <T> the result type
   * @param step the step
   * @return the result of the step
   */
  public <T> @Nullable T execute(Supplier<@Nullable T> step) {
    for (int attempt = 1; ; attempt++) {
      try {
        return template.execute(status -> step.get());
      } catch (DuplicateKeyException duplicate) {
        throw duplicate;
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS) {
          throw conflict;
        }
      } catch (TransactionException failure) {
        if (attempt >= MAX_ATTEMPTS || !transientError(failure)) {
          throw failure;
        }
      }
      TransactionRetries.pauseAfter(attempt);
    }
  }

  /**
   * Tells whether MongoDB labelled a failure as a transient error of the transaction.
   *
   * @param failure the failure
   * @return whether the whole transaction may be repeated
   */
  static boolean transientError(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoException mongo
          && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
        return true;
      }
    }
    return false;
  }
}
