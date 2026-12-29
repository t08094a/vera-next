/** Tests of the decisions on proposals and of the menu item (048 US2, FR-005 to FR-012; contracts/ui.md). */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { officeSession } from '../../test/officeNotices';
import { GRUBBER_ID, TEMPLATES } from '../../test/positionTemplates';
import { officeProposal, PROPOSAL_ID } from '../../test/proposals';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { ProposalListPage } from './ProposalListPage';
import { PROPOSALS_CHANGED_EVENT, type OfficeProposal } from './proposalsApi';
import { ProposalsMenuLink } from './ProposalsMenuLink';

/** Path of the proposals. */
const PATH = '/api/office/position-proposals';

/** The first page of the open proposals. */
const OPEN = `GET ${PATH}?status=OPEN&page=0`;

/** Path of the decisions on the proposal of these tests. */
const DECIDE = `POST ${PATH}/${PROPOSAL_ID}`;

/** The templates to choose from. */
const CHOICE: Readonly<Record<string, StubAnswer>> = {
  [`GET ${PATH}/templates`]: {
    status: 200,
    body: { templates: TEMPLATES.filter((template) => template.active) },
  },
};

/**
 * An answer of the list.
 *
 * @param items the proposals
 * @param totalItems the number on all pages
 * @returns the answer
 */
function list(items: readonly OfficeProposal[], totalItems = items.length): StubAnswer {
  return { status: 200, body: { items, page: 0, pageSize: 50, totalItems } };
}

/**
 * Opens the page with one open proposal.
 *
 * @param extra further answers
 * @returns the recorded requests
 */
async function open(extra: Readonly<Record<string, StubAnswer>> = {}): Promise<StubRequest[]> {
  const requests = stubServer({
    ...officeSession(),
    [OPEN]: list([officeProposal()]),
    ...CHOICE,
    ...extra,
  });
  await renderPage(<ProposalListPage />, 'Vorschläge');
  await screen.findByRole('table');
  return requests;
}

/**
 * Presses a button of the proposal and returns its dialog.
 *
 * @param decision the end of the button's name
 * @param title the title of the dialog
 * @returns the dialog
 */
async function ask(decision: string, title: string): Promise<HTMLElement> {
  await userEvent.click(screen.getByRole('button', { name: `Vorschlag „Hofkran“ ${decision}` }));
  return screen.findByRole('dialog', { name: title });
}

/**
 * The body of a request.
 *
 * @param requests the recorded requests
 * @param call the request
 * @returns the body
 */
function bodyOf(requests: readonly StubRequest[], call: string): unknown {
  return requests.find((request) => request.call === call)?.body;
}

/**
 * An answer that refuses a field.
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

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('ProposalListPage', () => {
  it('zeigt offene Vorschläge mit Art, Bereich und Vertrauensperson', async () => {
    await open({
      [OPEN]: list([
        officeProposal({ insuredSum: 'householdContents', group: 'KITCHEN', measureUnit: 'LITRE' }),
      ]),
    });

    const [, row] = screen.getAllByRole('row');
    expect(row).toHaveTextContent(/Hofkran.*4\. Häusliches Inventar, Küche/);
    expect(row).toHaveTextContent(/Allgemein, Menge in Liter \(l\)Verena Vertrauen29\.12\.2026/);
    expect(screen.getByRole('link', { name: 'Sonstige Positionen auswerten' })).toHaveAttribute(
      'href',
      '/geschaeftsstelle/sonstige-positionen',
    );
  });

  it('nimmt mit geänderten Angaben an', async () => {
    const requests = await open({
      [`${DECIDE}/acceptance`]: { status: 200, body: officeProposal({ status: 'ACCEPTED' }) },
    });
    const changed = vi.fn();
    window.addEventListener(PROPOSALS_CHANGED_EVENT, changed);
    const dialog = await ask('annehmen', 'Vorschlag annehmen');
    const title = within(dialog).getByLabelText('Titel *');
    expect(title).toHaveValue('Hofkran');
    await userEvent.clear(title);
    await userEvent.type(title, 'Kran');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Vorlage anlegen' }));

    expect(
      await screen.findByText('Der Vorschlag wurde angenommen. Die Vorlage „Kran“ gilt für alle.'),
    ).toHaveClass('success');
    expect(bodyOf(requests, `${DECIDE}/acceptance`)).toMatchObject({
      insuredSum: 'deadStock',
      title: 'Kran',
      kind: 'GENERAL',
    });
    expect(requests.filter(({ call }) => call === OPEN)).toHaveLength(2);
    expect(screen.getByRole('heading', { name: 'Vorschläge' })).toHaveFocus();
    expect(changed).toHaveBeenCalled();
    window.removeEventListener(PROPOSALS_CHANGED_EVENT, changed);
  });

  it('rät bei einer vorhandenen Vorlage zum Zusammenführen', async () => {
    await open({ [`${DECIDE}/acceptance`]: invalid('title', 'DUPLICATE') });
    const dialog = await ask('annehmen', 'Vorschlag annehmen');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Vorlage anlegen' }));

    expect(await within(dialog).findByRole('alert')).toHaveTextContent(
      'führen Sie den Vorschlag mit ihr zusammen',
    );
    expect(within(dialog).getByLabelText('Titel *')).toHaveAttribute('aria-invalid', 'true');
  });

  it('führt mit einer Vorlage derselben Summe zusammen', async () => {
    const requests = await open({
      [`${DECIDE}/merge`]: { status: 200, body: officeProposal({ status: 'MERGED' }) },
    });
    const dialog = await ask('zusammenführen', 'Vorschlag zusammenführen');
    await within(dialog).findByLabelText('Vorlage suchen');
    expect(within(dialog).queryByRole('radio', { name: /Kühlschrank/ })).not.toBeInTheDocument();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Zusammenführen' }));
    expect(within(dialog).getByRole('alert')).toHaveTextContent('Bitte wählen Sie eine Vorlage.');

    await userEvent.type(within(dialog).getByLabelText('Vorlage suchen'), 'Grubber');
    await userEvent.click(within(dialog).getByRole('radio', { name: /^Grubber/ }));
    await userEvent.click(within(dialog).getByRole('button', { name: 'Zusammenführen' }));

    expect(
      await screen.findByText('Der Vorschlag wurde mit der Vorlage „Grubber“ zusammengeführt.'),
    ).toBeVisible();
    expect(bodyOf(requests, `${DECIDE}/merge`)).toEqual({ templateId: GRUBBER_ID });
  });

  it('vergisst eine Vorlage, die eine neue Suche ausblendet', async () => {
    const requests = await open();
    const dialog = await ask('zusammenführen', 'Vorschlag zusammenführen');
    await userEvent.click(await within(dialog).findByRole('radio', { name: /^Grubber/ }));
    await userEvent.type(within(dialog).getByLabelText('Vorlage suchen'), 'gibtesnicht{Enter}');
    expect(within(dialog).getByText('Keine passende Vorlage.')).toBeVisible();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Zusammenführen' }));

    expect(within(dialog).getByRole('alert')).toHaveTextContent('Bitte wählen Sie eine Vorlage.');
    expect(requests.some(({ call }) => call === `${DECIDE}/merge`)).toBe(false);
  });

  it.each([
    [{ status: 200, body: { templates: [] } }, 'Zu dieser Summe gibt es noch keine Vorlage.'],
    [{ status: 500, body: { status: 500, code: 'INTERNAL' } }, /konnten nicht geladen werden/],
  ])('erklärt eine fehlende Auswahl', async (answer, text) => {
    await open({ [`GET ${PATH}/templates`]: answer });
    const dialog = await ask('zusammenführen', 'Vorschlag zusammenführen');

    expect(await within(dialog).findByText(text)).toBeVisible();
  });

  it('lehnt nur mit Begründung ab und sagt, wer sie liest', async () => {
    const requests = await open({
      [`${DECIDE}/rejection`]: { status: 200, body: officeProposal({ status: 'REJECTED' }) },
    });
    const dialog = await ask('ablehnen', 'Vorschlag ablehnen');
    const field = within(dialog).getByLabelText('Begründung *');
    expect(field).toHaveFocus();
    expect(field).toHaveAccessibleDescription(/Die Vertrauensperson liest die Begründung/);
    const button = within(dialog).getByRole('button', { name: 'Endgültig ablehnen' });
    await userEvent.type(field, '   ');
    await userEvent.click(button);
    expect(within(dialog).getByRole('alert')).toHaveTextContent('Begründung');
    await userEvent.type(field, 'Zu ungenau ');
    await userEvent.click(button);

    expect(await screen.findByText('Der Vorschlag wurde abgelehnt.')).toBeVisible();
    expect(bodyOf(requests, `${DECIDE}/rejection`)).toEqual({ reason: 'Zu ungenau' });
  });

  it('lässt den Dialog nach einem Fehler offen', async () => {
    await open({ [`${DECIDE}/rejection`]: invalid('reason', 'INVALID_CHARACTERS') });
    const dialog = await ask('ablehnen', 'Vorschlag ablehnen');
    await userEvent.type(within(dialog).getByLabelText('Begründung *'), 'x');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Endgültig ablehnen' }));

    expect(await within(dialog).findByRole('alert')).toHaveTextContent('nicht erlaubt');
    expect(within(dialog).getByRole('button', { name: 'Endgültig ablehnen' })).toBeEnabled();
  });

  it.each([
    ['annehmen', 'Vorschlag annehmen', 'Vorlage anlegen', 'acceptance'],
    ['ablehnen', 'Vorschlag ablehnen', 'Endgültig ablehnen', 'rejection'],
  ])('lädt neu, wenn jemand schneller war: %s', async (decision, title, button, step) => {
    const requests = await open({
      [`${DECIDE}/${step}`]: { status: 409, body: { status: 409, code: 'PROPOSAL_DECIDED' } },
    });
    const dialog = await ask(decision, title);
    const reason = within(dialog).queryByLabelText('Begründung *');
    if (reason !== null) {
      await userEvent.type(reason, 'x');
    }
    await userEvent.click(within(dialog).getByRole('button', { name: button }));

    expect(
      await screen.findByText('Über diesen Vorschlag wurde inzwischen entschieden.'),
    ).toHaveClass('failure');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(requests.filter(({ call }) => call === OPEN)).toHaveLength(2);
  });

  it('zeigt entschiedene mit Ergebnis und entscheidender Person, ohne Schaltflächen', async () => {
    await open({
      [`GET ${PATH}?status=DECIDED&page=0`]: list([
        officeProposal({
          status: 'REJECTED',
          reason: 'Zu ungenau',
          decidedBy: 'gf.b',
          decidedAt: '2026-12-29T10:00:00Z',
        }),
      ]),
    });
    await userEvent.selectOptions(screen.getByLabelText('Stand'), 'Entschieden');

    const cell = await screen.findByRole('cell', { name: 'abgelehnt' });
    expect(cell.closest('tr')).toHaveTextContent(/Zu ungenaugf\.b, 29\.12\.2026, 11:00/);
    expect(screen.queryByRole('button', { name: /annehmen/ })).not.toBeInTheDocument();
  });

  it('blättert und sagt, wenn nichts offen ist', async () => {
    const requests = await open({
      [OPEN]: list([officeProposal()], 51),
      [`GET ${PATH}?status=OPEN&page=1`]: list([]),
    });
    await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));

    expect(await screen.findByText('Es gibt keine offenen Vorschläge.')).toBeVisible();
    expect(requests.at(-1)?.call).toBe(`GET ${PATH}?status=OPEN&page=1`);
  });

  it('bietet nach einem Fehler einen neuen Versuch an', async () => {
    stubServer({ ...officeSession() });
    await renderPage(<ProposalListPage />, 'Vorschläge');
    expect(await screen.findByRole('alert')).toHaveTextContent('nicht geladen werden');

    stubServer({ ...officeSession(), [OPEN]: list([officeProposal()]) });
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));
    expect(await screen.findByRole('table')).toBeVisible();
  });
});

describe('ProposalsMenuLink', () => {
  it('zeigt die Zahl offener Vorschläge und liest sie nach einer Entscheidung neu', async () => {
    const count = `GET ${PATH}/count`;
    stubServer({ ...officeSession(), [count]: { status: 200, body: { open: 2 } } });
    await renderPage(
      <>
        <h1>Seite</h1>
        <ProposalsMenuLink />
      </>,
      'Seite',
    );
    expect(await screen.findByRole('link', { name: 'Vorschläge (2)' })).toHaveAttribute(
      'href',
      '/geschaeftsstelle/vorschlaege',
    );

    stubServer({ ...officeSession(), [count]: { status: 200, body: { open: 0 } } });
    window.dispatchEvent(new Event(PROPOSALS_CHANGED_EVENT));
    await waitFor(() => {
      expect(screen.getByRole('link', { name: 'Vorschläge' })).toBeVisible();
    });
  });
});
