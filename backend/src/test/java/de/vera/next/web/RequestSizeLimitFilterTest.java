package de.vera.next.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.web.internal.RequestSizeLimitFilter;
import de.vera.next.web.internal.RequestTooLargeException;
import jakarta.servlet.ServletRequest;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** Request size limit for requests without declared length (FR-044). */
class RequestSizeLimitFilterTest {

  /** A body without content length is cut off once it exceeds 64 KB. */
  @Test
  @DisplayName("Anfrage ohne Längenangabe wird beim Lesen nach 64 KB abgebrochen")
  void limitsStreamWithoutLength() throws Exception {
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/test/echo") {
          @Override
          public int getContentLength() {
            return -1;
          }

          @Override
          public long getContentLengthLong() {
            return -1;
          }
        };
    request.setContent(new byte[70_000]);
    AtomicReference<ServletRequest> seen = new AtomicReference<>();

    new RequestSizeLimitFilter()
        .doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(req));

    InputStream body = seen.get().getInputStream();
    assertThatThrownBy(body::readAllBytes).isInstanceOf(RequestTooLargeException.class);
  }

  /** Reading the body as text is limited like reading it as bytes (code review of 2026-12-01). */
  @Test
  @DisplayName("Lesen als Text wird ebenfalls nach 64 KB abgebrochen")
  void limitsReader() throws Exception {
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/test/echo") {
          @Override
          public long getContentLengthLong() {
            return -1;
          }
        };
    request.setContent(new byte[70_000]);
    AtomicReference<ServletRequest> seen = new AtomicReference<>();

    new RequestSizeLimitFilter()
        .doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(req));

    java.io.BufferedReader reader = seen.get().getReader();
    assertThatThrownBy(() -> reader.transferTo(java.io.Writer.nullWriter()))
        .isInstanceOf(RequestTooLargeException.class);
  }

  /**
   * An unknown character set is a client error like in the container, and the reader is the same on
   * every call (servlet specification; code review of 2026-12-01).
   */
  @Test
  @DisplayName("unbekannter Zeichensatz und wiederholter Aufruf des Readers")
  void readerLikeContainer() throws Exception {
    MockHttpServletRequest unknown = new MockHttpServletRequest("POST", "/api/test/echo");
    unknown.setContentType("text/plain; charset=x-no-such-charset");
    MockHttpServletRequest known = new MockHttpServletRequest("POST", "/api/test/echo");
    known.setContent("Text".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    AtomicReference<ServletRequest> seenUnknown = new AtomicReference<>();
    AtomicReference<ServletRequest> seenKnown = new AtomicReference<>();

    new RequestSizeLimitFilter()
        .doFilter(unknown, new MockHttpServletResponse(), (req, res) -> seenUnknown.set(req));
    new RequestSizeLimitFilter()
        .doFilter(known, new MockHttpServletResponse(), (req, res) -> seenKnown.set(req));

    assertThatThrownBy(() -> seenUnknown.get().getReader())
        .isInstanceOf(java.io.UnsupportedEncodingException.class);
    assertThat(seenKnown.get().getReader()).isSameAs(seenKnown.get().getReader());
  }

  /**
   * Stream and reader exclude each other as in the container (servlet specification; review of
   * 2026-12-01).
   */
  @Test
  @DisplayName("Stream und Reader schließen sich aus")
  void streamAndReaderExcludeEachOther() throws Exception {
    AtomicReference<ServletRequest> byStream = new AtomicReference<>();
    AtomicReference<ServletRequest> byReader = new AtomicReference<>();
    new RequestSizeLimitFilter()
        .doFilter(
            new MockHttpServletRequest("POST", "/api/test/echo"),
            new MockHttpServletResponse(),
            (req, res) -> byStream.set(req));
    new RequestSizeLimitFilter()
        .doFilter(
            new MockHttpServletRequest("POST", "/api/test/echo"),
            new MockHttpServletResponse(),
            (req, res) -> byReader.set(req));

    byStream.get().getInputStream();
    byReader.get().getReader();

    assertThatThrownBy(() -> byStream.get().getReader()).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> byReader.get().getInputStream())
        .isInstanceOf(IllegalStateException.class);
  }

  /** A body up to the limit is passed through unchanged. */
  @Test
  @DisplayName("Anfrage bis 64 KB wird unverändert gelesen")
  void passesSmallStream() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/test/echo");
    request.setContent(new byte[RequestSizeLimitFilter.MAX_BYTES]);
    AtomicReference<ServletRequest> seen = new AtomicReference<>();

    new RequestSizeLimitFilter()
        .doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(req));

    assertThat(seen.get().getInputStream().readAllBytes())
        .hasSize(RequestSizeLimitFilter.MAX_BYTES);
  }

  /**
   * Runs the filter with a declared length and tells whether the request was passed on.
   *
   * @param method the method
   * @param path the path
   * @param length the declared length
   * @return {@code true} if the request reached the next filter
   * @throws Exception if the filter fails
   */
  private static boolean passes(String method, String path, int length) throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest(method, path);
    request.setContent(new byte[length]);
    AtomicReference<ServletRequest> seen = new AtomicReference<>();
    MockHttpServletResponse response = new MockHttpServletResponse();
    new RequestSizeLimitFilter().doFilter(request, response, (req, res) -> seen.set(req));
    return seen.get() != null;
  }

  /** Check and storage of a logo may have 2,000,000 bytes, not more (022 FR-002, research R8). */
  @Test
  @DisplayName("Logo prüfen und speichern: bis 2.000.000 Byte, darüber 413")
  void logoLimit() throws Exception {
    String check = "/api/admin/organisation/logos/certificate/check";
    String store = "/api/admin/organisation/logos/program";
    assertThat(passes("POST", check, RequestSizeLimitFilter.MAX_LOGO_BYTES)).isTrue();
    assertThat(passes("POST", check, RequestSizeLimitFilter.MAX_LOGO_BYTES + 1)).isFalse();
    assertThat(passes("PUT", store, RequestSizeLimitFilter.MAX_LOGO_BYTES)).isTrue();
    assertThat(passes("PUT", store, RequestSizeLimitFilter.MAX_LOGO_BYTES + 1)).isFalse();
  }

  /** Other usages, methods and the settings keep 64 KB (022 contracts/api.md). */
  @Test
  @DisplayName("Andere Verwendungen, Methoden und die Höchstgröße bleiben bei 64 KB")
  void logoLimitOnlyForUsages() throws Exception {
    int above = RequestSizeLimitFilter.MAX_BYTES + 1;
    assertThat(passes("PUT", "/api/admin/organisation/logos/settings", above)).isFalse();
    assertThat(passes("PUT", "/api/admin/organisation/logo-settings", above)).isFalse();
    assertThat(passes("POST", "/api/admin/organisation/logos/program", above)).isFalse();
    assertThat(passes("PUT", "/api/admin/organisation/logos/program/check", above)).isFalse();
    assertThat(passes("PUT", "/api/admin/organisation/logos/other", above)).isFalse();
  }

  /** The sample with a selected logo in Base64 may have 3 MB (022 research R8). */
  @Test
  @DisplayName("Probedokument mit ausgewähltem Logo: bis 3 MB")
  void sampleLimit() throws Exception {
    String sample = "/api/admin/organisation/letterhead/sample";
    assertThat(passes("POST", sample, RequestSizeLimitFilter.MAX_SAMPLE_BYTES)).isTrue();
    assertThat(passes("POST", sample, RequestSizeLimitFilter.MAX_SAMPLE_BYTES + 1)).isFalse();
    assertThat(passes("PUT", sample, RequestSizeLimitFilter.MAX_BYTES + 1)).isFalse();
  }

  /** Only the two import endpoints of the old system may have 25 MB (024 FR-012). */
  @Test
  @DisplayName("Übernahme aus dem Altsystem: Vorschau und Übernahme bis 25 MB, sonst 64 KB")
  void legacyImportLimit() throws Exception {
    int limit = RequestSizeLimitFilter.MAX_LEGACY_IMPORT_BYTES;
    assertThat(limit).isEqualTo(25 * 1024 * 1024);
    assertThat(passes("POST", "/api/legacy-import/preview", limit)).isTrue();
    assertThat(passes("POST", "/api/legacy-import/preview", limit + 1)).isFalse();
    assertThat(passes("POST", "/api/legacy-import", limit)).isTrue();
    assertThat(passes("POST", "/api/legacy-import", limit + 1)).isFalse();
    int above = RequestSizeLimitFilter.MAX_BYTES + 1;
    assertThat(passes("PUT", "/api/legacy-import", above)).isFalse();
    assertThat(passes("GET", "/api/legacy-import/status", above)).isFalse();
    assertThat(passes("POST", "/api/legacy-import/other", above)).isFalse();
    assertThat(passes("PUT", "/api/admin/organisation/legacy-import", above)).isFalse();
  }

  /** Only the storage of a letter may have 10 MB (030 FR-010). */
  @Test
  @DisplayName("030: Schreiben ablegen bis 10 MB, andere Methoden und Pfade 64 KB")
  void letterLimit() throws Exception {
    String mandate = "/api/mandates/" + "a".repeat(22);
    String letter = mandate + "/terminations/1/letters/termination";
    int limit = RequestSizeLimitFilter.MAX_LETTER_BYTES;
    assertThat(limit).isEqualTo(10 * 1024 * 1024);
    assertThat(passes("PUT", letter, limit)).isTrue();
    assertThat(passes("PUT", letter, limit + 1)).isFalse();
    assertThat(passes("PUT", mandate + "/terminations/9999/letters/revocation", limit)).isTrue();
    int above = RequestSizeLimitFilter.MAX_BYTES + 1;
    assertThat(passes("DELETE", letter, above)).isFalse();
    assertThat(passes("POST", letter, above)).isFalse();
    assertThat(passes("PUT", letter + "/x", above)).isFalse();
    assertThat(passes("PUT", mandate + "/terminations/12345/letters/revocation", above)).isFalse();
    assertThat(passes("PUT", mandate + "/terminations/1/letters/other", above)).isFalse();
    assertThat(passes("PUT", "/api/mandates/x/terminations/1/letters/revocation", above)).isFalse();
  }

  /** Only storing a signed document may have 10 MB and its details (044 FR-035, T-U5). */
  @Test
  @DisplayName("044: Dokument ablegen bis 10 MB und 64 KB, andere Methoden und Pfade 64 KB")
  void signedDocumentLimit() throws Exception {
    String documents = "/api/mandates/" + "a".repeat(22) + "/documents";
    int limit = RequestSizeLimitFilter.MAX_DOCUMENT_BYTES;
    assertThat(limit).isEqualTo(10 * 1024 * 1024 + 64 * 1024);
    assertThat(passes("POST", documents, limit)).isTrue();
    assertThat(passes("POST", documents, limit + 1)).isFalse();
    int above = RequestSizeLimitFilter.MAX_BYTES + 1;
    assertThat(passes("PUT", documents, above)).isFalse();
    assertThat(passes("POST", documents + "/" + "b".repeat(22), above)).isFalse();
    assertThat(passes("POST", "/api/mandates/x/documents", above)).isFalse();
    assertThat(passes("POST", documents + "/", above)).isFalse();
  }
}
