package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.VeraApplication;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.MongoTestSupport;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Guard document and indexes of the retention module in the web application (tasks.md T013, T014;
 * research R5a).
 */
@SpringBootTest(classes = VeraApplication.class)
@Import(IdentityTestSupport.class)
class HoldGuardIT {

  @Autowired private HoldGuard guard;
  @Autowired private MongoTemplate mongo;
  @Autowired private TransactionTemplate transactions;

  /**
   * Connects as the application user.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** Removes holds of earlier tests. */
  @BeforeEach
  void noHolds() {
    try (var admin = MongoTestSupport.openAdministratorClient()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("deletion_holds")
          .deleteMany(new Document());
    }
  }

  /** Wächter wird in der Transaktion erhöht, außerhalb abgewiesen. */
  @Test
  @DisplayName("Wächter wird in der Transaktion erhöht, außerhalb abgewiesen")
  void touchNeedsTransaction() {
    long before = sequence();

    transactions.executeWithoutResult(status -> guard.touch());

    assertThat(sequence()).isEqualTo(before + 1);
    assertThatThrownBy(guard::touch).isInstanceOf(IllegalTransactionStateException.class);
  }

  /** Sperre für die Nummer oder die Instanz wirkt, andere Nummern nicht. */
  @Test
  @DisplayName("Sperre für die Nummer oder die Instanz wirkt, andere Nummern nicht")
  void heldByNumberOrInstance() {
    mongo.insert(new Document("_id", "M-12345"), "deletion_holds");

    assertThat(held(12345)).isTrue();
    assertThat(held(12346)).isFalse();

    mongo.insert(new Document("_id", "INSTANCE"), "deletion_holds");
    assertThat(held(12346)).isTrue();
  }

  /** Index der Läufe besteht; Löschnachweise sind für die Anwendung unzugänglich. */
  @Test
  @DisplayName("Index der Läufe besteht; Löschnachweise sind für die Anwendung unzugänglich")
  void indexes() {
    List<Document> keys =
        mongo.getCollection("retention_runs").listIndexes().into(new ArrayList<>()).stream()
            .map(index -> index.get("key", Document.class))
            .toList();
    assertThat(keys).contains(new Document("startedAt", -1));
  }

  /**
   * Asks the guard in a transaction.
   *
   * @param mandateNumber the mandate number
   * @return whether held
   */
  private boolean held(int mandateNumber) {
    return Boolean.TRUE.equals(transactions.execute(status -> guard.held(mandateNumber)));
  }

  /**
   * Reads the guard sequence.
   *
   * @return the sequence
   */
  private long sequence() {
    Document guardDocument = mongo.findById("guard", Document.class, "retention_state");
    assertThat(guardDocument).isNotNull();
    return guardDocument.get("seq", Number.class).longValue();
  }
}
