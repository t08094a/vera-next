package de.vera.next.mandate.internal.draft;

import de.vera.next.shared.ValidationFailedException.FieldError;
import java.io.Serial;
import java.util.List;

/**
 * A save of a draft failed the technical check (025 FR-010). Carries the form, so the security
 * event is recorded at most once per account, target and hour.
 */
public final class DraftRejectedException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  /** The field errors, at least one. */
  private final transient List<FieldError> errors;

  /** Name of the form; the throttle counts per form, never per target (code review). */
  private final String form;

  /**
   * Creates the exception.
   *
   * @param errors the field errors
   * @param form name of the form
   */
  DraftRejectedException(List<FieldError> errors, String form) {
    super("draft rejected", null, false, false);
    this.errors = List.copyOf(errors);
    this.form = form;
  }

  /**
   * The field errors.
   *
   * @return the errors, never values
   */
  public List<FieldError> errors() {
    return errors;
  }

  /**
   * The name of the form.
   *
   * @return the key
   */
  public String form() {
    return form;
  }
}
