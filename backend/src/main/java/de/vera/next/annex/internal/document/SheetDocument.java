package de.vera.next.annex.internal.document;

import de.vera.next.annex.internal.document.AnnexMarkup.Block;
import de.vera.next.annex.internal.document.SheetColumn.Piece;
import de.vera.next.organisation.LogoImage;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

/**
 * The product information sheet as PDF in the layout of Implementing Regulation (EU) 2017/1469 (043
 * FR-001 to FR-008, docs/adr/0038). Title, headings, icons, colours and signs are prescribed; the
 * texts come from the association. Contains no actions, forms, links or attachments.
 */
@Component
public class SheetDocument {

  /** The title (Art. 1). */
  public static final String TITLE = "Informationsblatt zu Versicherungsprodukten";

  /** Most pages (Art. 3). */
  public static final int MAX_PAGES = 3;

  /** Points per millimetre. */
  private static final float MM = 72f / 25.4f;

  /** Left and right margin in points. */
  private static final float SIDE = 40f;

  /** Top margin. */
  private static final float TOP = 36f;

  /** Bottom margin: room for the footer. */
  private static final float BOTTOM = 56f;

  /** Space between the two columns. */
  private static final float GUTTER = 20f;

  /** Widest logo. */
  private static final float LOGO_WIDTH = 30 * MM;

  /** Highest logo. */
  private static final float LOGO_HEIGHT = 18 * MM;

  /** Space between title and logo. */
  private static final float LOGO_GAP = 12f;

  /** Size of the title. */
  private static final float TITLE_SIZE = 16f;

  /** Size of a heading of the regulation. */
  private static final float HEADING_SIZE = 11.5f;

  /** Size of everything else; its small x is 1.66 mm high, 1.2 mm are prescribed (Art. 4). */
  private static final float TEXT_SIZE = 9f;

  /** Line spacing as a multiple of the size. */
  private static final float LEADING = 1.3f;

  /** Width and height of an icon. */
  private static final float ICON_SIZE = 21f;

  /** Indent of a heading behind its icon. */
  private static final float ICON_INDENT = 27f;

  /** How far an icon reaches below the base line of its heading. */
  private static final float ICON_DROP = 6.5f;

  /** Width and height of the sign of an item. */
  private static final float SIGN_SIZE = 8.5f;

  /** Indent of an item behind its sign. */
  private static final float SIGN_INDENT = 13f;

  /** How far a sign reaches below the base line of its item. */
  private static final float SIGN_DROP = 1.2f;

  /** Space above items. */
  private static final float SMALL_GAP = 2f;

  /** Space above paragraphs. */
  private static final float GAP = 4f;

  /** Space above and below the lines between sections, and above headings inside a column. */
  private static final float WIDE_GAP = 9f;

  /** Padding of the notice. */
  private static final float PADDING = 7f;

  /** Width of the lines between sections. */
  private static final float LINE_WIDTH = 0.6f;

  /** Colour of the lines between sections. */
  private static final Color LINE_COLOR = new Color(0xA9, 0xB8, 0xC8);

  /** Background of the notice. */
  private static final Color NOTICE_COLOR = new Color(0xEA, 0xF0, 0xF8);

  private final BaseFont regular;
  private final BaseFont bold;

  /** Loads the standard fonts. */
  public SheetDocument() {
    try {
      regular = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
      bold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
    } catch (IOException failure) {
      throw new IllegalStateException("standard font not available", failure);
    }
  }

  /**
   * Creates a sheet.
   *
   * @param content everything it shows
   * @return the PDF
   */
  public byte[] create(SheetContent content) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    write(content, out);
    return out.toByteArray();
  }

  /**
   * Counts the pages of a sheet.
   *
   * @param content everything it shows
   * @return the number of pages
   */
  public int pages(SheetContent content) {
    return write(content, new ByteArrayOutputStream());
  }

  /**
   * Writes a sheet.
   *
   * @param content everything it shows
   * @param out gets the PDF
   * @return the number of pages
   */
  private int write(SheetContent content, ByteArrayOutputStream out) {
    Document document = new Document(PageSize.A4, SIDE, SIDE, TOP, BOTTOM);
    PdfWriter writer = PdfWriter.getInstance(document, out);
    PageFooter footer = new PageFooter(regular, SIDE, TITLE + ", " + content.edition(), "");
    writer.setPageEvent(footer);
    document.addTitle(TITLE);
    document.open();
    writer.getInfo().put(PdfName.CREATOR, new PdfString("VERA"));
    new Drawing(document, writer).draw(content);
    document.close();
    return footer.pages();
  }

  /**
   * A text in one font.
   *
   * @param text the text
   * @param base the font
   * @param size its size
   * @return the phrase
   */
  private static Phrase phrase(String text, BaseFont base, float size) {
    return new Phrase(text, new Font(base, size));
  }

  /** One sheet being written: goes down the pages. */
  private final class Drawing {

    private final Document document;
    private final PdfWriter writer;
    private final PdfContentByte canvas;
    private final float left;
    private final float right;
    private final float top;
    private final float bottom;
    private final Map<SheetSign, Image> signs = new EnumMap<>(SheetSign.class);

    /** The lower edge of what is on the page. */
    private float lower;

    /**
     * Begins a sheet.
     *
     * @param document the open document
     * @param writer its writer
     */
    Drawing(Document document, PdfWriter writer) {
      this.document = document;
      this.writer = writer;
      this.canvas = writer.getDirectContent();
      this.left = document.left();
      this.right = document.right();
      this.top = document.top();
      this.bottom = document.bottom();
      this.lower = top;
    }

    /**
     * Draws everything in the prescribed order (Art. 4 and 6).
     *
     * @param content everything the sheet shows
     */
    void draw(SheetContent content) {
      ProductSheet sheet = content.sheet();
      head(content);
      notice(sheet.text(SheetField.NOTICE));
      wide(sheet, SheetField.TYPE);
      float middle = (left + right) / 2;
      List<Piece> restrictions = section(sheet, SheetField.RESTRICTIONS);
      List<Piece> besides = section(sheet, SheetField.NOT_INSURED);
      besides.addAll(restrictions);
      row(
          List.of(
              new SheetColumn(left, middle - GUTTER / 2, section(sheet, SheetField.INSURED)),
              new SheetColumn(middle + GUTTER / 2, right, besides)));
      wide(sheet, SheetField.AREA);
      wide(sheet, SheetField.OBLIGATIONS);
      wide(sheet, SheetField.PAYMENT);
      wide(sheet, SheetField.TERM);
      wide(sheet, SheetField.CANCELLATION);
    }

    /**
     * Title, insurer, product and logo (FR-003). The logo always has the same room, so that it
     * never changes the number of pages (research R6).
     *
     * @param content everything the sheet shows
     */
    private void head(SheetContent content) {
      ProductSheet sheet = content.sheet();
      logo(content.logo());
      List<Piece> pieces = new ArrayList<>();
      pieces.add(text(phrase(TITLE, bold, TITLE_SIZE), 0));
      pieces.add(labelled("Unternehmen: ", sheet.text(SheetField.COMPANY)));
      pieces.add(text(phrase(sheet.text(SheetField.STATUS), regular, TEXT_SIZE), SMALL_GAP));
      pieces.add(labelled("Aufsichtsbehörde: ", sheet.text(SheetField.AUTHORITY)));
      if (content.licenceNumber() != null) {
        pieces.add(labelled("Zulassungsnummer: ", content.licenceNumber()));
      }
      pieces.add(labelled("Produkt: ", sheet.text(SheetField.PRODUCT)));
      place(List.of(new SheetColumn(left, right - LOGO_WIDTH - LOGO_GAP, pieces)));
      lower = Math.min(lower, top - LOGO_HEIGHT);
    }

    /**
     * Draws the logo right of the title; one that cannot be drawn is left out (Edge Cases).
     *
     * @param logo the logo, or {@code null}
     */
    private void logo(@Nullable LogoImage logo) {
      if (logo == null) {
        return;
      }
      float scale = Math.min(LOGO_WIDTH / logo.width(), LOGO_HEIGHT / logo.height());
      float width = logo.width() * scale;
      float height = logo.height() * scale;
      try {
        Image image =
            switch (logo.type()) {
              case PNG -> Image.getInstance(logo.content());
              case SVG -> Image.getInstance(SvgForms.draw(writer, logo.content(), width, height));
            };
        image.scaleAbsolute(width, height);
        image.setAbsolutePosition(right - width, top - height);
        canvas.addImage(image);
      } catch (IOException | RuntimeException notDrawable) {
        // The sheet is complete without a logo (043 Edge Cases).
      }
    }

    /**
     * The highlighted notice (Art. 2).
     *
     * @param text the notice
     */
    private void notice(String text) {
      List<Piece> pieces = List.of(text(phrase(text, bold, TEXT_SIZE), 0));
      float upper = lower - WIDE_GAP;
      SheetColumn trial = new SheetColumn(left + PADDING, right - PADDING, pieces);
      float height = trial.height() + 2 * PADDING;
      canvas.saveState();
      canvas.setColorFill(NOTICE_COLOR);
      canvas.rectangle(left, upper - height, right - left, height);
      canvas.fill();
      canvas.restoreState();
      lower = upper - PADDING;
      place(List.of(trial));
      lower = upper - height;
    }

    /**
     * A section over the whole width (FR-002).
     *
     * @param sheet the texts
     * @param field the section
     */
    private void wide(ProductSheet sheet, SheetField field) {
      row(List.of(new SheetColumn(left, right, section(sheet, field))));
    }

    /**
     * Sections beside each other, separated by a line from what is above.
     *
     * @param columns the columns
     */
    private void row(List<SheetColumn> columns) {
      float upper = lower - WIDE_GAP;
      if (columns.stream().allMatch(column -> column.fits(upper, bottom))) {
        canvas.saveState();
        canvas.setLineWidth(LINE_WIDTH);
        canvas.setColorStroke(LINE_COLOR);
        canvas.moveTo(left, upper);
        canvas.lineTo(right, upper);
        canvas.stroke();
        canvas.restoreState();
        lower = upper;
      } else {
        document.newPage();
        lower = top;
      }
      place(columns);
    }

    /**
     * Puts down columns beside each other, on as many pages as they need. Each runs on for itself;
     * afterwards the lower edge is the one of the longer column.
     *
     * @param columns the columns
     */
    private void place(List<SheetColumn> columns) {
      while (true) {
        float upper = lower;
        columns.forEach(column -> column.fill(canvas, upper, bottom, top));
        if (columns.stream().allMatch(SheetColumn::finished)) {
          lower = columns.stream().map(SheetColumn::lower).min(Float::compare).orElse(upper);
          return;
        }
        document.newPage();
        lower = top;
      }
    }

    /**
     * The pieces of a section: heading with icon, then its text.
     *
     * @param sheet the texts
     * @param field the section
     * @return the pieces, can be extended
     */
    private List<Piece> section(ProductSheet sheet, SheetField field) {
      List<Piece> pieces = new ArrayList<>();
      Phrase heading = phrase(Objects.requireNonNull(field.heading()), bold, HEADING_SIZE);
      String icon = field.icon();
      pieces.add(
          icon == null
              ? new Piece(heading, HEADING_SIZE * LEADING, WIDE_GAP, 0, null, 0, true)
              : new Piece(
                  heading,
                  ICON_SIZE - ICON_DROP,
                  WIDE_GAP,
                  ICON_INDENT,
                  image(icon, ICON_SIZE),
                  ICON_DROP,
                  true));
      for (Block block : AnnexMarkup.sheetBlocks(sheet.text(field))) {
        if (!block.text().isBlank()) {
          pieces.add(piece(block, field.sign()));
        }
      }
      return pieces;
    }

    /**
     * A block of a section (FR-005, FR-011).
     *
     * @param block the block
     * @param sign the sign of the items of the section
     * @return the piece
     */
    private Piece piece(Block block, SheetSign sign) {
      return switch (block.kind()) {
        case HEADING ->
            new Piece(
                phrase(block.text(), bold, TEXT_SIZE), TEXT_SIZE * LEADING, GAP, 0, null, 0, true);
        case PARAGRAPH, WRITING_LINE -> text(phrase(block.text(), regular, TEXT_SIZE), GAP);
        case ITEM -> item(block.text(), sign);
        case OPTION -> item(block.text(), SheetSign.NEUTRAL);
      };
    }

    /**
     * An item with its sign.
     *
     * @param text the text
     * @param sign the sign
     * @return the piece
     */
    private Piece item(String text, SheetSign sign) {
      return new Piece(
          phrase(text, regular, TEXT_SIZE),
          TEXT_SIZE * LEADING,
          SMALL_GAP,
          SIGN_INDENT,
          signs.computeIfAbsent(sign, wanted -> image(wanted.icon(), SIGN_SIZE)),
          SIGN_DROP,
          false);
    }

    /**
     * A line of the head with a bold label.
     *
     * @param label the label
     * @param value the value
     * @return the piece
     */
    private Piece labelled(String label, String value) {
      Phrase line = phrase("", regular, TEXT_SIZE);
      line.add(new Chunk(label, new Font(bold, TEXT_SIZE)));
      line.add(new Chunk(value, new Font(regular, TEXT_SIZE)));
      return text(line, SMALL_GAP);
    }

    /**
     * A text over the whole column.
     *
     * @param text the text
     * @param before the space above
     * @return the piece
     */
    private Piece text(Phrase text, float before) {
      return new Piece(text, text.getFont().getSize() * LEADING, before, 0, null, 0, false);
    }

    /**
     * A drawing of the program.
     *
     * @param name its name
     * @param size width and height
     * @return the image
     */
    private Image image(String name, float size) {
      return Image.getInstance(SvgForms.icon(writer, name, size));
    }
  }
}
