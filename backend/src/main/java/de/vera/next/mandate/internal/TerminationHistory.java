package de.vera.next.mandate.internal;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The current and all earlier terminations of a mandate with the transitions between them (030
 * data-model.md: Regeln). Computes only; checks of time, version and permission are up to the
 * callers.
 *
 * <p>Terminations are numbered by their place from 1; the current one has the number after the last
 * earlier one. Numbers are computed, not stored (030 research R2).
 *
 * @param current the termination that counts, or null
 * @param past the earlier terminations, the oldest first
 */
public record TerminationHistory(@Nullable Termination current, List<PastTermination> past) {

  /** A mandate that was never terminated. */
  static final TerminationHistory EMPTY = new TerminationHistory(null, List.of());

  /**
   * Copies the list.
   *
   * @param current the termination that counts
   * @param past the earlier terminations
   */
  public TerminationHistory {
    past = List.copyOf(past);
  }

  /**
   * The terminations of a mandate.
   *
   * @param mandate the stored mandate
   * @return its terminations
   */
  public static TerminationHistory of(MandateDocument mandate) {
    return new TerminationHistory(mandate.termination(), mandate.pastTerminations());
  }

  /**
   * The number of the current termination, or of the next one.
   *
   * @return the number, from 1
   */
  public int currentNumber() {
    return past.size() + 1;
  }

  /**
   * A new termination; an earlier one still counting is replaced, which only an exclusion does (001
   * FR-069). A mandate set to 0,00 € stays so with the new one (045 data-model.md).
   *
   * @param termination the new termination
   * @return the changed terminations
   */
  TerminationHistory terminated(Termination termination) {
    Termination replaced = current;
    if (replaced == null) {
      return new TerminationHistory(termination, past);
    }
    return new TerminationHistory(
        termination.withZeroVersion(replaced.zeroVersion()),
        with(past, new PastTermination(replaced, PastTermination.End.EXCLUDED, null, null)));
  }

  /**
   * The current termination is revoked and becomes an earlier one with its letter.
   *
   * @param receivedOn receipt of the revocation
   * @return the changed terminations
   * @throws IllegalStateException without a current termination
   */
  TerminationHistory revoked(LocalDate receivedOn) {
    Termination revoked = current;
    if (revoked == null) {
      throw new IllegalStateException("Nothing to revoke");
    }
    return new TerminationHistory(
        null,
        with(past, new PastTermination(revoked, PastTermination.End.REVOKED, receivedOn, null)));
  }

  /**
   * Without the current termination, because it was recorded by mistake (030 FR-006).
   *
   * @return the changed terminations
   */
  TerminationHistory withoutCurrent() {
    return new TerminationHistory(null, past);
  }

  /**
   * The last revocation, if it can be undone: no termination was recorded after it (030 FR-008).
   *
   * @return the earlier termination with its revocation, or null
   */
  public @Nullable PastTermination undoableRevocation() {
    if (current != null || past.isEmpty()) {
      return null;
    }
    PastTermination last = past.getLast();
    return last.end() == PastTermination.End.REVOKED ? last : null;
  }

  /**
   * The last revocation is undone: its termination counts again, with its letter (030 FR-008).
   *
   * @return the changed terminations
   * @throws IllegalStateException if there is none to undo
   */
  TerminationHistory withoutLastRevocation() {
    PastTermination last = undoableRevocation();
    if (last == null) {
      throw new IllegalStateException("No revocation to undo");
    }
    return new TerminationHistory(last.termination(), past.subList(0, past.size() - 1));
  }

  /**
   * The same terminations, the current one without its version of 0,00 €: it stays lifted, so the
   * mandate can be set to 0,00 € again (045 FR-016).
   *
   * @return the changed terminations
   */
  TerminationHistory withoutZeroVersion() {
    Termination counting = current;
    return counting == null ? this : new TerminationHistory(counting.withZeroVersion(null), past);
  }

  /**
   * Whether a termination has this number.
   *
   * @param number the number
   * @return true if it exists
   */
  boolean exists(int number) {
    return number >= 1 && (number <= past.size() || (number == currentNumber() && current != null));
  }

  /**
   * Whether a letter of this kind can belong to a termination: never to an exclusion, and a letter
   * of revocation only to a revoked one (030 FR-010).
   *
   * @param number the number of an existing termination
   * @param kind the kind of letter
   * @return true if there is a place for it
   */
  boolean hasPlace(int number, LetterKind kind) {
    if (number <= past.size()) {
      return kind == LetterKind.TERMINATION
          || past.get(number - 1).end() == PastTermination.End.REVOKED;
    }
    Termination counting = current;
    return kind == LetterKind.TERMINATION
        && counting != null
        && counting.kind() != Termination.Kind.NON_PAYMENT;
  }

  /**
   * A stored letter.
   *
   * @param number the number of an existing termination
   * @param kind the kind of letter
   * @return the reference, or null if none is stored
   */
  @Nullable LetterReference letter(int number, LetterKind kind) {
    if (number <= past.size()) {
      PastTermination earlier = past.get(number - 1);
      return kind == LetterKind.TERMINATION
          ? earlier.termination().letter()
          : earlier.revocationLetter();
    }
    Termination counting = current;
    return kind == LetterKind.TERMINATION && counting != null ? counting.letter() : null;
  }

  /**
   * The receipt a letter proves, for change log and file name.
   *
   * @param number the number of an existing termination
   * @param kind a kind with a place at this termination
   * @return the receipt of the termination or of the revocation
   * @throws IllegalArgumentException without place for such a letter
   */
  LocalDate letterDate(int number, LetterKind kind) {
    LocalDate date = null;
    if (hasPlace(number, kind)) {
      Termination counting = current;
      if (number > past.size()) {
        date = counting == null ? null : counting.receivedOn();
      } else {
        PastTermination earlier = past.get(number - 1);
        date =
            kind == LetterKind.TERMINATION
                ? earlier.termination().receivedOn()
                : earlier.revokedOn();
      }
    }
    if (date == null) {
      throw new IllegalArgumentException("No place for this letter");
    }
    return date;
  }

  /**
   * The same terminations with another letter at one place.
   *
   * @param number the number of an existing termination
   * @param kind the kind of letter
   * @param letter the new reference, or null to remove it
   * @return the changed terminations
   * @throws IllegalArgumentException without place for such a letter
   */
  TerminationHistory withLetter(int number, LetterKind kind, @Nullable LetterReference letter) {
    if (!exists(number) || !hasPlace(number, kind)) {
      throw new IllegalArgumentException("No place for this letter");
    }
    if (number > past.size()) {
      return new TerminationHistory(Objects.requireNonNull(current).withLetter(letter), past);
    }
    PastTermination earlier = past.get(number - 1);
    PastTermination changed =
        kind == LetterKind.TERMINATION
            ? new PastTermination(
                earlier.termination().withLetter(letter),
                earlier.end(),
                earlier.revokedOn(),
                earlier.revocationLetter())
            : new PastTermination(
                earlier.termination(), earlier.end(), earlier.revokedOn(), letter);
    List<PastTermination> changedPast = new ArrayList<>(past);
    changedPast.set(number - 1, changed);
    return new TerminationHistory(current, changedPast);
  }

  /**
   * IDs of all letters the terminations refer to.
   *
   * @return the IDs
   */
  Set<String> letterIds() {
    Termination counting = current;
    return Stream.concat(
            Stream.of(counting == null ? null : counting.letter()),
            past.stream()
                .flatMap(earlier ->
                    Stream.of(earlier.termination().letter(), earlier.revocationLetter())))
        .filter(Objects::nonNull)
        .map(LetterReference::id)
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * Appends an entry.
   *
   * @param list the entries
   * @param entry the new last entry
   * @return a new list
   */
  private static List<PastTermination> with(List<PastTermination> list, PastTermination entry) {
    return Stream.concat(list.stream(), Stream.of(entry)).toList();
  }
}
