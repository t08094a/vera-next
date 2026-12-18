/**
 * The order of „4. Häusliches Inventar“: buildings and, per building, their rooms (spec 016
 * FR-006a, FR-006b; research R13).
 *
 * Pure functions: from a drop or a step of „Nach oben“/„Nach unten“ they compute the complete new
 * order that `reorderHousehold` sends. Standard groups are not part of the order; they always stand
 * after the rooms of their building.
 */
import { reorderWithEdge } from '@atlaskit/pragmatic-drag-and-drop-hitbox/util/reorder-with-edge';
import type { Mandate } from './mandateFormValues';
import { isStandardKind } from './positionGroups';

/** Upper or lower edge of a drop target. */
export type Edge = 'top' | 'bottom';

/** One building with its rooms in their order. */
export interface BuildingLayout {
  /** The building. */
  readonly buildingId: string;
  /** Its rooms in their order, without standard groups. */
  readonly roomIds: readonly string[];
}

/** The buildings in their order, each with its rooms. */
export type HouseholdLayout = readonly BuildingLayout[];

/** What is dragged: a room or a building. */
export interface DragItem {
  /** Room or building. */
  readonly type: 'room' | 'building';
  /** Its ID. */
  readonly id: string;
}

/** Where it is dropped. */
export type DropTarget =
  | {
      /** On a room, above or below it. */
      readonly type: 'room';
      /** The room. */
      readonly id: string;
      /** The edge closest to the pointer. */
      readonly edge: Edge;
    }
  | {
      /** On a building, above or below it. */
      readonly type: 'building';
      /** The building. */
      readonly id: string;
      /** The edge closest to the pointer. */
      readonly edge: Edge;
    }
  | {
      /** After the last room of a building: on its standard groups or an empty building. */
      readonly type: 'buildingEnd';
      /** The building. */
      readonly id: string;
    };

/**
 * The order of the household contents of a mandate as the server sends it.
 *
 * @param mandate the mandate
 * @returns the buildings in their order with their rooms
 */
export function layoutOf(mandate: Mandate): HouseholdLayout {
  const rooms = (mandate.positionGroups ?? []).filter(
    (group) => group.insuredSum === 'householdContents' && !isStandardKind(group.kind),
  );
  return (mandate.buildings ?? []).map((building) => ({
    buildingId: building.id,
    roomIds: rooms.filter((room) => room.buildingId === building.id).map((room) => room.id),
  }));
}

/**
 * The order after a drop.
 *
 * @param layout the current order
 * @param item what was dragged
 * @param target where it was dropped
 * @returns the new order, or undefined if nothing changes or the drop does not fit
 */
export function afterDrop(
  layout: HouseholdLayout,
  item: DragItem,
  target: DropTarget,
): HouseholdLayout | undefined {
  if (item.type === 'building') {
    return target.type === 'building' ? buildingAfterDrop(layout, item.id, target) : undefined;
  }
  return roomAfterDrop(layout, item.id, target);
}

/**
 * The order after „Nach oben“ (-1) or „Nach unten“ (+1): one place within the list of buildings or
 * within the rooms of the building.
 *
 * @param layout the current order
 * @param item the room or building
 * @param step -1 or +1
 * @returns the new order, or undefined at the first or last place
 */
export function afterStep(
  layout: HouseholdLayout,
  item: DragItem,
  step: -1 | 1,
): HouseholdLayout | undefined {
  if (item.type === 'building') {
    const index = layout.findIndex((building) => building.buildingId === item.id);
    return moved(layout, index, index + step);
  }
  return stepRoom(layout, item.id, step);
}

/**
 * A room one place up or down within its building.
 *
 * @param layout the current order
 * @param roomId the room
 * @param step -1 or +1
 * @returns the new order, or undefined at the first or last place
 */
function stepRoom(
  layout: HouseholdLayout,
  roomId: string,
  step: -1 | 1,
): HouseholdLayout | undefined {
  const owner = layout.findIndex((building) => building.roomIds.includes(roomId));
  const building = layout[owner];
  if (building === undefined) {
    return undefined;
  }
  const index = building.roomIds.indexOf(roomId);
  const rooms = moved(building.roomIds, index, index + step);
  return rooms === undefined
    ? undefined
    : layout.map((entry, i) => (i === owner ? { ...entry, roomIds: rooms } : entry));
}

/**
 * A list with one entry moved to another place.
 *
 * @param list the list
 * @param from the index of the entry
 * @param to the new index
 * @returns the new list, or undefined if an index is outside the list
 */
function moved<T>(list: readonly T[], from: number, to: number): T[] | undefined {
  if (from < 0 || to < 0 || from >= list.length || to >= list.length) {
    return undefined;
  }
  const result = [...list];
  const [entry] = result.splice(from, 1);
  if (entry === undefined) {
    return undefined;
  }
  result.splice(to, 0, entry);
  return result;
}

/**
 * The order after a building was dropped on the edge of another building.
 *
 * @param layout the current order
 * @param buildingId the dragged building
 * @param target the building it was dropped on
 * @param target.id its ID
 * @param target.edge the edge it was dropped on
 * @returns the new order, or undefined if nothing changes
 */
function buildingAfterDrop(
  layout: HouseholdLayout,
  buildingId: string,
  target: { readonly id: string; readonly edge: Edge },
): HouseholdLayout | undefined {
  const startIndex = layout.findIndex((building) => building.buildingId === buildingId);
  const indexOfTarget = layout.findIndex((building) => building.buildingId === target.id);
  if (startIndex < 0 || indexOfTarget < 0) {
    return undefined;
  }
  const result = reorderWithEdge({
    list: [...layout],
    startIndex,
    indexOfTarget,
    closestEdgeOfTarget: target.edge,
    axis: 'vertical',
  });
  return unchanged(layout, result) ? undefined : result;
}

/**
 * The order after a room was dropped: on the edge of a room of the same or another building, or
 * after the last room of a building.
 *
 * @param layout the current order
 * @param roomId the dragged room
 * @param target where it was dropped
 * @returns the new order, or undefined if nothing changes or the target is unknown
 */
function roomAfterDrop(
  layout: HouseholdLayout,
  roomId: string,
  target: DropTarget,
): HouseholdLayout | undefined {
  const without = layout.map((building) => ({
    ...building,
    roomIds: building.roomIds.filter((id) => id !== roomId),
  }));
  let result: HouseholdLayout | undefined;
  if (target.type === 'buildingEnd' || target.type === 'building') {
    result = without.map((building) =>
      building.buildingId === target.id
        ? { ...building, roomIds: [...building.roomIds, roomId] }
        : building,
    );
    if (!layout.some((building) => building.buildingId === target.id)) {
      return undefined;
    }
  } else {
    if (target.id === roomId) {
      return undefined;
    }
    const owner = without.find((building) => building.roomIds.includes(target.id));
    if (owner === undefined) {
      return undefined;
    }
    result = without.map((building) => {
      if (building !== owner) {
        return building;
      }
      const index = building.roomIds.indexOf(target.id) + (target.edge === 'bottom' ? 1 : 0);
      const rooms = [...building.roomIds];
      rooms.splice(index, 0, roomId);
      return { ...building, roomIds: rooms };
    });
  }
  return unchanged(layout, result) ? undefined : result;
}

/**
 * Whether two orders are the same.
 *
 * @param before the old order
 * @param after the new order
 * @returns true if equal
 */
function unchanged(before: HouseholdLayout, after: HouseholdLayout): boolean {
  return JSON.stringify(before) === JSON.stringify(after);
}
