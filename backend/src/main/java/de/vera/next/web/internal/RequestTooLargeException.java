package de.vera.next.web.internal;

import java.io.IOException;

/** A request body exceeded 64 KB while being read (FR-044). */
public final class RequestTooLargeException extends IOException {

  private static final long serialVersionUID = 1L;

  /** Creates the exception. */
  public RequestTooLargeException() {
    super("Request body exceeds " + RequestSizeLimitFilter.MAX_BYTES + " bytes");
  }
}
