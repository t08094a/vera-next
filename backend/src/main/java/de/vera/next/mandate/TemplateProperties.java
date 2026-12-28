package de.vera.next.mandate;

import org.jspecify.annotations.Nullable;

/**
 * The properties a template of a position presets (037 FR-001; data-model.md: position_templates).
 * Values are the names of the constants of {@code mandate}, checked by {@link TemplateRules}; a
 * template never holds amounts.
 *
 * @param insuredSum the field name of the insured sum
 * @param group the kind of a room, stable or standard group, or {@code null} for the whole sum
 * @param title the title
 * @param kind the kind of the position
 * @param machineType the type of machine, only for {@code MACHINE}
 * @param vehicleType the type of vehicle, only for {@code VEHICLE}
 * @param cropType the crop type, exactly for {@code HARVEST}
 * @param measureUnit the unit of the measure, only for {@code GENERAL} and {@code MACHINE}
 */
public record TemplateProperties(
    @Nullable String insuredSum,
    @Nullable String group,
    @Nullable String title,
    @Nullable String kind,
    @Nullable String machineType,
    @Nullable String vehicleType,
    @Nullable String cropType,
    @Nullable String measureUnit) {}
