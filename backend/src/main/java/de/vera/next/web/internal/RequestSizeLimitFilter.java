package de.vera.next.web.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits request bodies to 64 KB (FR-044, research R10); only the upload of a photo of a position
 * may have 10 MB (spec 010 FR-022, research R5), likewise the storage of a letter of a termination
 * or revocation (spec 030 FR-010), the check and storage of a logo 2,000,000 bytes and the sample
 * certificate with a selected logo in Base64 3 MB (spec 022 FR-002, research R8), the preview and
 * the import of files of the old system 25 MB (spec 024 FR-012), a signed document with its details
 * 10 MB and 64 KB (spec 044 FR-035).
 *
 * <p>A declared length above the limit is rejected before anything is read. Without declared length
 * the body is counted while being read and reading stops with {@link RequestTooLargeException},
 * which {@link ProblemResponses} answers with 413. Form parameters are parsed by the container from
 * the original request; their size is limited by {@code server.tomcat.max-http-form-post-size}.
 * Multipart is parsed only for the paths of {@link RestrictedMultipartResolver}, limited by the
 * declared length here and by {@code spring.servlet.multipart.max-request-size}; a file sent
 * without declared length is limited again by the service that checks it.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestSizeLimitFilter extends OncePerRequestFilter {

  /** Maximum size of a request body. */
  public static final int MAX_BYTES = 64 * 1024;

  /** Maximum size of a photo upload (spec 010 FR-022). */
  public static final int MAX_PHOTO_BYTES = 10 * 1024 * 1024;

  /** Maximum size of a letter of a termination or revocation (spec 030 FR-010). */
  public static final int MAX_LETTER_BYTES = 10 * 1024 * 1024;

  /** Largest check or storage of a logo: the highest settable maximum size (022 FR-002). */
  public static final int MAX_LOGO_BYTES = 2_000_000;

  /** Largest sample request: letterhead and a logo of 2,000,000 bytes in Base64 (022 R8). */
  public static final int MAX_SAMPLE_BYTES = 3 * 1024 * 1024;

  /** Largest preview or import of files of the old system (024 FR-012). */
  public static final int MAX_LEGACY_IMPORT_BYTES = 25 * 1024 * 1024;

  /**
   * Largest signed document of 10 MB with its details and the borders of the parts (044 FR-035).
   */
  public static final int MAX_DOCUMENT_BYTES = 10 * 1024 * 1024 + 64 * 1024;

  /** Path of a logo check or storage; the usage is exactly program or certificate. */
  private static final java.util.regex.Pattern LOGO_PATH =
      java.util.regex.Pattern.compile(
          "/api/admin/organisation/logos/(program|certificate)(/check)?");

  /** Path of the sample certificate. */
  private static final String SAMPLE_PATH = "/api/admin/organisation/letterhead/sample";

  /** Path of a photo upload: {@code PUT /api/mandates/{id}/positions/{id}/photo}. */
  private static final java.util.regex.Pattern PHOTO_PATH =
      java.util.regex.Pattern.compile(
          "/api/mandates/[A-Za-z0-9_-]{22}/positions/[A-Za-z0-9_-]{22}/photo");

  /** Path of a letter: {@code PUT /api/mandates/{id}/terminations/{number}/letters/{kind}}. */
  private static final java.util.regex.Pattern LETTER_PATH =
      java.util.regex.Pattern.compile(
          "/api/mandates/[A-Za-z0-9_-]{22}/terminations/[0-9]{1,4}/letters"
              + "/(termination|revocation)");

  /**
   * The limit of a request.
   *
   * @param request the request
   * @return 10 MB for a photo or letter, 2,000,000 bytes for a logo, 3 MB for the sample, 25 MB for
   *     the import of the old system, 10 MB and 64 KB for a signed document, otherwise 64 KB
   */
  static long limitOf(HttpServletRequest request) {
    String method = request.getMethod();
    String path = request.getRequestURI();
    if ("PUT".equals(method) && PHOTO_PATH.matcher(path).matches()) {
      return MAX_PHOTO_BYTES;
    }
    if ("PUT".equals(method) && LETTER_PATH.matcher(path).matches()) {
      return MAX_LETTER_BYTES;
    }
    java.util.regex.Matcher logo = LOGO_PATH.matcher(path);
    if (logo.matches()) {
      boolean check = logo.group(2) != null;
      if (check ? "POST".equals(method) : "PUT".equals(method)) {
        return MAX_LOGO_BYTES;
      }
    }
    if ("POST".equals(method) && SAMPLE_PATH.equals(path)) {
      return MAX_SAMPLE_BYTES;
    }
    if (RestrictedMultipartResolver.isImportRequest(request)) {
      return MAX_LEGACY_IMPORT_BYTES;
    }
    if (RestrictedMultipartResolver.isDocumentUpload(request)) {
      return MAX_DOCUMENT_BYTES;
    }
    return MAX_BYTES;
  }

  /**
   * Rejects or wraps the request.
   *
   * @param request the request
   * @param response the response
   * @param chain the remaining filters
   * @throws ServletException if a later filter fails
   * @throws IOException if writing fails
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    long limit = limitOf(request);
    if (request.getContentLengthLong() > limit) {
      ProblemResponses.writeDirectly(response, HttpStatus.CONTENT_TOO_LARGE, "PAYLOAD_TOO_LARGE");
      return;
    }
    chain.doFilter(new LimitedRequest(request, limit), response);
  }

  /** Request whose body stream stops after its limit. */
  private static final class LimitedRequest extends HttpServletRequestWrapper {

    private @org.jspecify.annotations.Nullable LimitedInputStream stream;
    private java.io.@org.jspecify.annotations.Nullable BufferedReader reader;
    private boolean streamHandedOut;
    private final long limit;

    /**
     * Wraps the request.
     *
     * @param request the original request
     * @param limit the maximum size of the body
     */
    LimitedRequest(HttpServletRequest request, long limit) {
      super(request);
      this.limit = limit;
    }

    /**
     * Returns the counting body stream; the same instance on every call.
     *
     * @return the stream
     * @throws IllegalStateException if the body is already read through {@link #getReader}, as in
     *     the container
     * @throws IOException if the original stream cannot be opened
     */
    @Override
    public ServletInputStream getInputStream() throws IOException {
      if (reader != null) {
        throw new IllegalStateException("getReader() has already been called for this request");
      }
      streamHandedOut = true;
      return limitedStream();
    }

    /**
     * The counting body stream, created on first use.
     *
     * @return the stream
     * @throws IOException if the original stream cannot be opened
     */
    private LimitedInputStream limitedStream() throws IOException {
      LimitedInputStream current = stream;
      if (current == null) {
        current = new LimitedInputStream(super.getInputStream(), limit);
        stream = current;
      }
      return current;
    }

    /**
     * Returns a reader over the counting body stream, so reading as text is limited as well; the
     * same instance on every call.
     *
     * @return the reader
     * @throws java.io.UnsupportedEncodingException if the character set of the request is unknown,
     *     as in the container
     * @throws IllegalStateException if the body is already read through {@link #getInputStream}, as
     *     in the container
     * @throws IOException if the original stream cannot be opened
     */
    @Override
    public java.io.BufferedReader getReader() throws IOException {
      if (streamHandedOut) {
        throw new IllegalStateException(
            "getInputStream() has already been called for this request");
      }
      java.io.BufferedReader current = reader;
      if (current == null) {
        current =
            new java.io.BufferedReader(new java.io.InputStreamReader(limitedStream(), charset()));
        reader = current;
      }
      return current;
    }

    /**
     * Character set of the body, UTF-8 if none is given.
     *
     * @return the character set
     * @throws java.io.UnsupportedEncodingException if it is unknown or its name is invalid
     */
    private java.nio.charset.Charset charset() throws java.io.UnsupportedEncodingException {
      String encoding = getCharacterEncoding();
      if (encoding == null) {
        return java.nio.charset.StandardCharsets.UTF_8;
      }
      try {
        return java.nio.charset.Charset.forName(encoding);
      } catch (java.nio.charset.UnsupportedCharsetException
          | java.nio.charset.IllegalCharsetNameException e) {
        java.io.UnsupportedEncodingException failure =
            new java.io.UnsupportedEncodingException(encoding);
        failure.initCause(e);
        throw failure;
      }
    }
  }

  /** Counts read bytes and fails beyond the limit. */
  private static final class LimitedInputStream extends ServletInputStream {

    private final ServletInputStream delegate;
    private final long limit;
    private long count;

    /**
     * Wraps the original stream.
     *
     * @param delegate the original stream
     * @param limit the maximum number of bytes
     */
    LimitedInputStream(ServletInputStream delegate, long limit) {
      this.delegate = delegate;
      this.limit = limit;
    }

    /**
     * Reads one byte.
     *
     * @return the byte or -1 at the end
     * @throws IOException if the limit is exceeded or reading fails
     */
    @Override
    public int read() throws IOException {
      int value = delegate.read();
      if (value >= 0) {
        count(1);
      }
      return value;
    }

    /**
     * Reads into a buffer.
     *
     * @param buffer the buffer
     * @param offset start in the buffer
     * @param length maximum number of bytes
     * @return the number of bytes read or -1 at the end
     * @throws IOException if the limit is exceeded or reading fails
     */
    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
      int read = delegate.read(buffer, offset, length);
      if (read > 0) {
        count(read);
      }
      return read;
    }

    /**
     * Tells whether the body has been read completely.
     *
     * @return true at the end of the body
     */
    @Override
    public boolean isFinished() {
      return delegate.isFinished();
    }

    /**
     * Tells whether data can be read without blocking.
     *
     * @return true if data is available
     */
    @Override
    public boolean isReady() {
      return delegate.isReady();
    }

    /**
     * Passes the listener of asynchronous reading on.
     *
     * @param listener the listener
     */
    @Override
    public void setReadListener(ReadListener listener) {
      delegate.setReadListener(listener);
    }

    /**
     * Adds read bytes to the count.
     *
     * @param bytes number of bytes read
     * @throws RequestTooLargeException if the limit is exceeded
     */
    private void count(int bytes) throws RequestTooLargeException {
      count += bytes;
      if (count > limit) {
        throw new RequestTooLargeException();
      }
    }
  }
}
