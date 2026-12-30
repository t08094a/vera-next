package de.vera.next.mandate.internal.document;

import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.DisplayOrder;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.HarvestYieldUnit;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VersionKind;
import de.vera.next.organisation.LetterheadTooLongException;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.LogoNotDrawableException;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.GregorianCalendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfDate;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;

/**
 * The insurance certificate of a closed version as PDF, DIN A4 portrait (021 FR-001 to FR-010,
 * FR-019): page 1 „Versicherungsschein“, from page 2 „Inhalt“. Uses the standard font Helvetica
 * (research R2); contains no actions, forms, links or attachments; the QR code is a drawing (047).
 */
@org.springframework.stereotype.Component
public class InsuranceDocument {

  /**
   * Pages of the certificate at the beginning of the document; the contents follow (021 FR-003).
   * {@link OutputComposer} separates the two documents by it.
   */
  static final int CERTIFICATE_PAGES = 1;

  /** Left and right margin in points. */
  private static final float SIDE = 42f;

  /** Top margin: room for the header of every page. */
  private static final float TOP = 112f;

  /** Bottom margin: room for the footer of every page. */
  private static final float BOTTOM = 62f;

  /** Size of the QR code with the check code at the top right (FR-010, 047 FR-001). */
  private static final float CODE_AREA = 62f;

  /** Size of the title „Versicherungsschein“ or „Inhalt“. */
  private static final float TITLE_SIZE = 15f;

  /** Size of the name of the association. */
  private static final float NAME_SIZE = 12f;

  /** Size of the heading of a sum. */
  private static final float HEADING_SIZE = 11f;

  /** Size of the kind of contract. */
  private static final float KIND_SIZE = 10f;

  /** Size of the heading of a building or group. */
  private static final float SUBHEADING_SIZE = 9.5f;

  /** Size of fields, sums and positions. */
  private static final float TEXT_SIZE = 9f;

  /** Size of the web address and the lines „darunter“. */
  private static final float NOTE_SIZE = 8f;

  /** Size of the fixed texts, signatures and detail lines. */
  private static final float SMALL_SIZE = 7.5f;

  /** Size of the remark, the header lines and the footer of the contents. */
  private static final float FINE_SIZE = 7f;

  /** Size of the labels of fields and the footer of page 1. */
  private static final float LABEL_SIZE = 6.5f;

  /** Usual space between blocks and indent of a position. */
  private static final float GAP = 6f;

  /** Small space between lines. */
  private static final float SMALL_GAP = 3f;

  /** Space before the tax notice and the line „darunter“. */
  private static final float TEXT_GAP = 8f;

  /** Space before a heading of a sum and before the end block. */
  private static final float WIDE_GAP = 10f;

  /** Space before a group heading. */
  private static final float GROUP_GAP = 5f;

  /** Space above the signature lines, room to sign. */
  private static final float SIGNATURE_GAP = 26f;

  /** Space right of a signature line. */
  private static final float SIGNATURE_PADDING = 18f;

  /** Indent of the detail lines of a position. */
  private static final float DETAIL_INDENT = 18f;

  /** Leading of the remark. */
  private static final float REMARK_LEADING = 8.5f;

  /** Padding above and below an amount. */
  private static final float AMOUNT_PADDING = 1.5f;

  /** Width of the borders of fields. */
  private static final float BORDER_WIDTH = 0.5f;

  /** Distance of the header from the top edge. */
  private static final float HEADER_TOP = 30f;

  /** Height of the header. */
  private static final float HEADER_HEIGHT = 78f;

  /** Leading of the head next to a logo, as factor of the font size (022, Jochen 2026-12-22). */
  private static final float HEAD_LEADING_WITH_LOGO = 1.2f;

  /** Inner distance of the cells of the block of fields on page 1 (023, Jochen 2026-12-23). */
  private static final float FIELD_PADDING = 2f;

  /**
   * Line spacing in the block of fields on page 1, as a multiple of the font size (023 FR-003,
   * Jochen 2026-12-23): 1.15 instead of the default 1.5, so that the row with e-mail and mobile of
   * the trusted person fits on page 1 even with the longest inputs.
   */
  private static final float FIELD_LEADING = 1.15f;

  /** Leading of the footer of the contents: four lines fit, for the longest name. */
  private static final float FOOTER_LEADING = 8f;

  /** Lower edge of the footer of page 1. */
  private static final float FOOTER_BOTTOM = 14f;

  /** Space between the footer of page 1 and the bottom margin. */
  private static final float FOOTER_GAP = 16f;

  /** Size of the placeholder for the number of pages. */
  private static final float PAGE_COUNT_WIDTH = 30f;

  /** Height of the placeholder for the number of pages. */
  private static final float PAGE_COUNT_HEIGHT = 10f;

  /** Tables use the full width. */
  private static final float FULL_WIDTH = 100f;

  /** Columns of the block of fields. */
  private static final int FIELD_COLUMNS = 4;

  /** Relative widths of the block of fields. */
  private static final float[] FIELD_WIDTHS = {34, 16, 30, 20};

  /** Relative widths of label and amount on page 1. */
  private static final float[] AMOUNT_WIDTHS = {70, 30};

  /** Relative widths of sums and lines „darunter“. */
  private static final float[] SUMS_WIDTHS = {60, 40};

  /** Relative widths of label and amount in the contents. */
  private static final float[] BLOCK_WIDTHS = {80, 20};

  /** Letters for the groups, a) to z). */
  private static final int LETTERS = 26;

  /** Number and label of each sum on the document. */
  private static final Map<String, String> SUMS = sumLabels();

  /** Sums with positions, in their order. */
  private static final List<String> POSITION_SUMS =
      List.of(
          "harvestValue",
          "deadStock",
          "deadStockCommercial",
          "deadStockSingleItems",
          "livestock",
          "householdContents");

  private final BaseFont regular;
  private final BaseFont bold;

  /** Creates the document builder with the standard fonts. */
  public InsuranceDocument() {
    try {
      regular = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
      bold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
    } catch (java.io.IOException failure) {
      throw new IllegalStateException("standard font not available", failure);
    }
  }

  /**
   * Creates the document.
   *
   * @param input everything the document shows
   * @return the PDF
   * @throws LetterheadTooLongException if head or foot do not fit
   * @throws LogoNotDrawableException if the logo cannot be drawn (022 FR-010)
   */
  public byte[] create(DocumentInput input) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4, SIDE, SIDE, TOP, BOTTOM);
    PdfWriter writer = PdfWriter.getInstance(document, out);
    Frame frame = new Frame(input);
    writer.setPageEvent(frame);
    document.addTitle(
        "Versicherungsschein " + input.mandateNumber() + " Version " + input.versionNumber());
    document.open();
    GregorianCalendar closed = new GregorianCalendar(TimeZone.getTimeZone(PdfText.BERLIN));
    closed.setTimeInMillis(input.closedAt().toEpochMilli());
    writer.getInfo().put(PdfName.CREATIONDATE, new PdfDate(closed));
    writer.getInfo().put(PdfName.MODDATE, new PdfDate(closed));
    writer.getInfo().put(PdfName.CREATOR, new PdfString("VERA"));
    firstPage(document, input);
    document.newPage();
    frame.contents = true;
    contents(document, input);
    document.close();
    return out.toByteArray();
  }

  /**
   * A sample certificate with invented data, for an administrator who checks a letterhead (021
   * FR-020).
   *
   * @param organisationName the name of the association
   * @param letterhead the letterhead
   * @param logo the logo of the certificate, or {@code null} (022 FR-004)
   * @return the PDF
   * @throws LetterheadTooLongException if head or foot do not fit
   * @throws LogoNotDrawableException if the logo cannot be drawn
   */
  public byte[] sample(
      String organisationName, LetterheadValues letterhead, @Nullable LogoImage logo) {
    return create(SampleInput.of(organisationName, letterhead, logo));
  }

  // ---------------------------------------------------------------- page 1

  /**
   * Page 1: the insurance certificate (FR-003).
   *
   * @param document the document
   * @param input the input
   */
  private void firstPage(Document document, DocumentInput input) {
    LetterheadValues letterhead = input.letterhead();
    document.add(paragraph(letterhead.mutualityText(), font(regular, SMALL_SIZE), 0, GAP));
    Paragraph kind = new Paragraph();
    kind.add(new Chunk("Art des Vertrages: ", font(regular, KIND_SIZE)));
    kind.add(new Chunk(kindName(input.kind()), font(bold, KIND_SIZE)));
    if (input.content().policyholderChangedIn(input.versionNumber())) {
      // Without the reason (042 FR-007).
      kind.add(new Chunk(", Wechsel des Versicherungsnehmers", font(bold, KIND_SIZE)));
    }
    kind.add(
        new Chunk(
            "    Version "
                + input.versionNumber()
                + ", gültig ab "
                + PdfText.date(input.validFrom()),
            font(regular, KIND_SIZE)));
    kind.setSpacingAfter(GAP);
    document.add(kind);
    document.add(fields(input));
    document.add(notice(input));
    document.add(sums(input));
    document.add(
        paragraph(letterhead.taxNoticeText(), font(regular, SMALL_SIZE), TEXT_GAP, SMALL_GAP));
    document.add(paragraph(letterhead.receiptText(), font(regular, SMALL_SIZE), 0, 0));
    document.add(signatures());
  }

  /**
   * The line above the sums: that they are rounded and, for a reduction to 0,00 €, from when there
   * is no insurance cover (045 FR-008). Both share one line, so page 1 stays one page.
   *
   * @param input the input
   * @return the line
   */
  private Paragraph notice(DocumentInput input) {
    Paragraph line = paragraph("", font(regular, FINE_SIZE), GAP, SMALL_GAP);
    if (input.endsCover()) {
      String end =
          "Ab dem " + PdfText.date(input.validFrom()) + " besteht kein Versicherungsschutz mehr.";
      line.add(new Chunk(end + "    ", font(bold, TEXT_SIZE)));
    }
    line.add(new Chunk("Alle Werte gerundet auf ganze Euro", font(regular, FINE_SIZE)));
    return line;
  }

  /**
   * The block of fields of the policyholder (FR-003; no fax).
   *
   * @param input the input
   * @return the table
   */
  private PdfPTable fields(DocumentInput input) {
    MandateContent content = input.content();
    MandateContent.Contact contact = content.policyholder().contact();
    MandateContent.BankAccount account = content.bankAccount();
    PdfPTable table = new PdfPTable(FIELD_COLUMNS);
    table.setWidthPercentage(FULL_WIDTH);
    table.setWidths(FIELD_WIDTHS);
    field(table, "Versicherungsnehmer", content.policyholder().displayName(), 1);
    field(table, "Mandatsnummer", Integer.toString(input.mandateNumber()), 1);
    TrustedPersonLine trustedPerson = input.trustedPerson();
    field(table, "Vertrauensperson", trustedPerson.name(), 1);
    field(table, "Telefon Vertrauensperson", trustedPerson.phone(), 1);
    trustedPersonContact(table, trustedPerson);
    field(table, "Straße", content.address().street() + " " + content.address().houseNumber(), 1);
    field(table, "Mitglied seit", PdfText.date(content.memberSince()), 1);
    field(table, "gültig ab", PdfText.date(input.validFrom()), 2);
    field(table, "PLZ", content.address().postalCode(), 1);
    field(table, "Ort", content.address().city(), 1);
    field(table, "IBAN", account == null ? "" : spaced(account.iban()), 2);
    field(table, "Telefon", contact == null ? "" : orEmpty(contact.phone()), 1);
    field(table, "Mobil", contact == null ? "" : orEmpty(contact.mobile()), 1);
    field(table, "Bankverbindung", bank(input, account), 2);
    field(table, "E-Mail", contact == null ? "" : orEmpty(contact.email()), FIELD_COLUMNS);
    PdfPCell note = cell(label("Bemerkung"), FIELD_COLUMNS);
    Paragraph text =
        new Paragraph(PdfText.printable(content.publicNote()), font(regular, FINE_SIZE));
    text.setLeading(REMARK_LEADING);
    note.addElement(text);
    table.addCell(note);
    table.setSpacingAfter(2);
    return table;
  }

  /**
   * The row with e-mail and mobile of the trusted person, only with the filled ones (023 FR-003):
   * e-mail over three columns and mobile under her phone; a single one over all four; none, no row.
   *
   * @param table the block of fields
   * @param trustedPerson the trusted person
   */
  private void trustedPersonContact(PdfPTable table, TrustedPersonLine trustedPerson) {
    String email = trustedPerson.email();
    String mobile = trustedPerson.mobile();
    if (email != null && mobile != null) {
      field(table, "E-Mail Vertrauensperson", email, FIELD_COLUMNS - 1);
      field(table, "Mobil Vertrauensperson", mobile, 1);
    } else if (email != null) {
      field(table, "E-Mail Vertrauensperson", email, FIELD_COLUMNS);
    } else if (mobile != null) {
      field(table, "Mobil Vertrauensperson", mobile, FIELD_COLUMNS);
    }
  }

  /**
   * The sums 1 to 7 with totals on the left, the lines „darunter“ on the right (FR-003, FR-004).
   *
   * @param input the input
   * @return the table
   */
  private PdfPTable sums(DocumentInput input) {
    MandateContent content = input.content();
    Map<String, BigDecimal> values = content.insuredSums().byField();
    DocumentFigures figures = DocumentFigures.of(content, input.tractorLimit());
    PdfPTable left = new PdfPTable(2);
    left.setWidths(AMOUNT_WIDTHS);
    for (Map.Entry<String, String> sum : SUMS.entrySet()) {
      String label = sum.getValue();
      if ("precautionaryCover".equals(sum.getKey())) {
        label += " (" + figures.precautionPercent() + " %)";
      } else if ("clearanceAndSalvageCosts".equals(sum.getKey())) {
        label += " (" + figures.clearancePercent() + " %)";
      }
      label += basis(content.vatDeductible(), sum.getKey());
      amountRow(left, label, values.get(sum.getKey()), font(regular, TEXT_SIZE));
    }
    amountRow(left, "Gesamte Versicherungssumme neu", input.totalSumNew(), font(bold, TEXT_SIZE));
    amountRow(
        left, "Gesamte Versicherungssumme alt", input.totalSumPrevious(), font(regular, TEXT_SIZE));
    PdfPTable right = new PdfPTable(2);
    right.setWidths(AMOUNT_WIDTHS);
    Font small = font(regular, NOTE_SIZE);
    amountRow(right, "darunter:", null, font(bold, NOTE_SIZE));
    amountRow(right, "1. Vorräte aus alter Ernte", figures.oldHarvestStocks(), small);
    amountRow(right, "1. Aufräumungsarbeiten", figures.clearanceWork(), small);
    amountRow(right, "davon Mähdrescher", figures.combineHarvesters(), small);
    amountRow(
        right,
        "davon Schlepper über " + PdfText.euros(figures.tractorLimit()) + " €",
        figures.tractorsAboveLimit(),
        small);
    PdfPTable table = new PdfPTable(2);
    table.setWidthPercentage(FULL_WIDTH);
    table.setWidths(SUMS_WIDTHS);
    PdfPCell leftCell = new PdfPCell(left);
    leftCell.setBorder(Rectangle.NO_BORDER);
    leftCell.setPaddingRight(WIDE_GAP);
    PdfPCell rightCell = new PdfPCell(right);
    rightCell.setBorder(Rectangle.LEFT);
    rightCell.setPaddingLeft(TEXT_GAP);
    table.addCell(leftCell);
    table.addCell(rightCell);
    return table;
  }

  /**
   * Two signature fields (FR-003).
   *
   * @return the table
   */
  private PdfPTable signatures() {
    PdfPTable table = new PdfPTable(2);
    table.setWidthPercentage(FULL_WIDTH);
    table.setSpacingBefore(SIGNATURE_GAP);
    for (String who : List.of("Vertrauensperson", "Versicherungsnehmer")) {
      PdfPCell cell =
          new PdfPCell(new Phrase("Datum, Unterschrift (" + who + ")", font(regular, SMALL_SIZE)));
      cell.setBorder(Rectangle.TOP);
      cell.setPaddingTop(SMALL_GAP);
      cell.setPaddingRight(SIGNATURE_PADDING);
      table.addCell(cell);
    }
    return table;
  }

  // ---------------------------------------------------------------- contents

  /**
   * From page 2: all positions by sum and group (FR-005, FR-006).
   *
   * @param document the document
   * @param input the input
   */
  private void contents(Document document, DocumentInput input) {
    MandateContent content = input.content();
    Map<String, BigDecimal> values = content.insuredSums().byField();
    List<PositionGroup> groups = DisplayOrder.sortedGroups(content.groups());
    for (String sum : POSITION_SUMS) {
      List<Position> positions =
          content.positions().stream().filter(p -> sum.equals(p.insuredSum())).toList();
      if (positions.isEmpty()) {
        continue;
      }
      List<Block> blocks = new ArrayList<>();
      blocks.add(Block.heading(sumLabel(sum) + basis(content.vatDeductible(), sum)));
      positions.stream()
          .filter(p -> p.groupId() == null)
          .sorted(DisplayOrder.POSITIONS)
          .forEach(p -> blocks.add(Block.position(p)));
      List<PositionGroup> ofSum = groups.stream().filter(g -> sum.equals(g.insuredSum())).toList();
      String building = null;
      int letter = 0;
      for (PositionGroup group : ofSum) {
        List<Position> inGroup =
            positions.stream()
                .filter(p -> group.id().equals(p.groupId()))
                .sorted(DisplayOrder.POSITIONS)
                .toList();
        if (inGroup.isEmpty()) {
          continue;
        }
        String groupBuilding = buildingName(content, group);
        if (groupBuilding != null && !groupBuilding.equals(building)) {
          blocks.add(Block.building(groupBuilding));
          building = groupBuilding;
        }
        blocks.add(Block.group((char) ('a' + letter % LETTERS) + ") " + group.name()));
        letter++;
        inGroup.forEach(p -> blocks.add(Block.position(p)));
        blocks.add(Block.total("Summe " + group.name(), sumOf(inGroup)));
      }
      blocks.add(Block.total("Summe " + sumLabel(sum), values.get(sum)));
      write(document, blocks);
    }
    PdfPTable end = new PdfPTable(2);
    end.setWidthPercentage(FULL_WIDTH);
    end.setWidths(BLOCK_WIDTHS);
    end.setSpacingBefore(WIDE_GAP);
    end.setKeepTogether(true);
    DocumentFigures figures = DocumentFigures.of(content, input.tractorLimit());
    amountRow(
        end,
        sumLabel("precautionaryCover") + " (" + figures.precautionPercent() + " %)",
        values.get("precautionaryCover"),
        font(regular, TEXT_SIZE));
    amountRow(
        end,
        sumLabel("fireBrigadeCosts"),
        values.get("fireBrigadeCosts"),
        font(regular, TEXT_SIZE));
    amountRow(
        end,
        sumLabel("clearanceAndSalvageCosts") + " (" + figures.clearancePercent() + " %)",
        values.get("clearanceAndSalvageCosts"),
        font(regular, TEXT_SIZE));
    amountRow(end, "Gesamte Versicherungssumme neu", input.totalSumNew(), font(bold, TEXT_SIZE));
    amountRow(
        end, "Gesamte Versicherungssumme alt", input.totalSumPrevious(), font(regular, TEXT_SIZE));
    document.add(end);
  }

  /**
   * Writes the blocks of one sum; a heading stays with the block after it (FR-006).
   *
   * @param document the document
   * @param blocks the blocks
   */
  private void write(Document document, List<Block> blocks) {
    PdfPTable pending = null;
    for (Block block : blocks) {
      PdfPTable table = table();
      block.addTo(this, table);
      if (pending != null) {
        for (PdfPCell cell : cellsOf(table)) {
          pending.addCell(cell);
        }
        table = pending;
        pending = null;
      }
      if (block.heading) {
        pending = table;
        continue;
      }
      document.add(table);
    }
    if (pending != null) {
      document.add(pending);
    }
  }

  /**
   * A table of two columns for one block, kept on one page.
   *
   * @return the table
   */
  private static PdfPTable table() {
    PdfPTable table = new PdfPTable(2);
    table.setWidthPercentage(FULL_WIDTH);
    table.setWidths(BLOCK_WIDTHS);
    table.setKeepTogether(true);
    return table;
  }

  /**
   * The cells of a table, to join a heading with the block after it.
   *
   * @param table the table
   * @return its cells
   */
  private static List<PdfPCell> cellsOf(PdfPTable table) {
    List<PdfPCell> cells = new ArrayList<>();
    table
        .getRows()
        .forEach(row -> {
          for (PdfPCell cell : row.getCells()) {
            if (cell != null) {
              cells.add(cell);
            }
          }
        });
    return cells;
  }

  /** One block of the contents: heading, position with details, or total. */
  private static final class Block {
    private final boolean heading;
    private final java.util.function.BiConsumer<InsuranceDocument, PdfPTable> writer;

    /**
     * Creates a block.
     *
     * @param heading whether it is a heading that stays with the block after it
     * @param w writes the rows of the block
     */
    private Block(boolean heading, java.util.function.BiConsumer<InsuranceDocument, PdfPTable> w) {
      this.heading = heading;
      this.writer = w;
    }

    /**
     * The heading of a sum.
     *
     * @param text the heading
     * @return the block
     */
    static Block heading(String text) {
      return new Block(true, (doc, table) -> doc.headingRow(table, text, HEADING_SIZE, WIDE_GAP));
    }

    /**
     * The heading of a building, only with more than one building.
     *
     * @param text the name of the building
     * @return the block
     */
    static Block building(String text) {
      return new Block(
          true, (doc, table) -> doc.headingRow(table, "Gebäude: " + text, SUBHEADING_SIZE, GAP));
    }

    /**
     * The heading of a group with its letter.
     *
     * @param text the heading
     * @return the block
     */
    static Block group(String text) {
      return new Block(
          true, (doc, table) -> doc.headingRow(table, text, SUBHEADING_SIZE, GROUP_GAP));
    }

    /**
     * A position with its detail lines, never split.
     *
     * @param position the position
     * @return the block
     */
    static Block position(Position position) {
      return new Block(false, (doc, table) -> doc.positionRows(table, position));
    }

    /**
     * The total of a group or sum.
     *
     * @param label the label
     * @param amount the total
     * @return the block
     */
    static Block total(String label, @Nullable BigDecimal amount) {
      return new Block(false, (doc, table) -> doc.totalRow(table, label, amount));
    }

    /**
     * Writes the rows of the block.
     *
     * @param document the builder with its fonts
     * @param table the table to add to
     */
    void addTo(InsuranceDocument document, PdfPTable table) {
      writer.accept(document, table);
    }
  }

  /**
   * A heading over both columns.
   *
   * @param table the table
   * @param text the heading
   * @param size the font size
   * @param before the space above
   */
  private void headingRow(PdfPTable table, String text, float size, float before) {
    PdfPCell cell = new PdfPCell(new Phrase(PdfText.printable(text), font(bold, size)));
    cell.setColspan(2);
    cell.setBorder(Rectangle.NO_BORDER);
    cell.setPaddingTop(before);
    cell.setPaddingBottom(2);
    table.addCell(cell);
  }

  /**
   * The row of a position and its detail lines (FR-005).
   *
   * @param table the table
   * @param position the position
   */
  private void positionRows(PdfPTable table, Position position) {
    BigDecimal amount = position.amount().multiply(BigDecimal.valueOf(position.quantity()));
    PdfPCell title =
        new PdfPCell(new Phrase(PdfText.printable(position.title()), font(regular, TEXT_SIZE)));
    title.setBorder(Rectangle.NO_BORDER);
    title.setPaddingLeft(GAP);
    table.addCell(title);
    table.addCell(amountCell(amount, font(regular, TEXT_SIZE)));
    for (String detail : details(position)) {
      PdfPCell cell =
          new PdfPCell(new Phrase(PdfText.printable(detail), font(regular, SMALL_SIZE)));
      cell.setColspan(2);
      cell.setBorder(Rectangle.NO_BORDER);
      cell.setPaddingLeft(DETAIL_INDENT);
      cell.setPaddingTop(0);
      table.addCell(cell);
    }
  }

  /**
   * The total of a group or sum with a line above.
   *
   * @param table the table
   * @param label the label
   * @param amount the total
   */
  private void totalRow(PdfPTable table, String label, @Nullable BigDecimal amount) {
    PdfPCell cell = new PdfPCell(new Phrase(PdfText.printable(label), font(bold, TEXT_SIZE)));
    cell.setBorder(Rectangle.TOP);
    cell.setPaddingTop(2);
    table.addCell(cell);
    PdfPCell value = amountCell(amount, font(bold, TEXT_SIZE));
    value.setBorder(Rectangle.TOP);
    table.addCell(value);
  }

  /**
   * The detail lines of a position (FR-005); never the internal note.
   *
   * @param position the position
   * @return the lines
   */
  static List<String> details(Position position) {
    List<String> lines = new ArrayList<>();
    HarvestDetails harvest = position.harvest();
    if (harvest != null) {
      String unit = unit(harvest.yieldUnit());
      if (harvest.area() != null && harvest.yieldPerHectare() != null && harvest.price() != null) {
        lines.add(
            PdfText.number(harvest.area())
                + " ha à "
                + PdfText.number(harvest.yieldPerHectare())
                + " "
                + unit
                + " zu "
                + PdfText.number(harvest.price())
                + " EUR pro "
                + unit);
      } else if (harvest.quantity() != null && harvest.price() != null) {
        lines.add(
            PdfText.number(harvest.quantity())
                + " "
                + unit
                + " zu "
                + PdfText.number(harvest.price())
                + " EUR pro "
                + unit);
      }
    }
    VehicleDetails vehicle = position.vehicle();
    if (vehicle != null) {
      if (vehicle.registrationPlate() != null) {
        lines.add("Kennzeichen: " + vehicle.registrationPlate());
      }
      String type = joined(vehicle.manufacturer(), vehicle.model());
      if (!type.isEmpty()) {
        lines.add("Fabrikat/Typ: " + type);
      }
    }
    MachineDetails machine = position.machine();
    if (machine != null) {
      String type = joined(machine.manufacturer(), machine.model());
      if (!type.isEmpty()) {
        lines.add("Fabrikat/Typ: " + type);
      }
    }
    if (position.quantity() > 1) {
      lines.add(
          "Anzahl: " + position.quantity() + " à " + PdfText.euros(position.amount()) + " EUR");
    }
    if (position.publicNote() != null && !position.publicNote().isBlank()) {
      lines.add("Kommentar: " + position.publicNote());
    }
    return lines;
  }

  // ---------------------------------------------------------------- frame

  /** Header and footer of every page and „Seite n von m“ (FR-003, FR-007, FR-010). */
  private final class Frame extends PdfPageEventHelper {
    private final DocumentInput input;
    private @Nullable PdfTemplate total;
    private LogoDrawing.@Nullable PlacedLogo logo;
    private @Nullable PdfTemplate checkCode;
    private boolean contents;

    /** The last page written; the page number of the writer may already count an empty one. */
    private int lastPage;

    /**
     * Creates the frame.
     *
     * @param input the input
     */
    Frame(DocumentInput input) {
      this.input = input;
    }

    @Override
    public void onOpenDocument(PdfWriter writer, Document document) {
      total = writer.getDirectContent().createTemplate(PAGE_COUNT_WIDTH, PAGE_COUNT_HEIGHT);
      LogoImage image = input.logo();
      logo = image == null ? null : LogoDrawing.prepare(writer, image);
      checkCode = CheckCodeDrawing.draw(writer.getDirectContent(), input.checkLink(), CODE_AREA);
    }

    @Override
    public void onEndPage(PdfWriter writer, Document document) {
      lastPage = writer.getPageNumber();
      PdfContentByte canvas = writer.getDirectContent();
      header(canvas, document);
      if (contents) {
        contentsFooter(canvas, document, writer);
      } else {
        firstFooter(canvas, document);
      }
    }

    @Override
    public void onCloseDocument(PdfWriter writer, Document document) {
      PdfTemplate template = Objects.requireNonNull(total);
      template.beginText();
      template.setFontAndSize(regular, FINE_SIZE);
      template.showText(Integer.toString(lastPage - CERTIFICATE_PAGES));
      template.endText();
    }

    /**
     * The header of every page with the QR code at the top right (FR-010, 047 FR-001).
     *
     * @param canvas the page
     * @param document the document
     */
    private void header(PdfContentByte canvas, Document document) {
      LetterheadValues letterhead = input.letterhead();
      float top = document.getPageSize().getHeight() - HEADER_TOP;
      float left = SIDE;
      LogoDrawing.PlacedLogo placed = logo;
      if (placed != null) {
        // The logo stands left of the name (022 FR-004); the text moves by its width.
        placed.image().setAbsolutePosition(SIDE, top - placed.height());
        canvas.addImage(placed.image());
        left = SIDE + placed.width() + LogoDrawing.GAP;
      }
      float right = document.getPageSize().getWidth() - SIDE - CODE_AREA - WIDE_GAP;
      canvas.addTemplate(
          Objects.requireNonNull(checkCode),
          document.getPageSize().getWidth() - SIDE - CODE_AREA,
          top - CODE_AREA);
      ColumnText column = new ColumnText(canvas);
      column.setSimpleColumn(left, top - HEADER_HEIGHT, right, top);
      Paragraph name =
          headLine(PdfText.printable(input.organisationName()), font(bold, NAME_SIZE), placed);
      column.addElement(name);
      if (letterhead.website() != null) {
        column.addElement(
            headLine(PdfText.printable(letterhead.website()), font(regular, NOTE_SIZE), placed));
      }
      Paragraph title =
          headLine(contents ? "Inhalt" : "Versicherungsschein", font(bold, TITLE_SIZE), placed);
      title.setSpacingBefore(2);
      column.addElement(title);
      String office =
          Stream.of(
                  letterhead.managerName() == null
                      ? null
                      : "Geschäftsführer: " + letterhead.managerName(),
                  oneLine(letterhead.officeAddress()),
                  letterhead.officePhone() == null ? null : "Tel. " + letterhead.officePhone())
              .filter(Objects::nonNull)
              .collect(Collectors.joining(" · "));
      if (!office.isEmpty()) {
        column.addElement(
            headLine(
                "Geschäftsstelle: " + PdfText.printable(office), font(regular, FINE_SIZE), placed));
      }
      String board =
          Stream.of(letterhead.chairman(), oneLine(letterhead.board()))
              .filter(Objects::nonNull)
              .collect(Collectors.joining(", "));
      if (!board.isEmpty()) {
        column.addElement(
            headLine("Vorstand: " + PdfText.printable(board), font(regular, FINE_SIZE), placed));
      }
      if (ColumnText.hasMoreText(column.go())) {
        throw new LetterheadTooLongException(LetterheadTooLongException.Part.HEADER);
      }
    }

    /**
     * A line of the head. Next to a logo the text column is narrower, so the lines are set closer
     * (1.2 times the font size instead of 1.5, Jochen 2026-12-22); without logo the head stays as
     * before (022 FR-004, SC-005).
     *
     * @param text the text
     * @param font the font
     * @param placed the logo, or {@code null}
     * @return the paragraph
     */
    private Paragraph headLine(String text, Font font, LogoDrawing.@Nullable PlacedLogo placed) {
      Paragraph line = new Paragraph(text, font);
      if (placed != null) {
        line.setLeading(font.getSize() * HEAD_LEADING_WITH_LOGO);
      }
      return line;
    }

    /**
     * The footer of page 1: chairman, manager, office and bank account of the association.
     *
     * @param canvas the page
     * @param document the document
     */
    private void firstFooter(PdfContentByte canvas, Document document) {
      LetterheadValues letterhead = input.letterhead();
      String bank =
          Stream.of(
                  letterhead.bankAccountHolder(),
                  letterhead.bankIban() == null ? null : "IBAN " + spaced(letterhead.bankIban()),
                  letterhead.bankName())
              .filter(Objects::nonNull)
              .collect(Collectors.joining(", "));
      List<String> parts = new ArrayList<>();
      if (letterhead.chairman() != null) {
        parts.add("1. Vorsitzender: " + letterhead.chairman());
      }
      if (letterhead.managerName() != null) {
        parts.add("Geschäftsführer: " + letterhead.managerName());
      }
      if (letterhead.officeAddress() != null) {
        parts.add("Geschäftsstelle: " + oneLine(letterhead.officeAddress()));
      }
      if (!bank.isEmpty()) {
        parts.add("Bankverbindung: " + bank);
      }
      if (!footerText(canvas, document, PdfText.printable(String.join(" · ", parts)))) {
        throw new LetterheadTooLongException(LetterheadTooLongException.Part.FOOTER);
      }
    }

    /**
     * The footer of the contents with „Seite n von m“; the certificate does not count (FR-007).
     *
     * @param canvas the page
     * @param document the document
     * @param writer the writer
     */
    private void contentsFooter(PdfContentByte canvas, Document document, PdfWriter writer) {
      String text =
          PdfText.printable(input.content().policyholder().displayName())
              + " · Positionen: "
              + input.content().positions().size()
              + " · Mandat "
              + input.mandateNumber()
              + " · Stand "
              + PdfText.dateTime(input.closedAt());
      String page = "Seite " + (writer.getPageNumber() - CERTIFICATE_PAGES) + " von ";
      float right = document.getPageSize().getWidth() - SIDE;
      float pageStart = right - PAGE_COUNT_WIDTH - regular.getWidthPoint(page, FINE_SIZE);
      // A long name wraps instead of being shortened (FR-007); the page number stays right.
      ColumnText column = new ColumnText(canvas);
      column.setSimpleColumn(SIDE, FOOTER_BOTTOM, pageStart - GAP, BOTTOM - FOOTER_GAP);
      Paragraph footer = new Paragraph(text, font(regular, FINE_SIZE));
      footer.setLeading(FOOTER_LEADING);
      column.addElement(footer);
      if (ColumnText.hasMoreText(column.go())) {
        throw new IllegalStateException("footer of the contents does not fit");
      }
      float y = BOTTOM - FOOTER_GAP - FOOTER_LEADING;
      ColumnText.showTextAligned(
          canvas, Element.ALIGN_LEFT, new Phrase(page, font(regular, FINE_SIZE)), pageStart, y, 0);
      canvas.addTemplate(Objects.requireNonNull(total), right - PAGE_COUNT_WIDTH, y);
    }

    /**
     * Writes a footer text in the bottom margin.
     *
     * @param canvas the page
     * @param document the document
     * @param text the text
     * @return whether it fits
     */
    private boolean footerText(PdfContentByte canvas, Document document, String text) {
      ColumnText column = new ColumnText(canvas);
      column.setSimpleColumn(
          SIDE, FOOTER_BOTTOM, document.getPageSize().getWidth() - SIDE, BOTTOM - FOOTER_GAP);
      column.addElement(new Paragraph(text, font(regular, LABEL_SIZE)));
      return !ColumnText.hasMoreText(column.go());
    }
  }

  // ---------------------------------------------------------------- helpers

  /**
   * A font.
   *
   * @param base regular or bold
   * @param size the size in points
   * @return the font
   */
  private Font font(BaseFont base, float size) {
    return new Font(base, size);
  }

  /**
   * A paragraph with spaces before and after.
   *
   * @param text the text
   * @param font the font
   * @param before space before
   * @param after space after
   * @return the paragraph
   */
  private Paragraph paragraph(String text, Font font, float before, float after) {
    Paragraph paragraph = new Paragraph(PdfText.printable(text), font);
    paragraph.setSpacingBefore(before);
    paragraph.setSpacingAfter(after);
    return paragraph;
  }

  /**
   * The label of a field.
   *
   * @param text the label
   * @return the phrase
   */
  private Phrase label(String text) {
    return new Phrase(text, font(regular, LABEL_SIZE));
  }

  /**
   * A framed field cell with its label.
   *
   * @param label the label
   * @param colspan the columns it spans
   * @return the cell
   */
  private PdfPCell cell(Phrase label, int colspan) {
    PdfPCell cell = new PdfPCell();
    cell.setColspan(colspan);
    cell.setBorderWidth(BORDER_WIDTH);
    cell.setPadding(FIELD_PADDING);
    Paragraph caption = new Paragraph(label);
    caption.setLeading(LABEL_SIZE * FIELD_LEADING);
    cell.addElement(caption);
    return cell;
  }

  /**
   * A field with label and value.
   *
   * @param table the table
   * @param label the label
   * @param value the value
   * @param colspan the columns it spans
   */
  private void field(PdfPTable table, String label, String value, int colspan) {
    PdfPCell cell = cell(label(label), colspan);
    Paragraph text = new Paragraph(PdfText.printable(value), font(regular, TEXT_SIZE));
    text.setLeading(TEXT_SIZE * FIELD_LEADING);
    cell.addElement(text);
    table.addCell(cell);
  }

  /**
   * A row with label and amount.
   *
   * @param table the table
   * @param label the label
   * @param amount the amount, or {@code null} for none
   * @param font the font
   */
  private void amountRow(PdfPTable table, String label, @Nullable BigDecimal amount, Font font) {
    PdfPCell text = new PdfPCell(new Phrase(PdfText.printable(label), font));
    text.setBorder(Rectangle.NO_BORDER);
    text.setPaddingTop(AMOUNT_PADDING);
    text.setPaddingBottom(AMOUNT_PADDING);
    table.addCell(text);
    table.addCell(amountCell(amount, font));
  }

  /**
   * An amount in whole euros, right aligned.
   *
   * @param amount the amount, or {@code null} for an empty cell
   * @param font the font
   * @return the cell
   */
  private PdfPCell amountCell(@Nullable BigDecimal amount, Font font) {
    PdfPCell cell =
        new PdfPCell(new Phrase(amount == null ? "" : PdfText.euros(amount) + " €", font));
    cell.setBorder(Rectangle.NO_BORDER);
    cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
    cell.setPaddingTop(AMOUNT_PADDING);
    cell.setPaddingBottom(AMOUNT_PADDING);
    return cell;
  }

  /**
   * The total of positions, amount times quantity.
   *
   * @param positions the positions
   * @return the total
   */
  private static BigDecimal sumOf(List<Position> positions) {
    return positions.stream()
        .map(p -> p.amount().multiply(BigDecimal.valueOf(p.quantity())))
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  /**
   * The building of a group, only if the mandate has more than one building.
   *
   * @param content the content
   * @param group the group
   * @return the name, or {@code null}
   */
  private static @Nullable String buildingName(MandateContent content, PositionGroup group) {
    if (group.buildingId() == null || content.buildings().size() < 2) {
      return null;
    }
    return content.buildings().stream()
        .filter(b -> b.id().equals(group.buildingId()))
        .map(Building::name)
        .findFirst()
        .orElse(null);
  }

  /**
   * Bank name and BIC of the account of the policyholder, as at closing.
   *
   * @param input the input
   * @param account the account, if any
   * @return the bank connection, or empty
   */
  private static String bank(DocumentInput input, MandateContent.@Nullable BankAccount account) {
    if (account == null) {
      return "";
    }
    return Stream.of(input.bankName(), input.bic())
        .filter(Objects::nonNull)
        .collect(Collectors.joining(", "));
  }

  /**
   * Net or gross for a mandate opting for VAT (018).
   *
   * @param vatDeductible whether the mandate opts
   * @param sum the sum
   * @return the suffix, or empty
   */
  private static String basis(@Nullable Boolean vatDeductible, String sum) {
    if (!Boolean.TRUE.equals(vatDeductible) || !SUMS.containsKey(sum)) {
      return "";
    }
    return "householdContents".equals(sum) ? " (brutto)" : " (netto)";
  }

  /**
   * The German name of the kind of contract.
   *
   * @param kind the kind
   * @return the name
   */
  private static String kindName(VersionKind kind) {
    return switch (kind) {
      case NEW -> "Neuaufnahme";
      case INCREASE -> "Erhöhung";
      case DECREASE -> "Reduzierung";
      case DATA_CHANGE -> "Datenänderung";
    };
  }

  /**
   * The abbreviation of a yield unit; decitonnes if missing.
   *
   * @param unit the unit
   * @return the abbreviation
   */
  private static String unit(@Nullable HarvestYieldUnit unit) {
    if (unit == null) {
      return "dt";
    }
    return switch (unit) {
      case QUINTAL -> "dt";
      case KILOGRAM -> "kg";
      case TONNE -> "t";
      case LITRE -> "l";
      case PIECE -> "Stück";
    };
  }

  /**
   * An IBAN in groups of four.
   *
   * @param iban the IBAN
   * @return the grouped IBAN
   */
  private static String spaced(String iban) {
    return iban.replaceAll("(.{4})(?!$)", "$1 ");
  }

  /**
   * A text or empty.
   *
   * @param text the text
   * @return the text, or empty
   */
  private static String orEmpty(@Nullable String text) {
    return text == null ? "" : text;
  }

  /**
   * Two texts joined by a space, missing ones left out.
   *
   * @param first the first
   * @param second the second
   * @return the joined text
   */
  private static String joined(@Nullable String first, @Nullable String second) {
    return Stream.of(first, second)
        .filter(Objects::nonNull)
        .filter(s -> !s.isBlank())
        .collect(Collectors.joining(" "));
  }

  /**
   * A text of several lines in one line.
   *
   * @param text the text
   * @return the line, or {@code null}
   */
  private static @Nullable String oneLine(@Nullable String text) {
    return text == null ? null : text.replace('\n', ',').replace(",", ", ").replaceAll(" +", " ");
  }

  /**
   * Number and label of a sum.
   *
   * @param sum the field name of the sum
   * @return the label
   */
  private static String sumLabel(String sum) {
    return Objects.requireNonNull(SUMS.get(sum));
  }

  /**
   * Number and label of each sum in the order of the document.
   *
   * @return the labels
   */
  private static Map<String, String> sumLabels() {
    Map<String, String> labels = new LinkedHashMap<>();
    labels.put("harvestValue", "1) Erntewert/Vorräte aus alter Ernte");
    labels.put("deadStock", "2a) Totes Inventar");
    labels.put("deadStockCommercial", "2b) Totes Inventar Gewerbebetrieb");
    labels.put("deadStockSingleItems", "2c) Totes Inventar Einzelstücke");
    labels.put("livestock", "3) Lebendes Inventar");
    labels.put("householdContents", "4) Häusliches Inventar");
    labels.put("precautionaryCover", "5) Vorsorgeversicherung");
    labels.put("fireBrigadeCosts", "6) Feuerwehrkosten");
    labels.put("clearanceAndSalvageCosts", "7) Aufräumungs- und Rettungskosten");
    return labels;
  }
}
