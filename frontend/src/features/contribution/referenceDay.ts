/**
 * The reference day of a collection (027 FR-018, FR-019): the day whose state counts. The fiscal
 * year follows from it; only the server decides whether the day is allowed.
 */
import type { ContributionOverview, ContributionYear } from './contributionApi';

/** The choice of the holder: today, or a certain day as ISO date (empty while typing). */
export type ReferenceChoice =
  { readonly kind: 'today' } | { readonly kind: 'day'; readonly day: string };

/**
 * The chosen day; „Heute“ is the day the server named, so the preview and the file mean the same
 * day even after midnight.
 *
 * @param choice the choice
 * @param overview the answer of the server
 * @returns the day as ISO date, or an empty text
 */
export function referenceDay(choice: ReferenceChoice, overview: ContributionOverview): string {
  return choice.kind === 'today' ? overview.today : choice.day;
}

/**
 * Tells whether a day may be chosen. ISO dates compare like days.
 *
 * @param day the day as ISO date
 * @param overview the answer of the server
 * @returns whether it lies between the first day of the previous fiscal year and today
 */
export function allowedDay(day: string, overview: ContributionOverview): boolean {
  return day >= overview.earliestReferenceDate && day <= overview.today;
}

/**
 * Finds the fiscal year of the chosen day.
 *
 * @param choice the choice
 * @param overview the answer of the server
 * @returns the year, or `undefined` for a day that may not be chosen
 */
export function chosenYear(
  choice: ReferenceChoice,
  overview: ContributionOverview,
): ContributionYear | undefined {
  const day = referenceDay(choice, overview);
  return choice.kind === 'day' && !allowedDay(day, overview)
    ? undefined
    : overview.fiscalYears.find((year) => year.start <= day && day <= year.end);
}
