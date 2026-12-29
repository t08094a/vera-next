package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The rules for the texts of queries and answers (046 FR-020, FR-022). */
final class QueryTexts {

  /** Longest text, a technical limit like the one of the remarks (046 data-model.md). */
  private static final int MAX_LENGTH = 2000;

  /** Utility class. */
  private QueryTexts() {}

  /**
   * Checks a text by the rules for remarks of a mandate.
   *
   * @param text the entered text
   * @return the trimmed text
   * @throws ValidationFailedException field {@code text} with {@code REQUIRED}, {@code LENGTH} or
   *     {@code INVALID_CHARACTERS}
   */
  static String checked(@Nullable String text) {
    List<FieldError> errors = new ArrayList<>();
    String checked = MandateInputValidator.requiredMultilineText("text", text, MAX_LENGTH, errors);
    if (checked == null || !errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return checked;
  }
}
