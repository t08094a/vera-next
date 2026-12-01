package de.vera.next.shared;

/**
 * The requested resource does not exist or belongs to somebody else. Both cases are answered
 * identically (FR-013), so the exception carries no detail at all.
 */
public final class ResourceNotAccessibleException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Creates the exception without any information about the resource. */
  public ResourceNotAccessibleException() {
    super("Resource not accessible", null, false, false);
  }
}
