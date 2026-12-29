package de.vera.next.annex.internal.document;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;

/**
 * The footer of every page of an annex: a line, what it is, and „Seite n von m“ (041 FR-002, 043
 * FR-007).
 */
final class PageFooter extends PdfPageEventHelper {

  /** Size of the text. */
  private static final float SIZE = 8f;

  /** Width of the line. */
  private static final float LINE_WIDTH = 0.5f;

  /** Lower edge of the text. */
  private static final float BOTTOM = 36f;

  /** Width of the placeholder for the number of pages. */
  private static final float PAGE_COUNT_WIDTH = 24f;

  /** Space between the note and the page number. */
  private static final float GAP = 12f;

  private final BaseFont font;
  private final float side;
  private final String text;
  private final String note;
  private @Nullable PdfTemplate total;

  /** The last page written; the page number of the writer may already count an empty one. */
  private int lastPage;

  /**
   * Creates the footer.
   *
   * @param font the font
   * @param side left and right margin in points
   * @param text what it is, on the left
   * @param note a note before the page number, or empty
   */
  PageFooter(BaseFont font, float side, String text, String note) {
    this.font = font;
    this.side = side;
    this.text = text;
    this.note = note;
  }

  /**
   * The number of pages; known once the document is closed.
   *
   * @return the number
   */
  int pages() {
    return lastPage;
  }

  @Override
  public void onOpenDocument(PdfWriter writer, Document document) {
    total = writer.getDirectContent().createTemplate(PAGE_COUNT_WIDTH, SIZE);
  }

  @Override
  public void onEndPage(PdfWriter writer, Document document) {
    lastPage = writer.getPageNumber();
    PdfContentByte canvas = writer.getDirectContent();
    float right = document.getPageSize().getWidth() - side;
    canvas.setLineWidth(LINE_WIDTH);
    canvas.moveTo(side, BOTTOM + SIZE + 2);
    canvas.lineTo(right, BOTTOM + SIZE + 2);
    canvas.stroke();
    String page = "Seite " + lastPage + " von ";
    float pageLeft = right - PAGE_COUNT_WIDTH - font.getWidthPoint(page, SIZE);
    canvas.beginText();
    canvas.setFontAndSize(font, SIZE);
    canvas.showTextAligned(Element.ALIGN_LEFT, text, side, BOTTOM, 0);
    if (!note.isEmpty()) {
      canvas.showTextAligned(Element.ALIGN_RIGHT, note, pageLeft - GAP, BOTTOM, 0);
    }
    canvas.showTextAligned(Element.ALIGN_LEFT, page, pageLeft, BOTTOM, 0);
    canvas.endText();
    canvas.addTemplate(Objects.requireNonNull(total), right - PAGE_COUNT_WIDTH, BOTTOM);
  }

  @Override
  public void onCloseDocument(PdfWriter writer, Document document) {
    PdfTemplate template = Objects.requireNonNull(total);
    template.beginText();
    template.setFontAndSize(font, SIZE);
    template.showText(Integer.toString(lastPage));
    template.endText();
  }
}
