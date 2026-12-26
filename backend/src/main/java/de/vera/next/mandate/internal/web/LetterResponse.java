package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.LetterReference;
import de.vera.next.mandate.internal.LetterRules;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A stored letter, without ID and original file name (contracts/openapi.yaml: Letter; 030 FR-015).
 *
 * @param mediaType the format found when it was checked
 * @param bytes the size
 * @param storedAt when it was stored
 * @param removableUntil end of the removal of a letter added to the archived mandate, while
 *     possible (030 FR-014)
 */
public record LetterResponse(
    String mediaType, int bytes, Instant storedAt, @Nullable Instant removableUntil) {

  /**
   * Builds the answer.
   *
   * @param letter the reference, or null
   * @param now the time of the answer
   * @return the answer, or null without letter
   */
  static @Nullable LetterResponse of(@Nullable LetterReference letter, Instant now) {
    if (letter == null) {
      return null;
    }
    return new LetterResponse(
        letter.mediaType().value(),
        letter.bytes(),
        letter.storedAt(),
        LetterRules.removableUntil(letter, now));
  }
}
