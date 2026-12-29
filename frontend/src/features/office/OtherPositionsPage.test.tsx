/** Tests of evaluation and assignment of free positions (048 US3, US4, FR-013 to FR-020; contracts/ui.md). */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { officeSession } from '../../test/officeNotices';
import { GRUBBER_ID, TEMPLATES } from '../../test/positionTemplates';
import { otherRow } from '../../test/proposals';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { OtherPositionsPage } from './OtherPositionsPage';
import type { OtherPositions, OtherPositionsRow } from './otherPositionsApi';

/** Path of the evaluation. */
const PATH = '/api/office/other-positions';

/** Evaluation of the free positions. */
const FREE = `GET ${PATH}?assigned=false`;

/** Evaluation of the assigned positions. */
const ASSIGNED = `GET ${PATH}?assigned=true`;

/** Request that assigns. */
const ASSIGN = `POST ${PATH}/assignments`;

/** Request that removes assignments. */
const REMOVE = `POST ${PATH}/assignment-removals`;

/** Free positions of two sums, two titles similar. */
const ROWS: readonly OtherPositionsRow[] = [
  otherRow('Hofkran', { cluster: 1 }),
  otherRow('Hofkrahn', { cluster: 1, count: 1 }),
  otherRow('Gefriertruhe', { insuredSum: 'householdContents', group: 'KITCHEN' }),
];

/**
 * An answer of the evaluation.
 *
 * @param rows the rows
 * @param extra fields to change
 * @returns the answer
 */
function evaluation(
  rows: readonly OtherPositionsRow[],
  extra: Partial<OtherPositions> = {},
): StubAnswer {
  return {
    status: 200,
    body: { rows, totalRows: rows.length, mandates: 12, unreadable: 0, ...extra },
  };
}

/**
 * Opens the page.
 *
 * @param extra further answers
 * @returns the recorded requests
 */
async function open(extra: Readonly<Record<string, StubAnswer>> = {}): Promise<StubRequest[]> {
  const requests = stubServer({
    ...officeSession(),
    [FREE]: evaluation(ROWS),
    'GET /api/office/position-proposals/templates': {
      status: 200,
      body: { templates: TEMPLATES.filter((template) => template.active) },
    },
    ...extra,
  });
  await renderPage(<OtherPositionsPage />, 'Sonstige Positionen');
  await screen.findByText(/ausgewertet\.$/);
  return requests;
}

/**
 * Chooses rows and opens the dialog.
 *
 * @param titles the titles of the rows
 * @returns the dialog
 */
async function choose(...titles: readonly string[]): Promise<HTMLElement> {
  for (const title of titles) {
    await userEvent.click(screen.getByRole('checkbox', { name: new RegExp(`^„${title}“`) }));
  }
  await userEvent.click(screen.getByRole('button', { name: 'Zuordnen' }));
  return screen.findByRole('dialog', { name: 'Vorlage zuordnen' });
}

/**
 * The shown titles.
 *
 * @returns the texts of the row headers
 */
function titles(): readonly (string | null)[] {
  return screen.getAllByRole('rowheader').map((cell) => cell.textContent);
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Auswertung', () => {
  it('zeigt Häufigkeit, Beträge und ähnliche Zeilen als Text', async () => {
    await open();

    expect(titles()).toEqual(['Hofkran ähnlich', 'Hofkrahn ähnlich', 'Gefriertruhe']);
    const [, row] = screen.getAllByRole('row');
    expect(row).toHaveTextContent(/Totes Inventar23\.000,00 €1\.000,00 €2\.000,00 €$/);
    expect(screen.getByText('12 Mandate ausgewertet.')).toBeVisible();
    expect(screen.queryByText(/nicht lesbar/)).not.toBeInTheDocument();
  });

  it('sagt, was fehlt', async () => {
    await open({ [FREE]: evaluation(ROWS, { totalRows: 1234, mandates: 1, unreadable: 1 }) });

    expect(screen.getByText('1 Mandat ausgewertet.')).toBeVisible();
    expect(screen.getByText('1 Mandat war nicht lesbar und fehlt.')).toHaveClass('warning');
    expect(screen.getByText(/Es gibt 1\.234 Zeilen/)).toBeVisible();
  });

  it('grenzt nach Summe und Titel ein', async () => {
    const requests = await open();
    await userEvent.type(screen.getByLabelText('Titel suchen'), 'HOF');
    expect(titles()).toHaveLength(2);
    await userEvent.selectOptions(screen.getByLabelText('Summe'), '4. Häusliches Inventar');
    expect(screen.getByText('Keine freie Position passt zu dieser Auswahl.')).toBeVisible();
    await userEvent.clear(screen.getByLabelText('Titel suchen'));
    expect(titles()).toEqual(['Gefriertruhe']);
    expect(requests.filter(({ call }) => call.includes(PATH))).toHaveLength(1);
  });

  it('zeigt 100 Zeilen auf einmal', async () => {
    const many = Array.from({ length: 150 }, (_, index) => otherRow(`Gerät ${String(index)}`));
    await open({ [FREE]: evaluation(many) });
    expect(titles()).toHaveLength(100);
    await userEvent.click(screen.getByRole('button', { name: 'Weitere anzeigen' }));
    expect(titles()).toHaveLength(150);
  });

  it.each([
    [429, 'USAGE_LIMIT_EXCEEDED', /Zu viele Aktionen/],
    [503, 'SECURITY_EVENT_NOT_RECORDED', /nicht protokolliert/],
    [500, 'INTERNAL', /nicht möglich/],
  ])('erklärt einen Fehler: %i %s', async (status, code, text) => {
    stubServer({ ...officeSession(), [FREE]: { status, body: { status, code } } });
    await renderPage(<OtherPositionsPage />, 'Sonstige Positionen');
    expect(await screen.findByRole('alert')).toHaveTextContent(text);

    stubServer({ ...officeSession(), [FREE]: evaluation(ROWS) });
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));
    expect(await screen.findByRole('table')).toBeVisible();
  });
});

describe('Zuordnung', () => {
  it('sperrt Zeilen anderer Summen und erklärt es', async () => {
    await open();
    expect(screen.getByRole('button', { name: 'Zuordnen' })).toBeDisabled();
    await userEvent.click(screen.getByRole('checkbox', { name: /^„Hofkran“/ }));

    expect(screen.getByRole('checkbox', { name: /^„Hofkrahn“/ })).toBeEnabled();
    expect(screen.getByRole('checkbox', { name: /^„Gefriertruhe“/ })).toBeDisabled();
    expect(screen.getByText(/^1 Zeile unter.*Zeilen anderer Summen sind solange/)).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Auswahl aufheben' }));
    expect(screen.getByRole('checkbox', { name: /^„Gefriertruhe“/ })).toBeEnabled();
  });

  it('nimmt höchstens 100 Zeilen', async () => {
    const many = Array.from({ length: 101 }, (_, index) => otherRow(`Gerät ${String(index)}`));
    await open({ [FREE]: evaluation(many) });
    await userEvent.click(screen.getByRole('button', { name: 'Weitere anzeigen' }));
    for (const box of screen.getAllByRole('checkbox')) {
      box.click();
    }

    expect(await screen.findByText(/Bitte höchstens 100 Zeilen/)).toBeVisible();
    expect(screen.getByRole('button', { name: 'Zuordnen' })).toBeDisabled();
  });

  it('ordnet mehrere Zeilen einer vorhandenen Vorlage zu und wertet neu aus', async () => {
    const requests = await open({ [ASSIGN]: { status: 200, body: { assigned: 3 } } });
    const dialog = await choose('Hofkran', 'Hofkrahn');
    expect(
      within(dialog)
        .getAllByRole('listitem')
        .map((item) => item.textContent),
    ).toEqual([
      expect.stringMatching(/^Hofkran, .*: 2 Positionen$/),
      expect.stringMatching(/^Hofkrahn, .*: 1 Position$/),
    ]);
    expect(within(dialog).getByText(/Versicherungsscheine bleiben unverändert/)).toBeVisible();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Zuordnen' }));
    expect(within(dialog).getByRole('alert')).toHaveTextContent('Bitte wählen Sie eine Vorlage');
    await userEvent.click(await within(dialog).findByRole('radio', { name: /^Grubber/ }));
    await userEvent.click(within(dialog).getByRole('button', { name: 'Zuordnen' }));

    expect(await screen.findByText('3 Positionen der Vorlage „Grubber“ zugeordnet.')).toHaveClass(
      'success',
    );
    expect(requests.find(({ call }) => call === ASSIGN)?.body).toEqual({
      rows: [
        { insuredSum: 'deadStock', key: 'hofkran' },
        { insuredSum: 'deadStock', key: 'hofkrahn' },
      ],
      templateId: GRUBBER_ID,
    });
    expect(requests.filter(({ call }) => call === FREE)).toHaveLength(2);
    expect(screen.getByText('Keine Zeile gewählt.')).toBeVisible();
    expect(screen.getByRole('heading', { name: 'Sonstige Positionen' })).toHaveFocus();
  });

  it('legt eine neue Vorlage mit fester Summe und gemeinsamem Raum an', async () => {
    const requests = await open({ [ASSIGN]: { status: 200, body: { assigned: 2 } } });
    const first = await choose('Gefriertruhe');
    await userEvent.click(within(first).getByRole('button', { name: 'Neue Vorlage' }));
    const dialog = await screen.findByRole('dialog', { name: 'Neuer Vorlage zuordnen' });
    expect(within(dialog).queryByLabelText('Summe *')).not.toBeInTheDocument();
    expect(within(dialog).getByLabelText('Raum oder Stall')).toHaveValue('KITCHEN');
    await userEvent.click(
      within(dialog).getByRole('button', { name: 'Vorlage anlegen und zuordnen' }),
    );

    expect(
      await screen.findByText('2 Positionen der Vorlage „Gefriertruhe“ zugeordnet.'),
    ).toBeVisible();
    expect(requests.find(({ call }) => call === ASSIGN)?.body).toMatchObject({
      rows: [{ insuredSum: 'householdContents', group: 'KITCHEN', key: 'gefriertruhe' }],
      template: { insuredSum: 'householdContents', group: 'KITCHEN', title: 'Gefriertruhe' },
    });
  });

  it('zeigt Fehler der neuen Vorlage am Feld', async () => {
    await open({
      [ASSIGN]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'template.title', code: 'DUPLICATE' }],
        },
      },
    });
    await userEvent.click(
      within(await choose('Hofkran')).getByRole('button', { name: 'Neue Vorlage' }),
    );
    const dialog = await screen.findByRole('dialog', { name: 'Neuer Vorlage zuordnen' });
    await userEvent.click(within(dialog).getByRole('button', { name: /^Vorlage anlegen/ }));

    expect(await within(dialog).findByRole('alert')).toHaveTextContent('gibt es schon');
    expect(within(dialog).getByLabelText('Titel *')).toHaveAttribute('aria-invalid', 'true');
  });

  it('wertet neu aus, wenn eine Zeile verschwunden ist', async () => {
    const requests = await open({
      [ASSIGN]: { status: 409, body: { status: 409, code: 'NO_FREE_POSITIONS' } },
    });
    const dialog = await choose('Hofkran');
    await userEvent.click(await within(dialog).findByRole('radio', { name: /^Grubber/ }));
    await userEvent.click(within(dialog).getByRole('button', { name: 'Zuordnen' }));

    expect(await screen.findByText(/Es wurde nichts zugeordnet/)).toHaveClass('failure');
    expect(requests.filter(({ call }) => call === FREE)).toHaveLength(2);
  });

  it('lässt den Dialog nach anderen Fehlern offen', async () => {
    await open({ [ASSIGN]: { status: 500, body: { status: 500, code: 'INTERNAL' } } });
    const dialog = await choose('Hofkran');
    await userEvent.click(await within(dialog).findByRole('radio', { name: /^Grubber/ }));
    await userEvent.click(within(dialog).getByRole('button', { name: 'Zuordnen' }));

    expect(await within(dialog).findByRole('alert')).toHaveTextContent('nicht möglich');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Abbrechen' }));
    expect(screen.getByRole('checkbox', { name: /^„Hofkran“/ })).toBeChecked();
  });

  it('zeigt Zugeordnete mit Vorlage und hebt nach einer Rückfrage auf', async () => {
    const requests = await open({
      [ASSIGNED]: evaluation([
        otherRow('Hofkran', { templateId: GRUBBER_ID, templateTitle: 'Grubber' }),
      ]),
      [REMOVE]: { status: 200, body: { removed: 2 } },
    });
    await userEvent.selectOptions(screen.getByLabelText('Anzeige'), 'Zugeordnet');
    expect(await screen.findByRole('cell', { name: 'Grubber' })).toBeVisible();
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Zuordnung von „Hofkran“ aufheben' }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Zuordnung aufheben' }),
    );

    expect(await screen.findByText('Zuordnung aufgehoben: 2 Positionen.')).toHaveClass('success');
    expect(requests.find(({ call }) => call === REMOVE)?.body).toEqual({
      row: { insuredSum: 'deadStock', key: 'hofkran' },
      templateId: GRUBBER_ID,
    });
  });

  it('erklärt eine schon aufgehobene Zuordnung', async () => {
    await open({
      [ASSIGNED]: evaluation([
        otherRow('Hofkran', { templateId: GRUBBER_ID, templateTitle: 'Grubber' }),
      ]),
      [REMOVE]: { status: 409, body: { status: 409, code: 'NO_ASSIGNED_POSITIONS' } },
    });
    await userEvent.selectOptions(screen.getByLabelText('Anzeige'), 'Zugeordnet');
    await userEvent.click(await screen.findByRole('button', { name: /^Zuordnung von/ }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Zuordnung aufheben' }),
    );

    expect(await screen.findByText(/Diese Zuordnung gibt es nicht mehr/)).toHaveClass('failure');
  });
});
