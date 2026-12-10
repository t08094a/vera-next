package de.vera.next.organisation.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Checks the VAT rates of an administrator against allowlists (008 FR-012, FR-013; research R9).
 *
 * <p>Rates are plain decimals from 0.1 to 99.9 with at most one decimal, each rate once; exactly
 * one is preselected; one to {@value #MAX_RATES} rates. Texts are normalised to NFC and must
 * consist of letters, digits, single spaces and a documented set of punctuation that includes
 * {@code %} and {@code §}; control, format, private-use characters, line breaks and markup
 * characters are refused (plan T-O8). Invalid input is refused with one code per field, never
 * corrected.
 */
public final class VatRateValidation {

  /** Most rates in the list. */
  static final int MAX_RATES = 6;

  /** Shortest label in code points. */
  static final int LABEL_MIN = 3;

  /** Longest label in code points. */
  static final int LABEL_MAX = 100;

  /** Longest note in code points. */
  static final int NOTE_MAX = 300;

  /** Digits with an optional single decimal after a dot. */
  private static final Pattern RATE = Pattern.compile("(?:0|[1-9][0-9]?)(?:\\.[0-9])?");

  /** Letters, decimal digits, space and the documented punctuation. */
  private static final Pattern TEXT = Pattern.compile("[\\p{L}\\p{Nd} .,;:\\-–&()/'’\"„“”%§]+");

  /** Smallest rate. */
  private static final BigDecimal MIN_RATE = new BigDecimal("0.1");

  /** Utility class. */
  private VatRateValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the rates in the given order, texts in NFC
   * @throws ValidationFailedException with one code per invalid field
   */
  public static List<VatRate> forChange(VatRatesInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    List<VatRatesInput.@Nullable RateInput> rates = input.rates();
    if (rates == null || rates.isEmpty()) {
      errors.add(new FieldError("rates", "REQUIRED"));
      throw new ValidationFailedException(errors);
    }
    if (rates.size() > MAX_RATES) {
      errors.add(new FieldError("rates", "TOO_MANY"));
      throw new ValidationFailedException(errors);
    }
    List<VatRate> checked = new ArrayList<>();
    Set<BigDecimal> seen = new HashSet<>();
    int preselected = 0;
    for (int index = 0; index < rates.size(); index++) {
      VatRate rate = rate("rates[" + index + "]", rates.get(index), errors);
      if (rate == null) {
        continue;
      }
      if (!seen.add(rate.percent().stripTrailingZeros())) {
        errors.add(new FieldError("rates[" + index + "].rate", "DUPLICATE"));
      }
      if (rate.preselected()) {
        preselected++;
      }
      checked.add(rate);
    }
    if (errors.isEmpty() && preselected != 1) {
      errors.add(new FieldError("rates", "ONE_PRESELECTED_REQUIRED"));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return List.copyOf(checked);
  }

  /**
   * Checks one rate.
   *
   * @param field the field path, for example {@code rates[0]}
   * @param input the input, may be missing
   * @param errors list to add errors to
   * @return the rate, or {@code null} if invalid
   */
  private static @Nullable VatRate rate(
      String field, VatRatesInput.@Nullable RateInput input, List<FieldError> errors) {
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
    String label = text(field + ".label", input.label(), LABEL_MIN, LABEL_MAX, errors);
    String note =
        input.note() == null || input.note().isEmpty()
            ? null
            : text(field + ".note", input.note(), 1, NOTE_MAX, errors);
    if (input.preselected() == null) {
      errors.add(new FieldError(field + ".preselected", "REQUIRED"));
    }
    if (errors.size() > before || rate == null || label == null || input.preselected() == null) {
      return null;
    }
    return new VatRate(rate, label, note, input.preselected());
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
}
