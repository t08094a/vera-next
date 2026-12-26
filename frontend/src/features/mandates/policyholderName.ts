/**
 * The name of the policyholder as shown everywhere (028 FR-023), for example „Huber GbR, Hans Huber“.
 */
import type { components } from '../../shared/api/schema';

/** The name fields of the policyholder. */
type PolicyholderNames = Pick<
  components['schemas']['MandateInput']['policyholder'],
  'company' | 'firstName' | 'lastName'
>;

/**
 * Joins the texts that are present.
 *
 * @param separator the text between them
 * @param texts the texts
 * @returns the joined text
 */
function join(separator: string, ...texts: readonly (string | null | undefined)[]): string {
  return texts.filter((text) => text !== null && text !== undefined && text !== '').join(separator);
}

/**
 * The name of a policyholder: company, then first and last name.
 *
 * @param policyholder the name fields
 * @returns the name
 */
export function policyholderName(policyholder: PolicyholderNames): string {
  const { company, firstName, lastName } = policyholder;
  return join(', ', company, join(' ', firstName, lastName));
}
