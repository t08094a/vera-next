package de.vera.next.identity.internal.invitation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mongodb.MongoException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * A setup code is stored even if its first transaction loses against the start-up of the web
 * application, which creates collections and indexes at the same time (002 FR-026; found with the
 * end-to-end test of the first setup on an empty instance, 004 tasks.md T074).
 */
class SetupCodeRetryTest {

  private final MongoTemplate mongo = mock(MongoTemplate.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final InvitationRepository repository = new InvitationRepository(mongo, manager);
  private final Invitation code =
      Invitation.open(
          UUID.randomUUID(),
          InvitationKind.SETUP,
          null,
          null,
          Instant.parse("2026-12-08T10:00:00Z"),
          Instant.parse("2026-12-09T10:00:00Z"));

  /** A commit failing with a transient write conflict is repeated. */
  @Test
  @DisplayName("vorübergehender Schreibkonflikt beim Commit: Vorgang wird wiederholt")
  void retriesTransientConflict() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    doThrow(new TransactionSystemException("commit", transient112()))
        .doNothing()
        .when(manager)
        .commit(any());
    AtomicInteger runs = new AtomicInteger();

    repository.replaceSetupCode(code, new byte[] {1}, runs::incrementAndGet);

    assertThat(runs).hasValue(2);
  }

  /** Other failures are not repeated. */
  @Test
  @DisplayName("andere Fehler werden nicht wiederholt")
  void otherFailuresNotRepeated() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    doNothing().when(manager).commit(any());
    AtomicInteger runs = new AtomicInteger();

    assertThatThrownBy(() ->
            repository.replaceSetupCode(
                code,
                new byte[] {1},
                () -> {
                  runs.incrementAndGet();
                  throw new IllegalStateException(
                      "An administrator exists; no setup code is given");
                }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(runs).hasValue(1);
  }

  /**
   * A write conflict as MongoDB reports it, labelled as transient.
   *
   * @return the exception
   */
  private static MongoException transient112() {
    MongoException conflict = new MongoException(112, "Collection namespace is already in use");
    conflict.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
    return conflict;
  }
}
