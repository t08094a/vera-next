package de.vera.next.mandate.internal.validation;

import de.vera.next.banking.IbanRules;
import de.vera.next.banking.IbanViolation;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateContent.Address;
import de.vera.next.mandate.internal.MandateContent.BankAccount;
import de.vera.next.mandate.internal.MandateContent.Contact;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.MandateContent.Policyholder;
import de.vera.next.mandate.internal.PolicyholderChange.Holder;
import de.vera.next.mandate.internal.PolicyholderChange.Reason;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import de.vera.next.mandate.internal.web.PolicyholderChangeInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Checks a mandate input against every rule of data-model.md: MandateContent (FR-016, FR-017,
 * FR-022, FR-070, FR-071; Constitution II).
 *
 * <p>Allowlists only. Leading and trailing white space is removed, which does not count as
 * correction (FR-022); an empty text counts as missing. Every other deviation is a field error; all
 * field errors are collected and reported together, and nothing is stored. Errors name field path
 * and code, never the value (FR-031). Assumptions: dates are calendar dates in Europe/Berlin;
 * lengths are counted in Unicode code points.
 */
@Component
public class MandateInputValidator {

  /** Time zone of all calendar rules. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Maximum length of names, streets, cities and account holders. */
  private static final int SHORT_TEXT = 200;

  /** Field path of the company. */
  private static final String COMPANY = "policyholder.company";

  /** Field path of the last name. */
  private static final String LAST_NAME = "policyholder.lastName";

  /** Code of a missing value. */
  private static final String REQUIRED = "REQUIRED";

  /** Maximum length of a house number. */
  private static final int HOUSE_NUMBER = 20;

  /** Maximum length of a phone number. */
  private static final int PHONE = 30;

  /** Maximum length of an e-mail address. */
  private static final int EMAIL = 254;

  /** Length of a postal code. */
  private static final int POSTAL_CODE_LENGTH = 5;

  /** Maximum length of a remark. */
  private static final int NOTE = 2000;

  /** Earliest allowed date. */
  private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);

  /** Latest allowed start of insurance (planning assumption of data-model.md). */
  private static final LocalDate LATEST_VALID_FROM = LocalDate.of(2100, 12, 31);

  /** ISO date with four digit year. */
  private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

  /** Amount from 0 to 999999999.99 with at most two decimal places, no leading zeros. */
  private static final Pattern AMOUNT = Pattern.compile("(0|[1-9][0-9]{0,8})(\\.[0-9]{1,2})?");

  /** Characters of a phone number. */
  private static final Pattern PHONE_CHARACTERS = Pattern.compile("[0-9 +\\-/()]+");

  /** Five digit German postal code. */
  private static final Pattern POSTAL_CODE = Pattern.compile("[0-9]{5}");

  /**
   * Plausible e-mail address: one {@code @}, a domain with a dot, no spaces. The possessive {@code
   * ++} keeps long input from overflowing the stack.
   */
  private static final Pattern EMAIL_FORMAT = Pattern.compile("[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)++");

  /** The sums of a new mandate as long as they are not known (033 FR-002). */
  private static final InsuredSumsInput ZERO_SUMS =
      new InsuredSumsInput("0", "0", "0", "0", "0", "0", "0", "0", "0");

  /** Stand-in if no sums were sent at all, so each sum is reported as missing. */
  private static final InsuredSumsInput NO_SUMS =
      new InsuredSumsInput(null, null, null, null, null, null, null, null, null);

  private final Clock clock;

  /**
   * Creates the validator.
   *
   * @param clock time source for "not in the future"
   */
  public MandateInputValidator(Clock clock) {
    this.clock = clock;
  }

  /**
   * Checks the input of a new mandate; without insured sums all of them are 0.00 (033 FR-002).
   *
   * @param input the unchecked input
   * @return the checked content
   * @throws ValidationFailedException with every field error found
   */
  public MandateContent validateNew(MandateInput input) {
    InsuredSumsInput sums = input.insuredSums();
    return validate(input, sums == null ? ZERO_SUMS : sums);
  }

  /**
   * Checks the input of a changed or imported mandate; the insured sums are required, so that a
   * missing one never resets a stored amount (033 FR-002).
   *
   * @param input the unchecked input
   * @return the checked content
   * @throws ValidationFailedException with every field error found
   */
  public MandateContent validate(MandateInput input) {
    return validate(input, input.insuredSums());
  }

  /**
   * A checked change of the policyholder (042 data-model.md: Wechsel).
   *
   * @param reason transfer of the farm or succession
   * @param effectiveOn the day of the transfer
   * @param knownOn the day the acquirer learned of the insurance, or null
   * @param holder the new policyholder with address and bank account
   */
  public record CheckedChange(
      Reason reason, LocalDate effectiveOn, @Nullable LocalDate knownOn, Holder holder) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "CheckedChange[redacted]";
    }
  }

  /**
   * Checks a change of the policyholder (042 FR-001, FR-002); the new policyholder follows the same
   * rules as at the creation of a mandate.
   *
   * @param input the unchecked input
   * @param earliest the earliest day of the transfer
   * @return the checked change
   * @throws ValidationFailedException with every field error found
   */
  public CheckedChange validateChange(PolicyholderChangeInput input, LocalDate earliest) {
    Errors errors = new Errors();
    LocalDate today = LocalDate.ofInstant(clock.instant(), BERLIN);
    Reason reason = input.reason();
    if (reason == null) {
      errors.add("reason", REQUIRED);
    }
    LocalDate effectiveOn = date("effectiveOn", input.effectiveOn(), true, earliest, today, errors);
    LocalDate knownOn = null;
    if (reason == Reason.INHERITANCE && strip(input.knownOn()) != null) {
      errors.add("knownOn", "NOT_ALLOWED");
    } else {
      LocalDate first = effectiveOn == null ? earliest : effectiveOn;
      knownOn = date("knownOn", input.knownOn(), false, first, today, errors);
    }
    Holder holder =
        holder(
            input.policyholder(),
            input.address(),
            input.directDebit(),
            input.bankAccount(),
            errors);
    errors.throwIfAny();
    return new CheckedChange(required(reason), required(effectiveOn), knownOn, required(holder));
  }

  /**
   * Checks everything that belongs to the person of the policyholder.
   *
   * @param policyholder name and contact
   * @param address the address
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account
   * @param errors collected errors
   * @return the policyholder, or null if anything is invalid
   */
  private static @Nullable Holder holder(
      @Nullable PolicyholderInput policyholder,
      @Nullable AddressInput address,
      @Nullable Boolean directDebit,
      @Nullable BankAccountInput bankAccount,
      Errors errors) {
    Policyholder checkedPolicyholder = policyholder(policyholder, errors);
    Address checkedAddress = address(address, errors);
    if (directDebit == null) {
      errors.add("directDebit", REQUIRED);
      return null;
    }
    BankAccount checkedAccount = bankAccount(directDebit, bankAccount, errors);
    if (checkedPolicyholder == null
        || checkedAddress == null
        || directDebit != (checkedAccount != null)) {
      return null;
    }
    return new Holder(checkedPolicyholder, checkedAddress, directDebit, checkedAccount);
  }

  /**
   * Checks the input with the given insured sums.
   *
   * @param input the unchecked input
   * @param sumsInput the unchecked insured sums
   * @return the checked content
   * @throws ValidationFailedException with every field error found
   */
  private MandateContent validate(MandateInput input, @Nullable InsuredSumsInput sumsInput) {
    Errors errors = new Errors();
    LocalDate today = LocalDate.ofInstant(clock.instant(), BERLIN);

    Holder holder =
        holder(
            input.policyholder(),
            input.address(),
            input.directDebit(),
            input.bankAccount(),
            errors);
    LocalDate validFrom =
        date("validFrom", input.validFrom(), true, EARLIEST, LATEST_VALID_FROM, errors);
    LocalDate memberSince =
        date("memberSince", input.memberSince(), false, EARLIEST, today, errors);
    String publicNote = note("publicNote", input.publicNote(), errors);
    String internalNote = note("internalNote", input.internalNote(), errors);
    InsuredSums sums = insuredSums(sumsInput, errors);

    errors.throwIfAny();
    Holder checked = required(holder);
    return new MandateContent(
        checked.policyholder(),
        checked.address(),
        checked.directDebit(),
        checked.bankAccount(),
        required(validFrom),
        memberSince,
        publicNote,
        internalNote,
        input.vatDeductible(),
        required(sums),
        List.of(),
        List.of(),
        null,
        input.commercialOperation());
  }

  /**
   * Checks the policyholder (028 data-model.md: Policyholder): company or last name, a first name
   * only with a last name, and all together short enough for the insurance certificate.
   *
   * @param input the input
   * @param errors collected errors
   * @return the policyholder, or null if invalid
   */
  private static @Nullable Policyholder policyholder(
      @Nullable PolicyholderInput input, Errors errors) {
    PolicyholderInput given = input == null ? new PolicyholderInput(null, null, null, null) : input;
    Contact contact = contact(given.contact(), errors);
    String company = text(COMPANY, given.company(), SHORT_TEXT, false, errors);
    String firstName = text("policyholder.firstName", given.firstName(), SHORT_TEXT, false, errors);
    String lastName = text(LAST_NAME, given.lastName(), SHORT_TEXT, false, errors);
    boolean firstNameGiven = strip(given.firstName()) != null;
    if (strip(given.lastName()) == null && (firstNameGiven || strip(given.company()) == null)) {
      if (!firstNameGiven) {
        errors.add(COMPANY, REQUIRED);
      }
      errors.add(LAST_NAME, REQUIRED);
      return null;
    }
    if (lastName == null && (company == null || firstName != null)) {
      return null;
    }
    Policyholder policyholder = new Policyholder(company, firstName, lastName, contact);
    String name = policyholder.displayName();
    if (name.codePointCount(0, name.length()) > SHORT_TEXT) {
      errors.add(company == null ? LAST_NAME : COMPANY, "TOO_LONG");
    }
    return policyholder;
  }

  /**
   * Checks the optional contact data.
   *
   * @param input the input
   * @param errors collected errors
   * @return the contact, or null if empty
   */
  private static @Nullable Contact contact(@Nullable ContactInput input, Errors errors) {
    if (input == null) {
      return null;
    }
    String phone = phone("policyholder.contact.phone", input.phone(), errors);
    String mobile = phone("policyholder.contact.mobile", input.mobile(), errors);
    String email = text("policyholder.contact.email", input.email(), EMAIL, false, errors);
    if (email != null && !EMAIL_FORMAT.matcher(email).matches()) {
      errors.add("policyholder.contact.email", "FORMAT");
      email = null;
    }
    if (phone == null && mobile == null && email == null) {
      return null;
    }
    return new Contact(phone, mobile, email);
  }

  /**
   * Checks a phone number.
   *
   * @param field the field path
   * @param value the value
   * @param errors collected errors
   * @return the number, or null if missing or invalid
   */
  private static @Nullable String phone(String field, @Nullable String value, Errors errors) {
    String phone = text(field, value, PHONE, false, errors);
    if (phone != null && !PHONE_CHARACTERS.matcher(phone).matches()) {
      errors.add(field, "FORMAT");
      return null;
    }
    return phone;
  }

  /**
   * Checks the address.
   *
   * @param input the input
   * @param errors collected errors
   * @return the address, or null if invalid
   */
  private static @Nullable Address address(@Nullable AddressInput input, Errors errors) {
    String street =
        text("address.street", input == null ? null : input.street(), SHORT_TEXT, true, errors);
    String houseNumber =
        text(
            "address.houseNumber",
            input == null ? null : input.houseNumber(),
            HOUSE_NUMBER,
            true,
            errors);
    String postalCode =
        text(
            "address.postalCode",
            input == null ? null : input.postalCode(),
            POSTAL_CODE_LENGTH,
            true,
            errors);
    if (postalCode != null && !POSTAL_CODE.matcher(postalCode).matches()) {
      errors.add("address.postalCode", "FORMAT");
      postalCode = null;
    }
    String city =
        text("address.city", input == null ? null : input.city(), SHORT_TEXT, true, errors);
    if (street == null || houseNumber == null || postalCode == null || city == null) {
      return null;
    }
    return new Address(street, houseNumber, postalCode, city);
  }

  /**
   * Checks the bank account against the direct debit choice (FR-070).
   *
   * @param directDebit the choice
   * @param input the input
   * @param errors collected errors
   * @return the bank account, or null if not allowed, missing or invalid
   */
  private static @Nullable BankAccount bankAccount(
      boolean directDebit, @Nullable BankAccountInput input, Errors errors) {
    Optional<String> inconsistent = DirectDebitConsistency.check(directDebit, input);
    if (inconsistent.isPresent()) {
      errors.add("bankAccount", inconsistent.get());
      return null;
    }
    if (!directDebit) {
      return null;
    }
    String holder =
        text(
            "bankAccount.accountHolder",
            input == null ? null : input.accountHolder(),
            SHORT_TEXT,
            true,
            errors);
    String iban = input == null ? null : strip(input.iban());
    if (iban == null) {
      errors.add("bankAccount.iban", "REQUIRED");
    } else {
      Optional<IbanViolation> invalid = IbanRules.sepa().check(iban);
      if (invalid.isPresent()) {
        errors.add("bankAccount.iban", invalid.get().name());
        iban = null;
      }
    }
    if (holder == null || iban == null) {
      return null;
    }
    return new BankAccount(holder, iban);
  }

  /**
   * Checks the nine insured sums.
   *
   * @param input the input
   * @param errors collected errors
   * @return the sums, or null if one is invalid
   */
  private static @Nullable InsuredSums insuredSums(
      @Nullable InsuredSumsInput input, Errors errors) {
    InsuredSumsInput sums = input == null ? NO_SUMS : input;
    BigDecimal harvest = amount("harvestValue", sums.harvestValue(), errors);
    BigDecimal dead = amount("deadStock", sums.deadStock(), errors);
    BigDecimal commercial = amount("deadStockCommercial", sums.deadStockCommercial(), errors);
    BigDecimal single = amount("deadStockSingleItems", sums.deadStockSingleItems(), errors);
    BigDecimal livestock = amount("livestock", sums.livestock(), errors);
    BigDecimal household = amount("householdContents", sums.householdContents(), errors);
    BigDecimal precautionary = amount("precautionaryCover", sums.precautionaryCover(), errors);
    BigDecimal fireBrigade = amount("fireBrigadeCosts", sums.fireBrigadeCosts(), errors);
    BigDecimal clearance =
        amount("clearanceAndSalvageCosts", sums.clearanceAndSalvageCosts(), errors);
    if (harvest == null
        || dead == null
        || commercial == null
        || single == null
        || livestock == null
        || household == null
        || precautionary == null
        || fireBrigade == null
        || clearance == null) {
      return null;
    }
    return new InsuredSums(
        harvest,
        dead,
        commercial,
        single,
        livestock,
        household,
        precautionary,
        fireBrigade,
        clearance);
  }

  /**
   * Checks a required amount.
   *
   * @param name the field name below {@code insuredSums}
   * @param value the value as text
   * @param errors collected errors
   * @return the amount with two decimal places, or null if missing or invalid
   */
  private static @Nullable BigDecimal amount(String name, @Nullable String value, Errors errors) {
    String field = "insuredSums." + name;
    String amount = strip(value);
    if (amount == null) {
      errors.add(field, "REQUIRED");
      return null;
    }
    if (!AMOUNT.matcher(amount).matches()) {
      errors.add(field, "FORMAT");
      return null;
    }
    return new BigDecimal(amount).setScale(2);
  }

  /**
   * Checks a date.
   *
   * @param field the field path
   * @param value the value as ISO text
   * @param required whether the date is required
   * @param earliest earliest allowed date
   * @param latest latest allowed date
   * @param errors collected errors
   * @return the date, or null if missing or invalid
   */
  private static @Nullable LocalDate date(
      String field,
      @Nullable String value,
      boolean required,
      LocalDate earliest,
      LocalDate latest,
      Errors errors) {
    String text = strip(value);
    if (text == null) {
      if (required) {
        errors.add(field, "REQUIRED");
      }
      return null;
    }
    LocalDate date;
    try {
      date = DATE.matcher(text).matches() ? LocalDate.parse(text) : null;
    } catch (DateTimeException e) {
      date = null;
    }
    if (date == null) {
      errors.add(field, "FORMAT");
      return null;
    }
    if (date.isBefore(earliest) || date.isAfter(latest)) {
      errors.add(field, "DATE_RANGE");
      return null;
    }
    return date;
  }

  /**
   * Checks a remark; line breaks are allowed.
   *
   * @param field the field path
   * @param value the value
   * @param errors collected errors
   * @return the remark, or null if missing or invalid
   */
  private static @Nullable String note(String field, @Nullable String value, Errors errors) {
    return checkedText(field, value, NOTE, false, true, errors);
  }

  /**
   * Checks a single line text.
   *
   * @param field the field path
   * @param value the value
   * @param maxLength maximum number of code points
   * @param required whether the text is required
   * @param errors collected errors
   * @return the trimmed text, or null if missing or invalid
   */
  private static @Nullable String text(
      String field, @Nullable String value, int maxLength, boolean required, Errors errors) {
    return checkedText(field, value, maxLength, required, false, errors);
  }

  /**
   * Checks a required text of several lines outside the content of a mandate, such as a reason, by
   * the same rules as the texts of a mandate.
   *
   * @param field the field path
   * @param value the value
   * @param maxLength maximum number of code points
   * @param errors collected errors; {@code REQUIRED}, {@code INVALID_CHARACTERS} or {@code LENGTH}
   * @return the trimmed text, or null if missing or invalid
   */
  public static @Nullable String requiredMultilineText(
      String field, @Nullable String value, int maxLength, List<FieldError> errors) {
    Errors found = new Errors();
    String text = checkedText(field, value, maxLength, true, true, found);
    errors.addAll(found.errors);
    return text;
  }

  /**
   * Checks a text: trimmed, allowed characters only, not too long.
   *
   * @param field the field path
   * @param value the value
   * @param maxLength maximum number of code points
   * @param required whether the text is required
   * @param multiline whether line breaks are allowed
   * @param errors collected errors
   * @return the trimmed text, or null if missing or invalid
   */
  private static @Nullable String checkedText(
      String field,
      @Nullable String value,
      int maxLength,
      boolean required,
      boolean multiline,
      Errors errors) {
    String text = strip(value);
    if (text == null) {
      if (required) {
        errors.add(field, "REQUIRED");
      }
      return null;
    }
    if (!text.codePoints().allMatch(c -> allowed(c, multiline))) {
      errors.add(field, "INVALID_CHARACTERS");
      return null;
    }
    if (text.codePointCount(0, text.length()) > maxLength) {
      errors.add(field, "LENGTH");
      return null;
    }
    return text;
  }

  /**
   * Allowlist of characters: letters, marks, digits, punctuation, symbols and spaces of Unicode;
   * line breaks only in remarks. Control, format, private use and unassigned characters are
   * rejected.
   *
   * @param codePoint the character
   * @param multiline whether line breaks are allowed
   * @return true if allowed
   */
  public static boolean allowed(int codePoint, boolean multiline) {
    if (codePoint == '\n' || codePoint == '\r') {
      return multiline;
    }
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
   * Removes leading and trailing white space; empty counts as missing.
   *
   * @param value the value
   * @return the trimmed value, or null if empty
   */
  private static @Nullable String strip(@Nullable String value) {
    if (value == null) {
      return null;
    }
    String stripped = value.strip();
    return stripped.isEmpty() ? null : stripped;
  }

  /**
   * Returns a value that is present once no error was found.
   *
   * @param <T> the type
   * @param value the value
   * @return the value
   */
  private static <T> T required(@Nullable T value) {
    if (value == null) {
      throw new IllegalStateException("Checked value missing without field error");
    }
    return value;
  }

  /** Collected field errors. */
  private static final class Errors {

    private final List<FieldError> errors = new ArrayList<>();

    /**
     * Adds an error.
     *
     * @param field the field path
     * @param code the code
     */
    void add(String field, String code) {
      errors.add(new FieldError(field, code));
    }

    /**
     * Throws if an error was found.
     *
     * @throws ValidationFailedException with all errors
     */
    void throwIfAny() {
      if (!errors.isEmpty()) {
        throw new ValidationFailedException(errors);
      }
    }
  }
}
