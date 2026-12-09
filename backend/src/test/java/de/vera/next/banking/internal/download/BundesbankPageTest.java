package de.vera.next.banking.internal.download;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.banking.internal.download.BundesbankPage.FileLink;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Reading the download page (007 T036, research R12). */
class BundesbankPageTest {

  private static final URI ORIGIN = URI.create("https://www.bundesbank.de");

  private static final URI PAGE =
      URI.create("https://www.bundesbank.de/de/aufgaben/download-bankleitzahlen-602592");

  private static final String TXT =
      "https://www.bundesbank.de/resource/blob/602632/1eec9c7e103a692143b3f0b93223c71e/"
          + "472B63F073F071307366337C94F8C870/blz-aktuell-txt-data.txt";

  /**
   * A page in the shape of the Bundesbank page (as read on 2026-12-09).
   *
   * @param txtHref the address of the text file
   * @param text the link text
   * @return the page
   */
  static String page(String txtHref, String text) {
    return "<html><body><ul>"
        + "<li><a href=\"/resource/blob/602618/11597e0231662fbd5e3ebf77551036ab/"
        + "472B63F073F071307366337C94F8C870/blz-loeschungen-neu-data.pdf\" class=\"link\">"
        + "<span>BLZ Löschungen zum 7. September 2026</span><span>209 KB, PDF</span></a></li>"
        + "<li><a class=\"download\" href=\""
        + txtHref
        + "\" title=\"x\"><span class=\"title\">"
        + text
        + "</span>\n<span class=\"meta\">2 MB, TXT</span></a></li>"
        + "<li><a href=\"/resource/blob/926192/f59abcdcf30c13019223134473b74fe8/"
        + "472B63F073F071307366337C94F8C870/blz-aktuell-csv-data.csv\">"
        + "Bankleitzahlendateien gültig vom 07.12.2026 bis 07.03.2027</a></li>"
        + "</ul></body></html>";
  }

  /** Findet die Textdatei und ihre Gültigkeit, auch relativ und mit Entität. */
  @Test
  @DisplayName("findet die Textdatei und ihre Gültigkeit, auch relativ und mit Entität")
  void findsTextFile() {
    List<FileLink> absolute =
        BundesbankPage.links(
            page(TXT, "Bankleitzahlendateien gültig vom 07.12.2026 bis 07.03.2027"), PAGE, ORIGIN);
    List<FileLink> relative =
        BundesbankPage.links(
            page(
                TXT.substring("https://www.bundesbank.de".length()),
                "Bankleitzahlendateien g&uuml;ltig vom 07.12.2026 bis 07.03.2027"),
            PAGE,
            ORIGIN);

    FileLink expected =
        new FileLink(URI.create(TXT), LocalDate.of(2026, 12, 7), LocalDate.of(2027, 3, 7));
    assertThat(absolute).containsExactly(expected);
    assertThat(relative).containsExactly(expected);
  }

  /** Liest den Ausschnitt der echten Seite vom 09.12.2026. */
  @Test
  @DisplayName("liest den Ausschnitt der echten Seite vom 09.12.2026")
  void readsRealMarkup() {
    String html =
        "<li class=\"linklist__item\">\n<div class=>\n<a href=\"/resource/blob/602632/"
            + "1eec9c7e103a692143b3f0b93223c71e/472B63F073F071307366337C94F8C870/"
            + "blz-aktuell-txt-data.txt\" target=\"_blank\" rel=\"noopener noreferrer\" "
            + "class=\"collection__link linklist__link linklist__link--blocklist\" =\"\">\n"
            + "<div class=\"teasable__title mb-0\">\n<div class=\"h3\">\n"
            + "<i class=\"fa fa-download\" aria-hidden=\"true\"></i>\nBankleitzahlendateien\n"
            + "<small class=\"d-block teasable__subtitle\">gültig vom 07.12.2026 bis 07.03.2027"
            + "</small>\n</div></div> <div class=\"metadata\">\n<span class=\"teasable__size\">"
            + "\n2 MB,\n</span>\n<span class=\"teasable__format\">\nTXT\n</span></div>\n</a> </div>"
            + "\n</li>\n<a href=\"/resource/blob/602678/29cfb05c25529f60004c27b4ec341e40/"
            + "472B63F073F071307366337C94F8C870/blz-aktuell-txt-zip-data.zip\">ZIP</a>";

    assertThat(BundesbankPage.links(html, PAGE, ORIGIN))
        .containsExactly(
            new FileLink(URI.create(TXT), LocalDate.of(2026, 12, 7), LocalDate.of(2027, 3, 7)));
  }

  /** Angekündigte neue Fassung wird zusätzlich gefunden, früheste zuerst. */
  @Test
  @DisplayName("angekündigte neue Fassung wird zusätzlich gefunden, früheste zuerst")
  void findsAnnouncedVersion() {
    String html =
        page(
                TXT.replace("aktuell", "neu").replace("602632", "602633"),
                "Bankleitzahlendateien gültig vom 08.03.2027 bis 06.06.2027")
            + page(TXT, "Bankleitzahlendateien gültig vom 07.12.2026 bis 07.03.2027");

    assertThat(BundesbankPage.links(html, PAGE, ORIGIN))
        .extracting(FileLink::validFrom)
        .containsExactly(LocalDate.of(2026, 12, 7), LocalDate.of(2027, 3, 8));
  }

  /**
   * Links außerhalb von https://www.bundesbank.de/resource/blob/ werden abgelehnt.
   *
   * @param href the href
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://evil.example/resource/blob/1/blz-aktuell-txt-data.txt",
        "http://www.bundesbank.de/resource/blob/1/blz-aktuell-txt-data.txt",
        "https://user@www.bundesbank.de/resource/blob/1/blz-aktuell-txt-data.txt",
        "https://www.bundesbank.de:8443/resource/blob/1/blz-aktuell-txt-data.txt",
        "https://195.20.0.1/resource/blob/1/blz-aktuell-txt-data.txt",
        "https://www.bundesbank.de/other/blz-aktuell-txt-data.txt",
        "https://www.bundesbank.de/resource/blob/../../x/blz-aktuell-txt-data.txt",
        "https://www.bundesbank.de/resource/blob/1/blz-aktuell-txt-data.txt?x=1",
        "//evil.example/resource/blob/1/blz-aktuell-txt-data.txt",
      })
  @DisplayName("Links außerhalb von https://www.bundesbank.de/resource/blob/ werden abgelehnt")
  void rejectsForeignLinks(String href) {
    String html = page(href, "Bankleitzahlendateien gültig vom 07.12.2026 bis 07.03.2027");

    assertThatThrownBy(() -> BundesbankPage.links(html, PAGE, ORIGIN))
        .isInstanceOfSatisfying(
            DownloadRejectedException.class,
            e -> assertThat(e.reason()).isEqualTo(RejectionReason.PAGE_CHANGED));
  }

  /**
   * Linktext ohne lesbare Gültigkeit wird abgelehnt.
   *
   * @param text the text
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "Bankleitzahlendateien",
        "Bankleitzahlendateien gültig vom 07.12.2026",
        "Bankleitzahlendateien gültig vom 31.02.2026 bis 07.03.2027",
        "Bankleitzahlendateien gültig vom 07.03.2027 bis 07.12.2026",
      })
  @DisplayName("Linktext ohne lesbare Gültigkeit wird abgelehnt")
  void rejectsMissingValidity(String text) {
    assertThatThrownBy(() -> BundesbankPage.links(page(TXT, text), PAGE, ORIGIN))
        .isInstanceOf(DownloadRejectedException.class);
  }

  /** Seite ohne Textdatei wird abgelehnt. */
  @Test
  @DisplayName("Seite ohne Textdatei wird abgelehnt")
  void rejectsPageWithoutLink() {
    assertThatThrownBy(() -> BundesbankPage.links("<html></html>", PAGE, ORIGIN))
        .isInstanceOf(DownloadRejectedException.class);
  }
}
