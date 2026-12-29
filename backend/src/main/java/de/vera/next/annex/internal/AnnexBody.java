package de.vera.next.annex.internal;

import de.vera.next.annex.internal.document.ProductSheet;

/**
 * The checked content of an annex (043 FR-013): the product information gets a sheet in the layout
 * of the European Union, every other annex a text. Versions published before 043 are texts, also
 * those of the product information.
 */
public sealed interface AnnexBody {

  /**
   * A text with markup (041 FR-003).
   *
   * @param text the checked text
   */
  record PlainText(String text) implements AnnexBody {

    /**
     * Hides the text.
     *
     * @return the kind of content
     */
    @Override
    public String toString() {
      return "PlainText";
    }
  }

  /**
   * A product information sheet (043 FR-010).
   *
   * @param sheet the checked texts
   */
  record Sheet(ProductSheet sheet) implements AnnexBody {}
}
