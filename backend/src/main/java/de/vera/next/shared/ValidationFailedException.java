package de.vera.next.shared;

import java.util.List;
import java.util.stream.Collectors;

/**
 * An input was rejected completely (FR-022). It names the affected fields and error codes, never
 * the rejected values (FR-031, research R10).
 */
public final class ValidationFailedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** The field errors, at least one. */
  private final transient List<FieldError> errors;

  /**
   * Creates the exception.
   *
   * @param errors the field errors; at least one
   * @throws IllegalArgumentException if the list is empty
   */
  public ValidationFailedException(List<FieldError> errors) {
    super(describe(errors));
    this.errors = List.copyOf(errors);
  }

  /**
   * Returns the field errors.
   *
   * @return an unmodifiable list
   */
  public List<FieldError> errors() {
    return errors;
  }

  /**
   * Builds the message from field names and codes only.
   *
   * @param errors the field errors
   * @return the message
   */
  private static String describe(List<FieldError> errors) {
    if (errors.isEmpty()) {
      throw new IllegalArgumentException("A validation failure needs at least one field error");
    }
    return "Validation failed: "
        + errors.stream().map(e -> e.field() + "=" + e.code()).collect(Collectors.joining(", "));
  }

  /**
   * One rejected field.
   *
   * @param field path of the field in the request, for example {@code bankAccount.iban}
   * @param code error code, for example {@code REQUIRED}
   */
  public record FieldError(String field, String code) {}
}
