/**
 * Drag and drop of buildings and rooms under „4. Häusliches Inventar“ with Pragmatic Drag and Drop
 * (spec 016 FR-006a, FR-006b; research R13).
 *
 * The library uses the drag and drop of the browser and injects no styles, so the CSP
 * `style-src 'self'` stays. This hook connects it to React: every room and building registers as
 * draggable with its handle and as drop target; the standard groups and empty buildings only as
 * drop target „after the last room“. The insertion point is shown by the attribute
 * `data-drop-edge` and a class of print.css, never by inline styles. On a drop the new order is
 * computed by {@link afterDrop} and handed over once; nothing is sent if it does not change.
 *
 * Only the drag icon of a room or building is draggable, never its section: a draggable section
 * would keep the user from selecting the text of its positions (Firefox allows no text selection in
 * draggable elements, Chrome starts a drag instead).
 */
import {
  draggable,
  dropTargetForElements,
  monitorForElements,
} from '@atlaskit/pragmatic-drag-and-drop/element/adapter';
import { attachClosestEdge } from '@atlaskit/pragmatic-drag-and-drop-hitbox/closest-edge/attach-closest-edge';
import { extractClosestEdge } from '@atlaskit/pragmatic-drag-and-drop-hitbox/closest-edge/extract-closest-edge';
import { useCallback, useEffect, useRef } from 'react';
import { usePageLock } from '../../shared/ui/PageLock';
import {
  afterDrop,
  type DragItem,
  type DropTarget,
  type Edge,
  type HouseholdLayout,
} from './householdOrder';

/** Marks the drag data of the household contents, so other drags are ignored. */
const MARK = 'veraHousehold';

/** A target without edge, as registered; the edge follows from the pointer. */
type TargetBase =
  | { readonly type: 'room' | 'building'; readonly id: string }
  | { readonly type: 'buildingEnd'; readonly id: string };

/** A ref callback that cleans up when the element goes away (React 19). */
type RefWithCleanup = (element: HTMLElement | null) => (() => void) | undefined;

/** What the hook offers to the section. */
export interface HouseholdDrag {
  /**
   * A ref for the section of a room or building: a drop target with upper and lower edge.
   *
   * @param item the room or building
   * @returns the ref callback
   */
  readonly itemRef: (item: DragItem) => RefWithCleanup;
  /**
   * A ref for the drag icon of a room or building: the only draggable element.
   *
   * @param item the room or building
   * @returns the ref callback
   */
  readonly iconRef: (item: DragItem) => RefWithCleanup;
  /**
   * A ref for the place after the last room of a building: its standard groups or the empty
   * building. Only rooms can be dropped there.
   *
   * @param buildingId the building
   * @returns the ref callback
   */
  readonly endRef: (buildingId: string) => RefWithCleanup;
}

/**
 * Reads the item of drag data.
 *
 * @param data the data of the source
 * @returns the item, or undefined for another drag
 */
function itemOf(data: Record<string | symbol, unknown>): DragItem | undefined {
  const item = data[MARK];
  if (typeof item !== 'object' || item === null) {
    return undefined;
  }
  const { type, id } = item as { type?: unknown; id?: unknown };
  return (type === 'room' || type === 'building') && typeof id === 'string'
    ? { type, id }
    : undefined;
}

/**
 * Reads the drop target of target data.
 *
 * @param data the data of the target
 * @returns the target with its edge, or undefined for another target
 */
function targetOf(data: Record<string | symbol, unknown>): DropTarget | undefined {
  const base = data[MARK] as TargetBase | undefined;
  if (base === undefined) {
    return undefined;
  }
  if (base.type === 'buildingEnd') {
    return base;
  }
  const edge: Edge = extractClosestEdge(data) === 'bottom' ? 'bottom' : 'top';
  return { type: base.type, id: base.id, edge };
}

/**
 * Shows or hides the insertion point at an element.
 *
 * @param element the drop target
 * @param edge the edge, or null to hide
 */
function showEdge(element: HTMLElement, edge: Edge | 'end' | null): void {
  if (edge === null) {
    delete element.dataset.dropEdge;
  } else {
    element.dataset.dropEdge = edge;
  }
}

/**
 * Connects drag and drop of the household contents.
 *
 * @param layout the current order
 * @param editable whether dragging is possible (editable and not saving); beside an open form it
 *     never is (031 FR-020)
 * @param onMove called once with the new order after a drop that changes it
 * @returns the refs for rooms, buildings and the places after the last room
 */
export function useHouseholdDrag(
  layout: HouseholdLayout,
  editable: boolean,
  onMove: (next: HouseholdLayout) => void,
): HouseholdDrag {
  const { open } = usePageLock();
  const enabled = editable && !open;
  const current = useRef({ layout, enabled, onMove });
  useEffect(() => {
    current.current = { layout, enabled, onMove };
  });

  useEffect(() => {
    /**
     * Whether the monitor follows a drag: only drags of the household contents.
     *
     * @param args the drag
     * @param args.source the dragged element
     * @param args.source.data its data
     * @returns true for a room or building
     */
    function canMonitor(args: { source: { data: Record<string | symbol, unknown> } }): boolean {
      return itemOf(args.source.data) !== undefined;
    }
    /**
     * Computes the new order after a drop and hands it over if it changes.
     *
     * @param args the drop
     * @param args.source the dragged element
     * @param args.source.data its data
     * @param args.location where it was dropped
     * @param args.location.current the targets under the pointer
     * @param args.location.current.dropTargets the targets, innermost first
     */
    function onDrop(args: {
      source: { data: Record<string | symbol, unknown> };
      location: { current: { dropTargets: readonly { data: Record<string | symbol, unknown> }[] } };
    }): void {
      const item = itemOf(args.source.data);
      const data = args.location.current.dropTargets[0]?.data;
      const target = data === undefined ? undefined : targetOf(data);
      if (item === undefined || target === undefined || !current.current.enabled) {
        return;
      }
      const next = afterDrop(current.current.layout, item, target);
      if (next !== undefined) {
        current.current.onMove(next);
      }
    }
    return monitorForElements({ canMonitor, onDrop });
  }, []);

  const cache = useRef(new Map<string, RefWithCleanup>());

  const createItemRef = useCallback(
    (item: DragItem): RefWithCleanup =>
      (element) => {
        if (element === null) {
          return undefined;
        }
        const target = element;
        /**
         * Whether the dragged element may be dropped here: rooms on rooms, buildings on buildings.
         *
         * @param args the drag
         * @param args.source the dragged element
         * @param args.source.data its data
         * @returns true if the types fit
         */
        function canDrop(args: { source: { data: Record<string | symbol, unknown> } }): boolean {
          return itemOf(args.source.data)?.type === item.type;
        }
        /**
         * The data of this target with the edge closest to the pointer.
         *
         * @param args the drag
         * @param args.input the pointer
         * @returns the data
         */
        function getData(args: { input: Parameters<typeof attachClosestEdge>[1]['input'] }) {
          return attachClosestEdge(
            { [MARK]: item },
            { element: target, input: args.input, allowedEdges: ['top', 'bottom'] },
          );
        }
        /**
         * Shows the insertion point while the pointer is over this target.
         *
         * @param args the drag
         * @param args.self this target
         * @param args.self.data its data
         */
        function onDrag(args: { self: { data: Record<string | symbol, unknown> } }): void {
          const edge = extractClosestEdge(args.self.data);
          showEdge(target, edge === 'top' || edge === 'bottom' ? edge : null);
        }
        /** Hides the insertion point. */
        function hide(): void {
          showEdge(target, null);
        }
        return dropTargetForElements({
          element: target,
          canDrop,
          getData,
          onDrag,
          onDragLeave: hide,
          onDrop: hide,
        });
      },
    [],
  );

  const createIconRef = useCallback(
    (item: DragItem): RefWithCleanup =>
      (element) => {
        if (element === null) {
          return undefined;
        }
        /**
         * Whether dragging is possible now.
         *
         * @returns true if editable and not saving
         */
        function canDrag(): boolean {
          return current.current.enabled;
        }
        /**
         * The data of the dragged room or building.
         *
         * @returns the data
         */
        function getInitialData(): Record<string, unknown> {
          return { [MARK]: item };
        }
        return draggable({ element, canDrag, getInitialData });
      },
    [],
  );

  const createEndRef = useCallback(
    (buildingId: string): RefWithCleanup =>
      (element) => {
        if (element === null) {
          return undefined;
        }
        const target = element;
        /**
         * Only rooms can be dropped after the last room.
         *
         * @param args the drag
         * @param args.source the dragged element
         * @param args.source.data its data
         * @returns true for a room
         */
        function canDrop(args: { source: { data: Record<string | symbol, unknown> } }): boolean {
          return itemOf(args.source.data)?.type === 'room';
        }
        /**
         * The data of this target.
         *
         * @returns the data
         */
        function getData(): Record<string, unknown> {
          return { [MARK]: { type: 'buildingEnd', id: buildingId } };
        }
        /** Shows the insertion point after the last room. */
        function show(): void {
          showEdge(target, 'end');
        }
        /** Hides the insertion point. */
        function hide(): void {
          showEdge(target, null);
        }
        return dropTargetForElements({
          element: target,
          canDrop,
          getData,
          onDragEnter: show,
          onDragLeave: hide,
          onDrop: hide,
        });
      },
    [],
  );

  /**
   * The same ref callback for the same key on every render, so a re-render during a drag does not
   * unregister the dragged element.
   *
   * @param key the key
   * @param create creates the callback the first time
   * @returns the callback
   */
  function cached(key: string, create: () => RefWithCleanup): RefWithCleanup {
    let ref = cache.current.get(key);
    if (ref === undefined) {
      ref = create();
      cache.current.set(key, ref);
    }
    return ref;
  }

  /**
   * The ref of a room or building.
   *
   * @param item the room or building
   * @returns the cached ref callback
   */
  function itemRef(item: DragItem): RefWithCleanup {
    return cached(`${item.type}:${item.id}`, () => createItemRef(item));
  }

  /**
   * The ref of the drag icon of a room or building.
   *
   * @param item the room or building
   * @returns the cached ref callback
   */
  function iconRef(item: DragItem): RefWithCleanup {
    return cached(`icon:${item.type}:${item.id}`, () => createIconRef(item));
  }

  /**
   * The ref of the place after the last room of a building.
   *
   * @param buildingId the building
   * @returns the cached ref callback
   */
  function endRef(buildingId: string): RefWithCleanup {
    return cached(`end:${buildingId}`, () => createEndRef(buildingId));
  }

  return { itemRef, iconRef, endRef };
}
