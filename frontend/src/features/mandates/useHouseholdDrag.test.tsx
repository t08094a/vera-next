/**
 * Tests of the drag and drop of rooms with Pragmatic Drag and Drop (spec 016 FR-006b; research
 * R13). The element adapter of the library is replaced, because jsdom has no native drag and drop.
 */
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { PageLockProvider } from '../../shared/ui/PageLock';
import { stubServer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import type { PositionGroup } from './positionGroups';
import { PositionsSection } from './PositionsSection';

/** A registration with the replaced adapter. */
interface Registration {
  /** The arguments of the registration. */
  readonly args: Record<string, unknown> & { readonly element?: Element };
  /** Called when unregistered. */
  readonly cleanup: ReturnType<typeof vi.fn>;
}

const adapter = vi.hoisted(() => ({
  draggables: [] as Registration[],
  targets: [] as Registration[],
  monitors: [] as Registration[],
}));

vi.mock('@atlaskit/pragmatic-drag-and-drop/element/adapter', () => {
  /**
   * A replaced registration function.
   *
   * @param list where to record it
   * @returns the function
   */
  const register =
    (list: Registration[]) =>
    (args: Registration['args']): (() => void) => {
      const cleanup = vi.fn();
      list.push({ args, cleanup });
      return cleanup;
    };
  return {
    draggable: register(adapter.draggables),
    dropTargetForElements: register(adapter.targets),
    monitorForElements: register(adapter.monitors),
  };
});

vi.mock('@atlaskit/pragmatic-drag-and-drop-hitbox/closest-edge/attach-closest-edge', () => ({
  /**
   * Marks every drop as on the upper edge.
   *
   * @param data the data of the target
   * @returns the data with the edge
   */
  attachClosestEdge: (data: Record<string, unknown>) => ({ ...data, testEdge: 'top' }),
}));

vi.mock('@atlaskit/pragmatic-drag-and-drop-hitbox/closest-edge/extract-closest-edge', () => ({
  /**
   * Reads the edge marked by the replaced attachClosestEdge.
   *
   * @param data the data of the target
   * @returns the edge, or null
   */
  extractClosestEdge: (data: Record<string, unknown>) => data.testEdge ?? null,
}));

/** The ID of the first building. */
const BUILDING = 'h'.repeat(22);

/** Path of the order. */
const ORDER = `/api/mandates/${MANDATE_ID}/household-order`;

/**
 * A group under 4 of the first building.
 *
 * @param id the id letter
 * @param kind the kind
 * @param name the name
 * @returns the group
 */
function household(id: string, kind: PositionGroup['kind'], name: string): PositionGroup {
  return {
    id: id.repeat(22),
    insuredSum: 'householdContents',
    kind,
    name,
    sortOrder: null,
    buildingId: BUILDING,
  };
}

const KITCHEN = household('k', 'KITCHEN', 'Küche');
const BATH = household('b', 'BATHROOM', 'Bad');
const MISC = household('m', 'HOUSEHOLD_MISC', 'Sonstiges häusliches Inventar');
const NON_OWNER = household('n', 'HOUSEHOLD_NON_OWNER', 'Nicht Hauseigent. o. häusliches Inventar');

/** A mandate with kitchen, bath and the standard groups. */
const MANDATE: Mandate = {
  ...testMandate(),
  positionGroups: [KITCHEN, BATH, MISC, NON_OWNER],
  buildings: [{ id: BUILDING, name: 'Wohnhaus' }],
};

/**
 * The registration of an element.
 *
 * @param list the registrations
 * @param name the accessible name of the part
 * @returns the registration
 */
function of(list: Registration[], name: string): Registration | undefined {
  const element = screen.getByRole('region', { name });
  return list.findLast((registration) => registration.args.element === element);
}

/**
 * The registration of the drag icon of a part.
 *
 * @param name the accessible name of the part
 * @returns the registration of its drag icon
 */
function iconOf(name: string): Registration | undefined {
  const icon = within(screen.getByRole('region', { name })).queryByTitle(DRAG_TITLE);
  return adapter.draggables.findLast((registration) => registration.args.element === icon);
}

/** The tooltip of the drag icon. */
const DRAG_TITLE = 'Zum Verschieben ziehen';

/**
 * Drops a room on a target through the monitor, as the library would.
 *
 * @param room the dragged room
 * @param target the registration of the drop target
 */
function drop(room: Registration, target: Registration): void {
  const getInitialData = room.args.getInitialData as () => Record<string, unknown>;
  const getData = target.args.getData as (args: unknown) => Record<string, unknown>;
  const onDrop = adapter.monitors.at(-1)?.args.onDrop as (args: unknown) => void;
  onDrop({
    source: { data: getInitialData() },
    location: {
      current: { dropTargets: [{ data: getData({ input: {}, element: target.args.element }) }] },
    },
  });
}

describe('useHouseholdDrag', () => {
  beforeEach(() => {
    adapter.draggables.length = 0;
    adapter.targets.length = 0;
    adapter.monitors.length = 0;
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('macht nur das Zieh-Symbol ziehbar, Abschnitte sind Ziele, Text bleibt markierbar', () => {
    render(<PositionsSection mandate={MANDATE} editable reduced={false} onChanged={vi.fn()} />);

    const icon = within(screen.getByRole('region', { name: 'Küche' })).getByTitle(DRAG_TITLE);
    expect(icon).toHaveTextContent('⠿');
    expect(iconOf('Küche')).toBeDefined();
    expect(iconOf('Küche')?.args.dragHandle).toBeUndefined();
    expect(of(adapter.draggables, 'Küche')).toBeUndefined();
    expect(
      adapter.draggables.every((registration) => registration.args.element?.tagName !== 'SECTION'),
    ).toBe(true);
    expect(of(adapter.targets, 'Küche')).toBeDefined();
    expect(
      within(screen.getByRole('region', { name: 'Sonstiges häusliches Inventar' })).queryByTitle(
        DRAG_TITLE,
      ),
    ).toBeNull();
    expect(of(adapter.targets, 'Sonstiges häusliches Inventar')).toBeDefined();
    expect(adapter.monitors).not.toHaveLength(0);
  });

  it('zieht nichts, solange ein Formular offen ist (031 FR-020)', async () => {
    const changed = vi.fn();
    const requests = stubServer({});
    render(
      <PageLockProvider>
        <PositionsSection mandate={MANDATE} editable reduced={false} onChanged={changed} />
      </PageLockProvider>,
    );
    const kitchen = iconOf('Küche');
    const misc = of(adapter.targets, 'Sonstiges häusliches Inventar');
    const canDrag = kitchen?.args.canDrag as () => boolean;
    if (kitchen === undefined || misc === undefined) {
      throw new Error('not registered');
    }
    expect(canDrag()).toBe(true);

    await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));

    expect(canDrag()).toBe(false);
    drop(kitchen, misc);
    expect(requests.filter((request) => request.call.startsWith('PUT'))).toHaveLength(0);

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(canDrag()).toBe(true);
  });

  it('meldet beim Unmount alles wieder ab', () => {
    const view = render(
      <PositionsSection mandate={MANDATE} editable reduced={false} onChanged={vi.fn()} />,
    );
    const registrations = [...adapter.draggables, ...adapter.targets, ...adapter.monitors];

    view.unmount();

    for (const registration of registrations) {
      expect(registration.cleanup).toHaveBeenCalled();
    }
  });

  it('schickt nach dem Ablegen die neue Reihenfolge, bei unveränderter keine Anfrage', async () => {
    const changed = vi.fn();
    const requests = stubServer({
      [`PUT ${ORDER}`]: { status: 200, body: { ...MANDATE, version: 3 } },
    });
    render(<PositionsSection mandate={MANDATE} editable reduced={false} onChanged={changed} />);
    const kitchen = iconOf('Küche');
    const bath = of(adapter.targets, 'Bad (Bad/WC)');
    const kitchenTarget = of(adapter.targets, 'Küche');
    if (kitchen === undefined || bath === undefined || kitchenTarget === undefined) {
      throw new Error('not registered');
    }

    drop(kitchen, kitchenTarget);
    expect(requests).toHaveLength(0);

    drop(kitchen, of(adapter.targets, 'Nicht Hauseigent. o. häusliches Inventar') ?? bath);

    await waitFor(() => {
      expect(changed).toHaveBeenCalled();
    });
    expect(requests.find((r) => r.call === `PUT ${ORDER}`)?.body).toEqual({
      version: 2,
      order: { buildings: [{ buildingId: BUILDING, roomIds: [BATH.id, KITCHEN.id] }] },
    });
  });

  it('bietet ohne Ziehen „Nach oben“ und „Nach unten“ an, am Rand deaktiviert', () => {
    render(<PositionsSection mandate={MANDATE} editable reduced={false} onChanged={vi.fn()} />);

    expect(screen.getByRole('button', { name: 'Raum „Küche“ nach oben' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Raum „Küche“ nach unten' })).toBeEnabled();
    expect(screen.getByRole('button', { name: 'Raum „Bad“ nach unten' })).toBeDisabled();
  });
});
