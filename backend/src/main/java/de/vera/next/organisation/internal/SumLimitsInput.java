package de.vera.next.organisation.internal;

import org.jspecify.annotations.Nullable;

/**
 * Input of an administrator for the highest share of the clearance costs (013 contracts/api.md:
 * SumLimitsChange). Unknown fields are refused by the JSON reader; the values are checked by {@link
 * ClearanceLimitValidation} before any business logic runs.
 *
 * @param version the version the change is based on; 0 while the default applies
 * @param clearanceMaxPercent the share in percent as decimal text
 */
public record SumLimitsInput(@Nullable Long version, @Nullable String clearanceMaxPercent) {}
