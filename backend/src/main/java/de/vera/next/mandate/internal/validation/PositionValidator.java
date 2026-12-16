package de.vera.next.mandate.internal.validation;

import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.Measure;
import de.vera.next.mandate.internal.MeasureUnit;
import de.vera.next.mandate.internal.PositionDraft;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
import de.vera.next.mandate.internal.web.PositionInput.VehicleInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Checks the input of a position (spec 010 FR-002, FR-011; spec 011 FR-002, FR-020 to FR-022;
 * data-model.md: Position).
 *
 * <p>All field errors are collected; field paths are relative to the position, for example {@code
 * title} or {@code vehicle.vin}. Texts follow the rules of the mandate fields (allowlist of
 * characters, trimmed, empty counts as missing).
 */
@Component
public class PositionValidator {

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Longest title. */
  private static final int TITLE = 200;

  /** Longest description and remark. */
  private static final int NOTE = 2000;

  /** Longest manufacturer and model. */
  private static final int VEHICLE_TEXT = 100;

  /** Longest registration plate. */
  private static final int PLATE = 15;

  /** Largest quantity. */
  private static final int MAX_QUANTITY = 9999;

  /** Longest serial number of a machine. */
  private static final int SERIAL_NUMBER = 30;

  /** Longest design or version of a machine. */
  private static final int VARIANT = 200;

  /** Earliest year of manufacture. */
  private static final int EARLIEST_YEAR = 1900;

  /** Largest sort order. */
  private static final int MAX_SORT_ORDER = 9999;

  /** Earliest first registration. */
  private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);

  /** From this first registration on, the VIN has 17 characters by ISO 3779 (research R9). */
  private static final LocalDate ISO_VIN_FROM = LocalDate.of(1981, 1, 1);

  private static final Pattern AMOUNT = Pattern.compile("(0|[1-9][0-9]{0,8})(\\.[0-9]{1,2})?");
  private static final Pattern WHOLE_NUMBER = Pattern.compile("0|[1-9][0-9]{0,8}");
  private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
  private static final Pattern PLATE_CHARACTERS = Pattern.compile("[\\p{L}0-9 \\-]+");
  private static final Pattern ISO_VIN = Pattern.compile("[A-HJ-NPR-Z0-9]{17}");
  private static final Pattern OLD_VIN = Pattern.compile("[A-Z0-9]{1,17}");
  private static final Pattern SERIAL_CHARACTERS = Pattern.compile("[\\p{L}0-9 \\-/.]+");
  private static final Pattern MEASURE = Pattern.compile("(0|[1-9][0-9]{0,8})(\\.[0-9]{1,3})?");

  private final Clock clock;

  /**
   * Creates the validator.
   *
   * @param clock the clock for "not in the future"
   */
  public PositionValidator(Clock clock) {
    this.clock = clock;
  }

  /**
   * Checks a position.
   *
   * @param input the unchecked input
   * @return the checked fields
   * @throws ValidationFailedException with every field error found
   */
  public PositionDraft validate(PositionInput input) {
    List<FieldError> errors = new ArrayList<>();
    PositionKind kind = kind(input.kind(), errors);
    String insuredSum = insuredSum(input.insuredSum(), errors);
    String title = text("title", input.title(), TITLE, true, false, errors);
    BigDecimal amount = amount(input.amount(), errors);
    Integer quantity = quantity(input.quantity(), errors);
    Integer sortOrder = wholeNumber("sortOrder", input.sortOrder(), 0, MAX_SORT_ORDER, errors);
    String description = text("description", input.description(), NOTE, false, true, errors);
    String internalNote = text("internalNote", input.internalNote(), NOTE, false, true, errors);
    String publicNote = text("publicNote", input.publicNote(), NOTE, false, true, errors);
    VehicleDetails vehicle = null;
    if (kind == PositionKind.VEHICLE) {
      vehicle = vehicle(input.vehicle(), errors);
    } else if (kind != null && input.vehicle() != null) {
      errors.add(new FieldError("vehicle", "NOT_ALLOWED"));
    }
    MachineDetails machine = null;
    if (kind == PositionKind.MACHINE) {
      machine = machine(input.machine(), errors);
    } else if (kind != null && input.machine() != null) {
      errors.add(new FieldError("machine", "NOT_ALLOWED"));
    }
    Measure measure = null;
    if (kind == PositionKind.VEHICLE && input.measure() != null) {
      errors.add(new FieldError("measure", "NOT_ALLOWED"));
    } else if (kind != null) {
      measure = measure(input.measure(), errors);
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return new PositionDraft(
        required(kind),
        required(insuredSum),
        required(title),
        required(amount),
        required(quantity),
        sortOrder,
        description,
        internalNote,
        publicNote,
        vehicle,
        machine,
        measure);
  }

  /**
   * Checks the kind.
   *
   * @param value the value
   * @param errors collected errors
   * @return the kind, or null
   */
  private static @Nullable PositionKind kind(@Nullable String value, List<FieldError> errors) {
    if (value == null) {
      errors.add(new FieldError("kind", "REQUIRED"));
      return null;
    }
    for (PositionKind kind : PositionKind.values()) {
      if (kind.name().equals(value)) {
        return kind;
      }
    }
    errors.add(new FieldError("kind", "FORMAT"));
    return null;
  }

  /**
   * Checks the insured sum.
   *
   * @param value the value
   * @param errors collected errors
   * @return the field name, or null
   */
  private static @Nullable String insuredSum(@Nullable String value, List<FieldError> errors) {
    if (value == null) {
      errors.add(new FieldError("insuredSum", "REQUIRED"));
      return null;
    }
    if (!InsuredSums.FIELDS.contains(value)) {
      errors.add(new FieldError("insuredSum", "FORMAT"));
      return null;
    }
    return value;
  }

  /**
   * Checks the amount per piece.
   *
   * @param value the value
   * @param errors collected errors
   * @return the amount, or null
   */
  private static @Nullable BigDecimal amount(@Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      errors.add(new FieldError("amount", "REQUIRED"));
      return null;
    }
    if (!AMOUNT.matcher(text).matches()) {
      errors.add(new FieldError("amount", "FORMAT"));
      return null;
    }
    return new BigDecimal(text).setScale(2);
  }

  /**
   * Checks the quantity; missing means 1.
   *
   * @param value the value
   * @param errors collected errors
   * @return the quantity, or null
   */
  private static @Nullable Integer quantity(@Nullable String value, List<FieldError> errors) {
    if (strip(value) == null) {
      return 1;
    }
    return wholeNumber("quantity", value, 1, MAX_QUANTITY, errors);
  }

  /**
   * Checks an optional whole number.
   *
   * @param field the field path
   * @param value the value
   * @param min smallest value
   * @param max largest value
   * @param errors collected errors
   * @return the number, or null if missing or invalid
   */
  private static @Nullable Integer wholeNumber(
      String field, @Nullable String value, int min, int max, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    if (!WHOLE_NUMBER.matcher(text).matches()) {
      errors.add(new FieldError(field, "FORMAT"));
      return null;
    }
    int number = Integer.parseInt(text);
    if (number < min || number > max) {
      errors.add(new FieldError(field, "RANGE"));
      return null;
    }
    return number;
  }

  /**
   * Checks the vehicle details.
   *
   * @param input the input
   * @param errors collected errors
   * @return the details, or null if invalid
   */
  private @Nullable VehicleDetails vehicle(@Nullable VehicleInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError("vehicle.registrationPlate", "PLATE_OR_VIN_REQUIRED"));
      return null;
    }
    int before = errors.size();
    String plate = plate(input.registrationPlate(), errors);
    String manufacturer =
        text("vehicle.manufacturer", input.manufacturer(), VEHICLE_TEXT, false, false, errors);
    String model = text("vehicle.model", input.model(), VEHICLE_TEXT, false, false, errors);
    VehicleType type = vehicleType(input.vehicleType(), errors);
    LocalDate firstRegistration = firstRegistration(input.firstRegistration(), errors);
    String vin = vin(input.vin(), firstRegistration, errors);
    if (errors.size() > before) {
      return null;
    }
    if (plate == null && vin == null) {
      errors.add(new FieldError("vehicle.registrationPlate", "PLATE_OR_VIN_REQUIRED"));
      return null;
    }
    return new VehicleDetails(plate, manufacturer, model, type, firstRegistration, vin);
  }

  /**
   * Checks the machine details (spec 011 FR-002): the manufacturer is required.
   *
   * @param input the input
   * @param errors collected errors
   * @return the details, or null if invalid
   */
  private @Nullable MachineDetails machine(@Nullable MachineInput input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError("machine.manufacturer", "REQUIRED"));
      return null;
    }
    int before = errors.size();
    String manufacturer =
        text("machine.manufacturer", input.manufacturer(), VEHICLE_TEXT, true, false, errors);
    String model = text("machine.model", input.model(), VEHICLE_TEXT, false, false, errors);
    String serialNumber = serialNumber(input.serialNumber(), errors);
    LocalDate today = LocalDate.ofInstant(clock.instant(), BERLIN);
    Integer year =
        wholeNumber(
            "machine.yearOfManufacture",
            input.yearOfManufacture(),
            EARLIEST_YEAR,
            today.getYear(),
            errors);
    String variant = text("machine.variant", input.variant(), VARIANT, false, false, errors);
    MachineType type =
        constant("machine.machineType", input.machineType(), MachineType.class, errors);
    if (errors.size() > before) {
      return null;
    }
    return new MachineDetails(required(manufacturer), model, serialNumber, year, variant, type);
  }

  /**
   * Checks the serial number of a machine and writes it in upper case.
   *
   * @param value the value
   * @param errors collected errors
   * @return the serial number, or null
   */
  private static @Nullable String serialNumber(@Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    if (!SERIAL_CHARACTERS.matcher(text).matches()) {
      errors.add(new FieldError("machine.serialNumber", "INVALID_CHARACTERS"));
      return null;
    }
    if (text.codePointCount(0, text.length()) > SERIAL_NUMBER) {
      errors.add(new FieldError("machine.serialNumber", "LENGTH"));
      return null;
    }
    return text.toUpperCase(Locale.GERMAN);
  }

  /**
   * Checks the measure with unit (spec 011 FR-021, FR-022): both or neither.
   *
   * @param input the input
   * @param errors collected errors
   * @return the measure, or null if missing or invalid
   */
  private static @Nullable Measure measure(@Nullable MeasureInput input, List<FieldError> errors) {
    String text = input == null ? null : strip(input.value());
    String unitText = input == null ? null : strip(input.unit());
    if (text == null && unitText == null) {
      return null;
    }
    BigDecimal value = null;
    if (text == null) {
      errors.add(new FieldError("measure.value", "REQUIRED"));
    } else if (!MEASURE.matcher(text).matches()) {
      errors.add(new FieldError("measure.value", "FORMAT"));
    } else if (new BigDecimal(text).signum() == 0) {
      errors.add(new FieldError("measure.value", "RANGE"));
    } else {
      value = new BigDecimal(text);
    }
    MeasureUnit unit = null;
    if (unitText == null) {
      errors.add(new FieldError("measure.unit", "REQUIRED"));
    } else {
      unit = constant("measure.unit", unitText, MeasureUnit.class, errors);
    }
    return value == null || unit == null ? null : new Measure(value, unit);
  }

  /**
   * Checks an optional constant of an enumeration.
   *
   * @param <E> the enumeration
   * @param field the field path
   * @param value the value
   * @param type the enumeration class
   * @param errors collected errors
   * @return the constant, or null
   */
  private static <E extends Enum<E>> @Nullable E constant(
      String field, @Nullable String value, Class<E> type, List<FieldError> errors) {
    if (value == null) {
      return null;
    }
    for (E constant : type.getEnumConstants()) {
      if (constant.name().equals(value)) {
        return constant;
      }
    }
    errors.add(new FieldError(field, "FORMAT"));
    return null;
  }

  /**
   * Checks the registration plate and writes it in upper case (research R10).
   *
   * @param value the value
   * @param errors collected errors
   * @return the plate, or null
   */
  private static @Nullable String plate(@Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    if (!PLATE_CHARACTERS.matcher(text).matches()) {
      errors.add(new FieldError("vehicle.registrationPlate", "INVALID_CHARACTERS"));
      return null;
    }
    if (text.codePointCount(0, text.length()) > PLATE) {
      errors.add(new FieldError("vehicle.registrationPlate", "LENGTH"));
      return null;
    }
    return text.toUpperCase(Locale.GERMAN);
  }

  /**
   * Checks the vehicle type.
   *
   * @param value the value
   * @param errors collected errors
   * @return the type, or null
   */
  private static @Nullable VehicleType vehicleType(
      @Nullable String value, List<FieldError> errors) {
    if (value == null) {
      return null;
    }
    for (VehicleType type : VehicleType.values()) {
      if (type.name().equals(value)) {
        return type;
      }
    }
    errors.add(new FieldError("vehicle.vehicleType", "FORMAT"));
    return null;
  }

  /**
   * Checks the date of the first registration: from 1900, not in the future.
   *
   * @param value the value
   * @param errors collected errors
   * @return the date, or null
   */
  private @Nullable LocalDate firstRegistration(@Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    LocalDate date;
    try {
      date = DATE.matcher(text).matches() ? LocalDate.parse(text) : null;
    } catch (DateTimeException e) {
      date = null;
    }
    if (date == null) {
      errors.add(new FieldError("vehicle.firstRegistration", "FORMAT"));
      return null;
    }
    LocalDate today = LocalDate.ofInstant(clock.instant(), BERLIN);
    if (date.isBefore(EARLIEST) || date.isAfter(today)) {
      errors.add(new FieldError("vehicle.firstRegistration", "DATE_RANGE"));
      return null;
    }
    return date;
  }

  /**
   * Checks the vehicle identification number (research R9): 17 characters without I, O, Q from 1981
   * or without first registration, otherwise 1 to 17 digits and upper case letters. Spaces are
   * removed and letters written in upper case.
   *
   * @param value the value
   * @param firstRegistration the checked first registration, or null
   * @param errors collected errors
   * @return the VIN, or null
   */
  private static @Nullable String vin(
      @Nullable String value, @Nullable LocalDate firstRegistration, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    String vin = text.replace(" ", "").toUpperCase(Locale.ROOT);
    boolean old = firstRegistration != null && firstRegistration.isBefore(ISO_VIN_FROM);
    if (!(old ? OLD_VIN : ISO_VIN).matcher(vin).matches()) {
      errors.add(new FieldError("vehicle.vin", "FORMAT"));
      return null;
    }
    return vin;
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
  private static @Nullable String text(
      String field,
      @Nullable String value,
      int maxLength,
      boolean required,
      boolean multiline,
      List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      if (required) {
        errors.add(new FieldError(field, "REQUIRED"));
      }
      return null;
    }
    if (!text.codePoints().allMatch(c -> MandateInputValidator.allowed(c, multiline))) {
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
}
