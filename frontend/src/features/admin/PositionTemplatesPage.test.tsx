/**
 * Tests of the page „Positionsvorlagen“ (037 US2, US3; FR-001 to FR-004, FR-012 to FR-016;
 * contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { template, TEMPLATES } from '../../test/positionTemplates';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { PositionTemplatesPage } from './PositionTemplatesPage';

/** Path of the administration of the catalog. */
const PATH = '/api/admin/position-templates';

/** The catalog as administrators get it. */
const CATALOG = TEMPLATES.map((entry) => ({
  ...entry,
  version: 3,
  updatedAt: '2026-12-01T10:00:00Z',
}));

/** An entry of the history. */
const CHANGED = {
  occurredAt: '2026-12-27T09:30:00Z',
  userName: 'admin.a',
  action: 'CHANGED',
  title: 'Grubber',
  changes: [
    { field: 'title', before: 'Kultivator', after: 'Grubber' },
    { field: 'machineType', before: null, after: 'SOIL_AND_CROP_CARE' },
    { field: 'group', before: 'CATTLE_STABLE', after: null },
  ],
};

/**
 * Opens the page.
 *
 * @param extra answers that differ from the usual ones
 * @returns the recorded requests
 */
async function open(extra: Readonly<Record<string, StubAnswer>> = {}): Promise<StubRequest[]> {
  const requests = stubServer({
    'GET /api/auth/session': {
      status: 200,
      body: { step: 'AUTHENTICATED', username: 'admin.a', roles: ['ADMINISTRATOR'] },
    },
    [`GET ${PATH}`]: { status: 200, body: { templates: CATALOG, legacyListComplete: true } },
    [`GET ${PATH}/history`]: { status: 200, body: [CHANGED] },
    ...extra,
  });
  await renderPage(<PositionTemplatesPage />, 'Positionsvorlagen');
  await screen.findByRole('table', { name: 'Vorlagen' });
  return requests;
}

/**
 * An answer that refuses fields.
 *
 * @param field the field
 * @param code the code
 * @returns the answer
 */
function invalid(field: string, code: string): StubAnswer {
  return {
    status: 422,
    body: { status: 422, code: 'VALIDATION_FAILED', errors: [{ field, code }] },
  };
}

/**
 * The titles shown in the table of templates.
 *
 * @returns the titles
 */
function shown(): readonly (string | null)[] {
  return within(screen.getByRole('table', { name: 'Vorlagen' }))
    .getAllByRole('rowheader')
    .map((cell) => cell.textContent);
}

/**
 * The body of the last request of a call.
 *
 * @param requests the recorded requests
 * @param call method and path
 * @returns the body
 */
function lastBody(requests: readonly StubRequest[], call: string): unknown {
  return requests.filter((request) => request.call === call).at(-1)?.body;
}

describe('PositionTemplatesPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('nennt Wirkung und Datenschutz und zeigt gültige Vorlagen mit ihren Angaben', async () => {
    await open();

    expect(screen.getByText(/gelten sofort für alle Vertrauenspersonen/)).toBeVisible();
    expect(screen.getByText(/keine Namen von Mitgliedern/)).toBeVisible();
    expect(shown()).toHaveLength(TEMPLATES.length - 1);
    const row = screen.getByRole('row', { name: /^Grubber/ });
    expect(row).toHaveTextContent('2a) Totes Inventar');
    expect(row).toHaveTextContent('Maschine');
    expect(row).toHaveTextContent('Bodenbearbeitung, Saat und Pflege');
  });

  it('sucht, grenzt ein und zeigt zurückgezogene auf Wunsch', async () => {
    await open();

    await userEvent.type(screen.getByLabelText('Vorlage suchen'), 'grub');
    expect(shown()).toEqual(['Grubber', 'Federzahngrubber']);

    await userEvent.clear(screen.getByLabelText('Vorlage suchen'));
    await userEvent.selectOptions(screen.getByLabelText('Bereich'), 'householdContents');
    expect(shown()).toEqual(['Kühlschrank']);

    await userEvent.selectOptions(screen.getByLabelText('Bereich'), '');
    await userEvent.click(screen.getByLabelText('Auch zurückgezogene zeigen'));
    expect(shown()).toContain('Videogerät zurückgezogen');

    await userEvent.type(screen.getByLabelText('Vorlage suchen'), 'xyz');
    expect(screen.getByText('Keine Vorlage passt zu dieser Auswahl.')).toBeVisible();
  });

  it('zeigt höchstens 50 und weitere auf Knopfdruck', async () => {
    const many = Array.from({ length: 60 }, (_, index) => ({
      ...template('x', `Pflug ${String(index)}`),
      id: String(index).padStart(22, 'x'),
      version: 0,
      updatedAt: '2026-12-01T10:00:00Z',
    }));
    await open({
      [`GET ${PATH}`]: { status: 200, body: { templates: many, legacyListComplete: true } },
    });
    expect(shown()).toHaveLength(50);
    expect(screen.getByText('50 von 60 Vorlagen')).toBeVisible();

    await userEvent.click(screen.getByRole('button', { name: 'Weitere anzeigen' }));

    expect(shown()).toHaveLength(60);
    expect(screen.queryByRole('button', { name: 'Weitere anzeigen' })).toBeNull();
  });

  it('legt eine Vorlage für einen Stall an', async () => {
    const requests = await open({
      [`POST ${PATH}`]: { status: 201, body: CATALOG[0] },
    });

    await userEvent.click(screen.getByRole('button', { name: 'Vorlage hinzufügen' }));
    const dialog = screen.getByRole('dialog', { name: 'Vorlage hinzufügen' });
    await userEvent.selectOptions(
      within(dialog).getByLabelText('Raum oder Stall'),
      'CATTLE_STABLE',
    );
    await userEvent.type(within(dialog).getByLabelText(/^Titel/), ' Melkroboter ');
    await userEvent.selectOptions(within(dialog).getByLabelText(/^Art/), 'MACHINE');
    await userEvent.selectOptions(
      within(dialog).getByLabelText('Maschinenart'),
      'INDOOR_AND_INSTALLATIONS',
    );
    await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

    expect(await screen.findByText('Die Vorlage „Melkroboter“ wurde gespeichert.')).toHaveClass(
      'success',
    );
    expect(lastBody(requests, `POST ${PATH}`)).toEqual({
      insuredSum: 'deadStock',
      group: 'CATTLE_STABLE',
      title: 'Melkroboter',
      kind: 'MACHINE',
      machineType: 'INDOOR_AND_INSTALLATIONS',
      vehicleType: null,
      cropType: null,
      measureUnit: null,
    });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(requests.filter(({ call }) => call === `GET ${PATH}`)).toHaveLength(2);
  });

  it('kennt unter 1 nur Erntewerte mit Fruchtart und unter 3 keinen Raum', async () => {
    const requests = await open({ [`POST ${PATH}`]: { status: 201, body: CATALOG[0] } });
    await userEvent.click(screen.getByRole('button', { name: 'Vorlage hinzufügen' }));
    const dialog = within(screen.getByRole('dialog'));

    await userEvent.selectOptions(dialog.getByLabelText(/^Summe/), 'livestock');
    expect(dialog.queryByLabelText('Raum oder Stall')).toBeNull();
    await userEvent.selectOptions(dialog.getByLabelText(/^Summe/), 'harvestValue');
    expect(dialog.queryByLabelText(/^Art/)).toBeNull();
    await userEvent.type(dialog.getByLabelText(/^Titel/), 'Raps');
    await userEvent.selectOptions(dialog.getByLabelText(/^Fruchtart/), 'GRAIN');
    await userEvent.click(dialog.getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(lastBody(requests, `POST ${PATH}`)).toMatchObject({
        insuredSum: 'harvestValue',
        kind: 'HARVEST',
        cropType: 'GRAIN',
        measureUnit: null,
      });
    });
  });

  it('zeigt einen doppelten Titel am Feld und behält die Eingaben', async () => {
    await open({ [`POST ${PATH}`]: invalid('title', 'DUPLICATE') });
    await userEvent.click(screen.getByRole('button', { name: 'Vorlage hinzufügen' }));
    const dialog = within(screen.getByRole('dialog'));
    await userEvent.type(dialog.getByLabelText(/^Titel/), 'grubber');

    await userEvent.click(dialog.getByRole('button', { name: 'Speichern' }));

    expect(await dialog.findByText('Diesen Titel gibt es in diesem Bereich schon.')).toBeVisible();
    expect(dialog.getByLabelText(/^Titel/)).toHaveValue('grubber');
    expect(dialog.getByLabelText(/^Titel/)).toHaveAttribute('aria-invalid', 'true');
  });

  it('ändert eine Vorlage auf ihrem Stand', async () => {
    const path = `PUT ${PATH}/${'g'.repeat(22)}`;
    const requests = await open({ [path]: { status: 200, body: CATALOG[2] } });

    await userEvent.click(screen.getByRole('button', { name: 'Vorlage „Grubber“ bearbeiten' }));
    const dialog = within(screen.getByRole('dialog', { name: 'Vorlage bearbeiten' }));
    expect(dialog.getByLabelText('Maschinenart')).toHaveValue('SOIL_AND_CROP_CARE');
    await userEvent.type(dialog.getByLabelText(/^Titel/), ' groß');
    await userEvent.click(dialog.getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(lastBody(requests, path)).toMatchObject({ title: 'Grubber groß', version: 3 });
    });
  });

  it('meldet einen veralteten Stand und lädt neu', async () => {
    const requests = await open({
      [`PUT ${PATH}/${'g'.repeat(22)}`]: {
        status: 409,
        body: { status: 409, code: 'STALE_VERSION' },
      },
    });
    await userEvent.click(screen.getByRole('button', { name: 'Vorlage „Grubber“ bearbeiten' }));

    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(
      await screen.findByText(
        'Die Vorlage wurde inzwischen geändert. Der aktuelle Stand wurde geladen.',
      ),
    ).toHaveClass('failure');
    expect(screen.queryByRole('dialog')).toBeNull();
    await waitFor(() => {
      expect(requests.filter(({ call }) => call === `GET ${PATH}`)).toHaveLength(2);
    });
  });

  it('zieht eine Vorlage zurück und nimmt eine wieder auf', async () => {
    const withdraw = `POST ${PATH}/${'g'.repeat(22)}/withdrawal`;
    const restore = `POST ${PATH}/${'v'.repeat(22)}/restoration`;
    const requests = await open({
      [withdraw]: { status: 200, body: CATALOG[2] },
      [restore]: { status: 200, body: CATALOG[5] },
    });

    await userEvent.click(screen.getByRole('button', { name: 'Vorlage „Grubber“ zurückziehen' }));
    expect(await screen.findByText('Die Vorlage „Grubber“ wurde zurückgezogen.')).toBeVisible();
    expect(screen.getByRole('heading', { name: 'Vorlagen' })).toHaveFocus();
    expect(lastBody(requests, withdraw)).toEqual({ version: 3 });

    await userEvent.click(screen.getByLabelText('Auch zurückgezogene zeigen'));
    expect(screen.queryByRole('button', { name: 'Vorlage „Videogerät“ bearbeiten' })).toBeNull();
    await userEvent.click(
      screen.getByRole('button', { name: 'Vorlage „Videogerät“ wieder aufnehmen' }),
    );
    expect(
      await screen.findByText('Die Vorlage „Videogerät“ wurde wieder aufgenommen.'),
    ).toBeVisible();
    expect(lastBody(requests, restore)).toEqual({ version: 3 });
  });

  it('nennt beim Wiederaufnehmen den Grund, wenn der Titel vergeben ist', async () => {
    await open({
      [`POST ${PATH}/${'v'.repeat(22)}/restoration`]: invalid('title', 'DUPLICATE'),
    });
    await userEvent.click(screen.getByLabelText('Auch zurückgezogene zeigen'));

    await userEvent.click(
      screen.getByRole('button', { name: 'Vorlage „Videogerät“ wieder aufnehmen' }),
    );

    expect(await screen.findByText('Diesen Titel gibt es in diesem Bereich schon.')).toHaveClass(
      'failure',
    );
  });

  it('übernimmt nach Rückfrage die Liste des Altsystems', async () => {
    const requests = await open({
      [`GET ${PATH}`]: { status: 200, body: { templates: CATALOG, legacyListComplete: false } },
      [`POST ${PATH}/legacy-list`]: { status: 200, body: { added: 378 } },
    });

    await userEvent.click(screen.getByRole('button', { name: 'Liste des Altsystems übernehmen' }));
    expect(requests.some(({ call }) => call.endsWith('/legacy-list'))).toBe(false);
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Liste übernehmen' }),
    );

    expect(await screen.findByText('378 Vorlagen wurden übernommen.')).toBeVisible();
  });

  it('bietet die Übernahme nicht an, wenn nichts fehlt', async () => {
    await open();

    expect(screen.queryByRole('button', { name: 'Liste des Altsystems übernehmen' })).toBeNull();
  });

  it('zeigt den Verlauf mit alten und neuen Werten', async () => {
    await open({
      [`GET ${PATH}/history`]: {
        status: 200,
        body: [
          CHANGED,
          {
            occurredAt: '2026-12-26T09:30:00Z',
            userName: 'admin.b',
            action: 'LEGACY_LIST_ADOPTED',
            count: 378,
            changes: [],
          },
          {
            occurredAt: '2026-12-25T09:30:00Z',
            userName: 'gf.a',
            action: 'PROPOSAL_ACCEPTED',
            title: 'Hofkran',
            changes: [{ field: 'title', before: null, after: 'Hofkran' }],
          },
          {
            occurredAt: '2026-12-25T09:20:00Z',
            userName: 'gf.a',
            action: 'POSITIONS_ASSIGNED',
            title: 'Hofkran',
            count: 12,
            changes: [],
          },
          {
            occurredAt: '2026-12-25T09:10:00Z',
            userName: 'gf.a',
            action: 'PROPOSAL_REJECTED',
            changes: [],
          },
        ],
      },
    });

    const history = await screen.findByRole('table', { name: 'Verlauf' });
    const [, first, second] = within(history).getAllByRole('row');
    expect(first).toHaveTextContent('admin.a');
    expect(first).toHaveTextContent('geändert');
    expect(first).toHaveTextContent('Titel: „Grubber“, bisher „Kultivator“');
    expect(first).toHaveTextContent(
      'Maschinenart: „Bodenbearbeitung, Saat und Pflege“, bisher leer',
    );
    expect(first).toHaveTextContent('Raum oder Stall: leer, bisher „Rinderstall“');
    expect(second).toHaveTextContent('Liste des Altsystems übernommen');
    expect(second).toHaveTextContent('378 Vorlagen');
    const [accepted, assigned, rejected] = within(history).getAllByRole('row').slice(3);
    expect(accepted).toHaveTextContent('aus einem Vorschlag angelegt');
    expect(accepted).toHaveTextContent(/Titel: „Hofkran“$/);
    expect(assigned).toHaveTextContent('freie Positionen zugeordnetHofkran, 12 Positionen');
    expect(rejected).toHaveTextContent('Vorschlag abgelehnt–');
  });

  it('meldet einen Ladefehler', async () => {
    stubServer({ 'GET /api/auth/session': { status: 200, body: { step: 'AUTHENTICATED' } } });

    await renderPage(<PositionTemplatesPage />, 'Positionsvorlagen');

    expect(await screen.findByText('Die Vorlagen konnten nicht geladen werden.')).toHaveClass(
      'failure',
    );
  });
});
