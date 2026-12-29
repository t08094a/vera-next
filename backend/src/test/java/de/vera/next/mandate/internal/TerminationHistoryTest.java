package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.LetterReference.MediaType;
import de.vera.next.mandate.internal.PastTermination.End;
import de.vera.next.mandate.internal.Termination.Kind;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Current and past terminations of a mandate (030 tasks.md T005, data-model.md). */
class TerminationHistoryTest {

  private static final LocalDate RECEIVED = LocalDate.of(2026, 3, 10);
  private static final LocalDate REVOKED = LocalDate.of(2026, 5, 2);
  private static final LocalDate ENDS = LocalDate.of(2026, 12, 31);
  private static final Instant STORED = Instant.parse("2026-03-11T08:00:00Z");
  private static final Termination ORDINARY = new Termination(Kind.ORDINARY, ENDS, RECEIVED);
  private static final Termination EXCLUSION =
      new Termination(Kind.NON_PAYMENT, LocalDate.of(2026, 6, 1), null);

  /**
   * A reference to a letter.
   *
   * @param letter the letter repeated as ID
   * @return the reference
   */
  private static LetterReference letter(String letter) {
    return new LetterReference(letter.repeat(22), MediaType.PDF, 1000, STORED, false);
  }

  /** Every state survives storing and reading, with and without letters. */
  @Test
  @DisplayName("Speichern und Lesen mit und ohne Verlauf und Schreiben")
  void roundTrip() {
    Termination withLetter = ORDINARY.withLetter(letter("a"));
    PastTermination revoked =
        new PastTermination(withLetter, End.REVOKED, REVOKED, letter("b").asAddedToArchived());
    PastTermination excluded = new PastTermination(ORDINARY, End.EXCLUDED, null, null);

    assertThat(Termination.fromBson(withLetter.toBson())).isEqualTo(withLetter);
    assertThat(Termination.fromBson(ORDINARY.toBson())).isEqualTo(ORDINARY);
    assertThat(PastTermination.fromBson(revoked.toBson())).isEqualTo(revoked);
    assertThat(PastTermination.fromBson(excluded.toBson())).isEqualTo(excluded);
  }

  /** Documents from before this feature stay readable; new fields are missing without values. */
  @Test
  @DisplayName("bestehende Kündigung ohne neue Felder bleibt lesbar, leere Felder fehlen")
  void existingDocuments() {
    Document before =
        new Document("kind", "ORDINARY")
            .append("endsOn", "2026-12-31")
            .append("receivedOn", "2026-03-10");

    assertThat(Termination.fromBson(before)).isEqualTo(ORDINARY);
    assertThat(ORDINARY.toBson()).isEqualTo(before);
    assertThat(letter("a").toBson()).doesNotContainKey("addedToArchived");
  }

  /** The rules of the data model hold for every entity. */
  @Test
  @DisplayName("Regeln der Entitäten: Ausschluss ohne Schreiben, Termin genau bei Rücknahme")
  void entityRules() {
    LetterReference letter = letter("a");
    List<org.assertj.core.api.ThrowableAssert.ThrowingCallable> invalid =
        List.of(
            () -> EXCLUSION.withLetter(letter),
            () -> new PastTermination(EXCLUSION, End.REVOKED, REVOKED, null),
            () -> new PastTermination(ORDINARY, End.REVOKED, null, null),
            () -> new PastTermination(ORDINARY, End.EXCLUDED, REVOKED, null),
            () -> new PastTermination(ORDINARY, End.EXCLUDED, null, letter));

    assertThat(invalid)
        .allSatisfy(
            creation -> assertThatThrownBy(creation).isInstanceOf(IllegalArgumentException.class));
  }

  /**
   * Sizes outside 1 byte to 10 MB are no letter.
   *
   * @param bytes the size
   */
  @ParameterizedTest
  @ValueSource(ints = {0, -1, 10 * 1024 * 1024 + 1})
  @DisplayName("Größe eines Schreibens nur 1 Byte bis 10 MB")
  void letterSize(int bytes) {
    assertThatThrownBy(
            () -> new LetterReference("a".repeat(22), MediaType.JPEG, bytes, STORED, false))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** A malformed ID is never stored. */
  @Test
  @DisplayName("Kennung eines Schreibens nur mit 128 Bit in Base64url")
  void letterId() {
    assertThatThrownBy(() -> new LetterReference("../x", MediaType.PDF, 1, STORED, false))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** Terminations are numbered by their place from 1; the current one has the next number. */
  @Test
  @DisplayName("laufende Nummern ab 1, die geltende Kündigung hat die nächste")
  void numbers() {
    TerminationHistory history =
        TerminationHistory.EMPTY
            .terminated(ORDINARY)
            .revoked(REVOKED)
            .terminated(ORDINARY)
            .terminated(EXCLUSION);

    assertThat(history.past())
        .extracting(PastTermination::end)
        .containsExactly(End.REVOKED, End.EXCLUDED);
    assertThat(history.past())
        .extracting(PastTermination::revokedOn)
        .containsExactly(REVOKED, null);
    assertThat(history.current()).isEqualTo(EXCLUSION);
    assertThat(history.currentNumber()).isEqualTo(3);
  }

  /** A revoked termination keeps its letter and returns with it. */
  @Test
  @DisplayName("Rücknahme und ihre Aufhebung: Kündigung gilt wieder mit ihrem Schreiben")
  void revocationAndUndo() {
    Termination withLetter = ORDINARY.withLetter(letter("a"));
    TerminationHistory revoked = TerminationHistory.EMPTY.terminated(withLetter).revoked(REVOKED);
    TerminationHistory withRevocationLetter =
        revoked.withLetter(1, LetterKind.REVOCATION, letter("b"));

    assertThat(revoked.current()).isNull();
    assertThat(withRevocationLetter.letterIds())
        .containsExactlyInAnyOrder("a".repeat(22), "b".repeat(22));
    assertThat(withRevocationLetter.undoableRevocation())
        .isEqualTo(withRevocationLetter.past().get(0));
    TerminationHistory undone = withRevocationLetter.withoutLastRevocation();
    assertThat(undone.current()).isEqualTo(withLetter);
    assertThat(undone.past()).isEmpty();
    assertThat(undone.letterIds()).containsExactly("a".repeat(22));
    assertThat(undone.withoutCurrent()).isEqualTo(TerminationHistory.EMPTY);
  }

  /** The number of the version of 0,00 € survives storing and every copy (045 data-model.md). */
  @Test
  @DisplayName("045: Nummer der 0-€-Version bleibt beim Speichern und bei jeder Kopie")
  void zeroVersion() {
    Termination zeroed = ORDINARY.withZeroVersion(4);

    assertThat(ORDINARY.zeroVersion()).isNull();
    assertThat(ORDINARY.toBson()).doesNotContainKey("zeroVersion");
    assertThat(zeroed.zeroVersion()).isEqualTo(4);
    assertThat(Termination.fromBson(zeroed.toBson())).isEqualTo(zeroed);
    assertThat(zeroed.withLetter(letter("a")).zeroVersion()).isEqualTo(4);
    assertThat(zeroed.restingOn(2).zeroVersion()).isEqualTo(4);
    assertThat(zeroed.withZeroVersion(null)).isEqualTo(ORDINARY);
  }

  /** An exclusion keeps the mandate at 0,00 €; a new termination starts without a version. */
  @Test
  @DisplayName(
      "045: Ausschluss übernimmt die 0-€-Version, eine neue Kündigung nach Rücknahme nicht")
  void zeroVersionPassesToExclusion() {
    TerminationHistory zeroed = TerminationHistory.EMPTY.terminated(ORDINARY.withZeroVersion(4));

    assertThat(zeroed.terminated(EXCLUSION).current()).isEqualTo(EXCLUSION.withZeroVersion(4));
    assertThat(TerminationHistory.EMPTY.terminated(ORDINARY).terminated(EXCLUSION).current())
        .isEqualTo(EXCLUSION);
    TerminationHistory revoked = zeroed.revoked(REVOKED);
    assertThat(revoked.past().getLast().termination().zeroVersion()).isEqualTo(4);
    assertThat(revoked.terminated(ORDINARY).current()).isEqualTo(ORDINARY);
    assertThat(revoked.withoutLastRevocation().current()).isEqualTo(ORDINARY.withZeroVersion(4));
  }

  /** Only the last revocation can be undone, and only without a later termination. */
  @Test
  @DisplayName("Aufhebung nur für die letzte Rücknahme ohne neue Kündigung und nie nach Ausschluss")
  void undoableOnlyAtTheEnd() {
    TerminationHistory revoked = TerminationHistory.EMPTY.terminated(ORDINARY).revoked(REVOKED);
    TerminationHistory excluded =
        TerminationHistory.EMPTY.terminated(ORDINARY).terminated(EXCLUSION);

    assertThat(TerminationHistory.EMPTY.undoableRevocation()).isNull();
    assertThat(revoked.terminated(ORDINARY).undoableRevocation()).isNull();
    assertThat(excluded.undoableRevocation()).isNull();
    assertThatThrownBy(() -> excluded.withoutLastRevocation())
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> revoked.revoked(REVOKED)).isInstanceOf(IllegalStateException.class);
  }

  /** Letters have a place only at terminations and revocations that exist. */
  @Test
  @DisplayName("Platz für Schreiben: vorhandene Kündigung und Rücknahme, nie beim Ausschluss")
  void letterPlaces() {
    TerminationHistory history =
        TerminationHistory.EMPTY
            .terminated(ORDINARY)
            .revoked(REVOKED)
            .terminated(ORDINARY)
            .terminated(EXCLUSION);

    assertThat(history.exists(0)).isFalse();
    assertThat(history.exists(3)).isTrue();
    assertThat(history.exists(4)).isFalse();
    assertThat(history.hasPlace(1, LetterKind.TERMINATION)).isTrue();
    assertThat(history.hasPlace(1, LetterKind.REVOCATION)).isTrue();
    assertThat(history.hasPlace(2, LetterKind.TERMINATION)).isTrue();
    assertThat(history.hasPlace(2, LetterKind.REVOCATION)).isFalse();
    assertThat(history.hasPlace(3, LetterKind.TERMINATION)).isFalse();
    assertThat(history.hasPlace(3, LetterKind.REVOCATION)).isFalse();
    TerminationHistory stored = history.withLetter(2, LetterKind.TERMINATION, letter("c"));
    assertThat(stored.letter(2, LetterKind.TERMINATION)).isEqualTo(letter("c"));
    assertThat(stored.letterDate(1, LetterKind.TERMINATION)).isEqualTo(RECEIVED);
    assertThat(stored.letterDate(1, LetterKind.REVOCATION)).isEqualTo(REVOKED);
    assertThat(stored.withLetter(2, LetterKind.TERMINATION, null)).isEqualTo(history);
    assertThatThrownBy(() -> history.withLetter(3, LetterKind.TERMINATION, letter("d")))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
