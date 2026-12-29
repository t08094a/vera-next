package de.vera.next.annex.internal;

import de.vera.next.annex.AnnexKind;
import java.time.Instant;

/**
 * A published version of the text of an annex; never changes (041 FR-011). Names no person, because
 * it is kept forever (FR-031).
 *
 * @param kind the annex
 * @param number the number, counted per annex from 1
 * @param text the text
 * @param publishedAt when it was published, also the beginning of its validity
 */
public record AnnexText(AnnexKind kind, int number, String text, Instant publishedAt) {

  /**
   * The ID in the collection and in the security event.
   *
   * @return for example {@code PRIVACY_NOTICE:3}
   */
  String id() {
    return kind.name() + ":" + number;
  }

  /**
   * Hides the text.
   *
   * @return the ID
   */
  @Override
  public String toString() {
    return "AnnexText[" + id() + "]";
  }

  /**
   * A version without its text, for a list.
   *
   * @param number the number
   * @param publishedAt when it was published
   */
  public record Version(int number, Instant publishedAt) {}
}
