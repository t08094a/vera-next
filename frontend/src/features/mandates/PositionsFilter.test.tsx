/**
 * The filter of the list of positions on the page of a mandate (029 US1, US2, US4; FR-001, FR-005 to
 * FR-007, FR-009, FR-011 to FR-016; tasks.md T010, T012, T018).
 */
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { holdAnswer, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { Mandate, SumField } from './mandateFormValues';
import type { PositionGroup } from './positionGroups';
import type { Position } from './positionsApi';
import { PositionsSection } from './PositionsSection';

/** Path of the mandate. */
const PATH = `/api/mandates/${MANDATE_ID}`;

/** The house and the barn. */
const HOUSE = { id: 'h'.repeat(22), name: 'Wohnhaus' };
const BARN = { id: 'b'.repeat(22), name: 'Austragshaus' };

/** The rooms and a free group. */
const KITCHEN = group('k', 'KITCHEN', 'Küche', 'householdContents', HOUSE.id);
const CELLAR = group('c', 'CELLAR', 'Keller', 'householdContents', BARN.id);
const HALL = group('w', 'GENERAL', 'Maschinenhalle', 'deadStock');

/** The positions of the test mandate. */
const TRACTOR = position('1', 'Vario 724', 'deadStock', HALL.id, {
  kind: 'VEHICLE',
  vehicle: {
    registrationPlate: 'NEA-AB 123',
    manufacturer: 'Fendt',
    model: null,
    vehicleType: 'TRACTOR',
    firstRegistration: null,
    vin: null,
  },
});
const PLOUGH = position('2', 'Pflug', 'deadStock');
const STOVE = position('3', 'Herd', 'householdContents', KITCHEN.id);
const OLD_STOVE = position('4', 'Herd alt', 'householdContents', CELLAR.id);
const CATTLE = position('5', 'Milchkühe', 'livestock');

/**
 * A group.
 *
 * @param letter a letter for the ID
 * @param kind the kind
 * @param name the name
 * @param insuredSum the sum
 * @param buildingId the building
 * @returns the group
 */
function group(
  letter: string,
  kind: PositionGroup['kind'],
  name: string,
  insuredSum: SumField,
  buildingId?: string,
): PositionGroup {
  return {
    id: letter.repeat(22),
    insuredSum,
    kind,
    name,
    sortOrder: null,
    ...(buildingId === undefined ? {} : { buildingId }),
  };
}

/**
 * A position of 100 €.
 *
 * @param letter a letter for the ID
 * @param title the title
 * @param insuredSum the sum
 * @param groupId the group
 * @param extra further fields
 * @returns the position
 */
function position(
  letter: string,
  title: string,
  insuredSum: SumField,
  groupId: string | null = null,
  extra: Partial<Position> = {},
): Position {
  return {
    id: letter.repeat(22),
    kind: 'GENERAL',
    insuredSum,
    title,
    amount: '100.00',
    quantity: '1',
    value: '100.00',
    hasPhoto: false,
    groupId,
    ...extra,
  };
}

/**
 * The test mandate.
 *
 * @param extra fields to change
 * @returns the mandate
 */
function mandateWith(extra: Partial<Mandate> = {}): Mandate {
  return testMandate({
    positions: [TRACTOR, PLOUGH, STOVE, OLD_STOVE, CATTLE],
    positionGroups: [HALL, KITCHEN, CELLAR],
    buildings: [HOUSE, BARN],
    ...extra,
  });
}

/**
 * The section as on the page: it shows every change.
 *
 * @param props the mandate and whether it can be changed
 * @param props.initial the first state
 * @param props.editable whether changes are possible
 * @returns the section
 */
function Page(props: { readonly initial: Mandate; readonly editable: boolean }): React.JSX.Element {
  const [mandate, setMandate] = useState(props.initial);
  return (
    <PositionsSection
      mandate={mandate}
      editable={props.editable}
      reduced={false}
      onChanged={setMandate}
    />
  );
}

/**
 * Shows the section.
 *
 * @param answers the answers of the server
 * @param initial the mandate
 * @param editable whether changes are possible
 * @returns the requests
 */
function open(
  answers: Record<string, StubAnswer> = {},
  initial: Mandate = mandateWith(),
  editable = true,
): StubRequest[] {
  const requests = stubServer(answers);
  render(<Page initial={initial} editable={editable} />);
  return requests;
}

/**
 * The field.
 *
 * @returns the input
 */
const field = (): HTMLElement => screen.getByLabelText('Positionsliste filtern');

/**
 * Types a term and waits until the list follows.
 *
 * @param term the term
 * @param result the expected announcement
 */
async function filter(term: string, result: string | RegExp): Promise<void> {
  // In one step, as typing each character takes long.
  fireEvent.change(field(), { target: { value: term } });
  await waitFor(() => {
    expect(screen.getByText(result)).toBeVisible();
  });
}

/**
 * Titles of the visible positions; hidden elements have no role.
 *
 * @returns the titles
 */
const titles = (): (string | null)[] =>
  screen.queryAllByRole('article').map((article) => article.getAttribute('aria-label'));

/**
 * Names of the visible sections below „Positionen“.
 *
 * @returns the names
 */
const sections = (): (string | null)[] =>
  within(screen.getByRole('region', { name: 'Positionen' }))
    .queryAllByRole('region')
    .map((region) => region.getAttribute('aria-label'));

/** The style of search.css, which the unit tests do not load. */
let style: HTMLStyleElement;

beforeEach(() => {
  style = document.createElement('style');
  style.textContent = '.filtered-out { display: none; }';
  document.head.append(style);
});

afterEach(() => {
  style.remove();
  vi.unstubAllGlobals();
});

describe('Positionsliste filtern (US1)', () => {
  it.each([
    ['neaab123', 1, ['Vario 724'], ['2a) Totes Inventar', 'Maschinenhalle']],
    [
      'herd',
      2,
      ['Herd', 'Herd alt'],
      ['4. Häusliches Inventar', 'Wohnhaus', 'Küche', 'Austragshaus', 'Keller'],
    ],
    ['küche herd', 1, ['Herd'], ['4. Häusliches Inventar', 'Wohnhaus', 'Küche']],
  ])('„%s“ lässt nur passende Positionen mit Summe, Gebäude und Gruppe stehen', async (...row) => {
    const [term, count, positions, headings] = row;
    open();
    expect(titles()).toHaveLength(5);
    await filter(term, new RegExp(`^${String(count)} von 5 Positionen`));
    expect(titles()).toEqual(positions);
    expect(sections()).toEqual(headings);
  });

  it('blendet „Zwischensumme 2a bis 2c“ nur ohne passendes totes Inventar aus', async () => {
    open();
    await filter('pflug', /^1 von 5 Positionen/);
    expect(screen.getByText(/Zwischensumme 2a bis 2c/)).toBeVisible();
    expect(sections()).toEqual(['2a) Totes Inventar', 'ohne Gruppe']);
    await filter('herd', /^2 von 5 Positionen/);
    expect(screen.getByText(/Zwischensumme 2a bis 2c/)).not.toBeVisible();
  });

  it('lässt alle Summen unverändert und sagt es', async () => {
    open();
    const kitchen = screen.getByText('Küche: Zwischensumme 100,00 €');
    const headings = screen.getAllByRole('heading', { level: 3 }).map((h) => h.textContent);
    await filter('herd', '2 von 5 Positionen. Die Summen gelten für alle Positionen.');
    expect(kitchen).toHaveTextContent('Küche: Zwischensumme 100,00 €');
    expect(headings).toContain(screen.getByRole('heading', { level: 3 }).textContent);
  });

  it('nennt einen Filter ohne Treffer und setzt ihn zurück', async () => {
    open();
    await filter('küche', 'Keine Position passt zum Filter (0 von 5 Positionen).');
    expect(titles()).toEqual([]);
    expect(screen.queryByText('Keine Positionen erfasst.')).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Filter zurücksetzen' }));
    expect(titles()).toHaveLength(5);
    expect(field()).toHaveValue('');
    expect(field()).toHaveFocus();
  });

  it('zeigt ohne Positionen kein Feld, auch leere Gruppen bleiben sichtbar', () => {
    open({}, mandateWith({ positions: [] }));
    expect(screen.queryByLabelText('Positionsliste filtern')).toBeNull();
    expect(screen.getByText('Keine Positionen erfasst.')).toBeVisible();
    expect(sections()).toContain('Küche');
  });

  it('filtert auch ohne Bearbeitung', async () => {
    open({}, mandateWith({ status: 'ARCHIVED' }), false);
    await filter('fendt', /^1 von 5 Positionen/);
    expect(titles()).toEqual(['Vario 724']);
    expect(screen.queryByText(/lassen sich nur ohne Filter verschieben/)).toBeNull();
  });
});

describe('Mit aktivem Filter weiterarbeiten (US2)', () => {
  it('blendet nach dem Löschen der letzten Position nichts mehr aus', async () => {
    const id = STOVE.id;
    open(
      {
        [`DELETE ${PATH}/positions/${id}?version=2`]: {
          status: 200,
          body: mandateWith({ positions: [] }),
        },
      },
      mandateWith({ positions: [STOVE] }),
    );
    await filter('herd', /^1 von 1 Positionen/);
    await userEvent.click(
      within(screen.getByRole('listitem')).getByRole('button', { name: 'Löschen' }),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Position löschen' }));
    // Without positions there is no field, so nothing may stay hidden.
    await waitFor(() => {
      expect(screen.getByText('Keine Positionen erfasst.')).toBeVisible();
    });
    expect(sections()).toContain('Küche');
  });

  it('meldet eine geänderte Position, die nicht mehr passt', async () => {
    const changed = mandateWith({
      positions: [TRACTOR, PLOUGH, { ...STOVE, title: 'Ofen' }, OLD_STOVE, CATTLE],
    });
    open({ [`PUT ${PATH}/positions/${STOVE.id}`]: { status: 200, body: changed } });
    await filter('herd', /^2 von 5 Positionen/);
    const stove = screen.getByRole('article', { name: 'Herd' }).closest('li') ?? document.body;
    await userEvent.click(within(stove).getByRole('button', { name: 'Ändern' }));
    const title = screen.getByLabelText(/^Titel/);
    await userEvent.clear(title);
    await userEvent.type(title, 'Ofen');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    const notice = 'Gespeichert. Die Position ist wegen des Filters ausgeblendet.';
    expect(await screen.findByText(notice)).toBeVisible();
    expect(field()).toHaveValue('herd');
    expect(titles()).toEqual(['Herd alt']);
    expect(screen.getByText(/^1 von 5 Positionen/)).toBeVisible();

    await userEvent.click(screen.getByRole('button', { name: 'Filter zurücksetzen' }));
    expect(screen.queryByText(notice)).toBeNull();
    expect(titles()).toContain('Ofen');
    // The notice is about the last change, so it stays away when the same term is typed again.
    await filter('herd', /^1 von 5 Positionen/);
    expect(screen.queryByText(notice)).toBeNull();
  });

  it('meldet Gespeichertes auch, wenn sich der Filter während des Speicherns ändert', async () => {
    const call = `PUT ${PATH}/positions/${STOVE.id}`;
    stubServer({ [call]: { status: 200, body: mandateWith() } });
    const release = holdAnswer(call);
    const view = render(<Page initial={mandateWith()} editable />);
    await filter('herd', /^2 von 5 Positionen/);
    const stove = screen.getByRole('article', { name: 'Herd' }).closest('li') ?? document.body;
    await userEvent.click(within(stove).getByRole('button', { name: 'Ändern' }));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await filter('pflug', /^1 von 5 Positionen/);
    release();
    expect(await screen.findByText(/Die Position ist wegen des Filters/)).toBeVisible();
    view.unmount();
  });

  it('meldet nichts mehr, wenn das Gespeicherte anderswo entfernt wurde', async () => {
    const harrow = position('7', 'Egge', 'deadStock');
    const all = mandateWith({ positions: [STOVE, PLOUGH, harrow] });
    stubServer({ [`PUT ${PATH}/positions/${harrow.id}`]: { status: 200, body: all } });
    const props = { editable: true, reduced: false, onChanged: vi.fn() };
    const view = render(<PositionsSection mandate={all} {...props} />);
    const item = screen.getByRole('article', { name: 'Egge' }).closest('li') ?? document.body;
    fireEvent.change(field(), { target: { value: 'herd' } });
    await userEvent.click(within(item).getByRole('button', { name: 'Ändern', hidden: true }));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(await screen.findByText(/Die Position ist wegen des Filters/)).toBeVisible();
    view.rerender(
      <PositionsSection mandate={mandateWith({ positions: [STOVE, PLOUGH] })} {...props} />,
    );
    expect(screen.queryByText(/Die Position ist wegen des Filters/)).toBeNull();
  });

  it('behält Filter und Anzahl nach dem Löschen einer von mehreren Positionen', async () => {
    const rest = mandateWith({ positions: [TRACTOR, PLOUGH, OLD_STOVE, CATTLE] });
    open({
      [`DELETE ${PATH}/positions/${STOVE.id}?version=2`]: { status: 200, body: rest },
    });
    await filter('herd', /^2 von 5 Positionen/);
    const stove = screen.getByRole('article', { name: 'Herd' }).closest('li') ?? document.body;
    await userEvent.click(within(stove).getByRole('button', { name: 'Löschen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Position löschen' }));
    expect(await screen.findByText(/^1 von 4 Positionen/)).toBeVisible();
    expect(field()).toHaveValue('herd');
    expect(titles()).toEqual(['Herd alt']);
    expect(screen.queryByText(/wegen des Filters ausgeblendet/)).toBeNull();
  });

  it('behält Eingaben eines offenen Dialogs, wenn der Filter seine Position ausblendet', async () => {
    open();
    const stove = screen.getByRole('article', { name: 'Herd' }).closest('li') ?? document.body;
    await userEvent.click(within(stove).getByRole('button', { name: 'Ändern' }));
    const title = screen.getByLabelText(/^Titel/);
    fireEvent.change(title, { target: { value: 'Ofen neu' } });
    await filter('pflug', /^1 von 5 Positionen/);
    expect(title).toBeVisible();
    expect(title).toHaveValue('Ofen neu');
  });

  it('meldet einen neuen Raum und ein neues Gebäude, aber nichts Sichtbares', async () => {
    const bath = group('x', 'BATHROOM', 'Bad', 'householdContents', HOUSE.id);
    const shed = { id: 's'.repeat(22), name: 'Schuppen' };
    open({
      [`POST ${PATH}/position-groups`]: {
        status: 200,
        body: mandateWith({ positionGroups: [HALL, KITCHEN, bath, CELLAR] }),
      },
      [`POST ${PATH}/buildings`]: {
        status: 200,
        body: mandateWith({ buildings: [HOUSE, BARN, shed] }),
      },
      [`PUT ${PATH}/position-groups/${KITCHEN.id}`]: {
        status: 200,
        body: mandateWith({ positionGroups: [HALL, { ...KITCHEN, name: 'Küche EG' }, CELLAR] }),
      },
    });
    await filter('herd', /^2 von 5 Positionen/);

    await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));
    await userEvent.type(screen.getByLabelText(/^Bezeichnung/), 'Schuppen');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(
      await screen.findByText('Gespeichert. Das Gebäude ist wegen des Filters ausgeblendet.'),
    ).toBeVisible();

    await userEvent.click(screen.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }));
    await userEvent.selectOptions(screen.getByLabelText(/^Art/), 'BATHROOM');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(
      await screen.findByText(
        'Gespeichert. Der Raum oder die Gruppe ist wegen des Filters ausgeblendet.',
      ),
    ).toBeVisible();

    await userEvent.click(screen.getByRole('button', { name: 'Raum „Küche“ bearbeiten' }));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await waitFor(() => {
      expect(sections()).toContain('Küche EG (Küche)');
    });
    expect(screen.queryByText(/wegen des Filters ausgeblendet/)).toBeNull();
  });

  it('sperrt das Verschieben und nennt den Grund', async () => {
    open();
    const note = 'Räume und Gebäude lassen sich nur ohne Filter verschieben.';
    expect(screen.getByRole('button', { name: 'Gebäude „Wohnhaus“ nach unten' })).toBeEnabled();
    expect(screen.queryByText(note)).toBeNull();
    await filter('herd', /^2 von 5 Positionen/);
    expect(screen.getByText(note)).toBeVisible();
    for (const button of screen.getAllByRole('button', { name: /nach (oben|unten)$/ })) {
      expect(button).toBeDisabled();
      expect(button).toHaveAccessibleDescription(note);
    }
    expect(document.querySelector('.drag-handle')).toBeNull();
  });

  it('nennt keinen Grund, wenn es nichts zu verschieben gibt', async () => {
    const misc = group('m', 'HOUSEHOLD_MISC', 'Sonstiges', 'householdContents', HOUSE.id);
    open({}, mandateWith({ positionGroups: [misc], buildings: [HOUSE] }));
    expect(screen.queryByRole('button', { name: /nach (oben|unten)$/ })).toBeNull();
    await filter('pflug', /^1 von 5 Positionen/);
    expect(screen.queryByText(/nur ohne Filter verschieben/)).toBeNull();
  });

  it('zählt beim Löschen von Raum und Gebäude auch ausgeblendete Positionen', async () => {
    const pan = position('6', 'Pfanne', 'householdContents', KITCHEN.id);
    open({}, mandateWith({ positions: [STOVE, pan, OLD_STOVE] }));
    await filter('küche herd', /^1 von 3 Positionen/);
    await userEvent.click(screen.getByRole('button', { name: 'Raum „Küche“ löschen' }));
    expect(screen.getByText(/seine 2 Positionen werden gelöscht/)).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Gebäude „Wohnhaus“ löschen' }));
    expect(within(screen.getByRole('alertdialog')).getByText(/2 Positionen/)).toBeVisible();
  });
});

describe('Keine Spuren (US4)', () => {
  it('ruft den Server nicht auf und ändert weder Adresse noch Speicher', async () => {
    const requests = open();
    const address = location.href;
    const state = JSON.stringify(history.state);
    await filter('fendt', /^1 von 5 Positionen/);
    expect(requests).toEqual([]);
    expect(location.href).toBe(address);
    expect(JSON.stringify(history.state)).toBe(state);
    expect(localStorage).toHaveLength(0);
    expect(sessionStorage).toHaveLength(0);
    expect(field()).toHaveAttribute('autocomplete', 'off');
  });

  it('ist nach dem Verlassen leer', async () => {
    stubServer({});
    const view = render(<Page initial={mandateWith()} editable />);
    await filter('fendt', /^1 von 5 Positionen/);
    view.unmount();
    render(<Page initial={mandateWith()} editable />);
    act(() => undefined);
    expect(field()).toHaveValue('');
    expect(titles()).toHaveLength(5);
  });
});
