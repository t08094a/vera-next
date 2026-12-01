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
 * Limits request bodies to 64 KB (FR-044, research R10).
 *
 * <p>A declared length above the limit is rejected before anything is read. Without declared length
 * the body is counted while being read and reading stops with {@link RequestTooLargeException},
 * which {@link ProblemResponses} answers with 413. Form parameters are parsed by the container from
 * the original request; their size is limited by {@code server.tomcat.max-http-form-post-size} and
 * multipart is switched off (application.yaml).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestSizeLimitFilter extends OncePerRequestFilter {

  /** Maximum size of a request body. */
  public static final int MAX_BYTES = 64 * 1024;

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
    if (request.getContentLengthLong() > MAX_BYTES) {
      ProblemResponses.writeDirectly(response, HttpStatus.CONTENT_TOO_LARGE, "PAYLOAD_TOO_LARGE");
      return;
    }
    chain.doFilter(new LimitedRequest(request), response);
  }

  /** Request whose body stream stops after {@link #MAX_BYTES}. */
  private static final class LimitedRequest extends HttpServletRequestWrapper {

    private @org.jspecify.annotations.Nullable LimitedInputStream stream;
    private java.io.@org.jspecify.annotations.Nullable BufferedReader reader;
    private boolean streamHandedOut;

    /**
     * Wraps the request.
     *
     * @param request the original request
     */
    LimitedRequest(HttpServletRequest request) {
      super(request);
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
        current = new LimitedInputStream(super.getInputStream());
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
    private long count;

    /**
     * Wraps the original stream.
     *
     * @param delegate the original stream
     */
    LimitedInputStream(ServletInputStream delegate) {
      this.delegate = delegate;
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
      if (count > MAX_BYTES) {
        throw new RequestTooLargeException();
      }
    }
  }
}
