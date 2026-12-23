package de.vera.next.organisation.internal;

import org.jspecify.annotations.Nullable;

/**
 * Input of an administrator for the check limits (013 contracts/api.md: SumLimitsChange; 014
 * research R5): the highest share of the clearance costs and the usual range of the clearance work
 * in sum 1. Unknown fields are refused by the JSON reader; the values are checked by {@link
 * ClearanceLimitValidation} before any business logic runs.
 *
 * @param version the version the change is based on; 0 while the default applies
 * @param clearanceMaxPercent the share in percent as decimal text
 * @param harvestClearanceMinPercent lower bound of the clearance work in sum 1, in percent
 * @param harvestClearanceMaxPercent upper bound of the clearance work in sum 1, in percent
 * @param versionValidFromMonths how many months the valid-from date of a version may lie in the
 *     future (020 FR-019); {@code null} keeps the stored value
 * @param tractorValueLimit the limit of the line „Schlepper über …“ on the insurance certificate
 *     (021 FR-017) as decimal text; {@code null} keeps the stored value
 * @param maxPositions most positions of a mandate, 100 to 10000 (024); {@code null} keeps the
 *     stored value
 * @param firstMandateNumber first number of new mandates, 10000 to 99999 (024); {@code null} keeps
 *     the stored value
 */
public record SumLimitsInput(
    @Nullable Long version,
    @Nullable String clearanceMaxPercent,
    @Nullable String harvestClearanceMinPercent,
    @Nullable String harvestClearanceMaxPercent,
    @Nullable Integer versionValidFromMonths,
    @Nullable String tractorValueLimit,
    @Nullable Integer maxPositions,
    @Nullable Integer firstMandateNumber) {}
