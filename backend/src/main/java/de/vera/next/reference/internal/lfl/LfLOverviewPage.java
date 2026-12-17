package de.vera.next.reference.internal.lfl;

import de.vera.next.reference.internal.BoundedHttp;
import de.vera.next.reference.internal.ReferenceRejectedException;
import de.vera.next.reference.internal.RejectionReason;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Finds the newest LfL-Preistelegramm on the overview page (014 FR-017, research R7). File names
 * change between issues, so the issue month comes from the link text; the path must fit an
 * allowlist on the origin of the page.
 */
public final class LfLOverviewPage {

  /** Links of the page: address and text. */
  private static final Pattern LINK =
      Pattern.compile(
          "<a\\s[^>]*?href\\s*=\\s*\"([^\"]{1,300})\"[^>]*>(.{1,300}?)</a>",
          Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

  /** Allowed paths of an issue. */
  private static final Pattern PATH =
      Pattern.compile("/mam/cms07/iba/(?:dateien|bilder)/[a-z0-9._-]{1,120}\\.pdf");

  /** Link text of an issue, for example „LfL Preistelegramm November 2026“. */
  private static final Pattern TEXT =
      Pattern.compile(
          "LfL[- ]Preistelegramm,?\\s+(?:für\\s+)?([A-Za-zäÄ]{3,9})\\s+(20[0-9]{2})",
          Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

  /** Tags inside a link text. */
  private static final Pattern TAG = Pattern.compile("<[^>]{0,300}>");

  /** German month names. */
  static final Map<String, Integer> MONTHS =
      Map.ofEntries(
          Map.entry("januar", 1),
          Map.entry("februar", 2),
          Map.entry("märz", 3),
          Map.entry("april", 4),
          Map.entry("mai", 5),
          Map.entry("juni", 6),
          Map.entry("juli", 7),
          Map.entry("august", 8),
          Map.entry("september", 9),
          Map.entry("oktober", 10),
          Map.entry("november", 11),
          Map.entry("dezember", 12));

  /** Utility class. */
  private LfLOverviewPage() {}

  /**
   * An issue on the page.
   *
   * @param month the issue month
   * @param file the address of the PDF
   */
  public record Issue(YearMonth month, URI file) {}

  /**
   * The newest issue linked on the page.
   *
   * @param html the page
   * @param page the address of the page
   * @return the newest issue
   * @throws ReferenceRejectedException {@code PAGE_CHANGED} if no link fits
   */
  public static Issue newest(String html, URI page) {
    Issue newest = null;
    Matcher links = LINK.matcher(html);
    while (links.find()) {
      Issue issue = issue(links.group(1), links.group(2), page);
      if (issue != null && (newest == null || issue.month().isAfter(newest.month()))) {
        newest = issue;
      }
    }
    if (newest == null) {
      throw new ReferenceRejectedException(RejectionReason.PAGE_CHANGED, "no issue link");
    }
    return newest;
  }

  /**
   * One link, if it names an issue on an allowed path.
   *
   * @param href the address as written
   * @param text the link text
   * @param page the address of the page
   * @return the issue, or {@code null}
   */
  private static @Nullable Issue issue(String href, String text, URI page) {
    Matcher name = TEXT.matcher(TAG.matcher(text).replaceAll(" ").replace("&nbsp;", " "));
    if (!name.find()) {
      return null;
    }
    Integer month = MONTHS.get(name.group(1).toLowerCase(Locale.GERMAN));
    if (month == null) {
      return null;
    }
    URI file;
    try {
      file = page.resolve(new URI(href.replace("&amp;", "&")));
    } catch (URISyntaxException | IllegalArgumentException e) {
      return null;
    }
    if (!BoundedHttp.sameOrigin(file, page)
        || file.getRawQuery() != null
        || file.getRawFragment() != null
        || file.getRawPath() == null
        || !PATH.matcher(file.getRawPath()).matches()) {
      return null;
    }
    return new Issue(YearMonth.of(Integer.parseInt(name.group(2)), month), file);
  }
}
