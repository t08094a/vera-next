package de.vera.next.reference.internal.genesis;

import de.vera.next.reference.internal.ReferenceRejectedException;
import de.vera.next.reference.internal.RejectionReason;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.jspecify.annotations.Nullable;

/**
 * Reads the yields per hectare from table 41241-0001 in the flat file format „ffcsv“ (014 FR-013,
 * FR-015; research R6). The columns are found by their English names; values come one per row. Per
 * crop the newest harvest year with a number counts. GENESIS may send the file in a ZIP archive,
 * which is unpacked with a size limit.
 */
public final class GenesisYields {

  /** Table of the yields. */
  public static final String TABLE = "41241-0001";

  /** Oldest harvest year used, in years before the current one. */
  static final int OLDEST_YEARS = 3;

  /** Read buffer for archives. */
  private static final int BUFFER = 8192;

  /** Largest unpacked file. */
  static final int MAX_BYTES = 2 * 1024 * 1024;

  /** A year. */
  private static final Pattern YEAR = Pattern.compile("[0-9]{4}");

  /** A value as GENESIS writes it: digits with comma or dot and decimals. */
  private static final Pattern VALUE = Pattern.compile("[0-9]{1,5}(?:[.,][0-9]{1,3})?");

  /** Utility class. */
  private GenesisYields() {}

  /**
   * A yield of a crop.
   *
   * @param harvestYear the harvest year
   * @param yieldPerHectare dt/ha with one decimal
   */
  public record Yield(int harvestYear, BigDecimal yieldPerHectare) {}

  /**
   * Reads the yields.
   *
   * @param body the answer of GENESIS, CSV or ZIP
   * @param currentYear the current year
   * @return the yield per crop that the table has; always with {@link Culture#GRAIN}
   * @throws ReferenceRejectedException if the columns are unknown, grain is missing or a value is
   *     implausible
   */
  public static Map<Culture, Yield> read(byte[] body, int currentYear) {
    String text = new String(unpacked(body), StandardCharsets.UTF_8);
    if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
      text = text.substring(1);
    }
    List<String> lines = text.lines().filter(line -> !line.isBlank()).toList();
    if (lines.isEmpty()) {
      throw new ReferenceRejectedException(RejectionReason.PAGE_CHANGED, "empty table");
    }
    List<String> header = cells(lines.getFirst());
    int time = header.indexOf("time");
    int value = header.indexOf("value");
    int unit = header.indexOf("value_unit");
    int variable = header.indexOf("value_variable_label");
    List<Integer> labels = new ArrayList<>();
    for (int i = 0; i < header.size(); i++) {
      if (header.get(i).endsWith("_variable_attribute_label")) {
        labels.add(i);
      }
    }
    if (time < 0 || value < 0 || unit < 0 || variable < 0 || labels.isEmpty()) {
      throw new ReferenceRejectedException(RejectionReason.PAGE_CHANGED, "columns");
    }
    Map<Culture, Yield> yields = new EnumMap<>(Culture.class);
    for (String line : lines.subList(1, lines.size())) {
      List<String> row = cells(line);
      if (row.size() != header.size()
          || !row.get(variable).toLowerCase(Locale.GERMAN).contains("hektarertr")
          || !YEAR.matcher(row.get(time)).matches()
          || !VALUE.matcher(row.get(value)).matches()) {
        continue;
      }
      Culture culture = culture(row, labels);
      if (culture == null) {
        continue;
      }
      if (!"dt/ha".equalsIgnoreCase(row.get(unit).strip())) {
        throw new ReferenceRejectedException(RejectionReason.IMPLAUSIBLE, "unit");
      }
      int year = Integer.parseInt(row.get(time));
      if (year > currentYear || year < currentYear - OLDEST_YEARS) {
        continue;
      }
      Yield found =
          new Yield(
              year,
              new BigDecimal(row.get(value).replace(',', '.')).setScale(1, RoundingMode.HALF_UP));
      Yield known = yields.get(culture);
      if (known == null || known.harvestYear() < year) {
        yields.put(culture, found);
      }
    }
    if (!yields.containsKey(Culture.GRAIN)) {
      throw new ReferenceRejectedException(RejectionReason.ROW_MISSING, Culture.GRAIN.name());
    }
    for (Map.Entry<Culture, Yield> entry : yields.entrySet()) {
      if (!entry.getKey().plausible(entry.getValue().yieldPerHectare())) {
        throw new ReferenceRejectedException(RejectionReason.IMPLAUSIBLE, entry.getKey().name());
      }
    }
    return Map.copyOf(yields);
  }

  /**
   * The crop of a row.
   *
   * @param row the cells
   * @param labels the columns with labels of attributes
   * @return the crop, or {@code null}
   */
  private static @Nullable Culture culture(List<String> row, List<Integer> labels) {
    for (int column : labels) {
      for (Culture culture : Culture.values()) {
        if (culture.names(row.get(column))) {
          return culture;
        }
      }
    }
    return null;
  }

  /**
   * The cells of a line, separated by semicolons, quotes removed.
   *
   * @param line the line
   * @return the cells
   */
  private static List<String> cells(String line) {
    List<String> cells = new ArrayList<>();
    for (String cell : line.split(";", -1)) {
      String stripped = cell.strip();
      if (stripped.length() >= 2 && stripped.startsWith("\"") && stripped.endsWith("\"")) {
        stripped = stripped.substring(1, stripped.length() - 1);
      }
      cells.add(stripped);
    }
    return cells;
  }

  /**
   * The CSV file: the body itself, or the first CSV entry of a ZIP archive.
   *
   * @param body the answer
   * @return the CSV bytes
   */
  static byte[] unpacked(byte[] body) {
    if (body.length < 2 || body[0] != 'P' || body[1] != 'K') {
      return body;
    }
    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(body))) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (!entry.isDirectory() && entry.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
          return limited(zip);
        }
      }
    } catch (IOException e) {
      throw new ReferenceRejectedException(RejectionReason.PAGE_CHANGED, "archive");
    }
    throw new ReferenceRejectedException(RejectionReason.PAGE_CHANGED, "no CSV in archive");
  }

  /**
   * Reads an entry up to the limit.
   *
   * @param zip the archive at the entry
   * @return the bytes
   * @throws IOException if reading fails
   */
  private static byte[] limited(ZipInputStream zip) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buffer = new byte[BUFFER];
    int read;
    while ((read = zip.read(buffer)) > 0) {
      if (out.size() + read > MAX_BYTES) {
        throw new ReferenceRejectedException(RejectionReason.TOO_LARGE, null);
      }
      out.write(buffer, 0, read);
    }
    return out.toByteArray();
  }
}
