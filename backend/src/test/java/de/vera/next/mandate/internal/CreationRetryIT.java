package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import de.vera.next.mandate.MandateIntegrationTest;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * A creation repeated after a transient conflict keeps its mandate number (FR-020; code review of
 * 2026-12-01).
 */
class CreationRetryIT extends MandateIntegrationTest {

  @MockitoSpyBean private MandateRepository mandates;

  /** The aborted transaction stored nothing, so the repetition uses the same number. */
  @Test
  @DisplayName("Wiederholung nach vorübergehendem Konflikt verbraucht keine weitere Nummer")
  void retryKeepsNumber() throws Exception {
    TrustedPerson a = loggedIn();
    int first = number(createMandate(a));
    doThrow(new TransientDataAccessResourceException("write conflict"))
        .doCallRealMethod()
        .when(mandates)
        .insert(any());

    int second = number(createMandate(a));

    assertThat(second).isEqualTo(first + 1);
  }

  /** A number that turned out to be taken is not tried again; the next attempt draws a new one. */
  @Test
  @DisplayName("bereits vergebene Nummer: nächster Versuch mit neuer Nummer")
  void takenNumberIsReplaced() throws Exception {
    TrustedPerson a = loggedIn();
    int first = number(createMandate(a));
    doThrow(new DuplicateKeyException("mandateNumber"))
        .doCallRealMethod()
        .when(mandates)
        .insert(any());

    int second = number(createMandate(a));

    assertThat(second).isEqualTo(first + 2);
  }

  /**
   * The stored number of a mandate.
   *
   * @param id the mandate
   * @return the number
   */
  private int number(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return mandate.getInteger("mandateNumber");
  }
}
