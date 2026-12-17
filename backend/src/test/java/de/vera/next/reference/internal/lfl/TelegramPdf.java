package de.vera.next.reference.internal.lfl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * Builds a synthetic telegram in the layout of issue 11/2026 (the real PDF is not copied, research
 * R8): header, a table of other prices, the grain table with three weeks and foreign text between
 * numbers, and the footer with „Bearbeitungsstand“.
 */
public final class TelegramPdf {

  /** Utility class. */
  private TelegramPdf() {}

  /**
   * The lines of a telegram.
   *
   * @param month „November 2026“
   * @param wheat the third price of B-Weizen, for example „19,0“
   * @return the lines
   */
  public static List<String> lines(String month, String wheat) {
    return List.of(
        "LfL-Preistelegramm für " + month,
        "Tabelle 1: Schlachtschweine KW46 KW47 KW48",
        "Schweine E 1,85 1,86 1,87 +0.5%",
        "Tabelle 3: Niveau und Änderungen der Preise für Getreide und Ölsaaten",
        "Erzeugnis KW46 KW47 KW48 Vorwoche Vorjahr Vorjahr in %",
        "B-Weizen 18,4 18,5 " + wheat + " +2.7% 16,9 +12.4%",
        "Milchmarkt Braugerste 21,0 21,2 21,4 +0.9% 22,0 -2.7%",
        "Futtergerste 15,6 Details: siehe Abbildung 15,7 15,9 +1.3% 15,0 +6.0%",
        "Körnermais 17,9 18,0 18,1 +0.6% 17,5 +3.4%",
        "Raps 46,2 46,5 47,0 +1.1% 44,1 +6.6%",
        "Sojabohnen 39,0 39,4 39,8 +1.0% 38,2 +4.2%",
        "netto, konventionelle Ware, frei Lager Erfasser. Quelle: BBV Marktberichtstelle",
        "Bearbeitungsstand: 01.12.2026");
  }

  /**
   * Writes lines into a PDF.
   *
   * @param lines the lines, one per row from the top
   * @param pages the number of pages
   * @return the bytes
   */
  public static byte[] pdf(List<String> lines, int pages) {
    try (PDDocument document = new PDDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
      for (int p = 0; p < pages; p++) {
        PDPage page = new PDPage();
        document.addPage(page);
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
          float y = 750;
          for (String line : p == 0 ? lines : List.of("Seite " + (p + 1))) {
            content.beginText();
            content.setFont(font, 10);
            content.newLineAtOffset(40, y);
            content.showText(line);
            content.endText();
            y -= 16;
          }
        }
      }
      document.save(out);
      return out.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
