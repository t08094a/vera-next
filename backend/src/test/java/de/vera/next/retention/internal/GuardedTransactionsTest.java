package de.vera.next.retention.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mongodb.MongoException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * Transactions of the retention module repeat write conflicts with a concurrent run, also at
 * commit, but nothing else (code review of feature 004: approval and confirmation during a run,
 * transient errors at commit).
 */
class GuardedTransactionsTest {

  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final GuardedTransactions transactions = new GuardedTransactions(manager);
  private final AtomicInteger runs = new AtomicInteger();

  /** Every transaction begins. */
  @BeforeEach
  void begins() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
  }

  /** A write conflict in the step is repeated. */
  @Test
  @DisplayName("Schreibkonflikt im Schritt: wiederholt")
  void repeatsConflictInStep() {
    doNothing().when(manager).commit(any());

    Integer result =
        transactions.execute(() -> {
          if (runs.incrementAndGet() == 1) {
            throw new DataIntegrityViolationException("WriteConflict");
          }
          return 7;
        });

    assertThat(result).isEqualTo(7);
    assertThat(runs).hasValue(2);
  }

  /** A transient error at commit is repeated. */
  @Test
  @DisplayName("vorübergehender Fehler beim Commit: wiederholt")
  void repeatsTransientCommit() {
    MongoException conflict = new MongoException(112, "WriteConflict");
    conflict.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
    doThrow(new TransactionSystemException("commit", conflict))
        .doNothing()
        .when(manager)
        .commit(any());

    transactions.execute(runs::incrementAndGet);

    assertThat(runs).hasValue(2);
  }

  /** Duplicates and other failures at commit are not repeated. */
  @Test
  @DisplayName("Duplikat und andere Fehler beim Commit: nicht wiederholt")
  void otherFailuresNotRepeated() {
    doNothing().when(manager).commit(any());
    assertThatThrownBy(() ->
            transactions.execute(() -> {
              runs.incrementAndGet();
              throw new DuplicateKeyException("exists");
            }))
        .isInstanceOf(DuplicateKeyException.class);
    assertThat(runs).hasValue(1);

    doThrow(new TransactionSystemException("commit", new MongoException(13, "Unauthorized")))
        .when(manager)
        .commit(any());
    assertThatThrownBy(() -> transactions.execute(runs::incrementAndGet))
        .isInstanceOf(TransactionSystemException.class);
    assertThat(runs).hasValue(2);
  }

  /** After the last attempt the conflict is passed on. */
  @Test
  @DisplayName("nach dem letzten Versuch wird der Konflikt weitergegeben")
  void givesUpAfterLastAttempt() {
    doNothing().when(manager).commit(any());

    assertThatThrownBy(() ->
            transactions.execute(() -> {
              runs.incrementAndGet();
              throw new DataIntegrityViolationException("WriteConflict");
            }))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(runs).hasValue(GuardedTransactions.MAX_ATTEMPTS);
  }
}
