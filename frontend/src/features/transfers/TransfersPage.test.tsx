/** Tests of the page „Übergaben“ (049 US1 to US3, FR-006 to FR-011; contracts/ui.md: „Übergaben“). */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { transfer, transferSession, TRANSFER_ID } from '../../test/transfers';
import type { MandateTransfer } from './transferApi';
import { TransfersPage } from './TransfersPage';

/** The list. */
const LIST = 'GET /api/mandates/transfers';

/** Changeable answers of the server. */
let answers: Record<string, StubAnswer>;

/**
 * Opens the page.
 *
 * @param transfers the transfers
 * @param more further answers
 * @returns the recorded requests
 */
async function open(
  transfers: readonly MandateTransfer[],
  more: Readonly<Record<string, StubAnswer>> = {},
): Promise<StubRequest[]> {
  answers = { ...transferSession(), [LIST]: { status: 200, body: { transfers } }, ...more };
  const requests = stubServer(answers);
  await renderPage(<TransfersPage />, 'Übergaben');
  await waitFor(() => {
    expect(screen.queryByText('Übergaben werden geladen …')).toBeNull();
  });
  return requests;
}

/**
 * Decides and confirms.
 *
 * @param button the button at the offer
 * @param confirm the button of the question
 */
async function decide(button: string, confirm: string): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: button }));
  await userEvent.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: confirm }),
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('TransfersPage', () => {
  it('führt zum Formular und sagt, wenn es keine Übergaben gibt', async () => {
    await open([]);

    expect(screen.getByText('Es gibt keine Übergaben.')).toBeVisible();
    expect(screen.getByRole('link', { name: 'Mandate übergeben' })).toHaveAttribute(
      'href',
      '/mandate/uebergaben/neu',
    );
  });

  it('zeigt ein Angebot an mich mit Absender, Grund, Zeitpunkt und Nummern', async () => {
    await open([transfer()]);

    const incoming = screen.getByRole('region', { name: 'An mich' });
    expect(incoming).toHaveTextContent('Verena Vertrauen');
    expect(incoming).toHaveTextContent('Nachfolge');
    expect(incoming).toHaveTextContent('29.11.2026, 10:00');
    expect(incoming).toHaveTextContent('3 Mandate: 10001, 10002, 10003');
    expect(incoming).not.toHaveTextContent('Geschäftsstelle');
    expect(screen.queryByRole('region', { name: 'Von mir' })).toBeNull();
  });

  it('nennt ein Angebot durch die Geschäftsstelle nach Ausfall', async () => {
    await open([transfer({ byStaff: true, reason: 'ABSENCE' })]);

    expect(
      screen.getByText(
        /angeboten durch die Geschäftsstelle oder Verwaltung, weil das Konto gesperrt ist/,
      ),
    ).toBeVisible();
    expect(screen.getByText('Ausfall der Vertrauensperson')).toBeVisible();
  });

  it('nimmt erst nach der Rückfrage an und nennt die übergegangenen Mandate', async () => {
    const accepted = transfer({ status: 'ACCEPTED', decidedAt: '2026-11-29T10:00:00Z' });
    const requests = await open([transfer()], {
      [`POST /api/mandates/transfers/${TRANSFER_ID}/acceptance`]: { status: 200, body: accepted },
    });

    await userEvent.click(screen.getByRole('button', { name: 'Annehmen' }));
    const question = screen.getByRole('alertdialog', { name: 'Übergabe annehmen' });
    expect(question).toHaveTextContent(
      'Sie sind danach für diese Mandate zuständig und sehen alle Angaben.',
    );
    expect(requests.some(({ call }) => call.startsWith('POST'))).toBe(false);
    answers[LIST] = { status: 200, body: { transfers: [accepted] } };
    await userEvent.click(within(question).getByRole('button', { name: 'Annehmen' }));

    expect(await screen.findByText('Sie sind jetzt für 3 Mandate zuständig.')).toBeVisible();
    expect(await screen.findByRole('heading', { name: 'Abgeschlossen' })).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Annehmen' })).toBeNull();
  });

  it('nennt nicht übergegangene Mandate mit Grund', async () => {
    const accepted = transfer({
      status: 'ACCEPTED',
      decidedAt: '2026-11-29T10:00:00Z',
      keptBack: [
        { number: 10002, obstacle: 'OPEN_VERSION' },
        { number: 10003, obstacle: 'DRAFT' },
      ],
    });
    await open([transfer()], {
      [`POST /api/mandates/transfers/${TRANSFER_ID}/acceptance`]: { status: 200, body: accepted },
    });
    answers[LIST] = { status: 200, body: { transfers: [accepted] } };

    await decide('Annehmen', 'Annehmen');

    expect(
      await screen.findByText(
        'Sie sind jetzt für 1 Mandat zuständig. Nicht übergegangen: 10002 (offene Version), 10003 (offener Entwurf).',
      ),
    ).toBeVisible();
    const row = (await screen.findAllByRole('row'))[1];
    expect(row).toHaveTextContent('angenommen');
    expect(row).toHaveTextContent('Nicht übergegangen: 10002 (offene Version)');
  });

  it.each([
    ['Ablehnen', 'Ablehnen', 'refusal', 'REFUSED', 'Die Übergabe ist abgelehnt.', 'INCOMING'],
    [
      'Zurückziehen',
      'Zurückziehen',
      'withdrawal',
      'WITHDRAWN',
      'Die Übergabe ist zurückgezogen.',
      'OUTGOING',
    ],
  ] as const)('%s', async (button, confirm, path, status, text, direction) => {
    const closed = transfer({ direction, status, decidedAt: '2026-11-29T10:00:00Z' });
    const requests = await open([transfer({ direction })], {
      [`POST /api/mandates/transfers/${TRANSFER_ID}/${path}`]: { status: 200, body: closed },
    });
    answers[LIST] = { status: 200, body: { transfers: [closed] } };

    await decide(button, confirm);

    expect(await screen.findByText(text)).toBeVisible();
    expect(requests.filter(({ call }) => call.startsWith('POST'))).toHaveLength(1);
    expect(await screen.findByRole('heading', { name: 'Abgeschlossen' })).toBeVisible();
  });

  it('ändert beim Abbrechen nichts', async () => {
    const requests = await open([transfer({ direction: 'OUTGOING' })]);

    expect(screen.getByRole('region', { name: 'Von mir' })).toHaveTextContent('Nora Nachfolgerin');
    await decide('Zurückziehen', 'Abbrechen');

    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(requests.some(({ call }) => call.startsWith('POST'))).toBe(false);
  });

  it.each([
    [409, 'TRANSFER_CLOSED', 'Über diese Übergabe ist inzwischen entschieden.'],
    [
      409,
      'NOTHING_TRANSFERABLE',
      'Keines der Mandate kann zurzeit übergehen. Die bisherige Vertrauensperson muss zuerst offene Versionen und offene Entwürfe klären.',
    ],
    [
      409,
      'PERSON_NOT_LOCKED',
      'Das Konto der bisherigen Vertrauensperson ist nicht mehr gesperrt. Sie muss die Mandate selbst übergeben.',
    ],
    [404, 'NOT_FOUND', 'Diese Übergabe gibt es nicht mehr.'],
    [
      429,
      'USAGE_LIMIT_EXCEEDED',
      'Für heute sind keine weiteren Änderungen an Übergaben möglich. Bitte morgen erneut versuchen.',
    ],
    [500, 'X', 'Das hat nicht geklappt. Bitte versuchen Sie es erneut.'],
  ])('erklärt %i %s und lädt neu', async (status, code, text) => {
    const requests = await open([transfer()], {
      [`POST /api/mandates/transfers/${TRANSFER_ID}/acceptance`]: {
        status,
        body: { status, code },
      },
    });

    await decide('Annehmen', 'Annehmen');

    expect(await screen.findByText(text)).toBeVisible();
    await waitFor(() => {
      expect(requests.filter(({ call }) => call === LIST)).toHaveLength(2);
    });
  });

  it('klappt viele Nummern zusammen', async () => {
    const mandateNumbers = Array.from({ length: 1000 }, (_, index) => 10001 + index);
    await open([transfer({ mandateNumbers })]);

    expect(screen.getByText('1.000 Mandate')).toBeVisible();
    expect(screen.getByText(/10001, 10002/)).not.toBeVisible();
  });

  it('bietet nach einem Fehler einen neuen Versuch an', async () => {
    answers = {
      ...transferSession(),
      [LIST]: { status: 503, body: { status: 503, code: 'RESTORE_IN_PROGRESS' } },
    };
    stubServer(answers);
    await renderPage(<TransfersPage />, 'Übergaben');

    expect(await screen.findByRole('alert')).toHaveTextContent('Wartungsarbeiten');
    answers[LIST] = { status: 200, body: { transfers: [] } };
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    expect(await screen.findByText('Es gibt keine Übergaben.')).toBeVisible();
    expect(screen.queryByRole('alert')).toBeNull();
  });
});
