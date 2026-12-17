package de.vera.next.reference.internal.lfl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.reference.internal.ReferenceRejectedException;
import de.vera.next.reference.internal.RejectionReason;
import de.vera.next.reference.internal.lfl.LfLOverviewPage.Issue;
import java.net.URI;
import java.time.YearMonth;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Finding the newest issue on the overview page (014 T024, research R7). */
class LfLOverviewPageTest {

  private static final URI PAGE =
      URI.create("https://www.lfl.bayern.de/iba/agrarmarkt/356221/index.php");

  /**
   * A link of the page.
   *
   * @param href the address
   * @param text the link text
   * @return the HTML
   */
  private static String link(String href, String text) {
    return "<li><a class=\"pdf\" href=\"" + href + "\"><span>" + text + "</span></a></li>";
  }

  /** Neueste Ausgabe nach Monat und Jahr des Linktexts, Pfade unter dateien/ und bilder/. */
  @Test
  @DisplayName(
      "Neueste Ausgabe nach Monat und Jahr des Linktexts, Pfade unter dateien/ und bilder/")
  void newestByLinkText() {
    String html =
        "<ul>"
            + link(
                "/mam/cms07/iba/dateien/lfl-preistelegramm_2026-10.pdf",
                "LfL Preistelegramm Oktober 2026")
            + link(
                "/mam/cms07/iba/dateien/lfl-preistelegramm_2026-11.pdf",
                "LfL-Preistelegramm November 2026")
            + link(
                "/mam/cms07/iba/bilder/lfl-preistelegramm__januar_2026.pdf",
                "LfL Preistelegramm, Januar 2026")
            + link(
                "/mam/cms07/iba/dateien/lfl-preistelegramm_2025_12.pdf",
                "LfL Preistelegramm Dezember 2025")
            + "</ul>";

    Issue issue = LfLOverviewPage.newest(html, PAGE);

    assertThat(issue.month()).isEqualTo(YearMonth.of(2026, 11));
    assertThat(issue.file())
        .isEqualTo(
            URI.create(
                "https://www.lfl.bayern.de/mam/cms07/iba/dateien/lfl-preistelegramm_2026-11.pdf"));
  }

  /** Unterstrich-Variante unter bilder/ wird erkannt. */
  @Test
  @DisplayName("Unterstrich-Variante unter bilder/ wird erkannt")
  void imagesFolder() {
    Issue issue =
        LfLOverviewPage.newest(
            link(
                "https://www.lfl.bayern.de/mam/cms07/iba/bilder/lfl-preistelegramm__januar_2026.pdf",
                "LfL Preistelegramm Januar 2026"),
            PAGE);

    assertThat(issue.month()).isEqualTo(YearMonth.of(2026, 1));
  }

  /** Links auf fremde Origins, andere Pfade oder mit Query zählen nicht. */
  @Test
  @DisplayName("Links auf fremde Origins, andere Pfade oder mit Query zählen nicht")
  void foreignLinksIgnored() {
    String html =
        link(
                "https://example.org/mam/cms07/iba/dateien/lfl-preistelegramm_2026-12.pdf",
                "LfL Preistelegramm Dezember 2026")
            + link(
                "http://www.lfl.bayern.de/mam/cms07/iba/dateien/x.pdf",
                "LfL Preistelegramm Dezember 2026")
            + link("/mam/cms07/andere/lfl-preistelegramm.pdf", "LfL Preistelegramm Dezember 2026")
            + link("/mam/cms07/iba/dateien/x.pdf?y=1", "LfL Preistelegramm Dezember 2026")
            + link(
                "/mam/cms07/iba/dateien/lfl-preistelegramm_2026-11.pdf",
                "LfL Preistelegramm November 2026");

    assertThat(LfLOverviewPage.newest(html, PAGE).month()).isEqualTo(YearMonth.of(2026, 11));
  }

  /** Ohne passenden Link: PAGE_CHANGED. */
  @Test
  @DisplayName("Ohne passenden Link: PAGE_CHANGED")
  void noLinks() {
    String html =
        link("/mam/cms07/iba/dateien/milchpreise.pdf", "Milchpreise November 2026")
            + link("/mam/cms07/iba/dateien/x.pdf", "LfL Preistelegramm Novembr 2026");

    assertThatThrownBy(() -> LfLOverviewPage.newest(html, PAGE))
        .isInstanceOfSatisfying(
            ReferenceRejectedException.class,
            e -> assertThat(e.reason()).isEqualTo(RejectionReason.PAGE_CHANGED));
  }
}
