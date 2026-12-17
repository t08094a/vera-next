package de.vera.next.reference.internal.lfl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.reference.internal.ReferenceRejectedException;
import de.vera.next.reference.internal.RejectionReason;
import de.vera.next.reference.internal.lfl.PriceTelegram.Prices;
import de.vera.next.reference.internal.lfl.PriceTelegram.Row;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reading the grain table of the LfL-Preistelegramm (014 T026, research R7). */
class PriceTelegramTest {

  private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);

  /**
   * Asserts the reason of a refusal.
   *
   * @param pdf the file
   * @param reason the expected reason
   */
  private static void refused(byte[] pdf, RejectionReason reason) {
    assertThatThrownBy(() -> PriceTelegram.read(pdf, NOVEMBER))
        .isInstanceOfSatisfying(
            ReferenceRejectedException.class, e -> assertThat(e.reason()).isEqualTo(reason));
  }

  /** Sechs Preise der neuesten Woche, KW, Ausgabemonat und Bearbeitungsstand. */
  @Test
  @DisplayName("Sechs Preise der neuesten Woche, KW, Ausgabemonat und Bearbeitungsstand")
  void readsSixPrices() {
    Prices prices =
        PriceTelegram.read(
            TelegramPdf.pdf(TelegramPdf.lines("November 2026", "19,0"), 1), NOVEMBER);

    assertThat(prices.month()).isEqualTo(NOVEMBER);
    assertThat(prices.calendarWeek()).isEqualTo(48);
    assertThat(prices.editedOn()).isEqualTo(LocalDate.of(2026, 12, 1));
    assertThat(prices.prices())
        .containsEntry(Row.WHEAT_BREAD, new BigDecimal("19.0"))
        .containsEntry(Row.MALTING_BARLEY, new BigDecimal("21.4"))
        .containsEntry(Row.FEED_BARLEY, new BigDecimal("15.9"))
        .containsEntry(Row.GRAIN_MAIZE, new BigDecimal("18.1"))
        .containsEntry(Row.RAPESEED, new BigDecimal("47.0"))
        .containsEntry(Row.SOYBEANS, new BigDecimal("39.8"))
        .hasSize(6);
  }

  /** Fehlende Zeile: ROW_MISSING. */
  @Test
  @DisplayName("Fehlende Zeile: ROW_MISSING")
  void missingRow() {
    List<String> lines = new ArrayList<>(TelegramPdf.lines("November 2026", "19,0"));
    lines.removeIf(line -> line.startsWith("Raps"));

    refused(TelegramPdf.pdf(lines, 1), RejectionReason.ROW_MISSING);
  }

  /** Unplausibler Preis: IMPLAUSIBLE. */
  @Test
  @DisplayName("Unplausibler Preis: IMPLAUSIBLE")
  void implausible() {
    refused(
        TelegramPdf.pdf(TelegramPdf.lines("November 2026", "190,0"), 1),
        RejectionReason.IMPLAUSIBLE);
  }

  /** Anderer Ausgabemonat als im Linktext: IMPLAUSIBLE. */
  @Test
  @DisplayName("Anderer Ausgabemonat als im Linktext: IMPLAUSIBLE")
  void otherMonth() {
    refused(
        TelegramPdf.pdf(TelegramPdf.lines("Oktober 2026", "19,0"), 1), RejectionReason.IMPLAUSIBLE);
  }

  /** Kein PDF: NOT_PDF; mehr als zehn Seiten: NOT_PDF. */
  @Test
  @DisplayName("Kein PDF: NOT_PDF; mehr als zehn Seiten: NOT_PDF")
  void notPdf() {
    refused("<html>Fehler</html>".getBytes(StandardCharsets.UTF_8), RejectionReason.NOT_PDF);
    refused("%PDF-1.7 kaputt".getBytes(StandardCharsets.UTF_8), RejectionReason.NOT_PDF);
    refused(
        TelegramPdf.pdf(TelegramPdf.lines("November 2026", "19,0"), 11), RejectionReason.NOT_PDF);
  }

  /** Größer als 5 MB: TOO_LARGE. */
  @Test
  @DisplayName("Größer als 5 MB: TOO_LARGE")
  void tooLarge() {
    byte[] big = new byte[PriceTelegram.MAX_BYTES + 1];
    big[0] = '%';
    refused(big, RejectionReason.TOO_LARGE);
  }
}
