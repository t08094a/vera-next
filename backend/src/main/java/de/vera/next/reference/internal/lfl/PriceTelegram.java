package de.vera.next.reference.internal.lfl;

import de.vera.next.reference.internal.ReferenceRejectedException;
import de.vera.next.reference.internal.RejectionReason;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.Nullable;

/**
 * Reads the prices for grain and oilseeds from an LfL-Preistelegramm (014 FR-017, FR-018; research
 * R7, R13): text only, with limits on size, pages and memory, without AI. The table is found by its
 * text, not by its number, and each row gives its value of the newest calendar week.
 */
public final class PriceTelegram {

  /** Largest file. */
  public static final int MAX_BYTES = 5 * 1024 * 1024;

  /** Most pages read. */
  static final int MAX_PAGES = 10;

  /** Highest calendar week. */
  private static final int MAX_WEEK = 53;

  /** Start of every PDF. */
  private static final byte[] HEADER = "%PDF-".getBytes(StandardCharsets.US_ASCII);

  /** Memory for the parser. */
  private static final long MAX_MEMORY = 32L * 1024 * 1024;

  /** Rows that are read, in the order of the telegram. */
  public enum Row {
    /** B-Weizen. */
    WHEAT_BREAD("B-Weizen", 5, 100),
    /** Braugerste. */
    MALTING_BARLEY("Braugerste", 5, 100),
    /** Futtergerste. */
    FEED_BARLEY("Futtergerste", 5, 100),
    /** Körnermais. */
    GRAIN_MAIZE("Körnermais", 5, 100),
    /** Raps. */
    RAPESEED("Raps", 10, 150),
    /** Sojabohnen. */
    SOYBEANS("Sojabohnen", 10, 150);

    private final String label;
    private final BigDecimal min;
    private final BigDecimal max;

    /**
     * A row.
     *
     * @param label the text of the row
     * @param min smallest plausible price in €/dt
     * @param max largest plausible price in €/dt
     */
    Row(String label, int min, int max) {
      this.label = label;
      this.min = BigDecimal.valueOf(min);
      this.max = BigDecimal.valueOf(max);
    }
  }

  /**
   * The prices of an issue.
   *
   * @param month the issue month
   * @param calendarWeek the newest week of the table
   * @param editedOn the date of „Bearbeitungsstand“, or {@code null}
   * @param prices the price per row in €/dt without VAT
   */
  public record Prices(
      YearMonth month,
      int calendarWeek,
      @Nullable LocalDate editedOn,
      Map<Row, BigDecimal> prices) {

    /**
     * Copies the prices.
     *
     * @param month the issue month
     * @param calendarWeek the newest week
     * @param editedOn the date of „Bearbeitungsstand“
     * @param prices the prices
     */
    public Prices {
      prices = Map.copyOf(prices);
    }
  }

  /** „für November 2026“. */
  private static final Pattern MONTH =
      Pattern.compile("Preistelegramm\\s+für\\s+([A-Za-zä]{3,9})\\s+(20[0-9]{2})");

  /** „Bearbeitungsstand: 01.12.2026“. */
  private static final Pattern EDITED =
      Pattern.compile("Bearbeitungsstand:?\\s*([0-9]{2}\\.[0-9]{2}\\.[0-9]{4})");

  /** Start of the table. */
  private static final Pattern TABLE =
      Pattern.compile("Preise\\s+für\\s+Getreide\\s+und\\s+Ölsaaten");

  /** Week of a column. */
  private static final Pattern WEEK = Pattern.compile("KW\\s?([0-9]{1,2})");

  /** A price as written: up to three digits, comma and up to two decimals. */
  private static final Pattern PRICE = Pattern.compile("[0-9]{1,3}(?:,[0-9]{1,2})?");

  /** Most tokens between a label and its third price. */
  private static final int MAX_TOKENS = 20;

  /** Columns with prices before the changes. */
  private static final int WEEKS = 3;

  private static final DateTimeFormatter GERMAN_DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu");

  /** Utility class. */
  private PriceTelegram() {}

  /**
   * Reads an issue.
   *
   * @param pdf the file
   * @param expected the month of the link text
   * @return the prices
   * @throws ReferenceRejectedException if the file is no readable PDF, a row is missing or a value
   *     is implausible
   */
  public static Prices read(byte[] pdf, YearMonth expected) {
    if (pdf.length > MAX_BYTES) {
      throw new ReferenceRejectedException(RejectionReason.TOO_LARGE, null);
    }
    return parse(text(pdf), expected);
  }

  /**
   * The text of a PDF.
   *
   * @param pdf the file
   * @return the text of at most {@link #MAX_PAGES} pages
   */
  static String text(byte[] pdf) {
    if (pdf.length < HEADER.length || !Arrays.equals(Arrays.copyOf(pdf, HEADER.length), HEADER)) {
      throw new ReferenceRejectedException(RejectionReason.NOT_PDF, "no PDF header");
    }
    try (PDDocument document =
        Loader.loadPDF(
            pdf, "", null, null, MemoryUsageSetting.setupMainMemoryOnly(MAX_MEMORY).streamCache)) {
      if (document.getNumberOfPages() > MAX_PAGES) {
        throw new ReferenceRejectedException(RejectionReason.NOT_PDF, "too many pages");
      }
      PDFTextStripper stripper = new PDFTextStripper();
      stripper.setSortByPosition(true);
      stripper.setEndPage(MAX_PAGES);
      return stripper.getText(document);
    } catch (IOException | RuntimeException e) {
      if (e instanceof ReferenceRejectedException rejected) {
        throw rejected;
      }
      throw new ReferenceRejectedException(RejectionReason.NOT_PDF, "unreadable");
    }
  }

  /**
   * Reads the prices from the text.
   *
   * @param text the text of the telegram
   * @param expected the month of the link text
   * @return the prices
   */
  static Prices parse(String text, YearMonth expected) {
    Matcher month = MONTH.matcher(text);
    if (!month.find()) {
      throw new ReferenceRejectedException(RejectionReason.PAGE_CHANGED, "no issue month");
    }
    Integer number = LfLOverviewPage.MONTHS.get(month.group(1).toLowerCase(Locale.GERMAN));
    if (number == null
        || !YearMonth.of(Integer.parseInt(month.group(2)), number).equals(expected)) {
      throw new ReferenceRejectedException(RejectionReason.IMPLAUSIBLE, "issue month differs");
    }
    Matcher table = TABLE.matcher(text);
    if (!table.find()) {
      throw new ReferenceRejectedException(RejectionReason.ROW_MISSING, "no grain table");
    }
    String section = text.substring(table.end());
    int week = newestWeek(section);
    List<String> tokens = List.of(section.split("\\s+"));
    Map<Row, BigDecimal> prices = new EnumMap<>(Row.class);
    for (Row row : Row.values()) {
      BigDecimal price = price(tokens, row);
      if (price.compareTo(row.min) < 0 || price.compareTo(row.max) > 0) {
        throw new ReferenceRejectedException(RejectionReason.IMPLAUSIBLE, row.name());
      }
      prices.put(row, price);
    }
    return new Prices(expected, week, editedOn(text), prices);
  }

  /**
   * The newest of the three weeks of the table.
   *
   * @param section the text from the table on
   * @return the week
   */
  private static int newestWeek(String section) {
    Matcher weeks = WEEK.matcher(section);
    List<Integer> found = new ArrayList<>();
    while (found.size() < WEEKS && weeks.find()) {
      found.add(Integer.parseInt(weeks.group(1)));
    }
    if (found.size() < WEEKS) {
      throw new ReferenceRejectedException(RejectionReason.ROW_MISSING, "no weeks");
    }
    int week = found.get(WEEKS - 1);
    if (week < 1 || week > MAX_WEEK) {
      throw new ReferenceRejectedException(RejectionReason.IMPLAUSIBLE, "week");
    }
    return week;
  }

  /**
   * The price of the newest week of a row: the third price after its label.
   *
   * @param tokens the words of the section
   * @param row the row
   * @return the price
   */
  private static BigDecimal price(List<String> tokens, Row row) {
    int start = tokens.indexOf(row.label);
    if (start < 0) {
      throw new ReferenceRejectedException(RejectionReason.ROW_MISSING, row.name());
    }
    int seen = 0;
    for (int i = start + 1; i < tokens.size() && i <= start + MAX_TOKENS; i++) {
      if (PRICE.matcher(tokens.get(i)).matches()) {
        seen++;
        if (seen == WEEKS) {
          return new BigDecimal(tokens.get(i).replace(',', '.'));
        }
      }
    }
    throw new ReferenceRejectedException(RejectionReason.ROW_MISSING, row.name());
  }

  /**
   * The date of „Bearbeitungsstand“.
   *
   * @param text the text
   * @return the date, or {@code null}
   */
  private static @Nullable LocalDate editedOn(String text) {
    Matcher edited = EDITED.matcher(text);
    if (!edited.find()) {
      return null;
    }
    try {
      return LocalDate.parse(edited.group(1), GERMAN_DATE);
    } catch (DateTimeParseException e) {
      return null;
    }
  }
}
