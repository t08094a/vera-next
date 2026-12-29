package de.vera.next.annex.internal;

import java.io.Serial;

/** Publishing a text needs a renewed login with both factors of at most 5 minutes (041 FR-013). */
public final class ReauthenticationRequiredException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  /** Creates the exception. */
  public ReauthenticationRequiredException() {
    super("renewed login required");
  }
}
