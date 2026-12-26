package de.vera.next.mandate.internal;

import java.util.Arrays;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A letter that passed the checks and is about to be stored (030 FR-012).
 *
 * @param reference the reference for the mandate
 * @param content the bytes to store: a PDF unchanged, an image rewritten without metadata
 */
// The bytes are only passed on to the encryption; copies of 10 MB would serve no purpose.
@SuppressWarnings("ArrayRecordComponent")
record CheckedLetter(LetterReference reference, byte[] content) {

  /**
   * Compares the bytes by content.
   *
   * @param other the other object
   * @return true if equal
   */
  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof CheckedLetter that
        && reference.equals(that.reference)
        && Arrays.equals(content, that.content);
  }

  /**
   * Hash of the reference.
   *
   * @return the hash code
   */
  @Override
  public int hashCode() {
    return Objects.hashCode(reference);
  }

  /**
   * Names the letter without content.
   *
   * @return the reference
   */
  @Override
  public String toString() {
    return "CheckedLetter[" + reference + "]";
  }
}
