package de.vera.next.contribution.internal;

import de.vera.next.banking.IbanRules;
import de.vera.next.banking.IbanViolation;
import de.vera.next.contribution.internal.ContributionSettingsInput.CreditorInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.CutoffInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.FormatInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.RateInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Checks the settings of an administrator against allowlists (009 FR-002 to FR-006, FR-011; plan
 * T-C10; 027 FR-006).
 *
 * <p>Creditor identifier with check digits, payee name and remittance text in the SEPA character
 * set, IBAN after the rules of 007, BIC by structure; fiscal year start as month and day without 29
 * February; premium rates from 0.001 to 99.999 per mille with at most three decimals in periods
 * that do not overlap; cutoffs for reductions on days that exist every year, also in periods that
 * do not overlap; the validity of every supported format version exactly once. Invalid input is
 * refused with one code per field, never corrected; only leading and trailing spaces are removed.
 */
public final class ContributionSettingsValidation {

  /** Most premium rates. */
  static final int MAX_RATES = 50;

  /** Most cutoffs for reductions. */
  static final int MAX_CUTOFFS = 50;

  /** Longest payee name. */
  static final int NAME_MAX = 70;

  /** Longest remittance text after inserting the placeholders. */
  static final int REMITTANCE_MAX = 140;

  /** Longest note of a premium rate or cutoff. */
  static final int NOTE_MAX = 200;

  /** Earliest day of a period. */
  static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

  /** Latest day of a period. */
  static final LocalDate LATEST = LocalDate.of(2199, 12, 31);

  /** A rate: digits with at most three decimals after a dot. */
  private static final Pattern RATE = Pattern.compile("(?:0|[1-9][0-9]?)(?:\\.[0-9]{1,3})?");

  /** A BIC with 8 or 11 characters. */
  private static final Pattern BIC = Pattern.compile("[A-Z]{6}[A-Z0-9]{2}(?:[A-Z0-9]{3})?");

  /** Letters, digits, space and the documented punctuation of a note. */
  private static final Pattern NOTE = Pattern.compile("[\\p{L}\\p{Nd} .,;:\\-–&()/'’\"„“”%§]+");

  /** A day as {@code yyyy-MM-dd}. */
  private static final Pattern DAY = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

  /** A month and day as {@code MM-dd}. */
  private static final Pattern MONTH_DAY = Pattern.compile("([0-9]{2})-([0-9]{2})");

  /** Strict reader of a day. */
  private static final DateTimeFormatter DAY_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  /** Smallest rate. */
  private static final BigDecimal MIN_RATE = new BigDecimal("0.001");

  /** Longest label of a fiscal year, e.g. {@code 2026/27}. */
  private static final String LONGEST_YEAR = "2026/27";

  /** Largest mandate number (five digits). */
  private static final String LONGEST_NUMBER = "99999";

  /** 29 February, never a start of the fiscal year. */
  private static final MonthDay LEAP_DAY = MonthDay.of(2, 29);

  /** Utility class. */
  private ContributionSettingsValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the checked settings
   * @throws ValidationFailedException with one code per invalid field
   */
  public static ContributionSettings forChange(ContributionSettingsInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    Creditor creditor = creditor(input.creditor(), errors);
    MonthDay start = fiscalYearStart(input.fiscalYearStart(), errors);
    String remittance = remittance(input.remittance(), errors);
    List<PremiumRate> rates = rates(input.premiumRates(), errors);
    Map<FormatVersion, DatedPeriod> formats = formats(input.formatVersions(), errors);
    List<ReductionCutoff> cutoffs = cutoffs(input.reductionCutoffs(), errors);
    if (!errors.isEmpty()
        || start == null
        || remittance == null
        || rates == null
        || formats == null
        || cutoffs == null) {
      throw new ValidationFailedException(errors);
    }
    return new ContributionSettings(creditor, start, remittance, rates, formats, cutoffs);
  }

  /**
   * Checks the creditor; all fields empty means no creditor.
   *
   * @param input the input
   * @param errors list to add errors to
   * @return the creditor, or {@code null}
   */
  private static @Nullable Creditor creditor(
      @Nullable CreditorInput input, List<FieldError> errors) {
    if (input == null
        || (blank(input.id())
            && blank(input.name())
            && blank(input.iban())
            && blank(input.bic()))) {
      return null;
    }
    int before = errors.size();
    String id = strip(input.id());
    if (id == null) {
      errors.add(new FieldError("creditor.id", "REQUIRED"));
    } else if (!CreditorId.valid(id)) {
      errors.add(new FieldError("creditor.id", "INVALID"));
    }
    String name = strip(input.name());
    if (name == null) {
      errors.add(new FieldError("creditor.name", "REQUIRED"));
    } else if (name.length() > NAME_MAX) {
      errors.add(new FieldError("creditor.name", "TOO_LONG"));
    } else if (!SepaText.unchanged(name, NAME_MAX)) {
      errors.add(new FieldError("creditor.name", "INVALID_CHARACTERS"));
    }
    String iban = strip(input.iban());
    if (iban == null) {
      errors.add(new FieldError("creditor.iban", "REQUIRED"));
    } else {
      Optional<IbanViolation> violation = IbanRules.sepa().check(iban);
      violation.ifPresent(found -> errors.add(new FieldError("creditor.iban", found.name())));
    }
    String bic = strip(input.bic());
    if (bic != null && !BIC.matcher(bic).matches()) {
      errors.add(new FieldError("creditor.bic", "INVALID"));
    }
    if (errors.size() > before || id == null || name == null || iban == null) {
      return null;
    }
    return new Creditor(id, name, iban, bic);
  }

  /**
   * Checks the first day of the fiscal year.
   *
   * @param input {@code MM-dd}
   * @param errors list to add errors to
   * @return the month and day, or {@code null}
   */
  private static @Nullable MonthDay fiscalYearStart(
      @Nullable String input, List<FieldError> errors) {
    String text = strip(input);
    if (text == null) {
      errors.add(new FieldError("fiscalYearStart", "REQUIRED"));
      return null;
    }
    var matcher = MONTH_DAY.matcher(text);
    try {
      if (matcher.matches()) {
        MonthDay day =
            MonthDay.of(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)));
        if (!day.equals(LEAP_DAY)) {
          return day;
        }
      }
    } catch (DateTimeException invalid) {
      // reported below
    }
    errors.add(new FieldError("fiscalYearStart", "INVALID"));
    return null;
  }

  /**
   * Checks the remittance template: both placeholders allowed, the text with the longest values
   * inserted in the SEPA character set and at most {@value #REMITTANCE_MAX} characters.
   *
   * @param input the template
   * @param errors list to add errors to
   * @return the template, or {@code null}
   */
  private static @Nullable String remittance(@Nullable String input, List<FieldError> errors) {
    String text = strip(input);
    if (text == null) {
      errors.add(new FieldError("remittance", "REQUIRED"));
      return null;
    }
    String filled =
        text.replace(ContributionSettings.YEAR, LONGEST_YEAR)
            .replace(ContributionSettings.NUMBER, LONGEST_NUMBER);
    if (filled.length() > REMITTANCE_MAX) {
      errors.add(new FieldError("remittance", "TOO_LONG"));
      return null;
    }
    if (!SepaText.unchanged(filled, REMITTANCE_MAX)) {
      errors.add(new FieldError("remittance", "INVALID_CHARACTERS"));
      return null;
    }
    return text;
  }

  /**
   * Checks the premium rates and that their periods do not overlap.
   *
   * @param inputs the inputs
   * @param errors list to add errors to
   * @return the rates ordered by first day, or {@code null}
   */
  private static @Nullable List<PremiumRate> rates(
      @Nullable List<@Nullable RateInput> inputs, List<FieldError> errors) {
    if (inputs == null) {
      errors.add(new FieldError("premiumRates", "REQUIRED"));
      return null;
    }
    if (inputs.size() > MAX_RATES) {
      errors.add(new FieldError("premiumRates", "TOO_MANY"));
      return null;
    }
    int before = errors.size();
    List<Indexed<PremiumRate>> rates = new ArrayList<>();
    for (int index = 0; index < inputs.size(); index++) {
      PremiumRate rate = rate("premiumRates[" + index + "]", inputs.get(index), errors);
      if (rate != null) {
        rates.add(new Indexed<>(index, rate));
      }
    }
    if (errors.size() > before) {
      return null;
    }
    return ordered("premiumRates", rates, PremiumRate::period, errors);
  }

  /**
   * Checks one premium rate.
   *
   * @param field the field path
   * @param input the input
   * @param errors list to add errors to
   * @return the rate, or {@code null}
   */
  private static @Nullable PremiumRate rate(
      String field, @Nullable RateInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    int before = errors.size();
    String perMille = strip(input.perMille());
    if (perMille == null) {
      errors.add(new FieldError(field + ".perMille", "REQUIRED"));
    } else if (!RATE.matcher(perMille).matches()) {
      errors.add(new FieldError(field + ".perMille", "INVALID"));
    } else if (new BigDecimal(perMille).compareTo(MIN_RATE) < 0) {
      errors.add(new FieldError(field + ".perMille", "OUT_OF_RANGE"));
    }
    DatedPeriod period = period(field, input.validFrom(), input.validUntil(), errors);
    String note = note(field, input.note(), errors);
    if (errors.size() > before || perMille == null || period == null) {
      return null;
    }
    return new PremiumRate(
        new BigDecimal(perMille).stripTrailingZeros().toPlainString(), period, note);
  }

  /**
   * Checks the cutoffs for reductions and that their periods do not overlap (027 FR-006).
   *
   * @param inputs the inputs
   * @param errors list to add errors to
   * @return the cutoffs ordered by first day, or {@code null}
   */
  private static @Nullable List<ReductionCutoff> cutoffs(
      @Nullable List<@Nullable CutoffInput> inputs, List<FieldError> errors) {
    if (inputs == null || inputs.isEmpty()) {
      errors.add(new FieldError("reductionCutoffs", "REQUIRED"));
      return null;
    }
    if (inputs.size() > MAX_CUTOFFS) {
      errors.add(new FieldError("reductionCutoffs", "TOO_MANY"));
      return null;
    }
    int before = errors.size();
    List<Indexed<ReductionCutoff>> cutoffs = new ArrayList<>();
    for (int index = 0; index < inputs.size(); index++) {
      ReductionCutoff cutoff = cutoff("reductionCutoffs[" + index + "]", inputs.get(index), errors);
      if (cutoff != null) {
        cutoffs.add(new Indexed<>(index, cutoff));
      }
    }
    if (errors.size() > before) {
      return null;
    }
    return ordered("reductionCutoffs", cutoffs, ReductionCutoff::period, errors);
  }

  /**
   * Checks one cutoff.
   *
   * @param field the field path
   * @param input the input
   * @param errors list to add errors to
   * @return the cutoff, or {@code null}
   */
  private static @Nullable ReductionCutoff cutoff(
      String field, @Nullable CutoffInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    int before = errors.size();
    Integer month = input.month();
    Integer day = input.day();
    if (month == null) {
      errors.add(new FieldError(field + ".month", "REQUIRED"));
    } else if (month < 1 || month > Month.values().length) {
      errors.add(new FieldError(field + ".month", "OUT_OF_RANGE"));
    } else if (day != null && !ReductionCutoff.existsEveryYear(month, day)) {
      errors.add(new FieldError(field + ".day", "INVALID"));
    }
    DatedPeriod period = period(field, input.validFrom(), input.validUntil(), errors);
    String note = note(field, input.note(), errors);
    if (errors.size() > before || month == null || period == null) {
      return null;
    }
    return new ReductionCutoff(month, day, period, note);
  }

  /**
   * Checks the note of a premium rate or cutoff.
   *
   * @param field the field path of the owner
   * @param input the note
   * @param errors list to add errors to
   * @return the note, or {@code null} if empty
   */
  private static @Nullable String note(
      String field, @Nullable String input, List<FieldError> errors) {
    String note = strip(input);
    if (note == null) {
      return null;
    }
    note = Normalizer.normalize(note, Normalizer.Form.NFC);
    if (note.codePointCount(0, note.length()) > NOTE_MAX) {
      errors.add(new FieldError(field + ".note", "TOO_LONG"));
    } else if (!NOTE.matcher(note).matches() || note.contains("  ")) {
      errors.add(new FieldError(field + ".note", "INVALID_CHARACTERS"));
    }
    return note;
  }

  /**
   * Orders entries by their first day and refuses periods that overlap, at the later entry.
   *
   * @param field the name of the list
   * @param entries the entries with the index of their input
   * @param period reads the period of an entry
   * @param errors list to add errors to
   * @param <T> the type of the entries
   * @return the ordered entries, or {@code null}
   */
  private static <T> @Nullable List<T> ordered(
      String field,
      List<Indexed<T>> entries,
      Function<T, DatedPeriod> period,
      List<FieldError> errors) {
    int before = errors.size();
    List<Indexed<T>> sorted = new ArrayList<>(entries);
    sorted.sort(Comparator.comparing(entry -> period.apply(entry.value()).validFrom()));
    for (int index = 1; index < sorted.size(); index++) {
      LocalDate end = period.apply(sorted.get(index - 1).value()).validUntil();
      Indexed<T> later = sorted.get(index);
      if (end == null || !end.isBefore(period.apply(later.value()).validFrom())) {
        errors.add(new FieldError(field + "[" + later.index() + "].validFrom", "OVERLAP"));
      }
    }
    return errors.size() > before ? null : sorted.stream().map(Indexed::value).toList();
  }

  /**
   * Checks the validity of every format version: each supported version exactly once.
   *
   * @param inputs the inputs
   * @param errors list to add errors to
   * @return the validity per version, or {@code null}
   */
  private static @Nullable Map<FormatVersion, DatedPeriod> formats(
      @Nullable List<@Nullable FormatInput> inputs, List<FieldError> errors) {
    if (inputs == null) {
      errors.add(new FieldError("formatVersions", "REQUIRED"));
      return null;
    }
    int before = errors.size();
    Map<FormatVersion, DatedPeriod> validity = new EnumMap<>(FormatVersion.class);
    for (int index = 0; index < inputs.size(); index++) {
      String field = "formatVersions[" + index + "]";
      FormatInput input = inputs.get(index);
      if (input == null) {
        errors.add(new FieldError(field, "REQUIRED"));
        continue;
      }
      String code = strip(input.code());
      if (code == null) {
        errors.add(new FieldError(field + ".code", "REQUIRED"));
        continue;
      }
      Optional<FormatVersion> version = FormatVersion.byCode(code);
      if (version.isEmpty()) {
        errors.add(new FieldError(field + ".code", "UNKNOWN"));
        continue;
      }
      DatedPeriod period = period(field, input.validFrom(), input.validUntil(), errors);
      if (period != null && validity.put(version.get(), period) != null) {
        errors.add(new FieldError(field + ".code", "DUPLICATE"));
      }
    }
    if (errors.size() == before && validity.size() != FormatVersion.values().length) {
      errors.add(new FieldError("formatVersions", "INCOMPLETE"));
    }
    return errors.size() > before ? null : validity;
  }

  /**
   * Checks a period.
   *
   * @param field the field path of the owner
   * @param from first day
   * @param until last day or empty
   * @param errors list to add errors to
   * @return the period, or {@code null}
   */
  private static @Nullable DatedPeriod period(
      String field, @Nullable String from, @Nullable String until, List<FieldError> errors) {
    int before = errors.size();
    LocalDate first = day(field + ".validFrom", from, true, errors);
    LocalDate last = day(field + ".validUntil", until, false, errors);
    if (errors.size() > before || first == null) {
      return null;
    }
    if (last != null && last.isBefore(first)) {
      errors.add(new FieldError(field + ".validUntil", "BEFORE_START"));
      return null;
    }
    return new DatedPeriod(first, last);
  }

  /**
   * Reads a day.
   *
   * @param field the field path
   * @param input the text
   * @param required whether the day must be given
   * @param errors list to add errors to
   * @return the day, or {@code null}
   */
  private static @Nullable LocalDate day(
      String field, @Nullable String input, boolean required, List<FieldError> errors) {
    String text = strip(input);
    if (text == null) {
      if (required) {
        errors.add(new FieldError(field, "REQUIRED"));
      }
      return null;
    }
    if (!DAY.matcher(text).matches()) {
      errors.add(new FieldError(field, "INVALID"));
      return null;
    }
    try {
      LocalDate day = LocalDate.parse(text, DAY_FORMAT);
      if (day.isBefore(EARLIEST) || day.isAfter(LATEST)) {
        errors.add(new FieldError(field, "OUT_OF_RANGE"));
        return null;
      }
      return day;
    } catch (DateTimeParseException invalid) {
      errors.add(new FieldError(field, "INVALID"));
      return null;
    }
  }

  /**
   * Removes leading and trailing spaces.
   *
   * @param text the text
   * @return the text, or {@code null} if empty
   */
  private static @Nullable String strip(@Nullable String text) {
    if (text == null) {
      return null;
    }
    String stripped = text.strip();
    return stripped.isEmpty() ? null : stripped;
  }

  /**
   * Tells whether a text is missing or blank.
   *
   * @param text the text
   * @return {@code true} if empty
   */
  private static boolean blank(@Nullable String text) {
    return strip(text) == null;
  }

  /**
   * A value with the index of its input.
   *
   * @param index the index
   * @param value the value
   * @param <T> the type
   */
  private record Indexed<T>(int index, T value) {}
}
