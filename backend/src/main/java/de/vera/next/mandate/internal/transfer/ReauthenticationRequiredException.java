package de.vera.next.mandate.internal.transfer;

import java.io.Serial;

/** Offering mandates needs a renewed login with both factors of at most 5 minutes (049 FR-006). */
public final class ReauthenticationRequiredException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  /** Creates the exception. */
  public ReauthenticationRequiredException() {
    super("renewed login required");
  }
}
