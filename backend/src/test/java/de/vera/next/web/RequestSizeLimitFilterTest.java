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
}
