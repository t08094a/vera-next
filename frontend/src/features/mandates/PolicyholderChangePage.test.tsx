/**
 * Tests of the page for the change of the policyholder (042 US1; FR-001 to FR-006, FR-016;
 * contracts/ui.md).
 */
import { fireEvent, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { UnsavedChanges } from '../../shared/UnsavedChanges';
import { CLOSED_VERSION, MANDATE_ID, testChange, testMandate } from '../../test/mandates';
import { stubServer, type StubAnswer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import { PolicyholderChangePage } from './PolicyholderChangePage';

/** Request that loads the mandate. */
const LOAD = `GET /api/mandates/${MANDATE_ID}`;

/** Request that stores the change. */
const SAVE = `PUT /api/mandates/${MANDATE_ID}/policyholder-change`;

/** A mandate whose policyholder can be changed. */
const MANDATE = testMandate({ lastVersion: CLOSED_VERSION });

/**
 * Renders the guarded page like the application.
 *
 * @param answers further answers of the server
 * @param mandate the mandate
 * @returns the requests
 */
function renderPage(
  answers: Readonly<Record<string, StubAnswer>> = {},
  mandate: Mandate = MANDATE,
): ReturnType<typeof stubServer> {
  const requests = stubServer({ [LOAD]: { status: 200, body: mandate }, ...answers });
  const router = createMemoryRouter(
    [
      {
        path: '/mandate/:id/wechsel',
        element: (
          <UnsavedChanges>
            <PolicyholderChangePage />
          </UnsavedChanges>
        ),
      },
      { path: '/mandate/:id', element: <h1>Mandatsseite</h1> },
      { path: '/mandate', element: <h1>Mandatsliste</h1> },
    ],
    { initialEntries: [`/mandate/${MANDATE_ID}/wechsel`] },
  );
  render(<RouterProvider router={router} />);
  return requests;
}

/**
 * Fills in a field.
 *
 * @param label the label
 * @param value the value
 */
function fill(label: string | RegExp, value: string): void {
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
}

/** Presses the button for saving. */
async function save(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Wechsel speichern' }));
}

/** Fills in the new policyholder without direct debit. */
async function fillHolder(): Promise<void> {
  fill('Vorname', 'Jonas');
  fill('Nachname', 'Nachfolger');
  fill('Straße *', 'Hofweg');
  fill('Hausnummer *', '3');
  fill('Postleitzahl *', '80331');
  fill('Ort *', 'München');
  await userEvent.click(screen.getByLabelText('Nein'));
}

describe('PolicyholderChangePage (042)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('beginnt leer, ohne Angaben des bisherigen, und nennt ihn und die Folgen', async () => {
    renderPage();

    expect(
      await screen.findByRole('heading', { name: /Versicherungsnehmer wechseln: Mandat 10042/ }),
    ).toBeVisible();
    expect(screen.getByText('Erika Mustermann')).toBeVisible();
    expect(screen.getByRole('note')).toHaveTextContent(/gilt für den neuen nicht/);
    expect(screen.getByLabelText('Grund *')).toHaveValue('');
    expect(screen.getByLabelText('Übergang am *')).toHaveValue('');
    const holder = screen.getByRole('group', { name: 'Neuer Versicherungsnehmer' });
    for (const field of within(holder).getAllByRole('textbox')) {
      expect(field).toHaveValue('');
    }
    expect(screen.getByLabelText('Straße *')).toHaveValue('');
    expect(screen.getByLabelText('IBAN *')).toHaveValue('');
    // Everything else of the mandate stays and is not asked (FR-004).
    expect(screen.queryByLabelText('Gültig ab *')).toBeNull();
    expect(screen.queryByLabelText('Bemerkung (öffentlich)')).toBeNull();
    expect(screen.queryByLabelText('Optierend')).toBeNull();
  });

  it('speichert eine Hofübergabe mit Kenntnis und öffnet ohne Rückfrage das Mandat', async () => {
    const requests = renderPage({ [SAVE]: { status: 200, body: MANDATE } });
    await userEvent.selectOptions(await screen.findByLabelText('Grund *'), 'Hofübergabe');
    fill('Übergang am *', '2026-10-01');
    fill('Erwerber wusste davon seit', '2026-10-15');
    await fillHolder();

    await save();

    expect(await screen.findByRole('heading', { name: 'Mandatsseite' })).toBeVisible();
    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(requests.find(({ call }) => call === SAVE)?.body).toEqual({
      version: 2,
      reason: 'FARM_TRANSFER',
      effectiveOn: '2026-10-01',
      knownOn: '2026-10-15',
      policyholder: {
        company: null,
        firstName: 'Jonas',
        lastName: 'Nachfolger',
        contact: null,
      },
      address: { street: 'Hofweg', houseNumber: '3', postalCode: '80331', city: 'München' },
      directDebit: false,
      bankAccount: null,
    });
    expect(localStorage).toHaveLength(0);
    expect(sessionStorage).toHaveLength(0);
  });

  it('fragt beim Erbfall nicht nach der Kenntnis und nennt das Feld für Erbengemeinschaften', async () => {
    const requests = renderPage({ [SAVE]: { status: 200, body: MANDATE } });
    const reason = await screen.findByLabelText('Grund *');
    await userEvent.selectOptions(reason, 'Hofübergabe');
    fill('Erwerber wusste davon seit', '2026-10-15');

    await userEvent.selectOptions(reason, 'Erbfall');

    expect(screen.queryByLabelText('Erwerber wusste davon seit')).toBeNull();
    expect(screen.getByRole('group', { name: 'Wechsel' })).toHaveAccessibleDescription(
      /Erbengemeinschaft bitte ins Feld „Firma“/,
    );
    await fillHolder();
    await save();
    await screen.findByRole('heading', { name: 'Mandatsseite' });
    expect(requests.find(({ call }) => call === SAVE)?.body).toMatchObject({
      reason: 'INHERITANCE',
      effectiveOn: null,
      knownOn: null,
    });
  });

  it('zeigt Ablehnungen des Servers am Feld und behält die Eingaben', async () => {
    renderPage({
      [SAVE]: {
        status: 422,
        body: {
          code: 'VALIDATION_FAILED',
          errors: [
            { field: 'reason', code: 'REQUIRED' },
            { field: 'effectiveOn', code: 'DATE_RANGE' },
            { field: 'policyholder.company', code: 'REQUIRED' },
            { field: 'policyholder.lastName', code: 'REQUIRED' },
          ],
        },
      },
    });
    await screen.findByLabelText('Grund *');
    fill('Übergang am *', '2030-01-01');

    await save();

    expect(await screen.findByText('Bitte den Grund des Wechsels auswählen.')).toBeVisible();
    expect(screen.getByLabelText('Übergang am *')).toHaveAccessibleDescription(
      /nicht in der Zukunft/,
    );
    expect(screen.getByLabelText('Übergang am *')).toHaveValue('2030-01-01');
    expect(screen.getByLabelText('Firma')).toBeInvalid();
    expect(screen.getByRole('alert')).toHaveTextContent('Es wurde nichts gespeichert.');
  });

  it.each([
    ['STALE_VERSION', /inzwischen geändert/],
    ['TERMINATED', /Der Erwerber hat gekündigt/],
    ['FIRST_VERSION', /wenn Version 1 .* abgeschlossen ist/],
    ['UNBEKANNT', /konnte nicht gespeichert werden/],
  ])('nennt den Konflikt %s', async (code, message) => {
    renderPage({ [SAVE]: { status: 409, body: { status: 409, code } } });
    await screen.findByLabelText('Grund *');

    await save();

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
  });

  it('füllt einen offenen Wechsel zum Ändern vor', async () => {
    renderPage(
      {},
      testMandate({
        lastVersion: CLOSED_VERSION,
        policyholderChanges: [testChange({ knownOn: '2026-10-15', closed: false })],
      }),
    );

    expect(await screen.findByRole('heading', { name: /Wechsel ändern/ })).toBeVisible();
    expect(screen.getByText('Altbauer Hof GbR')).toBeVisible();
    expect(screen.getByLabelText('Grund *')).toHaveValue('FARM_TRANSFER');
    expect(screen.getByLabelText('Übergang am *')).toHaveValue('2026-10-01');
    expect(screen.getByLabelText('Erwerber wusste davon seit')).toHaveValue('2026-10-15');
    expect(screen.getByLabelText('Nachname')).toHaveValue('Mustermann');
  });

  it('fragt vor dem Verlassen mit Eingaben nach', async () => {
    renderPage();
    await screen.findByLabelText('Grund *');
    await userEvent.type(screen.getByLabelText('Nachname'), 'N');

    await userEvent.click(screen.getByRole('link', { name: 'Abbrechen' }));

    expect(await screen.findByRole('alertdialog', { name: 'Änderungen verwerfen?' })).toBeVisible();
  });

  it.each([
    ['archiviert', testMandate({ status: 'ARCHIVED', lastVersion: CLOSED_VERSION })],
    ['Version 1 offen', testMandate()],
    [
      'durch den Erwerber gekündigt',
      testMandate({
        lastVersion: CLOSED_VERSION,
        termination: { number: 1, kind: 'ACQUIRER_IMMEDIATE', endsOn: '2026-11-01' },
      }),
    ],
  ])('zeigt kein Formular: %s', async (_, mandate) => {
    renderPage({}, mandate);

    expect(await screen.findByRole('alert')).toHaveTextContent(/nicht wechseln/);
    expect(screen.queryByLabelText('Grund *')).toBeNull();
    await userEvent.click(screen.getByRole('link', { name: 'Zurück' }));
    expect(await screen.findByRole('heading', { name: 'Mandatsseite' })).toBeVisible();
  });

  it.each([
    [404, 'NOT_FOUND', /gibt es nicht oder es gehört nicht/],
    [500, 'INTERNAL', /konnte nicht geladen werden/],
  ])('meldet, wenn das Mandat nicht geladen wurde: %d', async (status, code, message) => {
    renderPage({ [LOAD]: { status, body: { status, code } } });

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(screen.getByRole('link', { name: 'Zurück' })).toHaveAttribute('href', '/mandate');
  });
});
