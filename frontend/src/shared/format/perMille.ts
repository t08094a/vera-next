/**
 * Shows a rate in per mille with a decimal comma.
 *
 * @param perMille for example `0.6`
 * @returns for example „0,6 ‰“
 */
export function formatPerMille(perMille: string): string {
  return `${perMille.replace('.', ',')} ‰`;
}
