package de.vera.next.mandate.internal.document;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** Text of the insurance certificate: amounts, dates and printable characters (021 FR-008). */
public final class PdfText {

  /** Factor of a percentage. */
  private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

  /** Time zone of the document. */
  static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Windows-1252, the encoding of the standard font (research R2). */
  private static final Charset WIN_ANSI = Charset.forName("windows-1252");

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

  private static final DateTimeFormatter DATE_TIME =
      DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(BERLIN);

  /** Utility class. */
  private PdfText() {}

  /**
   * An amount in whole euros, rounded half up, with thousands separator (FR-008).
   *
   * @param amount the amount
   * @return for example {@code 1.235}
   */
  public static String euros(BigDecimal amount) {
    DecimalFormat format =
        new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.GERMANY));
    return format.format(amount.setScale(0, RoundingMode.HALF_UP));
  }

  /**
   * A number with up to three decimals in German format, for areas, yields and prices.
   *
   * @param value the value
   * @return for example {@code 12,5}
   */
  public static String number(BigDecimal value) {
    DecimalFormat format =
        new DecimalFormat("#,##0.###", DecimalFormatSymbols.getInstance(Locale.GERMANY));
    return format.format(value);
  }

  /**
   * A share in percent with one decimal.
   *
   * @param part the part
   * @param total the total
   * @return for example {@code 10,0}, or {@code 0,0} without total
   */
  public static String percent(BigDecimal part, BigDecimal total) {
    if (total.signum() == 0) {
      return "0,0";
    }
    BigDecimal share = part.multiply(HUNDRED).divide(total, 1, RoundingMode.HALF_UP);
    return share.toPlainString().replace('.', ',');
  }

  /**
   * A date in German format.
   *
   * @param date the date, or {@code null}
   * @return for example {@code 01.01.2026}, or an empty text
   */
  public static String date(@Nullable LocalDate date) {
    return date == null ? "" : DATE.format(date);
  }

  /**
   * A time in German format in Europe/Berlin.
   *
   * @param time the time
   * @return for example {@code 22.12.2026 10:15}
   */
  public static String dateTime(Instant time) {
    return DATE_TIME.format(time);
  }

  /**
   * Replaces characters the standard font cannot show by „?“ (research R2), so no text breaks the
   * document; control characters except line breaks become spaces.
   *
   * @param text the text, or {@code null}
   * @return the printable text, empty for {@code null}
   */
  public static String printable(@Nullable String text) {
    if (text == null) {
      return "";
    }
    CharsetEncoder encoder = WIN_ANSI.newEncoder();
    StringBuilder out = new StringBuilder(text.length());
    text.codePoints()
        .forEach(c -> {
          if (c == '\n') {
            out.append('\n');
          } else if (Character.isISOControl(c)) {
            out.append(' ');
          } else if (Character.isBmpCodePoint(c) && encoder.canEncode((char) c)) {
            out.appendCodePoint(c);
          } else {
            out.append('?');
          }
        });
    return out.toString();
  }
}
