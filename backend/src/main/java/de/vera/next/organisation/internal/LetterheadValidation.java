package de.vera.next.organisation.internal;

import de.vera.next.banking.IbanRules;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Checks the letterhead of an administrator (021 FR-011): lengths of data-model.md, printable
 * characters only, line breaks only in address, board and texts, the three texts required, the IBAN
 * as in 007. Field errors instead of silent correction.
 */
public final class LetterheadValidation {

  /** Longest web address, name of the manager or of the chairman (data-model.md Letterhead). */
  private static final int NAME_LENGTH = 200;

  /** Longest address of the office. */
  private static final int ADDRESS_LENGTH = 300;

  /** Longest phone number of the office. */
  private static final int PHONE_LENGTH = 30;

  /** Longest board and fixed text. */
  private static final int TEXT_LENGTH = 500;

  /** Longest account holder, as in SEPA. */
  private static final int HOLDER_LENGTH = 70;

  /** Longest bank name. */
  private static final int BANK_NAME_LENGTH = 100;

  /** Longest IBAN (ISO 13616). */
  private static final int IBAN_LENGTH = 34;

  /** Utility class. */
  private LetterheadValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the checked values, blank optional fields as {@code null}
   * @throws ValidationFailedException with one code per invalid field
   */
  public static LetterheadValues forChange(LetterheadInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    String website = optional("website", input.website(), NAME_LENGTH, false, errors);
    String manager = optional("managerName", input.managerName(), NAME_LENGTH, false, errors);
    String address = optional("officeAddress", input.officeAddress(), ADDRESS_LENGTH, true, errors);
    String phone = optional("officePhone", input.officePhone(), PHONE_LENGTH, false, errors);
    String chairman = optional("chairman", input.chairman(), NAME_LENGTH, false, errors);
    String board = optional("board", input.board(), TEXT_LENGTH, true, errors);
    String holder =
        optional("bankAccountHolder", input.bankAccountHolder(), HOLDER_LENGTH, false, errors);
    String iban = iban(input.bankIban(), errors);
    String bank = optional("bankName", input.bankName(), BANK_NAME_LENGTH, false, errors);
    String mutuality = required("mutualityText", input.mutualityText(), errors);
    String tax = required("taxNoticeText", input.taxNoticeText(), errors);
    String receipt = required("receiptText", input.receiptText(), errors);
    if (!errors.isEmpty() || mutuality == null || tax == null || receipt == null) {
      throw new ValidationFailedException(errors);
    }
    return new LetterheadValues(
        website, manager, address, phone, chairman, board, holder, iban, bank, mutuality, tax,
        receipt);
  }

  /**
   * Checks an optional field.
   *
   * @param field the field name
   * @param value the entered text
   * @param max the longest length
   * @param lines whether line breaks are allowed
   * @param errors collected errors
   * @return the trimmed value, or {@code null} if blank or invalid
   */
  private static @Nullable String optional(
      String field, @Nullable String value, int max, boolean lines, List<FieldError> errors) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String text = value.replace("\r\n", "\n").strip();
    if (text.length() > max) {
      errors.add(new FieldError(field, "TOO_LONG"));
      return null;
    }
    if (!printable(text, lines)) {
      errors.add(new FieldError(field, "INVALID_CHARACTERS"));
      return null;
    }
    return text;
  }

  /**
   * Checks a required text with up to 500 characters and line breaks.
   *
   * @param field the field name
   * @param value the entered text
   * @param errors collected errors
   * @return the trimmed value, or {@code null} if missing or invalid
   */
  private static @Nullable String required(
      String field, @Nullable String value, List<FieldError> errors) {
    if (value == null || value.isBlank()) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    return optional(field, value, TEXT_LENGTH, true, errors);
  }

  /**
   * Checks the IBAN of the association like the IBANs of mandates (007).
   *
   * @param value the entered IBAN
   * @param errors collected errors
   * @return the IBAN without spaces in capitals, or {@code null}
   */
  private static @Nullable String iban(@Nullable String value, List<FieldError> errors) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String iban = value.replace(" ", "").toUpperCase(Locale.ROOT);
    if (iban.length() > IBAN_LENGTH || IbanRules.sepa().check(iban).isPresent()) {
      errors.add(new FieldError("bankIban", "INVALID_IBAN"));
      return null;
    }
    return iban;
  }

  /**
   * Whether a text holds printable characters only.
   *
   * @param text the text
   * @param lines whether line breaks are allowed
   * @return {@code true} if printable
   */
  private static boolean printable(String text, boolean lines) {
    return text.codePoints()
        .allMatch(c -> (lines && c == '\n') || !(Character.isISOControl(c) || isFormat(c)));
  }

  /**
   * Whether a character is an invisible format character such as a direction mark.
   *
   * @param c the code point
   * @return {@code true} for format characters
   */
  private static boolean isFormat(int c) {
    return Character.getType(c) == Character.FORMAT;
  }
}
