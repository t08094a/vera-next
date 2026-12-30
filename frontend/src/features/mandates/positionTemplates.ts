/**
 * Templates for positions from the catalog of all trusted persons (037; contracts/ui.md).
 *
 * The browser gets the whole catalog and searches in it, so no term reaches the server (FR-005). A
 * chosen template only fills in the form; every value stays editable, and the server checks the
 * position as before (FR-006).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { normalize, words } from '../search/searchText';
import { CROP_TYPES } from './harvest';
import type { Mandate, SumField } from './mandateFormValues';
import type { PositionFormValues } from './PositionForm';
import {
  GROUP_SUMS,
  isStandardKind,
  kindLabel,
  kindsFor,
  type GroupKind,
  type PositionGroup,
} from './positionGroups';
import { MACHINE_TYPES, MEASURE_UNITS, VEHICLE_TYPES } from './positionsApi';
import { sumLabel } from './sumGroups';

/** A template as trusted persons get it. */
export type PositionTemplate = components['schemas']['PositionTemplate'];

/** The values of the position form that a template fills in. */
export type TemplateValues = Pick<
  PositionFormValues,
  | 'kind'
  | 'insuredSum'
  | 'groupId'
  | 'title'
  | 'machineType'
  | 'vehicleType'
  | 'cropType'
  | 'measureUnit'
>;

/** A room, stable or standard group that has templates. */
export interface TemplateGroupArea {
  /** Value of the choice. */
  readonly key: string;
  /** Label of the choice. */
  readonly label: string;
}

/** A sum that has templates. */
export interface TemplateArea extends TemplateGroupArea {
  /** Its groups that have templates of their own. */
  readonly groups: readonly TemplateGroupArea[];
}

/** The sum of the rooms. */
const ROOM_SUM: SumField = 'householdContents';

/** The standard groups of every building (016). */
const STANDARD_GROUPS: readonly GroupKind[] = ['HOUSEHOLD_MISC', 'HOUSEHOLD_NON_OWNER'];

/**
 * Loads the catalog with the withdrawn templates, which only name the origin of older positions.
 *
 * @returns the templates in the order of the server: sum, group, title
 */
export async function getPositionTemplates(): Promise<readonly PositionTemplate[]> {
  const answer = await apiRequest<components['schemas']['PositionTemplates']>(
    'GET',
    '/api/position-templates',
  );
  return answer.templates;
}

/**
 * The rooms, stables and standard groups a template under a sum can name; the free kind names no
 * place and is left out.
 *
 * @param sum the sum
 * @returns the kinds with their labels; empty for sums without them
 */
export function templateGroups(sum: SumField): readonly (readonly [GroupKind, string])[] {
  const kinds = kindsFor(sum).filter(([kind]) => kind !== 'GENERAL');
  return sum === ROOM_SUM
    ? [...kinds, ...STANDARD_GROUPS.map((kind) => [kind, kindLabel(kind)] as const)]
    : kinds;
}

/**
 * The areas a catalog can be narrowed to, in the order 1 to 4.
 *
 * @param templates the templates
 * @returns the sums that have templates, each with its groups that have some
 */
export function templateAreas(templates: readonly PositionTemplate[]): readonly TemplateArea[] {
  return GROUP_SUMS.flatMap((sum) => {
    const own = templates.filter((template) => template.insuredSum === sum);
    if (own.length === 0) {
      return [];
    }
    const groups = templateGroups(sum)
      .filter(([kind]) => own.some((template) => template.group === kind))
      .map(([kind, label]) => ({ key: `${sum}/${kind}`, label }));
    return [{ key: sum, label: sumLabel(sum), groups }];
  });
}

/**
 * The area of a template as text.
 *
 * @param template the template
 * @returns for example „4. Häusliches Inventar, Küche“
 */
export function areaLabel(template: Pick<PositionTemplate, 'insuredSum' | 'group'>): string {
  const sum = sumLabel(template.insuredSum);
  return template.group === undefined ? sum : `${sum}, ${kindLabel(template.group)}`;
}

/**
 * The preset properties of a template as text.
 *
 * @param template the template
 * @returns for example „Menge in Liter (l)“; empty without properties
 */
export function propertiesText(
  template: Pick<PositionTemplate, 'machineType' | 'vehicleType' | 'cropType' | 'measureUnit'>,
): string {
  const unit = MEASURE_UNITS.find(({ value }) => value === template.measureUnit)?.label;
  return [
    MACHINE_TYPES.find(({ value }) => value === template.machineType)?.label,
    VEHICLE_TYPES.find(({ value }) => value === template.vehicleType)?.label,
    CROP_TYPES.find(({ code }) => code === template.cropType)?.label,
    unit === undefined ? undefined : `Menge in ${unit}`,
  ]
    .filter((part) => part !== undefined)
    .join(', ');
}

/**
 * The templates that contain every word of a term in their title, in an area. The exact title comes
 * first, then titles that begin with the term, each in the order of the server.
 *
 * @param templates the templates
 * @param text the term; without letters and digits it does not narrow
 * @param area the key of an area; empty for all
 * @returns the hits
 */
export function searchTemplates<T extends PositionTemplate>(
  templates: readonly T[],
  text: string,
  area: string,
): readonly T[] {
  const wanted = words(text);
  const inArea = templates.filter(
    ({ insuredSum, group }) =>
      area === '' || area === insuredSum || area === `${insuredSum}/${group ?? ''}`,
  );
  if (wanted.length === 0) {
    return inArea;
  }
  const term = normalize(text).trim();
  return inArea
    .map((template) => ({ template, title: normalize(template.title) }))
    .filter(({ title }) => wanted.every((word) => title.includes(word.text)))
    .map(({ template, title }) => ({
      template,
      rank: title === term ? 0 : title.startsWith(term) ? 1 : 2,
    }))
    .sort((left, right) => left.rank - right.rank)
    .map(({ template }) => template);
}

/**
 * The groups of a mandate that fit the room, stable or standard group of a template.
 *
 * @param mandate the mandate
 * @param template the template
 * @returns the groups; empty if the template names none
 */
function matchingGroups(mandate: Mandate, template: PositionTemplate): readonly PositionGroup[] {
  return (mandate.positionGroups ?? []).filter(
    (group) => group.insuredSum === template.insuredSum && group.kind === template.group,
  );
}

/**
 * The group after choosing a template: the only one that fits (FR-006). A group the user chose stays
 * if it fits, or if the template names none.
 *
 * @param values the values before
 * @param template the chosen template
 * @param previous the template chosen before, if any
 * @param mandate the mandate
 * @returns the ID of the group, or empty
 */
function groupAfter(
  values: TemplateValues,
  template: PositionTemplate,
  previous: PositionTemplate | undefined,
  mandate: Mandate,
): string {
  if (template.group === undefined) {
    const own = values.insuredSum === template.insuredSum && previous?.group === undefined;
    return own ? values.groupId : '';
  }
  const fitting = matchingGroups(mandate, template);
  if (fitting.some((group) => group.id === values.groupId)) {
    return values.groupId;
  }
  return fitting.length === 1 ? (fitting[0]?.id ?? '') : '';
}

/**
 * Fills the values of a template into the form (FR-006). Everything else stays as entered. What the
 * template chosen before had preset is taken back; an own choice stays if the new one presets none.
 *
 * @param values the values before
 * @param template the chosen template
 * @param previous the template chosen before, if any
 * @param mandate the mandate, for the group
 * @returns the values after
 */
export function fillFromTemplate<T extends TemplateValues>(
  values: T,
  template: PositionTemplate,
  previous: PositionTemplate | undefined,
  mandate: Mandate,
): T {
  /**
   * The value of one preset property.
   *
   * @param key the property
   * @returns the new value
   */
  const preset = (key: 'machineType' | 'vehicleType' | 'cropType' | 'measureUnit'): string =>
    template[key] ?? (values[key] === previous?.[key] ? '' : values[key]);
  return {
    ...values,
    title: template.title,
    kind: template.kind,
    insuredSum: template.insuredSum,
    groupId: groupAfter(values, template, previous, mandate),
    machineType: preset('machineType'),
    vehicleType: preset('vehicleType'),
    cropType: preset('cropType'),
    measureUnit: preset('measureUnit'),
  };
}

/**
 * The word for the place a template names.
 *
 * @param template the template
 * @returns its forms in the hints
 */
function placeWords(template: PositionTemplate): readonly [missing: string, several: string] {
  if (template.group !== undefined && isStandardKind(template.group)) {
    return ['keine Gruppe', 'mehrere Gruppen dieser Art. Bitte wählen Sie die passende.'];
  }
  return template.insuredSum === ROOM_SUM
    ? ['keinen Raum', 'mehrere Räume dieser Art. Bitte wählen Sie den passenden.']
    : ['keinen Stall', 'mehrere Ställe dieser Art. Bitte wählen Sie den passenden.'];
}

/**
 * What to say about the room or stable of a chosen template (FR-006).
 *
 * @param mandate the mandate
 * @param template the chosen template
 * @param values the current values
 * @returns the hint; undefined if the template names no place, a fitting one is chosen or the user
 *     moved the position to another sum
 */
export function groupHint(
  mandate: Mandate,
  template: PositionTemplate,
  values: Pick<TemplateValues, 'insuredSum' | 'groupId'>,
): string | undefined {
  if (template.group === undefined || values.insuredSum !== template.insuredSum) {
    return undefined;
  }
  const fitting = matchingGroups(mandate, template);
  const [missing, several] = placeWords(template);
  if (fitting.length === 0) {
    return `Das Mandat hat noch ${missing} „${kindLabel(template.group)}“. Sie können die Position trotzdem speichern und später zuordnen.`;
  }
  return fitting.length === 1 || fitting.some((group) => group.id === values.groupId)
    ? undefined
    : `Das Mandat hat ${several}`;
}
