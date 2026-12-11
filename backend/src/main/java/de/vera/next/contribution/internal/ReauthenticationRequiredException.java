package de.vera.next.contribution.internal;

import java.io.Serial;

/**
 * A change or a file needs a renewed login with both factors of at most 5 minutes (009 FR-006,
 * FR-020).
 */
public final class ReauthenticationRequiredException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  /** Creates the exception. */
  public ReauthenticationRequiredException() {
    super("renewed login required");
  }
}
