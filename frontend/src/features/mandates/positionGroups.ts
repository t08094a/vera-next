/**
 * Groups of positions under one insured sum: rooms, stables and free groups (spec 015,
 * contracts/ui.md).
 *
 * Every sum with positions may have groups; rooms exist only under „4. Häusliches Inventar“ and
 * stables only under „2a) Totes Inventar“, the kind „Gruppe“ everywhere (FR-002). Subtotals are
 * only shown, never stored (FR-005).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { SUM_FIELDS, type Mandate, type SumField } from './mandateFormValues';
import type { Position } from './positionsApi';
import { isSingleValue } from './sumGroups';
import { sumOf } from './vatConversion';

/** A stored group as the server returns it. */
export type PositionGroup = components['schemas']['PositionGroup'];

/** The input of a group. */
export type PositionGroupInput = components['schemas']['PositionGroupInput'];

/** Kinds of a group. */
export type GroupKind = components['schemas']['GroupKind'];

/** Most groups of a mandate (FR-009). */
export const MAX_GROUPS = 50;

/** The sum of the rooms. */
const ROOM_SUM: SumField = 'householdContents';

/** The sum of the stables. */
const STABLE_SUM: SumField = 'deadStock';

/** Kinds of rooms with their labels, in the order of the selection. */
const ROOM_KINDS: readonly (readonly [GroupKind, string])[] = [
  ['LIVING_ROOM', 'Wohnzimmer'],
  ['DINING_ROOM', 'Esszimmer'],
  ['KITCHEN', 'Küche'],
  ['BEDROOM', 'Schlafzimmer'],
  ['CHILDRENS_ROOM', 'Kinderzimmer'],
  ['YOUTH_ROOM', 'Jugendzimmer'],
  ['GUEST_ROOM', 'Fremdenzimmer'],
  ['SEWING_ROOM', 'Näh- und Bügelzimmer'],
  ['BATHROOM', 'Bad/WC'],
  ['HALLWAY', 'Flur/Diele'],
  ['STUDY', 'Arbeitszimmer/Büro'],
  ['CELLAR', 'Keller'],
  ['ATTIC', 'Dachboden'],
  ['GARAGE', 'Garage'],
  ['OTHER_ROOM', 'Sonstiger Raum'],
];

/** Kinds of stables with their labels. */
const STABLE_KINDS: readonly (readonly [GroupKind, string])[] = [
  ['CATTLE_STABLE', 'Rinderstall'],
  ['PIG_STABLE', 'Schweinestall'],
  ['OTHER_STABLE', 'Sonstiger Stall'],
];

/** The free kind. */
const GENERAL_KIND: readonly [GroupKind, string] = ['GENERAL', 'Gruppe'];

/**
 * Whether a sum can have groups: every sum that can have positions (FR-001).
 *
 * @param field the sum
 * @returns false for the single values 5 to 7
 */
export function groupsAllowed(field: SumField): boolean {
  return !isSingleValue(field);
}

/** The sums that can have groups, in the order 1 to 4. */
export const GROUP_SUMS: readonly SumField[] = SUM_FIELDS.filter(groupsAllowed);

/**
 * The kinds a group under a sum can have, with their labels.
 *
 * @param field the sum
 * @returns the kinds; „Gruppe“ always last
 */
export function kindsFor(field: SumField): readonly (readonly [GroupKind, string])[] {
  if (field === ROOM_SUM) {
    return [...ROOM_KINDS, GENERAL_KIND];
  }
  if (field === STABLE_SUM) {
    return [...STABLE_KINDS, GENERAL_KIND];
  }
  return [GENERAL_KIND];
}

/**
 * The label of a kind.
 *
 * @param kind the kind
 * @returns the label, e.g. „Rinderstall“
 */
export function kindLabel(kind: GroupKind): string {
  return [...ROOM_KINDS, ...STABLE_KINDS, GENERAL_KIND].find(([code]) => code === kind)?.[1] ?? '';
}

/**
 * The word for a group under a sum: rooms under 4, groups elsewhere.
 *
 * @param field the sum
 * @returns „Raum“ or „Gruppe“
 */
export function groupWord(field: SumField): string {
  return field === ROOM_SUM ? 'Raum' : 'Gruppe';
}

/**
 * The heading of the positions without group under a sum.
 *
 * @param field the sum
 * @returns „ohne Raum“ under 4, else „ohne Gruppe“
 */
export function ungroupedLabel(field: SumField): string {
  return field === ROOM_SUM ? 'ohne Raum' : 'ohne Gruppe';
}

/**
 * The heading of a group: its name, with the kind in brackets if they differ.
 *
 * @param group the group
 * @returns e.g. „Rinderstall Nord (Rinderstall)“ or „Küche“
 */
export function groupHeading(group: PositionGroup): string {
  const label = kindLabel(group.kind);
  if (group.kind === 'GENERAL' || label === '' || label === group.name) {
    return group.name;
  }
  return `${group.name} (${label})`;
}

/** The positions of one group, or the ungrouped positions of a sum. */
export interface GroupPart {
  /** The group; undefined for the positions without group. */
  readonly group: PositionGroup | undefined;
  /** Its positions in the order of the server. */
  readonly positions: readonly Position[];
  /** The subtotal of their values in API format, or undefined if one is unreadable. */
  readonly subtotal: string | undefined;
}

/**
 * The positions of a sum by group: first the groups in the order of the server (sort order,
 * name), then the positions without group. Empty groups are listed too; the part without group
 * only if it has positions.
 *
 * @param mandate the mandate
 * @param field the sum
 * @returns the parts; empty if the sum has no groups
 */
export function partsOf(mandate: Mandate, field: SumField): readonly GroupPart[] {
  const groups = (mandate.positionGroups ?? []).filter((group) => group.insuredSum === field);
  if (groups.length === 0) {
    return [];
  }
  const positions = (mandate.positions ?? []).filter((position) => position.insuredSum === field);
  const ids = new Set(groups.map((group) => group.id));
  const parts: GroupPart[] = groups.map((group) => part(group, positions, group.id));
  const ungrouped = positions.filter(
    (position) =>
      position.groupId === null || position.groupId === undefined || !ids.has(position.groupId),
  );
  if (ungrouped.length > 0) {
    parts.push({ group: undefined, positions: ungrouped, subtotal: subtotalOf(ungrouped) });
  }
  return parts;
}

/**
 * One group with its positions.
 *
 * @param group the group
 * @param positions the positions of the sum
 * @param id the group id
 * @returns the part
 */
function part(group: PositionGroup, positions: readonly Position[], id: string): GroupPart {
  const own = positions.filter((position) => position.groupId === id);
  return { group, positions: own, subtotal: subtotalOf(own) };
}

/**
 * The sum of the values of positions.
 *
 * @param positions the positions
 * @returns the subtotal in API format
 */
function subtotalOf(positions: readonly Position[]): string | undefined {
  return positions.length === 0 ? '0.00' : sumOf(positions.map((position) => position.value));
}

/**
 * The groups of a sum, for the selection in the position form.
 *
 * @param mandate the mandate
 * @param field the sum
 * @returns the groups in the order of the server
 */
export function groupsOf(mandate: Mandate, field: SumField): readonly PositionGroup[] {
  return (mandate.positionGroups ?? []).filter((group) => group.insuredSum === field);
}

/**
 * Path of the groups of a mandate.
 *
 * @param mandateId the mandate
 * @returns the path
 */
function base(mandateId: string): string {
  return `/api/mandates/${encodeURIComponent(mandateId)}/position-groups`;
}

/**
 * Creates a group.
 *
 * @param mandate the mandate with its current version
 * @param group the input
 * @returns the mandate after the change
 */
export function createGroup(mandate: Mandate, group: PositionGroupInput): Promise<Mandate> {
  return apiRequest<Mandate>('POST', base(mandate.id), { version: mandate.version, group });
}

/**
 * Changes a group; its sum stays.
 *
 * @param mandate the mandate with its current version
 * @param groupId the group
 * @param group the input
 * @returns the mandate after the change
 */
export function updateGroup(
  mandate: Mandate,
  groupId: string,
  group: PositionGroupInput,
): Promise<Mandate> {
  return apiRequest<Mandate>('PUT', `${base(mandate.id)}/${encodeURIComponent(groupId)}`, {
    version: mandate.version,
    group,
  });
}

/**
 * Removes a group with its positions and their photos (FR-007).
 *
 * @param mandate the mandate with its current version
 * @param groupId the group
 * @param confirmPositionsDeleted confirms that its positions are deleted too
 * @returns the mandate after the change
 */
export function deleteGroup(
  mandate: Mandate,
  groupId: string,
  confirmPositionsDeleted: boolean,
): Promise<Mandate> {
  return apiRequest<Mandate>(
    'DELETE',
    `${base(mandate.id)}/${encodeURIComponent(groupId)}?version=${String(mandate.version)}&confirmPositionsDeleted=${String(confirmPositionsDeleted)}`,
  );
}

/** Messages of group problems by field and code. */
const GROUP_MESSAGES: Readonly<Record<string, string>> = {
  'name:DUPLICATE': 'Diese Bezeichnung gibt es unter dieser Summe schon.',
  'groups:TOO_MANY': `Ein Mandat kann höchstens ${String(MAX_GROUPS)} Gruppen haben.`,
  'insuredSum:GROUPS_NOT_ALLOWED':
    'Vorsorge, Feuerwehrkosten sowie Aufräumungs- und Rettungskosten haben keine Gruppen.',
  'kind:KIND_NOT_ALLOWED': 'Diese Art passt nicht zur gewählten Versicherungssumme.',
  'insuredSum:IMMUTABLE': 'Die Versicherungssumme einer Gruppe lässt sich nicht ändern.',
  'group:CONFIRMATION_REQUIRED':
    'Bitte bestätigen, dass die Positionen der Gruppe mitgelöscht werden.',
  'groupId:GROUP_NOT_IN_SUM':
    'Die gewählte Gruppe gehört nicht zu dieser Versicherungssumme. Bitte neu wählen.',
};

/**
 * German text of a group problem, if it is one.
 *
 * @param error the error
 * @returns the text, or undefined for other problems
 */
export function groupProblemText(error: unknown): string | undefined {
  if (!(error instanceof ApiProblem)) {
    return undefined;
  }
  const field = error.fieldErrors[0];
  return field === undefined ? undefined : GROUP_MESSAGES[`${field.field}:${field.code}`];
}
