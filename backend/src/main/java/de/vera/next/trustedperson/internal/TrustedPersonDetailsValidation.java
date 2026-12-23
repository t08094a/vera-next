package de.vera.next.trustedperson.internal;

import de.vera.next.banking.IbanRules;
import de.vera.next.banking.IbanViolation;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.internal.DetailsInput.AddressInput;
import de.vera.next.trustedperson.internal.DetailsInput.BankAccountInput;
import de.vera.next.trustedperson.internal.TrustedPersonDetails.Address;
import de.vera.next.trustedperson.internal.TrustedPersonDetails.BankAccount;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Checks the details of a trusted person at the boundary of the module (023 FR-004, research R9),
 * with the rules of the same fields of a mandate (001 data-model.md, 007): trimmed, empty counts as
 * missing, letters, digits, punctuation, symbols and spaces only, no control characters and no line
 * breaks. Errors are field errors; nothing is corrected silently. The only accepted input format
 * beyond that is an IBAN in groups of four, whose spaces are left out.
 */
final class TrustedPersonDetailsValidation {

  /** Maximum length of name, street, city and account holder. */
  private static final int TEXT = 200;

  /** Maximum length of the house number. */
  private static final int HOUSE_NUMBER = 20;

  /** Maximum length of phone and mobile. */
  private static final int PHONE = 30;

  /** Maximum length of an e-mail address. */
  private static final int EMAIL = 254;

  /** Characters of a phone number. */
  private static final Pattern PHONE_CHARACTERS = Pattern.compile("[0-9 +\\-/()]+");

  /** Five digit postal code. */
  private static final Pattern POSTAL_CODE = Pattern.compile("[0-9]{5}");

  /**
   * Plausible e-mail address as for mandates: one {@code @}, a domain with a dot, no spaces. The
   * possessive {@code ++} keeps long input from overflowing the stack.
   */
  private static final Pattern EMAIL_FORMAT = Pattern.compile("[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)++");

  /** Not instantiable. */
  private TrustedPersonDetailsValidation() {}

  /**
   * Checks the input.
   *
   * @param input the unchecked input
   * @return the checked details
   * @throws ValidationFailedException with all field errors
   */
  static TrustedPersonDetails validate(DetailsInput input) {
    List<FieldError> errors = new ArrayList<>();
    String name = text("name", input.name(), TEXT, true, errors);
    String phone = phone("phone", input.phone(), true, errors);
    String mobile = phone("mobile", input.mobile(), false, errors);
    String email = email(input.email(), errors);
    Address address = address(input.address(), errors);
    BankAccount bankAccount = bankAccount(input.bankAccount(), errors);
    if (!errors.isEmpty() || name == null || phone == null) {
      throw new ValidationFailedException(errors);
    }
    return new TrustedPersonDetails(name, phone, mobile, email, address, bankAccount);
  }

  /**
   * Checks a phone number.
   *
   * @param field the field
   * @param value the value
   * @param required whether it is required
   * @param errors collected errors
   * @return the trimmed number, or {@code null}
   */
  private static @Nullable String phone(
      String field, @Nullable String value, boolean required, List<FieldError> errors) {
    String phone = text(field, value, PHONE, required, errors);
    if (phone != null && !PHONE_CHARACTERS.matcher(phone).matches()) {
      errors.add(new FieldError(field, "INVALID_CHARACTERS"));
      return null;
    }
    return phone;
  }

  /**
   * Checks the e-mail address.
   *
   * @param value the value
   * @param errors collected errors
   * @return the trimmed address, or {@code null}
   */
  private static @Nullable String email(@Nullable String value, List<FieldError> errors) {
    String email = text("email", value, EMAIL, false, errors);
    if (email != null && !EMAIL_FORMAT.matcher(email).matches()) {
      errors.add(new FieldError("email", "FORMAT"));
      return null;
    }
    return email;
  }

  /**
   * Checks the address: complete or not at all.
   *
   * @param input the input
   * @param errors collected errors
   * @return the address, or {@code null} if all parts are empty or one is invalid
   */
  private static @Nullable Address address(@Nullable AddressInput input, List<FieldError> errors) {
    if (input == null
        || allEmpty(input.street(), input.houseNumber(), input.postalCode(), input.city())) {
      return null;
    }
    String street = text("address.street", input.street(), TEXT, true, errors);
    String houseNumber =
        text("address.houseNumber", input.houseNumber(), HOUSE_NUMBER, true, errors);
    String postalCode = strip(input.postalCode());
    if (postalCode == null) {
      errors.add(new FieldError("address.postalCode", "REQUIRED"));
    } else if (!POSTAL_CODE.matcher(postalCode).matches()) {
      errors.add(new FieldError("address.postalCode", "FORMAT"));
      postalCode = null;
    }
    String city = text("address.city", input.city(), TEXT, true, errors);
    if (street == null || houseNumber == null || postalCode == null || city == null) {
      return null;
    }
    return new Address(street, houseNumber, postalCode, city);
  }

  /**
   * Checks the bank account: account holder and IBAN together or not at all.
   *
   * @param input the input
   * @param errors collected errors
   * @return the bank account, or {@code null} if both parts are empty or one is invalid
   */
  private static @Nullable BankAccount bankAccount(
      @Nullable BankAccountInput input, List<FieldError> errors) {
    if (input == null || allEmpty(input.accountHolder(), input.iban())) {
      return null;
    }
    String holder = text("bankAccount.accountHolder", input.accountHolder(), TEXT, true, errors);
    String iban = iban(input.iban(), errors);
    if (holder == null || iban == null) {
      return null;
    }
    return new BankAccount(holder, iban);
  }

  /**
   * Checks the IBAN like the IBANs of mandates (007). Single spaces between groups are an allowed
   * input format and are left out; lower case and other characters are refused.
   *
   * @param value the entered IBAN
   * @param errors collected errors
   * @return the IBAN without spaces, or {@code null}
   */
  private static @Nullable String iban(@Nullable String value, List<FieldError> errors) {
    String entered = strip(value);
    if (entered == null) {
      errors.add(new FieldError("bankAccount.iban", "REQUIRED"));
      return null;
    }
    // Groups are separated by single spaces; the ends are already trimmed. No regular expression,
    // so long input cannot overflow the stack (Sonar java:S5998).
    if (entered.contains("  ")) {
      errors.add(new FieldError("bankAccount.iban", IbanViolation.INVALID_CHARACTERS.name()));
      return null;
    }
    String iban = entered.replace(" ", "");
    Optional<IbanViolation> invalid = IbanRules.sepa().check(iban);
    if (invalid.isPresent()) {
      errors.add(new FieldError("bankAccount.iban", invalid.get().name()));
      return null;
    }
    return iban;
  }

  /**
   * Checks a text: trimmed, allowed characters only, not too long.
   *
   * @param field the field
   * @param value the value
   * @param maxLength maximum number of code points
   * @param required whether the text is required
   * @param errors collected errors
   * @return the trimmed text, or {@code null} if missing or invalid
   */
  private static @Nullable String text(
      String field,
      @Nullable String value,
      int maxLength,
      boolean required,
      List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      if (required) {
        errors.add(new FieldError(field, "REQUIRED"));
      }
      return null;
    }
    if (!text.codePoints().allMatch(TrustedPersonDetailsValidation::allowed)) {
      errors.add(new FieldError(field, "INVALID_CHARACTERS"));
      return null;
    }
    if (text.codePointCount(0, text.length()) > maxLength) {
      errors.add(new FieldError(field, "LENGTH"));
      return null;
    }
    return text;
  }

  /**
   * Tells whether a character is allowed: letters, marks, digits, punctuation, symbols and spaces;
   * never control or format characters and never line breaks.
   *
   * @param codePoint the character
   * @return whether it is allowed
   */
  private static boolean allowed(int codePoint) {
    return switch (Character.getType(codePoint)) {
      case Character.UPPERCASE_LETTER,
          Character.LOWERCASE_LETTER,
          Character.TITLECASE_LETTER,
          Character.MODIFIER_LETTER,
          Character.OTHER_LETTER,
          Character.NON_SPACING_MARK,
          Character.ENCLOSING_MARK,
          Character.COMBINING_SPACING_MARK,
          Character.DECIMAL_DIGIT_NUMBER,
          Character.LETTER_NUMBER,
          Character.OTHER_NUMBER,
          Character.CONNECTOR_PUNCTUATION,
          Character.DASH_PUNCTUATION,
          Character.START_PUNCTUATION,
          Character.END_PUNCTUATION,
          Character.INITIAL_QUOTE_PUNCTUATION,
          Character.FINAL_QUOTE_PUNCTUATION,
          Character.OTHER_PUNCTUATION,
          Character.MATH_SYMBOL,
          Character.CURRENCY_SYMBOL,
          Character.MODIFIER_SYMBOL,
          Character.OTHER_SYMBOL,
          Character.SPACE_SEPARATOR ->
          true;
      default -> false;
    };
  }

  /**
   * Tells whether all values are missing or blank.
   *
   * @param values the values
   * @return whether none has text
   */
  private static boolean allEmpty(@Nullable String... values) {
    for (String value : values) {
      if (strip(value) != null) {
        return false;
      }
    }
    return true;
  }

  /**
   * Removes leading and trailing white space; empty counts as missing.
   *
   * @param value the value
   * @return the trimmed value, or {@code null}
   */
  private static @Nullable String strip(@Nullable String value) {
    if (value == null) {
      return null;
    }
    String stripped = value.strip();
    return stripped.isEmpty() ? null : stripped;
  }
}
