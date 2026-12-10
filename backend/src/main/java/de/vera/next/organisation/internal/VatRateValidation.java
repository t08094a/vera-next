package de.vera.next.organisation.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Checks the VAT rates of an administrator against allowlists (008 FR-012, FR-013; research R9).
 *
 * <p>One to {@value #MAX_KINDS} kinds with distinct labels, exactly one preselected. Each kind has
 * one to {@value #MAX_PERIODS} periods; a period has a rate (plain decimal from 0.1 to 99.9 with at
 * most one decimal), a first day and an optional last day not before the first (both from {@link
 * #EARLIEST} to {@link #LATEST}). Periods of one kind must not overlap; an open end lasts forever,
 * so after it no period of the kind may start. Texts are normalised to NFC and must consist of
 * letters, digits, single spaces and a documented set of punctuation that includes {@code %} and
 * {@code §}; control, format, private-use characters, line breaks and markup characters are refused
 * (plan T-O8). Invalid input is refused with one code per field, never corrected.
 */
public final class VatRateValidation {

  /** Most kinds in the list. */
  static final int MAX_KINDS = 6;

  /** Most periods of one kind. */
  static final int MAX_PERIODS = 20;

  /** Shortest label in code points. */
  static final int LABEL_MIN = 3;

  /** Longest label in code points. */
  static final int LABEL_MAX = 100;

  /** Longest note in code points. */
  static final int NOTE_MAX = 300;

  /** Earliest first day: the value added tax was introduced in Germany on 1968-01-01. */
  static final LocalDate EARLIEST = LocalDate.of(1968, 1, 1);

  /** Latest day. */
  static final LocalDate LATEST = LocalDate.of(2199, 12, 31);

  /** Digits with an optional single decimal after a dot. */
  private static final Pattern RATE = Pattern.compile("(?:0|[1-9][0-9]?)(?:\\.[0-9])?");

  /** Letters, decimal digits, space and the documented punctuation. */
  private static final Pattern TEXT = Pattern.compile("[\\p{L}\\p{Nd} .,;:\\-–&()/'’\"„“”%§]+");

  /** A day as {@code yyyy-MM-dd}. */
  private static final Pattern DAY = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

  /** Strict reader of a day, refuses for example 2021-02-30. */
  private static final DateTimeFormatter DAY_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  /** Smallest rate. */
  private static final BigDecimal MIN_RATE = new BigDecimal("0.1");

  /** Utility class. */
  private VatRateValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the kinds in the given order, their periods ordered by first day, texts in NFC
   * @throws ValidationFailedException with one code per invalid field
   */
  public static List<VatRateKind> forChange(VatRatesInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    List<VatRatesInput.@Nullable KindInput> kinds = input.kinds();
    if (kinds == null || kinds.isEmpty()) {
      errors.add(new FieldError("kinds", "REQUIRED"));
      throw new ValidationFailedException(errors);
    }
    if (kinds.size() > MAX_KINDS) {
      errors.add(new FieldError("kinds", "TOO_MANY"));
      throw new ValidationFailedException(errors);
    }
    List<VatRateKind> checked = new ArrayList<>();
    Set<String> labels = new HashSet<>();
    int preselected = 0;
    for (int index = 0; index < kinds.size(); index++) {
      String field = "kinds[" + index + "]";
      VatRateKind kind = kind(field, kinds.get(index), errors);
      if (kind == null) {
        continue;
      }
      if (!labels.add(kind.label())) {
        errors.add(new FieldError(field + ".label", "DUPLICATE"));
      }
      if (kind.preselected()) {
        preselected++;
      }
      checked.add(kind);
    }
    if (errors.isEmpty() && preselected != 1) {
      errors.add(new FieldError("kinds", "ONE_PRESELECTED_REQUIRED"));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return List.copyOf(checked);
  }

  /**
   * Checks one kind.
   *
   * @param field the field path, for example {@code kinds[0]}
   * @param input the input, may be missing
   * @param errors list to add errors to
   * @return the kind, or {@code null} if invalid
   */
  private static @Nullable VatRateKind kind(
      String field, VatRatesInput.@Nullable KindInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    int before = errors.size();
    String label = text(field + ".label", input.label(), LABEL_MIN, LABEL_MAX, errors);
    String note =
        input.note() == null || input.note().isEmpty()
            ? null
            : text(field + ".note", input.note(), 1, NOTE_MAX, errors);
    Boolean preselected = input.preselected();
    if (preselected == null) {
      errors.add(new FieldError(field + ".preselected", "REQUIRED"));
    }
    List<VatRatePeriod> periods = periods(field + ".periods", input.periods(), errors);
    if (errors.size() > before || label == null || preselected == null || periods == null) {
      return null;
    }
    return new VatRateKind(label, note, preselected, periods);
  }

  /**
   * Checks the periods of one kind, including that they do not overlap.
   *
   * @param field the field path, for example {@code kinds[0].periods}
   * @param inputs the inputs, may be missing
   * @param errors list to add errors to
   * @return the periods ordered by first day, or {@code null} if invalid
   */
  private static @Nullable List<VatRatePeriod> periods(
      String field,
      @Nullable List<VatRatesInput.@Nullable PeriodInput> inputs,
      List<FieldError> errors) {
    if (inputs == null || inputs.isEmpty()) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (inputs.size() > MAX_PERIODS) {
      errors.add(new FieldError(field, "TOO_MANY"));
      return null;
    }
    int before = errors.size();
    List<Indexed> periods = new ArrayList<>();
    for (int index = 0; index < inputs.size(); index++) {
      VatRatePeriod period = period(field + "[" + index + "]", inputs.get(index), errors);
      if (period != null) {
        periods.add(new Indexed(index, period));
      }
    }
    if (errors.size() > before) {
      return null;
    }
    periods.sort(Comparator.comparing(indexed -> indexed.period().validFrom()));
    for (int index = 1; index < periods.size(); index++) {
      Indexed later = periods.get(index);
      if (periods.get(index - 1).period().overlapsLater(later.period())) {
        errors.add(new FieldError(field + "[" + later.index() + "].validFrom", "OVERLAP"));
      }
    }
    if (errors.size() > before) {
      return null;
    }
    return periods.stream().map(Indexed::period).toList();
  }

  /**
   * Checks one period.
   *
   * @param field the field path, for example {@code kinds[0].periods[1]}
   * @param input the input, may be missing
   * @param errors list to add errors to
   * @return the period, or {@code null} if invalid
   */
  private static @Nullable VatRatePeriod period(
      String field, VatRatesInput.@Nullable PeriodInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    int before = errors.size();
    String rate = input.rate();
    if (rate == null || rate.isEmpty()) {
      errors.add(new FieldError(field + ".rate", "REQUIRED"));
    } else if (!RATE.matcher(rate).matches()) {
      errors.add(new FieldError(field + ".rate", "INVALID_FORMAT"));
    } else if (new BigDecimal(rate).compareTo(MIN_RATE) < 0) {
      errors.add(new FieldError(field + ".rate", "OUT_OF_RANGE"));
    }
    LocalDate validFrom = day(field + ".validFrom", input.validFrom(), true, errors);
    LocalDate validUntil = day(field + ".validUntil", input.validUntil(), false, errors);
    if (validFrom != null && validUntil != null && validUntil.isBefore(validFrom)) {
      errors.add(new FieldError(field + ".validUntil", "BEFORE_VALID_FROM"));
    }
    if (errors.size() > before || rate == null || validFrom == null) {
      return null;
    }
    return new VatRatePeriod(rate, validFrom, validUntil);
  }

  /**
   * Checks a day.
   *
   * @param field the field name for errors
   * @param value the value, may be missing
   * @param required whether the day is required
   * @param errors list to add an error to
   * @return the day, or {@code null} if missing or invalid
   */
  private static @Nullable LocalDate day(
      String field, @Nullable String value, boolean required, List<FieldError> errors) {
    if (value == null || value.isEmpty()) {
      if (required) {
        errors.add(new FieldError(field, "REQUIRED"));
      }
      return null;
    }
    if (!DAY.matcher(value).matches()) {
      errors.add(new FieldError(field, "INVALID_FORMAT"));
      return null;
    }
    LocalDate day;
    try {
      day = LocalDate.parse(value, DAY_FORMAT);
    } catch (DateTimeParseException invalid) {
      errors.add(new FieldError(field, "INVALID_FORMAT"));
      return null;
    }
    if (day.isBefore(EARLIEST) || day.isAfter(LATEST)) {
      errors.add(new FieldError(field, "OUT_OF_RANGE"));
      return null;
    }
    return day;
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
   * A period with its position in the input, for the field path of an overlap.
   *
   * @param index the position in the input
   * @param period the period
   */
  private record Indexed(int index, VatRatePeriod period) {}
}
