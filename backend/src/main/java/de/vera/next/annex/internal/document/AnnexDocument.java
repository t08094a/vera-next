package de.vera.next.annex.internal.document;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.AnnexSubject;
import de.vera.next.annex.DebitAccount;
import de.vera.next.annex.internal.document.AnnexContent.DirectDebit;
import de.vera.next.annex.internal.document.AnnexMarkup.Block;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

/**
 * An annex as PDF, DIN A4 portrait (041 FR-002 to FR-007). Uses the standard font Helvetica like
 * the insurance certificate; contains no actions, forms, links or attachments. Only the text goes
 * through {@link AnnexMarkup}; details of a mandate appear literally (plan T-A6).
 */
@Component
public class AnnexDocument {

  /** Left and right margin in points. */
  private static final float SIDE = 56f;

  /** Top margin. */
  private static final float TOP = 48f;

  /** Bottom margin: room for the footer. */
  private static final float BOTTOM = 62f;

  /** Size of the title. */
  private static final float TITLE_SIZE = 16f;

  /** Size of a heading. */
  private static final float HEADING_SIZE = 11.5f;

  /** Size of the text. */
  private static final float TEXT_SIZE = 10f;

  /** Size of labels and footer. */
  private static final float SMALL_SIZE = 8f;

  /** Line spacing of the text as a multiple of its size. */
  private static final float LEADING = 1.35f;

  /** Space between blocks. */
  private static final float GAP = 6f;

  /** Space before headings and tables. */
  private static final float WIDE_GAP = 12f;

  /** Indent of the text of an item behind its bullet. */
  private static final float ITEM_INDENT = 12f;

  /** Height of a line to write on. */
  private static final float WRITING_HEIGHT = 24f;

  /** Room above a signature line. */
  private static final float SIGNATURE_HEIGHT = 44f;

  /** Width of thin lines. */
  private static final float LINE_WIDTH = 0.5f;

  /** Lower edge of the first line of the footer. */
  private static final float FOOTER_BOTTOM = 36f;

  /** Width and height of the placeholder for the number of pages. */
  private static final float PAGE_COUNT_WIDTH = 24f;

  /** Tables use the full width. */
  private static final float FULL_WIDTH = 100f;

  /** Relative widths of label and value. */
  private static final float[] FIELD_WIDTHS = {28, 72};

  /** Relative widths of „Ort, Datum“, the space between and the signature. */
  private static final float[] SIGNATURE_WIDTHS = {40, 6, 54};

  /** Characters of a group of an IBAN. */
  private static final String IBAN_GROUP = "(.{4})(?!$)";

  private final BaseFont regular;
  private final BaseFont bold;

  /** Loads the standard fonts. */
  public AnnexDocument() {
    try {
      regular = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
      bold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
    } catch (IOException failure) {
      throw new IllegalStateException("standard font not available", failure);
    }
  }

  /**
   * Creates an annex.
   *
   * @param content everything it shows
   * @return the PDF
   */
  public byte[] create(AnnexContent content) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4, SIDE, SIDE, TOP, BOTTOM);
    PdfWriter writer = PdfWriter.getInstance(document, out);
    writer.setPageEvent(new Footer(content));
    document.addTitle(content.kind().title() + " " + content.subject().mandateNumber());
    document.open();
    writer.getInfo().put(PdfName.CREATOR, new PdfString("VERA"));
    head(document, content);
    DirectDebit debit = content.debit();
    if (debit != null) {
      document.add(collection(debit, content.subject()));
    }
    for (Block block : AnnexMarkup.blocks(content.text())) {
      document.add(element(block));
    }
    documents(document, content.documents());
    if (debit != null) {
      document.add(account(debit.account()));
    }
    signatures(document, content.kind());
    document.close();
    return out.toByteArray();
  }

  /**
   * Name of the association, title and member (FR-002).
   *
   * @param document the document
   * @param content the content
   */
  private void head(Document document, AnnexContent content) {
    document.add(
        paragraph(WinAnsi.printable(content.organisationName()), font(regular, TEXT_SIZE), 0));
    document.add(paragraph(content.kind().title(), font(bold, TITLE_SIZE), 2));
    AnnexSubject subject = content.subject();
    PdfPTable table = fields();
    field(table, "Mitglied", subject.name());
    field(table, "Anschrift", subject.street() + "\n" + subject.place());
    field(table, "Mandatsnummer", Integer.toString(subject.mandateNumber()));
    document.add(table);
  }

  /**
   * A block of the text (FR-003).
   *
   * @param block the block
   * @return the element
   */
  private Element element(Block block) {
    return switch (block.kind()) {
      case HEADING -> {
        Paragraph heading = paragraph(block.text(), font(bold, HEADING_SIZE), WIDE_GAP);
        heading.setKeepTogether(true);
        yield heading;
      }
      case PARAGRAPH -> paragraph(block.text(), font(regular, TEXT_SIZE), GAP);
      case ITEM -> item(block.text());
      case WRITING_LINE -> writingLine();
    };
  }

  /**
   * An item of a list.
   *
   * @param text the text
   * @return the paragraph with a hanging indent
   */
  private Paragraph item(String text) {
    Paragraph item = paragraph("• " + text, font(regular, TEXT_SIZE), 2);
    item.setIndentationLeft(ITEM_INDENT);
    item.setFirstLineIndent(-ITEM_INDENT / 2);
    return item;
  }

  /**
   * A line to write on by hand.
   *
   * @return the table with one line
   */
  private static PdfPTable writingLine() {
    PdfPTable table = new PdfPTable(1);
    table.setWidthPercentage(FULL_WIDTH);
    PdfPCell cell = new PdfPCell(new Phrase(""));
    cell.setFixedHeight(WRITING_HEIGHT);
    cell.setBorder(Rectangle.BOTTOM);
    cell.setBorderWidth(LINE_WIDTH);
    table.addCell(cell);
    return table;
  }

  /**
   * The other annexes a receipt lists (FR-006).
   *
   * @param document the document
   * @param documents titles and editions
   */
  private void documents(Document document, List<String> documents) {
    if (documents.isEmpty()) {
      return;
    }
    document.add(paragraph("Unterlagen", font(bold, HEADING_SIZE), WIDE_GAP));
    for (String listed : documents) {
      document.add(item(listed));
    }
  }

  /**
   * Payee and kind of the direct debit (FR-007).
   *
   * @param debit payee and account
   * @param subject the member, for the reference
   * @return the table
   */
  private PdfPTable collection(DirectDebit debit, AnnexSubject subject) {
    PdfPTable table = fields();
    field(table, "Zahlungsempfänger", debit.payee().name());
    field(table, "Gläubiger-ID", debit.payee().creditorId());
    field(table, "Mandatsreferenz", Integer.toString(subject.mandateNumber()));
    field(table, "Zahlungsart", "Wiederkehrende Zahlung");
    return table;
  }

  /**
   * The account the direct debit is drawn from (FR-007).
   *
   * @param account the account
   * @return the table
   */
  private PdfPTable account(DebitAccount account) {
    PdfPTable table = fields();
    field(table, "Kontoinhaber", account.holder());
    field(table, "IBAN", account.iban().replaceAll(IBAN_GROUP, "$1 "));
    field(table, "BIC", Objects.requireNonNullElse(account.bic(), ""));
    field(table, "Bank", Objects.requireNonNullElse(account.bankName(), ""));
    return table;
  }

  /**
   * The fields for signatures; all of them stay on one page (FR-006, FR-007).
   *
   * @param document the document
   * @param kind the annex
   */
  private void signatures(Document document, AnnexKind kind) {
    List<String> signers =
        switch (kind) {
          case RECEIPT -> List.of("Versicherungsnehmer", "Vertrauensperson");
          case SEPA_MANDATE -> List.of("Kontoinhaber");
          case PRODUCT_INFORMATION, CONSULTATION_RECORD, PRIVACY_NOTICE -> List.of();
        };
    if (signers.isEmpty()) {
      return;
    }
    PdfPTable table = new PdfPTable(SIGNATURE_WIDTHS);
    table.setWidthPercentage(FULL_WIDTH);
    table.setSpacingBefore(WIDE_GAP);
    table.setKeepTogether(true);
    for (String signer : signers) {
      PdfPCell room = new PdfPCell(new Phrase(""));
      room.setColspan(SIGNATURE_WIDTHS.length);
      room.setFixedHeight(SIGNATURE_HEIGHT);
      room.setBorder(Rectangle.NO_BORDER);
      table.addCell(room);
      table.addCell(signatureLabel("Ort, Datum", Rectangle.TOP));
      table.addCell(signatureLabel("", Rectangle.NO_BORDER));
      table.addCell(signatureLabel("Unterschrift " + signer, Rectangle.TOP));
    }
    document.add(table);
  }

  /**
   * The label under a signature line.
   *
   * @param text the label
   * @param border the line above, or none
   * @return the cell
   */
  private PdfPCell signatureLabel(String text, int border) {
    PdfPCell cell = new PdfPCell(new Phrase(text, font(regular, SMALL_SIZE)));
    cell.setBorder(border);
    cell.setBorderWidth(LINE_WIDTH);
    cell.setPaddingLeft(0);
    return cell;
  }

  /**
   * An empty table of labels and values.
   *
   * @return the table
   */
  private static PdfPTable fields() {
    PdfPTable table = new PdfPTable(FIELD_WIDTHS);
    table.setWidthPercentage(FULL_WIDTH);
    table.setSpacingBefore(WIDE_GAP);
    table.setSpacingAfter(GAP);
    table.setKeepTogether(true);
    return table;
  }

  /**
   * Adds a label and a value, shown literally.
   *
   * @param table the table
   * @param label the label
   * @param value the value
   */
  private void field(PdfPTable table, String label, String value) {
    PdfPCell name = new PdfPCell(new Phrase(label, font(regular, TEXT_SIZE)));
    PdfPCell content = new PdfPCell(new Phrase(WinAnsi.printable(value), font(bold, TEXT_SIZE)));
    for (PdfPCell cell : List.of(name, content)) {
      cell.setBorder(Rectangle.NO_BORDER);
      cell.setPaddingLeft(0);
      cell.setLeading(0, LEADING);
      table.addCell(cell);
    }
  }

  /**
   * A paragraph.
   *
   * @param text the text
   * @param font the font
   * @param before the space before it
   * @return the paragraph
   */
  private static Paragraph paragraph(String text, Font font, float before) {
    Paragraph paragraph = new Paragraph(text, font);
    paragraph.setLeading(font.getSize() * LEADING);
    paragraph.setSpacingBefore(before);
    return paragraph;
  }

  /**
   * A font.
   *
   * @param base the base font
   * @param size the size
   * @return the font
   */
  private static Font font(BaseFont base, float size) {
    return new Font(base, size);
  }

  /** The footer of every page: annex, edition, mandate number and number of pages (FR-002). */
  private final class Footer extends PdfPageEventHelper {

    private final AnnexContent content;
    private @Nullable PdfTemplate total;

    /** The last page written; the page number of the writer may already count an empty one. */
    private int lastPage;

    /**
     * Creates the footer.
     *
     * @param content the content
     */
    Footer(AnnexContent content) {
      this.content = content;
    }

    @Override
    public void onOpenDocument(PdfWriter writer, Document document) {
      total = writer.getDirectContent().createTemplate(PAGE_COUNT_WIDTH, SMALL_SIZE);
    }

    @Override
    public void onEndPage(PdfWriter writer, Document document) {
      lastPage = writer.getPageNumber();
      PdfContentByte canvas = writer.getDirectContent();
      float right = document.getPageSize().getWidth() - SIDE;
      canvas.setLineWidth(LINE_WIDTH);
      canvas.moveTo(SIDE, FOOTER_BOTTOM + SMALL_SIZE + 2);
      canvas.lineTo(right, FOOTER_BOTTOM + SMALL_SIZE + 2);
      canvas.stroke();
      String page = "Seite " + lastPage + " von ";
      float pageLeft = right - PAGE_COUNT_WIDTH - regular.getWidthPoint(page, SMALL_SIZE);
      canvas.beginText();
      canvas.setFontAndSize(regular, SMALL_SIZE);
      canvas.showTextAligned(
          Element.ALIGN_LEFT,
          content.kind().title() + ", " + content.edition(),
          SIDE,
          FOOTER_BOTTOM,
          0);
      canvas.showTextAligned(
          Element.ALIGN_RIGHT,
          "Mandatsnummer " + content.subject().mandateNumber(),
          pageLeft - WIDE_GAP,
          FOOTER_BOTTOM,
          0);
      canvas.showTextAligned(Element.ALIGN_LEFT, page, pageLeft, FOOTER_BOTTOM, 0);
      canvas.endText();
      canvas.addTemplate(Objects.requireNonNull(total), right - PAGE_COUNT_WIDTH, FOOTER_BOTTOM);
    }

    @Override
    public void onCloseDocument(PdfWriter writer, Document document) {
      PdfTemplate template = Objects.requireNonNull(total);
      template.beginText();
      template.setFontAndSize(regular, SMALL_SIZE);
      template.showText(Integer.toString(lastPage));
      template.endText();
    }
  }
}
