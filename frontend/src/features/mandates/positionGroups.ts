/**
 * Groups of positions under one insured sum: rooms, stables and free groups (spec 015,
 * contracts/ui.md).
 *
 * Every sum with positions may have groups; rooms exist only under „4. Häusliches Inventar“ and
 * stables only under „2a) Totes Inventar“, the kind „Gruppe“ everywhere (FR-002). Subtotals are
 * only shown, never stored (FR-005).
 *
 * Under „4. Häusliches Inventar“ every building has two standard groups, „Sonstiges häusliches
 * Inventar“ and „Nicht Hauseigent. o. häusliches Inventar“, after its rooms (spec 016 FR-001,
 * FR-003); there is no „ohne Raum“ any more (FR-004).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { SUM_FIELDS, type Mandate, type SumField } from './mandateFormValues';
import type { Building } from './buildings';
import type { HouseholdLayout } from './householdOrder';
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

/** The standard kinds of every building with their fixed names, in their fixed order (016). */
const STANDARD_KINDS: readonly (readonly [GroupKind, string])[] = [
  ['HOUSEHOLD_MISC', 'Sonstiges häusliches Inventar'],
  ['HOUSEHOLD_NON_OWNER', 'Nicht Hauseigent. o. häusliches Inventar'],
];

/**
 * Whether a kind is that of a standard group, which only the server creates (016 FR-003).
 *
 * @param kind the kind
 * @returns true for the two standard kinds
 */
export function isStandardKind(kind: GroupKind): boolean {
  return STANDARD_KINDS.some(([code]) => code === kind);
}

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
  return (
    [...ROOM_KINDS, ...STABLE_KINDS, GENERAL_KIND, ...STANDARD_KINDS].find(
      ([code]) => code === kind,
    )?.[1] ?? ''
  );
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
 * The heading of the positions without group under a sum. Under 4 there is no „ohne Raum“ (016
 * FR-004): positions without a known group belong to „Sonstiges häusliches Inventar“.
 *
 * @param field the sum
 * @returns „Sonstiges häusliches Inventar“ under 4, else „ohne Gruppe“
 */
export function ungroupedLabel(field: SumField): string {
  return field === ROOM_SUM ? 'Sonstiges häusliches Inventar' : 'ohne Gruppe';
}

/**
 * The group a position under 4 gets without a choice: „Sonstiges häusliches Inventar“ of the first
 * building (016 FR-004).
 *
 * @param mandate the mandate
 * @returns the group ID, or undefined if the mandate has none
 */
export function householdDefaultGroupId(mandate: Mandate): string | undefined {
  const first = mandate.buildings?.[0]?.id;
  const misc = (mandate.positionGroups ?? []).filter(
    (group) => group.kind === 'HOUSEHOLD_MISC' && group.insuredSum === ROOM_SUM,
  );
  return (misc.find((group) => group.buildingId === first) ?? misc[0])?.id;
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
 * The positions of a sum by group: first the groups in the order of the server, then the positions
 * without group. Empty groups are listed too; the part without group only if it has positions.
 *
 * Under 4 the server orders per building the rooms first, then the standard groups (016 FR-006b,
 * FR-010); positions without a known group count to „Sonstiges häusliches Inventar“ of the first
 * building, so there is no part without group (FR-004).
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
  /**
   * Whether a position belongs to a group of the sum.
   *
   * @param position the position
   * @returns true if its group exists
   */
  const known = (position: Position): boolean =>
    position.groupId !== null && position.groupId !== undefined && ids.has(position.groupId);
  const fallback = field === ROOM_SUM ? householdDefaultGroupId(mandate) : undefined;
  const parts: GroupPart[] = groups.map((group) =>
    part(
      group,
      positions.filter(
        (position) => position.groupId === group.id || (group.id === fallback && !known(position)),
      ),
    ),
  );
  const ungrouped = fallback === undefined ? positions.filter((position) => !known(position)) : [];
  if (ungrouped.length > 0) {
    parts.push({ group: undefined, positions: ungrouped, subtotal: subtotalOf(ungrouped) });
  }
  return parts;
}

/**
 * One group with its positions.
 *
 * @param group the group
 * @param own the positions of the group
 * @returns the part
 */
function part(group: PositionGroup, own: readonly Position[]): GroupPart {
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
 * The key of a room name within its building: trimmed, without regard to case.
 *
 * @param buildingId the building
 * @param name the name
 * @returns the key
 */
function roomNameKey(buildingId: string | null | undefined, name: string): string {
  return `${buildingId ?? ''}\u0000${name.trim().toLocaleLowerCase('de')}`;
}

/**
 * The rooms under 4 whose name another room of the same building has (016 FR-007a). Such rooms are
 * allowed; the page asks to rename them.
 *
 * @param mandate the mandate
 * @returns the IDs of the rooms in a name conflict
 */
export function conflictingRoomIds(mandate: Mandate): ReadonlySet<string> {
  const rooms = (mandate.positionGroups ?? []).filter(
    (group) => group.insuredSum === ROOM_SUM && !isStandardKind(group.kind),
  );
  const counts = new Map<string, number>();
  for (const room of rooms) {
    const key = roomNameKey(room.buildingId, room.name);
    counts.set(key, (counts.get(key) ?? 0) + 1);
  }
  return new Set(
    rooms
      .filter((room) => (counts.get(roomNameKey(room.buildingId, room.name)) ?? 0) > 1)
      .map((room) => room.id),
  );
}

/**
 * Whether a name is taken by another room of a building (016 FR-007a), for the room dialog.
 *
 * @param mandate the mandate
 * @param buildingId the chosen building
 * @param name the entered name
 * @param ownId the room being changed, if any
 * @returns true if another room of the building has the name
 */
export function roomNameTaken(
  mandate: Mandate,
  buildingId: string,
  name: string,
  ownId: string | undefined,
): boolean {
  const key = roomNameKey(buildingId, name);
  return (mandate.positionGroups ?? []).some(
    (group) =>
      group.insuredSum === ROOM_SUM &&
      !isStandardKind(group.kind) &&
      group.id !== ownId &&
      roomNameKey(group.buildingId, group.name) === key,
  );
}

/** A building under 4 with its parts and subtotal (016 FR-010). */
export interface BuildingSection {
  /** The building. */
  readonly building: Building;
  /** Its rooms, then its two standard groups. */
  readonly parts: readonly GroupPart[];
  /** The subtotal of its positions in API format, or undefined if one is unreadable. */
  readonly subtotal: string | undefined;
}

/**
 * The parts of „4. Häusliches Inventar“ by building, in the order of the buildings (016 FR-010).
 * With one building there is one section; the page then shows no building level.
 *
 * @param mandate the mandate
 * @returns one section per building
 */
export function householdSections(mandate: Mandate): readonly BuildingSection[] {
  const parts = partsOf(mandate, ROOM_SUM);
  return (mandate.buildings ?? []).map((building) => {
    const own = parts.filter((part) => part.group?.buildingId === building.id);
    const positions = own.flatMap((part) => part.positions);
    return { building, parts: own, subtotal: subtotalOf(positions) };
  });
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

/**
 * Sets a new order of buildings and rooms under 4 (016 FR-006a, FR-006b; operation
 * `reorderHousehold`).
 *
 * @param mandate the mandate with its current version
 * @param layout the complete new order
 * @returns the mandate after the change
 */
export function reorderHousehold(mandate: Mandate, layout: HouseholdLayout): Promise<Mandate> {
  return apiRequest<Mandate>(
    'PUT',
    `/api/mandates/${encodeURIComponent(mandate.id)}/household-order`,
    {
      version: mandate.version,
      order: {
        buildings: layout.map((building) => ({
          buildingId: building.buildingId,
          roomIds: [...building.roomIds],
        })),
      },
    },
  );
}

/** Messages of group problems by field and code. */
const GROUP_MESSAGES: Readonly<Record<string, string>> = {
  'name:DUPLICATE': 'Diese Bezeichnung gibt es unter dieser Summe schon.',
  'rooms:NOT_A_PERMUTATION':
    'Die Reihenfolge passt nicht mehr zu den Räumen des Mandats. Bitte die Seite neu laden.',
  'buildings:NOT_A_PERMUTATION':
    'Die Reihenfolge passt nicht mehr zu den Gebäuden des Mandats. Bitte die Seite neu laden.',
  'group:STANDARD_GROUP':
    'Sonstiges häusliches Inventar und Nicht Hauseigent. o. häusliches Inventar lassen sich nicht ändern oder löschen.',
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
 * German text of a group problem, if it is one. Under 4 names are unique per building (016
 * FR-007).
 *
 * @param error the error
 * @param sum the sum of the group, if known
 * @returns the text, or undefined for other problems
 */
export function groupProblemText(error: unknown, sum?: SumField): string | undefined {
  if (!(error instanceof ApiProblem)) {
    return undefined;
  }
  const field = error.fieldErrors[0];
  if (field === undefined) {
    return undefined;
  }
  if (sum === ROOM_SUM && field.field === 'name' && field.code === 'DUPLICATE') {
    return 'Diese Bezeichnung gibt es in diesem Gebäude schon.';
  }
  return GROUP_MESSAGES[`${field.field}:${field.code}`];
}
