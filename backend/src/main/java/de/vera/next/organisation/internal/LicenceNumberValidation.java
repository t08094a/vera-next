package de.vera.next.organisation.internal;

import de.vera.next.organisation.InsurerLicence;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Checks the licence number (043 FR-020, plan T-S3). Invalid input is refused, never changed. */
public final class LicenceNumberValidation {

  /** Letters, digits, blanks and {@code . - / ( )}, beginning with a letter or digit. */
  private static final Pattern ALLOWED =
      Pattern.compile("[A-Za-zÄÖÜäöüß0-9][A-Za-zÄÖÜäöüß0-9 ./()-]*+");

  /** Blanks at both ends. */
  private static final Pattern OUTER_BLANKS = Pattern.compile("(?:^ ++)|(?:(?<! ) ++$)");

  /** Utility class. */
  private LicenceNumberValidation() {}

  /**
   * Checks a change.
   *
   * @param number the number; {@code null} or empty removes it
   * @param version the version read before, 0 without
   * @return the number without blanks at both ends, or {@code null} for none
   * @throws ValidationFailedException with one code per invalid field
   */
  public static @Nullable String forChange(@Nullable String number, @Nullable Long version) {
    List<FieldError> errors = new ArrayList<>();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    String trimmed = number == null ? "" : OUTER_BLANKS.matcher(number).replaceAll("");
    if (trimmed.length() > InsurerLicence.MAX_LENGTH) {
      errors.add(new FieldError("number", "TOO_LONG"));
    } else if (!trimmed.isEmpty() && !ALLOWED.matcher(trimmed).matches()) {
      errors.add(new FieldError("number", "INVALID_CHARACTERS"));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return trimmed.isEmpty() ? null : trimmed;
  }
}
