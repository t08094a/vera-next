package de.vera.next.banking.internal.download;

/** A download was refused for a reason that is recorded; carries no content. */
public class DownloadRejectedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** The reason. */
  private final RejectionReason reason;

  /**
   * Creates the exception.
   *
   * @param reason the reason
   */
  public DownloadRejectedException(RejectionReason reason) {
    super(reason.name());
    this.reason = reason;
  }

  /**
   * Creates the exception with a cause.
   *
   * @param reason the reason
   * @param cause the cause
   */
  public DownloadRejectedException(RejectionReason reason, Throwable cause) {
    super(reason.name(), cause);
    this.reason = reason;
  }

  /**
   * Returns the reason.
   *
   * @return the reason
   */
  public RejectionReason reason() {
    return reason;
  }
}
