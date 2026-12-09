package de.vera.next.banking.internal.download;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the download page of the Bundesbank (007 research R12): finds the links to the bank sort
 * code file in text format and the validity named in their link text, for example "gültig vom
 * 07.12.2026 bis 07.03.2027". The page is untrusted input: only links on the allowed origin below
 * {@code /resource/blob/} are taken, and anything unexpected refuses the page as {@link
 * RejectionReason#PAGE_CHANGED}.
 */
public final class BundesbankPage {

  /** Most links to text files accepted on one page (current and announced version). */
  private static final int MAX_LINKS = 3;

  /** A link: address and content up to the closing tag. */
  private static final Pattern ANCHOR =
      Pattern.compile(
          "<a\\b[^>]{0,1000}?\\bhref\\s*=\\s*\"([^\"]{1,500})\"[^>]{0,1000}>(.{0,2000}?)</a>",
          Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

  /** Path of a bank sort code file in text format. */
  private static final Pattern FILE_PATH =
      Pattern.compile("/resource/blob/[0-9A-Za-z/_-]{1,200}/blz-[a-z]{1,20}-txt-data\\.txt");

  /** Validity in the link text. */
  private static final Pattern VALIDITY =
      Pattern.compile(
          "gültig vom ([0-9]{2}\\.[0-9]{2}\\.[0-9]{4}) bis ([0-9]{2}\\.[0-9]{2}\\.[0-9]{4})");

  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);

  /** Utility class. */
  private BundesbankPage() {}

  /**
   * Finds the links to text files with their validity, earliest validity first.
   *
   * @param html the page
   * @param page the address of the page, for relative links
   * @param origin the only allowed origin of the file, for example {@code
   *     https://www.bundesbank.de}
   * @return at least one link
   * @throws DownloadRejectedException with {@code PAGE_CHANGED} if no usable link is found or a
   *     link breaks a rule
   */
  public static List<FileLink> links(String html, URI page, URI origin) {
    Map<URI, FileLink> found = new LinkedHashMap<>();
    Matcher anchor = ANCHOR.matcher(html);
    while (anchor.find()) {
      String href = decode(anchor.group(1));
      if (!href.endsWith("-txt-data.txt") || !href.contains("blz-")) {
        continue;
      }
      URI file = checkedFile(href, page, origin);
      FileLink link = withValidity(file, anchor.group(2));
      FileLink before = found.putIfAbsent(file, link);
      if (before != null && !before.equals(link)) {
        throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED);
      }
    }
    if (found.isEmpty() || found.size() > MAX_LINKS) {
      throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED);
    }
    List<FileLink> links = new ArrayList<>(found.values());
    links.sort(Comparator.comparing(FileLink::validFrom));
    return links;
  }

  /**
   * Resolves and checks the address of a file.
   *
   * @param href the address from the page
   * @param page the address of the page
   * @param origin the allowed origin
   * @return the absolute address
   */
  private static URI checkedFile(String href, URI page, URI origin) {
    URI file;
    try {
      file = page.resolve(new URI(href)).normalize();
    } catch (URISyntaxException | IllegalArgumentException e) {
      throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED, e);
    }
    if (!Origins.sameOrigin(file, origin)
        || file.getRawQuery() != null
        || file.getRawFragment() != null
        || file.getRawPath() == null
        || !FILE_PATH.matcher(file.getRawPath()).matches()) {
      throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED);
    }
    return file;
  }

  /**
   * Reads the validity from the link text.
   *
   * @param file the address
   * @param content the content of the link with tags
   * @return the link
   */
  private static FileLink withValidity(URI file, String content) {
    String text = decode(content.replaceAll("<[^>]{0,1000}>", " ")).replaceAll("\\s+", " ");
    Matcher validity = VALIDITY.matcher(text);
    if (!validity.find()) {
      throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED);
    }
    try {
      LocalDate from = LocalDate.parse(validity.group(1), DATE);
      LocalDate until = LocalDate.parse(validity.group(2), DATE);
      if (until.isBefore(from)) {
        throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED);
      }
      return new FileLink(file, from, until);
    } catch (DateTimeParseException e) {
      throw new DownloadRejectedException(RejectionReason.PAGE_CHANGED, e);
    }
  }

  /**
   * Decodes the character references that occur in the page.
   *
   * @param text text from the page
   * @return the decoded text
   */
  private static String decode(String text) {
    return text.replace("&uuml;", "ü")
        .replace("&#252;", "ü")
        .replace("&#xfc;", "ü")
        .replace("&nbsp;", " ")
        .replace("&#160;", " ")
        .replace("&amp;", "&");
  }

  /**
   * A link to a bank sort code file.
   *
   * @param file the absolute address
   * @param validFrom first day of validity
   * @param validUntil last day of validity
   */
  public record FileLink(URI file, LocalDate validFrom, LocalDate validUntil) {}
}
