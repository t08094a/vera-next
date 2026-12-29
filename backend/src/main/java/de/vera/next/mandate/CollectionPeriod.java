package de.vera.next.mandate;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * The days that decide which mandates a collection contains, with which sums and who pays (027
 * FR-002, FR-020; 042 FR-013 to FR-015). All of them in Europe/Berlin.
 *
 * @param referenceDate the day whose state counts
 * @param cutoff the cutoff for reductions whose total is wanted too, or {@code null}
 * @param yearStart the first day of the fiscal year
 * @param yearEnd the last day of the fiscal year
 */
public record CollectionPeriod(
    LocalDate referenceDate, @Nullable LocalDate cutoff, LocalDate yearStart, LocalDate yearEnd) {}
