package de.vera.next.web.internal;

import java.io.IOException;

/** A request body exceeded its limit while being read (FR-044, 010 FR-022). */
public final class RequestTooLargeException extends IOException {

  private static final long serialVersionUID = 1L;

  /** Creates the exception. */
  public RequestTooLargeException() {
    super("Request body exceeds its limit");
  }
}
