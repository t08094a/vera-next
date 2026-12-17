package de.vera.next.reference.internal;

import org.jspecify.annotations.Nullable;

/**
 * A download of reference values was refused, or the source could not be reached. The detail names
 * the place of the problem, never content of the file.
 */
public final class ReferenceRejectedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Longest detail (data-model.md: ReferenceStatus.lastRejection.detail). */
  private static final int MAX_DETAIL = 200;

  private final @Nullable RejectionReason reason;

  private final @Nullable String detail;

  /**
   * A refusal.
   *
   * @param reason the reason
   * @param detail the place of the problem, without content of the file, or {@code null}
   */
  public ReferenceRejectedException(RejectionReason reason, @Nullable String detail) {
    super(reason.name());
    this.reason = reason;
    this.detail =
        detail == null || detail.length() <= MAX_DETAIL ? detail : detail.substring(0, MAX_DETAIL);
  }

  /**
   * The source could not be reached.
   *
   * @param cause the cause, or {@code null}
   */
  public ReferenceRejectedException(@Nullable Throwable cause) {
    super("UNREACHABLE", cause);
    this.reason = null;
    this.detail = null;
  }

  /**
   * The reason.
   *
   * @return the reason, or {@code null} if the source could not be reached
   */
  public @Nullable RejectionReason reason() {
    return reason;
  }

  /**
   * The detail.
   *
   * @return the place of the problem, or {@code null}
   */
  public @Nullable String detail() {
    return detail;
  }
}
