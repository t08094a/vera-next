package de.vera.next.annex.internal;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.internal.AnnexBody.Sheet;
import de.vera.next.annex.internal.document.SheetDocument;
import java.time.Instant;

/**
 * A published version of an annex; never changes (041 FR-011). Names no person, because it is kept
 * forever (FR-031).
 *
 * @param kind the annex
 * @param number the number, counted per annex from 1
 * @param body the text, or the sheet of the product information (043 FR-013)
 * @param publishedAt when it was published, also the beginning of its validity
 */
public record AnnexText(AnnexKind kind, int number, AnnexBody body, Instant publishedAt) {

  /**
   * The ID in the collection and in the security event.
   *
   * @return for example {@code PRIVACY_NOTICE:3}
   */
  String id() {
    return kind.name() + ":" + number;
  }

  /**
   * The title of the printed version (043 FR-030).
   *
   * @return the title of the regulation for a sheet, otherwise the title of the annex
   */
  String title() {
    return body instanceof Sheet ? SheetDocument.TITLE : kind.title();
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
