/**
 * The filter of the positions of a closed version (029 US3; FR-001, FR-008, FR-010, FR-013;
 * tasks.md T016).
 */
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { MandateVersionPage } from './MandateVersionPage';
import type { Position } from './positionsApi';

/** The kitchen of the house. */
const HOUSE = { id: 'h'.repeat(22), name: 'Wohnhaus' };
const KITCHEN = {
  id: 'k'.repeat(22),
  insuredSum: 'householdContents',
  kind: 'KITCHEN',
  name: 'Küche',
  sortOrder: null,
  buildingId: HOUSE.id,
};

/** A long description with the word in the middle. */
const LONG = `${'Wort '.repeat(60)}Fundwort ${'Ende '.repeat(60)}`;

/**
 * A position.
 *
 * @param letter a letter for the ID
 * @param title the title
 * @param extra further fields
 * @returns the position
 */
function position(letter: string, title: string, extra: Partial<Position> = {}): Position {
  return {
    id: letter.repeat(22),
    kind: 'GENERAL',
    insuredSum: 'deadStock',
    title,
    amount: '10.00',
    quantity: '1',
    value: '10.00',
    hasPhoto: false,
    ...extra,
  };
}

/** The positions of the version. */
const POSITIONS = [
  position('1', 'Vario 724', {
    kind: 'VEHICLE',
    vehicle: {
      registrationPlate: 'NEA-AB 123',
      manufacturer: 'Fendt',
      model: null,
      vehicleType: 'TRACTOR',
      firstRegistration: null,
      vin: null,
    },
  }),
  position('2', 'Pflug', { internalNote: 'Rechnung fehlt', description: LONG }),
  position('3', 'Herd', { insuredSum: 'householdContents', groupId: KITCHEN.id }),
];

/**
 * The answer with a version.
 *
 * @param number the number of the version
 * @param positions its positions
 * @returns the answer
 */
function version(number: number, positions: readonly Position[]): StubAnswer {
  return {
    status: 200,
    body: {
      mandateNumber: 12345,
      version: {
        number,
        validFrom: '2026-01-01',
        closedAt: '2026-01-01T09:00:00Z',
        kind: 'NEW',
        totalSumNew: '30.00',
        totalSumPrevious: '0.00',
        summary: {
          positions: [],
          groups: [],
          buildings: [],
          values: [],
          totals: { before: '0.00', after: '30.00' },
        },
      },
      content: testMandate().content,
      positions,
      positionGroups: [KITCHEN],
      buildings: [HOUSE],
    },
  };
}

/**
 * Opens a version.
 *
 * @param positions the positions of version 1
 * @returns the requests and the router
 */
async function open(positions: readonly Position[] = POSITIONS): Promise<{
  requests: StubRequest[];
  router: ReturnType<typeof createMemoryRouter>;
}> {
  const requests = stubServer({
    [`GET /api/mandates/${MANDATE_ID}/versions/1`]: version(1, positions),
    [`GET /api/mandates/${MANDATE_ID}/versions/2`]: version(2, positions),
  });
  const router = createMemoryRouter(
    [{ path: '/mandate/:id/version/:number', element: <MandateVersionPage /> }],
    { initialEntries: [`/mandate/${MANDATE_ID}/version/1`] },
  );
  render(<RouterProvider router={router} />);
  await screen.findByRole('heading', { name: /^Version 1 / });
  return { requests, router };
}

/**
 * Types a term and waits for the count.
 *
 * @param term the term
 * @param result the announcement
 */
async function filter(term: string, result: string): Promise<void> {
  const field = screen.getByLabelText('Positionsliste filtern');
  // In one step, as typing each character takes long.
  fireEvent.change(field, { target: { value: term } });
  expect(await screen.findByText(result)).toBeVisible();
}

/**
 * The visible rows of the positions, without the heading.
 *
 * @returns the rows
 */
const rows = (): HTMLElement[] => screen.getAllByRole('row').slice(1);

/**
 * The only visible row.
 *
 * @returns the row
 */
function onlyRow(): HTMLElement {
  const [row, ...others] = rows();
  if (row === undefined || others.length > 0) {
    throw new Error(`${String(rows().length)} rows`);
  }
  return row;
}

/** The style of search.css, which the unit tests do not load. */
let style: HTMLStyleElement;

describe('Positionen einer früheren Version filtern (US3)', () => {
  beforeEach(() => {
    Element.prototype.scrollIntoView = vi.fn();
    style = document.createElement('style');
    style.textContent = '.filtered-out { display: none; }';
    document.head.append(style);
  });

  afterEach(() => {
    style.remove();
    vi.unstubAllGlobals();
  });

  it.each([
    ['neaab123', ['Kennzeichen: NEA-AB 123']],
    ['rechnung', ['gefunden in: Bemerkung intern']],
    ['küche wohnhaus herd', ['Raum oder Gruppe: Küche', 'Gebäude: Wohnhaus']],
    ['herd', []],
  ])('„%s“ zeigt nur die passende Position und wo der Begriff steht', async (term, places) => {
    const { requests } = await open();
    const before = requests.length;
    expect(rows()).toHaveLength(3);
    await filter(term, '1 von 3 Positionen');
    expect(
      within(onlyRow())
        .queryAllByRole('listitem')
        .map((place) => place.textContent),
    ).toEqual(places);
    expect(screen.queryByText(/Rechnung fehlt/)).toBeNull();
    expect(requests).toHaveLength(before);
  });

  it('kürzt lange Texte um das Wort und druckt keine Fundstellen', async () => {
    await open();
    await filter('fundwort', '1 von 3 Positionen');
    const place = within(onlyRow()).getByText(/^Beschreibung: …/);
    expect(place).toHaveTextContent('Fundwort');
    expect(place.closest('.filter-only')).not.toBeNull();
  });

  it('findet nichts allein nach dem Raum', async () => {
    await open();
    await filter('küche', 'Keine Position passt zum Filter (0 von 3 Positionen).');
    expect(screen.queryByRole('table')).toBeNull();
  });

  it('beginnt in einer anderen Version ohne Filter', async () => {
    const { router } = await open();
    await filter('fendt', '1 von 3 Positionen');
    await act(() => router.navigate(`/mandate/${MANDATE_ID}/version/2`));
    await screen.findByRole('heading', { name: /^Version 2 / });
    expect(screen.getByLabelText('Positionsliste filtern')).toHaveValue('');
    expect(rows()).toHaveLength(3);
  });

  it('zeigt eine geöffnete Position trotz Filter', async () => {
    const { router } = await open();
    await filter('fendt', '1 von 3 Positionen');
    const id = '2'.repeat(22);
    await act(() => router.navigate(`/mandate/${MANDATE_ID}/version/1#position-${id}`));
    await waitFor(() => {
      expect(document.getElementById(`position-${id}`)).toHaveFocus();
    });
    expect(screen.getByLabelText('Positionsliste filtern')).toHaveValue('');
    expect(rows()).toHaveLength(3);
  });

  it('gibt Suchfeld und Liste eigene Schlüssel, sonst bliebe ein altes Suchfeld stehen', async () => {
    const errors = vi.spyOn(console, 'error').mockImplementation(() => undefined);
    await open();
    expect(errors).not.toHaveBeenCalled();
  });

  it('zeigt ohne Positionen kein Feld', async () => {
    await open([]);
    expect(screen.getByText('Keine Positionen.')).toBeVisible();
    expect(screen.queryByLabelText('Positionsliste filtern')).toBeNull();
  });
});
