package de.vera.next.annex.internal.document;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.openpdf.text.Element;
import org.openpdf.text.Image;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;

/**
 * A column of a product information sheet: puts its pieces below each other and goes on where it
 * stopped when it gets the next page (043 FR-002, Edge Cases; research R3).
 */
final class SheetColumn {

  /** Part of the font size below the base line. */
  private static final float DESCENT = 0.25f;

  /** Higher than any text. */
  private static final float TALL = 100_000f;

  /** Lines that have to fit below a heading. */
  private static final int LINES_BELOW_HEADING = 2;

  private final float left;
  private final float right;
  private final List<Piece> waiting;

  /** The text that did not fit on the last page. */
  private @Nullable ColumnText unfinished;

  /** The lower edge of what was put down last. */
  private float lower;

  /**
   * Creates a column.
   *
   * @param left the left edge in points
   * @param right the right edge in points
   * @param pieces the pieces in order
   */
  SheetColumn(float left, float right, List<Piece> pieces) {
    this.left = left;
    this.right = right;
    this.waiting = new ArrayList<>(pieces);
  }

  /**
   * A text with an optional picture on its left.
   *
   * @param text the text
   * @param leading the distance of two lines
   * @param before the space above, dropped at the beginning of a page
   * @param indent the indent of the text, the place for the picture
   * @param mark the picture, or {@code null}
   * @param markDrop how far the lower edge of the picture is below the first base line
   * @param keepWithNext whether the next piece has to begin on the same page, as below a heading
   */
  record Piece(
      Phrase text,
      float leading,
      float before,
      float indent,
      @Nullable Image mark,
      float markDrop,
      boolean keepWithNext) {}

  /**
   * Whether everything is put down.
   *
   * @return {@code true} if nothing is left
   */
  boolean finished() {
    return waiting.isEmpty();
  }

  /**
   * The lower edge of what was put down last.
   *
   * @return the height above the bottom of the page
   */
  float lower() {
    return lower;
  }

  /**
   * Puts down as much as fits.
   *
   * @param canvas the content of the page
   * @param upper the upper edge
   * @param bottom the lowest edge
   * @param pageTop the upper edge of an empty page
   */
  void fill(PdfContentByte canvas, float upper, float bottom, float pageTop) {
    lower = upper;
    while (!waiting.isEmpty()) {
      Piece piece = waiting.getFirst();
      float start = lower - (lower < pageTop ? piece.before() : 0);
      if (unfinished == null) {
        if (start < pageTop && start - needed(waiting) < bottom) {
          return;
        }
        unfinished = new ColumnText(canvas);
        unfinished.addText(piece.text());
        mark(canvas, piece, start);
      }
      unfinished.setSimpleColumn(
          left + piece.indent(), bottom, right, start, piece.leading(), Element.ALIGN_LEFT);
      boolean complete = !ColumnText.hasMoreText(unfinished.go());
      lower = unfinished.getYLine() - piece.text().getFont().getSize() * DESCENT;
      lower = Math.min(lower, start - piece.leading() - piece.markDrop());
      if (!complete) {
        return;
      }
      unfinished = null;
      waiting.removeFirst();
    }
  }

  /**
   * Whether the column can begin at a height.
   *
   * @param upper the upper edge
   * @param bottom the lowest edge
   * @return {@code true} if the first piece fits, together with what has to stay with it
   */
  boolean fits(float upper, float bottom) {
    return waiting.isEmpty() || upper - waiting.getFirst().before() - needed(waiting) >= bottom;
  }

  /**
   * The height of everything that waits.
   *
   * @return the height in points
   */
  float height() {
    float height = 0;
    for (Piece piece : waiting) {
      height += piece.before() + height(piece) + piece.text().getFont().getSize() * DESCENT;
    }
    return height;
  }

  /**
   * The room the next piece needs to begin: one line, or a whole heading with the beginning of what
   * follows.
   *
   * @param pieces the waiting pieces, at least one
   * @return the height in points
   */
  private float needed(List<Piece> pieces) {
    Piece piece = pieces.getFirst();
    if (!piece.keepWithNext()) {
      return piece.leading() + piece.markDrop();
    }
    float height = height(piece);
    if (pieces.size() == 1) {
      return height;
    }
    Piece next = pieces.get(1);
    float below =
        next.keepWithNext()
            ? needed(pieces.subList(1, pieces.size()))
            : LINES_BELOW_HEADING * next.leading();
    return height + next.before() + below;
  }

  /**
   * The height of a whole piece.
   *
   * @param piece the piece
   * @return the height in points
   */
  private float height(Piece piece) {
    ColumnText trial = new ColumnText(null);
    trial.addText(piece.text());
    trial.setSimpleColumn(
        left + piece.indent(), 0, right, TALL, piece.leading(), Element.ALIGN_LEFT);
    trial.go(true);
    return TALL - trial.getYLine() + piece.markDrop();
  }

  /**
   * Draws the picture of a piece beside its first line.
   *
   * @param canvas the content of the page
   * @param piece the piece
   * @param start the upper edge of the first line
   */
  private void mark(PdfContentByte canvas, Piece piece, float start) {
    Image mark = piece.mark();
    if (mark != null) {
      mark.setAbsolutePosition(left, start - piece.leading() - piece.markDrop());
      canvas.addImage(mark);
    }
  }
}
