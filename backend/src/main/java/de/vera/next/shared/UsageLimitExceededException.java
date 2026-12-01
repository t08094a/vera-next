package de.vera.next.shared;

/** A usage limit of FR-056 is exhausted; the request changes nothing. */
public final class UsageLimitExceededException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** The exhausted kind of use. */
  private final UsageKind kind;

  /**
   * Creates the exception.
   *
   * @param kind the exhausted kind of use
   */
  public UsageLimitExceededException(UsageKind kind) {
    super("Usage limit exceeded: " + kind);
    this.kind = kind;
  }

  /**
   * Returns the exhausted kind of use.
   *
   * @return the kind
   */
  public UsageKind kind() {
    return kind;
  }
}
