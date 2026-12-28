package de.vera.next.mandate.internal.validation;

import de.vera.next.mandate.LegacyTemplate;
import de.vera.next.mandate.TemplateProperties;
import de.vera.next.mandate.TemplateRules;
import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.MeasureUnit;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.legacy.LegacyArticleMapping;
import de.vera.next.mandate.internal.legacy.LegacyArticleMapping.Article;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Checks templates of positions with the rules of {@link PositionValidator} and hands out the list
 * of the old system (037 FR-002, FR-016, FR-018; research R1, R7).
 */
@Component
class PositionTemplateRules implements TemplateRules {

  private static final String NOT_ALLOWED = "NOT_ALLOWED";

  private static final String KIND_NOT_ALLOWED = "KIND_NOT_ALLOWED";

  @Override
  public TemplateProperties check(TemplateProperties unchecked) {
    List<FieldError> errors = new ArrayList<>();
    String sum = insuredSum(unchecked.insuredSum(), errors);
    PositionKind kind = PositionValidator.kind(unchecked.kind(), errors);
    if (sum != null && kind != null) {
      requireHarvestRule(sum, kind, errors);
    }
    requireGroup(unchecked.group(), sum, errors);
    String title =
        PositionValidator.text(
            "title", unchecked.title(), PositionValidator.TITLE, true, false, errors);
    if (kind != null) {
      requireDetails(unchecked, kind, errors);
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return new TemplateProperties(
        sum,
        unchecked.group(),
        title,
        unchecked.kind(),
        unchecked.machineType(),
        unchecked.vehicleType(),
        unchecked.cropType(),
        unchecked.measureUnit());
  }

  @Override
  public Comparator<TemplateProperties> order() {
    Collator german = Collator.getInstance(Locale.GERMAN);
    return Comparator.<TemplateProperties>comparingInt(
            template -> InsuredSums.FIELDS.indexOf(template.insuredSum()))
        .thenComparing(
            template -> template.group() == null ? null : GroupKind.valueOf(template.group()),
            Comparator.nullsFirst(Comparator.naturalOrder()))
        .thenComparing(template -> Objects.requireNonNullElse(template.title(), ""), german);
  }

  @Override
  public List<LegacyTemplate> legacyList() {
    return LegacyArticleMapping.standard().templates().entrySet().stream()
        .map(entry -> new LegacyTemplate(entry.getKey(), properties(entry.getValue())))
        .toList();
  }

  /**
   * The properties of an article of the old system. The table also names a type of machine for
   * vehicles, for articles without a plate; a template of a vehicle has none.
   *
   * @param article the article
   * @return the properties
   */
  private static TemplateProperties properties(Article article) {
    return new TemplateProperties(
        article.insuredSum(),
        name(article.group()),
        article.title(),
        article.kind().name(),
        article.kind() == PositionKind.MACHINE ? name(article.machineType()) : null,
        name(article.vehicleType()),
        name(article.cropType()),
        name(article.measureUnit()));
  }

  /**
   * The name of an optional constant.
   *
   * @param constant the constant, or {@code null}
   * @return its name, or {@code null}
   */
  private static @Nullable String name(@Nullable Enum<?> constant) {
    return constant == null ? null : constant.name();
  }

  /**
   * Checks the sum: one with positions, not a single value (012 FR-005).
   *
   * @param value the input
   * @param errors collected errors
   * @return the sum, or {@code null} if invalid
   */
  private static @Nullable String insuredSum(@Nullable String value, List<FieldError> errors) {
    String sum = PositionValidator.insuredSum(value, errors);
    if (sum != null && InsuredSums.SINGLE_VALUES.contains(sum)) {
      errors.add(new FieldError("insuredSum", "SINGLE_VALUE"));
      return null;
    }
    return sum;
  }

  /**
   * Harvest values belong only under the sum of the harvest values, and nothing else does (014
   * FR-001).
   *
   * @param sum the checked sum
   * @param kind the checked kind
   * @param errors collected errors
   */
  private static void requireHarvestRule(String sum, PositionKind kind, List<FieldError> errors) {
    boolean harvestSum = InsuredSums.HARVEST_VALUE.equals(sum);
    boolean harvestKind = kind == PositionKind.HARVEST;
    if (harvestKind && !harvestSum) {
      errors.add(new FieldError("insuredSum", KIND_NOT_ALLOWED));
    } else if (harvestSum && !harvestKind) {
      errors.add(new FieldError("kind", KIND_NOT_ALLOWED));
    }
  }

  /**
   * Checks the group: a room, stable or standard group of the sum. The free kind is refused,
   * because it names no place that a mandate could be searched for.
   *
   * @param value the input
   * @param sum the checked sum, or {@code null}
   * @param errors collected errors
   */
  private static void requireGroup(
      @Nullable String value, @Nullable String sum, List<FieldError> errors) {
    GroupKind group = PositionValidator.constant("group", value, GroupKind.class, errors);
    if (group != null && (group == GroupKind.GENERAL || (sum != null && !group.allowedFor(sum)))) {
      errors.add(new FieldError("group", KIND_NOT_ALLOWED));
    }
  }

  /**
   * Checks the properties that belong to one kind of position only.
   *
   * @param input the input
   * @param kind the checked kind
   * @param errors collected errors
   */
  private static void requireDetails(
      TemplateProperties input, PositionKind kind, List<FieldError> errors) {
    boolean machine = kind == PositionKind.MACHINE;
    boolean harvest = kind == PositionKind.HARVEST;
    detail("machineType", input.machineType(), MachineType.class, machine, errors);
    detail(
        "vehicleType",
        input.vehicleType(),
        VehicleType.class,
        kind == PositionKind.VEHICLE,
        errors);
    if (harvest && input.cropType() == null) {
      errors.add(new FieldError("cropType", "REQUIRED"));
    }
    detail("cropType", input.cropType(), CropType.class, harvest, errors);
    boolean measured = machine || kind == PositionKind.GENERAL;
    detail("measureUnit", input.measureUnit(), MeasureUnit.class, measured, errors);
  }

  /**
   * Checks one property: a constant of its type, and only where the kind has it.
   *
   * @param field the field
   * @param value the input
   * @param type the type of the constants
   * @param allowed whether the kind has the property
   * @param errors collected errors
   * @param <E> the type of the constants
   */
  private static <E extends Enum<E>> void detail(
      String field,
      @Nullable String value,
      Class<E> type,
      boolean allowed,
      List<FieldError> errors) {
    if (value != null && !allowed) {
      errors.add(new FieldError(field, NOT_ALLOWED));
    } else {
      PositionValidator.constant(field, value, type, errors);
    }
  }
}
