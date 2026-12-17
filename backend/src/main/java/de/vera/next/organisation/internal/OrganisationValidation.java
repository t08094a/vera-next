package de.vera.next.organisation.internal;

import de.vera.next.organisation.AccessContact;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Checks the input of the organisation against allowlists (006 FR-006, FR-007, research R5).
 *
 * <p>Texts are normalised to NFC, which changes no visible character, and then must consist of
 * letters, digits, single spaces and a documented set of punctuation. Control, format (among them
 * the bidirectional controls), private-use and surrogate characters, line breaks and markup
 * characters are refused, so that no name can pretend to be another one or carry markup (plan T-O2,
 * T-O3). Invalid input is refused with one code per field, never corrected.
 */
public final class OrganisationValidation {

  /** Shortest and longest name in code points. */
  static final int NAME_MIN = 3;

  /** Longest name in code points. */
  static final int NAME_MAX = 150;

  /** Shortest short name in code points. */
  static final int SHORT_NAME_MIN = 2;

  /** Longest short name in code points. */
  static final int SHORT_NAME_MAX = 30;

  /** Shortest designation of the contact in code points. */
  static final int LABEL_MIN = 2;

  /** Longest designation of the contact in code points. */
  static final int LABEL_MAX = 80;

  /** Longest e-mail address (RFC 5321). */
  static final int EMAIL_MAX = 254;

  /** Fewest digits of a telephone number. */
  static final int PHONE_MIN_DIGITS = 5;

  /** Letters, decimal digits, space and the documented punctuation. */
  private static final Pattern TEXT = Pattern.compile("[\\p{L}\\p{Nd} .,\\-&()/'’\"„“”]+");

  /**
   * Local part in ASCII, domain of labels with at least one dot; no IP literals. The possessive
   * {@code ++} keeps long input from overflowing the stack.
   */
  private static final Pattern EMAIL =
      Pattern.compile(
          "[A-Za-z0-9._%+\\-]{1,64}@(?:[A-Za-z0-9](?:[A-Za-z0-9\\-]{0,61}[A-Za-z0-9])?\\.)++"
              + "[A-Za-z]{2,63}");

  /** Digits with optional leading plus and separators. */
  private static final Pattern PHONE = Pattern.compile("\\+?[0-9 ()/\\-]{5,30}");

  /** Utility class. */
  private OrganisationValidation() {}

  /**
   * Checks the input of a creation.
   *
   * @param input the input
   * @return the normalised details
   * @throws ValidationFailedException with one code per invalid field
   */
  public static ValidDetails forCreation(OrganisationInput input) {
    List<FieldError> errors = new ArrayList<>();
    if (input.version() != null) {
      errors.add(new FieldError("version", "NOT_ALLOWED"));
    }
    return details(input, errors);
  }

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the normalised details
   * @throws ValidationFailedException with one code per invalid field
   */
  public static ValidDetails forChange(OrganisationInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    return details(input, errors);
  }

  /**
   * Checks all details and throws if any is invalid.
   *
   * @param input the input
   * @param errors errors found so far, extended here
   * @return the normalised details
   */
  private static ValidDetails details(OrganisationInput input, List<FieldError> errors) {
    String name = text("name", input.name(), NAME_MIN, NAME_MAX, errors);
    String shortName = text("shortName", input.shortName(), SHORT_NAME_MIN, SHORT_NAME_MAX, errors);
    AccessContact contact = contact(input.accessContact(), errors);
    if (!errors.isEmpty() || name == null || shortName == null || contact == null) {
      throw new ValidationFailedException(errors);
    }
    return new ValidDetails(name, shortName, contact);
  }

  /**
   * Checks the access contact.
   *
   * @param input the input, may be missing
   * @param errors list to add errors to
   * @return the normalised contact, or {@code null} if invalid
   */
  private static @Nullable AccessContact contact(
      OrganisationInput.@Nullable ContactInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError("accessContact", "REQUIRED"));
      return null;
    }
    int before = errors.size();
    String label = text("accessContact.label", input.label(), LABEL_MIN, LABEL_MAX, errors);
    String email = input.email();
    String phone = input.phone();
    if (email == null && phone == null) {
      errors.add(new FieldError("accessContact", "EMAIL_OR_PHONE_REQUIRED"));
    }
    if (email != null && (email.length() > EMAIL_MAX || !EMAIL.matcher(email).matches())) {
      errors.add(new FieldError("accessContact.email", "INVALID_FORMAT"));
    }
    if (phone != null && !validPhone(phone)) {
      errors.add(new FieldError("accessContact.phone", "INVALID_FORMAT"));
    }
    if (errors.size() > before || label == null) {
      return null;
    }
    return new AccessContact(label, email, phone);
  }

  /**
   * Tells whether a telephone number has the documented format and enough digits.
   *
   * @param phone the number
   * @return {@code true} if valid
   */
  static boolean validPhone(String phone) {
    return PHONE.matcher(phone).matches()
        && phone.chars().filter(Character::isDigit).count() >= PHONE_MIN_DIGITS;
  }

  /**
   * Tells whether an e-mail address has the documented format (also used for links, research R10).
   *
   * @param email the address
   * @return {@code true} if valid
   */
  static boolean validEmail(String email) {
    return email.length() <= EMAIL_MAX && EMAIL.matcher(email).matches();
  }

  /**
   * Checks and normalises a text.
   *
   * @param field the field name for errors
   * @param value the value, may be missing
   * @param min fewest code points
   * @param max most code points
   * @param errors list to add an error to
   * @return the value in NFC, or {@code null} if invalid
   */
  private static @Nullable String text(
      String field, @Nullable String value, int min, int max, List<FieldError> errors) {
    if (value == null || value.isEmpty()) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    String normalised = Normalizer.normalize(value, Normalizer.Form.NFC);
    int length = normalised.codePointCount(0, normalised.length());
    if (length < min) {
      errors.add(new FieldError(field, "TOO_SHORT"));
      return null;
    }
    if (length > max) {
      errors.add(new FieldError(field, "TOO_LONG"));
      return null;
    }
    if (!TEXT.matcher(normalised).matches()) {
      errors.add(new FieldError(field, "INVALID_CHARACTERS"));
      return null;
    }
    if (!normalised.strip().equals(normalised) || normalised.contains("  ")) {
      errors.add(new FieldError(field, "INVALID_SPACES"));
      return null;
    }
    return normalised;
  }

  /**
   * Checked and normalised details of the organisation.
   *
   * @param name full name in NFC
   * @param shortName short name in NFC
   * @param accessContact contact with designation in NFC
   */
  public record ValidDetails(String name, String shortName, AccessContact accessContact) {}
}
