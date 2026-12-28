package de.vera.next.retention.internal;

import de.vera.next.shared.TransactionRetries;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transactions of the retention module that touch the guard (research R5a). Two of them conflict on
 * purpose; the loser is repeated with a growing random pause and then reads the new state. A
 * conflict reported only at commit is repeated as well, if MongoDB labels it as transient. A
 * duplicate key is never repeated.
 */
public final class GuardedTransactions {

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
    return TransactionRetries.run(() -> template.execute(status -> step.get()));
  }
}
