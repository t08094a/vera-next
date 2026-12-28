/**
 * Invented catalog of templates of the frontend tests (037).
 */
import type { PositionTemplate } from '../features/mandates/positionTemplates';

/** ID of the template „Grubber“. */
export const GRUBBER_ID = 'g'.repeat(22);

/**
 * A template under „2a) Totes Inventar“.
 *
 * @param id the letter of the ID
 * @param title the title
 * @param extra properties to change
 * @returns the template
 */
export function template(
  id: string,
  title: string,
  extra: Partial<PositionTemplate> = {},
): PositionTemplate {
  return {
    id: id.repeat(22),
    insuredSum: 'deadStock',
    title,
    kind: 'GENERAL',
    active: true,
    ...extra,
  };
}

/** Templates of several sums, rooms and stables in the order of the server. */
export const TEMPLATES: readonly PositionTemplate[] = [
  template('h', 'Winterweizen', {
    insuredSum: 'harvestValue',
    kind: 'HARVEST',
    cropType: 'GRAIN',
  }),
  template('f', 'Federzahngrubber', { kind: 'MACHINE' }),
  template('g', 'Grubber', { kind: 'MACHINE', machineType: 'SOIL_AND_CROP_CARE' }),
  template('t', 'Traktor', { kind: 'VEHICLE', vehicleType: 'TRACTOR' }),
  template('m', 'Melkstand', { group: 'CATTLE_STABLE' }),
  template('v', 'Videogerät', { active: false }),
  template('d', 'Dieselkraftstoff', { measureUnit: 'LITRE' }),
  template('k', 'Kühlschrank', { insuredSum: 'householdContents', group: 'KITCHEN' }),
];
