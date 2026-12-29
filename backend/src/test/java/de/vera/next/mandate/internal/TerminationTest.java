package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reading of stored terminations (042 FR-012). */
class TerminationTest {

  /** The former termination for death had no legal basis and counts as ordinary. */
  @Test
  @DisplayName("gespeicherte Kündigung wegen Todesfalls gilt als reguläre mit ihrem Vertragsende")
  void formerDeath() {
    Document stored =
        new Document("kind", "DEATH")
            .append("endsOn", "2026-12-31")
            .append("receivedOn", "2026-11-15");

    assertThat(Termination.read(stored))
        .isEqualTo(
            new Termination(
                Termination.Kind.ORDINARY, LocalDate.of(2026, 12, 31), LocalDate.of(2026, 11, 15)));
  }

  /** A termination by the acquirer keeps the change it rests on (042 FR-016). */
  @Test
  @DisplayName("Bezug auf den Wechsel übersteht Speichern und Lesen")
  void changeVersion() {
    LocalDate receivedOn = LocalDate.of(2026, 11, 15);
    Termination termination =
        new Termination(Termination.Kind.ACQUIRER_IMMEDIATE, receivedOn, receivedOn).restingOn(2);

    assertThat(Termination.read(termination.toBson())).isEqualTo(termination);
  }
}
