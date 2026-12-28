package de.vera.next.mandate.internal.validation;

import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupDraft;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.HarvestCalculation;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.HarvestYieldUnit;
import de.vera.next.mandate.internal.HouseholdOrder;
import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.Measure;
import de.vera.next.mandate.internal.MeasureUnit;
import de.vera.next.mandate.internal.PositionDraft;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.SingleItemDetails;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.web.BuildingInput;
import de.vera.next.mandate.internal.web.HouseholdOrderInput;
import de.vera.next.mandate.internal.web.PositionGroupInput;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.HarvestInput;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
import de.vera.next.mandate.internal.web.PositionInput.SingleItemInput;
import de.vera.next.mandate.internal.web.PositionInput.VehicleInput;
import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.organisation.SingleItemRules;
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
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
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
  static final int TITLE = 200;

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

  /** Longest name of a group (015 FR-002). */
  private static final int GROUP_NAME = 100;

  /** An ID as the system creates it: 22 characters Base64url. */
  private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{22}");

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

  /** Area, yield, quantity and price of a harvest value: 0 to 99999999.99 (014 FR-004). */
  private static final Pattern HARVEST_DECIMAL =
      Pattern.compile("(0|[1-9][0-9]{0,7})(\\.[0-9]{1,2})?");

  /** Sum 2c, dead stock single items, where single items are written off (019 FR-006). */
  private static final String SINGLE_ITEMS = "deadStockSingleItems";

  /** The sums of the dead stock, where single items above the value limit exist (019 FR-002). */
  private static final Set<String> DEAD_STOCK =
      Set.of("deadStock", "deadStockCommercial", SINGLE_ITEMS);

  private final Clock clock;
  private final SingleItemRules rules;

  /**
   * Creates the validator with the rules for single items of the settings.
   *
   * @param clock the clock for "not in the future"
   * @param rules the rules for single items (019 FR-014)
   */
  @Autowired
  public PositionValidator(Clock clock, SingleItemRules rules) {
    this.clock = clock;
    this.rules = rules;
  }

  /**
   * Creates the validator with the default rules for single items, for tests.
   *
   * @param clock the clock for "not in the future"
   */
  public PositionValidator(Clock clock) {
    this(clock, DefaultRules.INSTANCE);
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
    HarvestDetails harvest = null;
    boolean harvestFailed = false;
    if (kind == PositionKind.HARVEST) {
      int before = errors.size();
      harvest = harvest(input.harvest(), errors);
      harvestFailed = errors.size() > before;
    } else if (kind != null && input.harvest() != null) {
      errors.add(new FieldError("harvest", "NOT_ALLOWED"));
    }
    CropType crop = harvest == null ? knownCrop(input.harvest()) : harvest.cropType();
    String title = harvestTitle(input.title(), kind, crop, harvestFailed, errors);
    BigDecimal amount =
        harvest != null && harvest.cropType().calculated()
            ? calculated(harvest, errors)
            : harvestFailed ? null : amount(input.amount(), errors);
    Integer quantity =
        kind == PositionKind.HARVEST
            ? harvestQuantity(input.quantity(), errors)
            : quantity(input.quantity(), errors);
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
    if ((kind == PositionKind.VEHICLE || kind == PositionKind.HARVEST) && input.measure() != null) {
      errors.add(new FieldError("measure", "NOT_ALLOWED"));
    } else if (kind != null) {
      measure = measure(input.measure(), errors);
    }
    String groupId = strip(input.groupId());
    if (groupId != null && !ID.matcher(groupId).matches()) {
      errors.add(new FieldError("groupId", "FORMAT"));
    }
    String templateId = strip(input.templateId());
    if (templateId != null && !ID.matcher(templateId).matches()) {
      errors.add(new FieldError("templateId", "FORMAT"));
    }
    SingleItemDetails singleItem =
        singleItem(input.singleItem(), kind, insuredSum, amount, quantity, errors);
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
        measure,
        harvest,
        groupId,
        singleItem,
        templateId);
  }

  /**
   * Checks the details of a single item above the value limit (019 FR-001 to FR-007; data-model.md:
   * SingleItemDetails). They belong only to positions of the dead stock and are required there when
   * the amount per piece is above the value limit valid today; below it they may stay. In sum 2c
   * they need the first depreciation and quantity 1.
   *
   * @param input the input, or null
   * @param kind the checked kind, or null
   * @param insuredSum the checked sum, or null
   * @param amount the checked amount per piece, or null
   * @param quantity the checked quantity, or null
   * @param errors collected errors
   * @return the details, or null if absent or invalid
   */
  private @Nullable SingleItemDetails singleItem(
      @Nullable SingleItemInput input,
      @Nullable PositionKind kind,
      @Nullable String insuredSum,
      @Nullable BigDecimal amount,
      @Nullable Integer quantity,
      List<FieldError> errors) {
    if (kind == null || insuredSum == null || amount == null) {
      return null;
    }
    if (kind == PositionKind.HARVEST || !DEAD_STOCK.contains(insuredSum)) {
      if (input != null) {
        errors.add(new FieldError("singleItem", "NOT_ALLOWED"));
      }
      return null;
    }
    if (input == null) {
      // Above the value limit of today the details are required; below it a position may keep
      // them, so that a change of the rules or of the amount does not delete them (019 FR-011).
      if (amount.compareTo(rules.today().valueLimit()) > 0) {
        errors.add(new FieldError("singleItem", "REQUIRED"));
      }
      return null;
    }
    boolean inSingleItems = SINGLE_ITEMS.equals(insuredSum);
    if (inSingleItems && quantity != null && quantity != 1) {
      errors.add(new FieldError("quantity", "SINGLE_ITEM_QUANTITY"));
    }
    int before = errors.size();
    Boolean outside = input.mostlyUsedOutside();
    if (outside == null) {
      errors.add(new FieldError("singleItem.mostlyUsedOutside", "REQUIRED"));
    }
    Boolean community = input.contractingCommunity();
    if (community == null) {
      errors.add(new FieldError("singleItem.contractingCommunity", "REQUIRED"));
    }
    LocalDate today = LocalDate.ofInstant(clock.instant(), BERLIN);
    LocalDate first = null;
    if (inSingleItems) {
      first = firstDepreciation(input.firstDepreciationOn(), today, errors);
    } else if (strip(input.firstDepreciationOn()) != null) {
      errors.add(new FieldError("singleItem.firstDepreciationOn", "NOT_ALLOWED"));
    }
    LocalDate acquiredOn = pastDate("singleItem.acquiredOn", input.acquiredOn(), today, errors);
    BigDecimal price = price(input.price(), errors);
    String model = null;
    Integer year = null;
    String plate = null;
    String serialNumber = null;
    if (kind == PositionKind.GENERAL) {
      model = text("singleItem.model", input.model(), VEHICLE_TEXT, false, false, errors);
      year =
          wholeNumber(
              "singleItem.yearOfManufacture",
              input.yearOfManufacture(),
              EARLIEST_YEAR,
              today.getYear(),
              errors);
      plate = plate("singleItem.registrationPlate", input.registrationPlate(), errors);
      serialNumber = serialNumber("singleItem.serialNumber", input.serialNumber(), errors);
    } else {
      notAllowed("singleItem.model", input.model(), errors);
      notAllowed("singleItem.yearOfManufacture", input.yearOfManufacture(), errors);
      notAllowed("singleItem.registrationPlate", input.registrationPlate(), errors);
      notAllowed("singleItem.serialNumber", input.serialNumber(), errors);
    }
    if (errors.size() > before || outside == null || community == null) {
      return null;
    }
    return new SingleItemDetails(
        outside, community, first, acquiredOn, price, model, year, plate, serialNumber);
  }

  /**
   * Checks the first depreciation of a single item in sum 2c: required, a 1st of January from 1900
   * to next year (019 FR-007).
   *
   * @param value the value
   * @param today today in Europe/Berlin
   * @param errors collected errors
   * @return the date, or null
   */
  private static @Nullable LocalDate firstDepreciation(
      @Nullable String value, LocalDate today, List<FieldError> errors) {
    String field = "singleItem.firstDepreciationOn";
    if (strip(value) == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    LocalDate date = date(field, value, errors);
    if (date == null) {
      return null;
    }
    if (date.getDayOfMonth() != 1 || date.getMonthValue() != 1) {
      errors.add(new FieldError(field, "NOT_JANUARY_FIRST"));
      return null;
    }
    if (date.getYear() < EARLIEST_YEAR || date.getYear() > today.getYear() + 1) {
      errors.add(new FieldError(field, "DATE_RANGE"));
      return null;
    }
    return date;
  }

  /**
   * Checks an optional date from 1900 to today.
   *
   * @param field the field path
   * @param value the value
   * @param today today in Europe/Berlin
   * @param errors collected errors
   * @return the date, or null
   */
  private static @Nullable LocalDate pastDate(
      String field, @Nullable String value, LocalDate today, List<FieldError> errors) {
    if (strip(value) == null) {
      return null;
    }
    LocalDate date = date(field, value, errors);
    if (date != null && (date.isBefore(EARLIEST) || date.isAfter(today))) {
      errors.add(new FieldError(field, "DATE_RANGE"));
      return null;
    }
    return date;
  }

  /**
   * Parses a date in the form {@code yyyy-MM-dd}.
   *
   * @param field the field path
   * @param value the value; the callers pass only non-empty values
   * @param errors collected errors
   * @return the date, or null if missing or invalid
   */
  private static @Nullable LocalDate date(
      String field, @Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    try {
      if (DATE.matcher(text).matches()) {
        return LocalDate.parse(text);
      }
    } catch (DateTimeException e) {
      // reported below
    }
    errors.add(new FieldError(field, "FORMAT"));
    return null;
  }

  /**
   * Checks the optional price of a single item: like an amount, above 0.
   *
   * @param value the value
   * @param errors collected errors
   * @return the price, or null
   */
  private static @Nullable BigDecimal price(@Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    if (!AMOUNT.matcher(text).matches()) {
      errors.add(new FieldError("singleItem.price", "FORMAT"));
      return null;
    }
    BigDecimal price = new BigDecimal(text).setScale(2);
    if (price.signum() == 0) {
      errors.add(new FieldError("singleItem.price", "RANGE"));
      return null;
    }
    return price;
  }

  /**
   * Refuses a value that the kind keeps elsewhere (019 FR-004).
   *
   * @param field the field path
   * @param value the value
   * @param errors collected errors
   */
  private static void notAllowed(String field, @Nullable String value, List<FieldError> errors) {
    if (strip(value) != null) {
      errors.add(new FieldError(field, "NOT_ALLOWED"));
    }
  }

  /**
   * Checks a position group (spec 015 FR-001, FR-002; research R6). Uniqueness of the name and the
   * number of groups depend on the mandate and are checked when applied. The standard kinds of 016
   * are refused with {@code KIND_NOT_ALLOWED}, because only the server creates standard groups.
   *
   * @param input the unchecked input
   * @return the checked fields
   * @throws ValidationFailedException with every field error found
   */
  public GroupDraft validateGroup(PositionGroupInput input) {
    List<FieldError> errors = new ArrayList<>();
    String insuredSum = insuredSum(input.insuredSum(), errors);
    if (insuredSum != null && !GroupKind.groupsAllowed(insuredSum)) {
      errors.add(new FieldError("insuredSum", "GROUPS_NOT_ALLOWED"));
      insuredSum = null;
    }
    GroupKind kind = null;
    if (input.kind() == null) {
      errors.add(new FieldError("kind", "REQUIRED"));
    } else {
      kind = constant("kind", input.kind(), GroupKind.class, errors);
    }
    // Only the server creates standard groups (016 FR-003).
    boolean wrongSum = insuredSum != null && kind != null && !kind.allowedFor(insuredSum);
    if (kind != null && (kind.isStandard() || wrongSum)) {
      errors.add(new FieldError("kind", "KIND_NOT_ALLOWED"));
    }
    String name = text("name", input.name(), GROUP_NAME, true, false, errors);
    boolean household = InsuredSums.HOUSEHOLD_CONTENTS.equals(insuredSum);
    Integer sortOrder = null;
    if (household && strip(input.sortOrder()) != null) {
      // Under 4 the order is by drag and drop (016 FR-006b).
      errors.add(new FieldError("sortOrder", "NOT_ALLOWED"));
    } else {
      sortOrder = wholeNumber("sortOrder", input.sortOrder(), 0, MAX_SORT_ORDER, errors);
    }
    String buildingId = buildingOfGroup(input.buildingId(), insuredSum, household, errors);
    // A missing value always comes with a field error; the null checks only state that here.
    if (!errors.isEmpty() || insuredSum == null || kind == null || name == null) {
      throw new ValidationFailedException(errors);
    }
    return new GroupDraft(insuredSum, kind, name, sortOrder, buildingId);
  }

  /**
   * Checks a building (016 FR-006; data-model.md: Building.name): name 1 to 100 characters, text
   * rules like titles. Uniqueness in the mandate is checked when applied.
   *
   * @param input the unchecked input
   * @return the trimmed name
   * @throws ValidationFailedException field {@code name} with {@code REQUIRED}, {@code LENGTH} or
   *     {@code INVALID_CHARACTERS}
   */
  public String validateBuilding(BuildingInput input) {
    List<FieldError> errors = new ArrayList<>();
    String name = text("name", input.name(), GROUP_NAME, true, false, errors);
    // A missing name always comes with a field error; the null check only states that here.
    if (!errors.isEmpty() || name == null) {
      throw new ValidationFailedException(errors);
    }
    return name;
  }

  /**
   * Checks the new order of the household contents (016 FR-006a, FR-006b; research R13): one to 20
   * buildings, each with at most 50 rooms, every ID in the format of an ID. Whether the IDs are
   * exactly those of the mandate depends on the mandate and is checked when applied.
   *
   * @param input the unchecked input
   * @return the checked order
   * @throws ValidationFailedException with every field error found
   */
  public HouseholdOrder validateHouseholdOrder(HouseholdOrderInput input) {
    List<FieldError> errors = new ArrayList<>();
    List<HouseholdOrderInput.BuildingRooms> buildings = input.buildings();
    if (buildings == null || buildings.isEmpty()) {
      throw new ValidationFailedException(List.of(new FieldError("buildings", "REQUIRED")));
    }
    if (buildings.size() > Building.MAX_BUILDINGS) {
      throw new ValidationFailedException(List.of(new FieldError("buildings", "TOO_MANY")));
    }
    List<HouseholdOrder.BuildingRooms> checked = new ArrayList<>();
    for (HouseholdOrderInput.BuildingRooms building : buildings) {
      String buildingId = building == null ? null : building.buildingId();
      List<String> rooms = building == null ? null : building.roomIds();
      if (buildingId == null || !ID.matcher(buildingId).matches()) {
        errors.add(new FieldError("buildingId", "FORMAT"));
      }
      if (rooms == null) {
        errors.add(new FieldError("roomIds", "REQUIRED"));
      } else if (rooms.size() > PositionGroup.MAX_GROUPS) {
        errors.add(new FieldError("roomIds", "TOO_MANY"));
      } else if (rooms.stream().anyMatch(room -> room == null || !ID.matcher(room).matches())) {
        errors.add(new FieldError("roomIds", "FORMAT"));
      }
      if (errors.isEmpty() && buildingId != null && rooms != null) {
        checked.add(new HouseholdOrder.BuildingRooms(buildingId, rooms));
      }
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors.stream().distinct().toList());
    }
    return new HouseholdOrder(checked);
  }

  /**
   * Checks the building of a group (016 FR-005, FR-007): required under the household contents, not
   * allowed under other sums, in the format of an ID. Whether it exists depends on the mandate.
   *
   * @param value the value
   * @param insuredSum the checked sum, or null
   * @param household whether the sum is the household contents
   * @param errors collected errors
   * @return the building, or null
   */
  private static @Nullable String buildingOfGroup(
      @Nullable String value,
      @Nullable String insuredSum,
      boolean household,
      List<FieldError> errors) {
    String buildingId = strip(value);
    if (insuredSum == null) {
      return null;
    }
    if (!household) {
      if (buildingId != null) {
        errors.add(new FieldError("buildingId", "NOT_ALLOWED"));
      }
      return null;
    }
    if (buildingId == null) {
      errors.add(new FieldError("buildingId", "REQUIRED"));
      return null;
    }
    if (!ID.matcher(buildingId).matches()) {
      errors.add(new FieldError("buildingId", "FORMAT"));
      return null;
    }
    return buildingId;
  }

  /**
   * Checks the title; for a harvest value it is taken from the crop type when missing (014 FR-006),
   * except for Sonderkultur.
   *
   * @param value the value
   * @param kind the checked kind, or null
   * @param crop the checked crop type, or null
   * @param harvestFailed whether the harvest inputs had errors
   * @param errors collected errors
   * @return the title, or null
   */
  private static @Nullable String harvestTitle(
      @Nullable String value,
      @Nullable PositionKind kind,
      @Nullable CropType crop,
      boolean harvestFailed,
      List<FieldError> errors) {
    if (kind != PositionKind.HARVEST) {
      return text("title", value, TITLE, true, false, errors);
    }
    boolean required = crop == null ? !harvestFailed : crop.title() == null;
    String defaultTitle = crop == null ? null : crop.title();
    String title = text("title", value, TITLE, required, false, errors);
    return title == null ? defaultTitle : title;
  }

  /**
   * The crop type of harvest inputs that failed other checks, so the title rule still applies.
   *
   * @param input the input, or null
   * @return the crop type, or null if missing or unknown
   */
  private static @Nullable CropType knownCrop(@Nullable HarvestInput input) {
    if (input == null) {
      return null;
    }
    for (CropType crop : CropType.values()) {
      if (crop.name().equals(input.cropType())) {
        return crop;
      }
    }
    return null;
  }

  /**
   * Calculates the amount of a harvest value; an amount sent along is ignored (014 FR-005).
   *
   * @param harvest the checked inputs of a calculated crop
   * @param errors collected errors
   * @return the value without rounding to 50 €, or null if too large
   */
  private static @Nullable BigDecimal calculated(HarvestDetails harvest, List<FieldError> errors) {
    if (HarvestCalculation.tooLarge(harvest, false)) {
      errors.add(new FieldError("amount", "TOO_LARGE"));
      return null;
    }
    return HarvestCalculation.value(harvest);
  }

  /**
   * Checks the quantity of a harvest value: missing or 1 (014 FR-006).
   *
   * @param value the value
   * @param errors collected errors
   * @return 1, or null
   */
  private static @Nullable Integer harvestQuantity(
      @Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null || "1".equals(text)) {
      return 1;
    }
    errors.add(new FieldError("quantity", "RANGE"));
    return null;
  }

  /**
   * Checks the harvest value inputs against the crop type (014 FR-002 to FR-004; research R3):
   * required inputs must be present, all others must be missing.
   *
   * @param input the input
   * @param errors collected errors
   * @return the details, or null if invalid
   */
  private static @Nullable HarvestDetails harvest(
      @Nullable HarvestInput input, List<FieldError> errors) {
    if (input == null || input.cropType() == null) {
      errors.add(new FieldError("harvest.cropType", "REQUIRED"));
      return null;
    }
    CropType crop = constant("harvest.cropType", input.cropType(), CropType.class, errors);
    if (crop == null) {
      return null;
    }
    int before = errors.size();
    BigDecimal area = harvestDecimal("harvest.area", input.area(), crop.byArea(), errors);
    BigDecimal yieldPerHectare =
        harvestDecimal("harvest.yieldPerHectare", input.yieldPerHectare(), crop.byArea(), errors);
    BigDecimal quantity =
        harvestDecimal("harvest.quantity", input.quantity(), crop.byQuantity(), errors);
    BigDecimal price = harvestDecimal("harvest.price", input.price(), crop.calculated(), errors);
    HarvestYieldUnit unit = null;
    String unitText = strip(input.yieldUnit());
    if (crop != CropType.SPECIAL_CROP) {
      if (unitText != null) {
        errors.add(new FieldError("harvest.yieldUnit", "NOT_ALLOWED"));
      }
    } else if (unitText == null) {
      errors.add(new FieldError("harvest.yieldUnit", "REQUIRED"));
    } else {
      unit = constant("harvest.yieldUnit", unitText, HarvestYieldUnit.class, errors);
    }
    if (errors.size() > before) {
      return null;
    }
    return new HarvestDetails(crop, area, yieldPerHectare, unit, quantity, price);
  }

  /**
   * Checks a decimal of the harvest value inputs.
   *
   * @param field the field path
   * @param value the value
   * @param expected whether the crop type has this input
   * @param errors collected errors
   * @return the value, or null if missing, not expected or invalid
   */
  private static @Nullable BigDecimal harvestDecimal(
      String field, @Nullable String value, boolean expected, List<FieldError> errors) {
    String text = strip(value);
    if (!expected) {
      if (text != null) {
        errors.add(new FieldError(field, "NOT_ALLOWED"));
      }
      return null;
    }
    if (text == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (!HARVEST_DECIMAL.matcher(text).matches()) {
      errors.add(new FieldError(field, "FORMAT"));
      return null;
    }
    return new BigDecimal(text);
  }

  /**
   * Checks the kind.
   *
   * @param value the value
   * @param errors collected errors
   * @return the kind, or null
   */
  static @Nullable PositionKind kind(@Nullable String value, List<FieldError> errors) {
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
  static @Nullable String insuredSum(@Nullable String value, List<FieldError> errors) {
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
    String plate = plate("vehicle.registrationPlate", input.registrationPlate(), errors);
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
    String serialNumber = serialNumber("machine.serialNumber", input.serialNumber(), errors);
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
   * @param field the field path
   * @param value the value
   * @param errors collected errors
   * @return the serial number, or null
   */
  private static @Nullable String serialNumber(
      String field, @Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    if (!SERIAL_CHARACTERS.matcher(text).matches()) {
      errors.add(new FieldError(field, "INVALID_CHARACTERS"));
      return null;
    }
    if (text.codePointCount(0, text.length()) > SERIAL_NUMBER) {
      errors.add(new FieldError(field, "LENGTH"));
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
  static <E extends Enum<E>> @Nullable E constant(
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
   * @param field the field path
   * @param value the value
   * @param errors collected errors
   * @return the plate, or null
   */
  private static @Nullable String plate(
      String field, @Nullable String value, List<FieldError> errors) {
    String text = strip(value);
    if (text == null) {
      return null;
    }
    if (!PLATE_CHARACTERS.matcher(text).matches()) {
      errors.add(new FieldError(field, "INVALID_CHARACTERS"));
      return null;
    }
    if (text.codePointCount(0, text.length()) > PLATE) {
      errors.add(new FieldError(field, "LENGTH"));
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
  static @Nullable String text(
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
  static @Nullable String strip(@Nullable String value) {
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

  /** The default rules for single items, for the validator of tests. */
  private enum DefaultRules implements SingleItemRules {
    INSTANCE;

    @Override
    public Optional<SingleItemRuleValues> validOn(LocalDate day) {
      return Optional.of(SingleItemRuleValues.DEFAULT);
    }

    @Override
    public SingleItemRuleValues today() {
      return SingleItemRuleValues.DEFAULT;
    }
  }
}
