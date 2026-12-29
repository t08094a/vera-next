/** Tests of the list of the notices and of the menu item (046 US1, FR-009, FR-015; contracts/ui.md). */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { notice, officeSession, TRANSFERRED } from '../../test/officeNotices';
import { holdAnswer, renderPage, stubServer, type StubAnswer } from '../../test/session';
import { NoticeListPage } from './NoticeListPage';
import { OfficeMenuLink } from './OfficeMenuLink';
import { NOTICES_CHANGED_EVENT, type OfficeNotice } from './officeApi';

/** The first page of the open notices. */
const OPEN = 'GET /api/office/notices?status=OPEN&page=0';

/** The first page of the done notices. */
const DONE = 'GET /api/office/notices?status=DONE&page=0';

/**
 * An answer of the list.
 *
 * @param items the notices
 * @param totalItems the number on all pages
 * @returns the answer
 */
function list(items: readonly OfficeNotice[], totalItems = items.length): StubAnswer {
  return { status: 200, body: { items, page: 0, size: 50, totalItems } };
}

/**
 * The texts of the cells of all rows.
 *
 * @returns one list per row
 */
function rows(): (string | null)[][] {
  return screen
    .getAllByRole('row')
    .slice(1)
    .map((row) =>
      within(row)
        .getAllByRole('cell')
        .map((cell) => cell.textContent),
    );
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('NoticeListPage', () => {
  it('zeigt offene Meldungen mit Art, Mandat, Summe und Kennzeichen', async () => {
    stubServer({
      ...officeSession(),
      [OPEN]: list([
        notice(),
        notice({
          id: 'b',
          kind: 'TERMINATED',
          progress: { status: 'SEEN', query: 'OPEN', seen: null, done: null },
        }),
        notice({
          id: 'c',
          kind: 'NEW_MANDATE',
          progress: { status: 'NEW', query: 'ANSWERED', seen: null, done: null },
        }),
      ]),
    });
    await renderPage(<NoticeListPage />, 'Meldungen');
    await screen.findByRole('table');

    expect(rows()).toEqual([
      [
        '29.11.2026, 10:00',
        'Erhöhung',
        '10001',
        'Erika Beispiel',
        'Verena Vertrauen',
        '3.400,00 €',
        'neu',
      ],
      expect.arrayContaining(['Kündigung oder Ausschluss', 'gesehen Rückfrage offen']),
      expect.arrayContaining(['Neues Mandat', 'neu Antwort da']),
    ]);
    expect(screen.getByRole('link', { name: 'Erhöhung' })).toHaveAttribute(
      'href',
      '/geschaeftsstelle/meldungen/NNNNNNNNNNNNNNNNNNNNNN',
    );
  });

  it('nennt bei einer Übergabe die Zahl der Mandate und die neue Vertrauensperson (049)', async () => {
    stubServer({ ...officeSession(), [OPEN]: list([notice(TRANSFERRED)]) });
    await renderPage(<NoticeListPage />, 'Meldungen');
    await screen.findByRole('table');

    expect(rows()).toEqual([
      ['29.11.2026, 10:00', 'Übergabe', '3 Mandate', '–', 'Nora Nachfolgerin', '–', 'neu'],
    ]);
  });

  it('nennt nicht verfügbare und nicht lesbare Mandate ohne Daten', async () => {
    const without = {
      mandateNumber: null,
      policyholderName: null,
      trustedPerson: null,
      totalSum: null,
    };
    stubServer({
      ...officeSession(),
      [OPEN]: list([
        notice({ id: 'a', mandateState: 'UNAVAILABLE', ...without }),
        notice({ id: 'b', mandateState: 'UNREADABLE', ...without }),
      ]),
    });
    await renderPage(<NoticeListPage />, 'Meldungen');
    await screen.findByRole('table');

    expect(rows().map((cells) => cells.slice(2, 6))).toEqual([
      ['–', 'Mandat nicht mehr verfügbar', '–', '–'],
      ['–', 'Mandat derzeit nicht lesbar', '–', '–'],
    ]);
  });

  it('wechselt zu den erledigten und sagt, von wem', async () => {
    const done = { by: 'gf.b', at: '2026-11-30T09:00:00Z' };
    stubServer({
      ...officeSession(),
      [OPEN]: list([]),
      [DONE]: list([
        notice({ progress: { status: 'DONE', query: 'ANSWERED', seen: done, done } }),
        notice({
          id: 'b',
          progress: { status: 'DONE', query: null, seen: done, done: { ...done, by: null } },
        }),
      ]),
    });
    await renderPage(<NoticeListPage />, 'Meldungen');
    expect(await screen.findByText('Es gibt keine offenen Meldungen.')).toBeVisible();

    await userEvent.selectOptions(screen.getByLabelText('Status'), 'Erledigt');

    await screen.findByRole('columnheader', { name: 'Erledigt von' });
    expect(rows().map((cells) => cells.slice(6))).toEqual([
      ['erledigt', 'gf.b'],
      ['erledigt', '–'],
    ]);
  });

  it('zeigt beim Wechsel keine Zeilen der anderen Auswahl', async () => {
    stubServer({ ...officeSession(), [OPEN]: list([notice()]), [DONE]: list([]) });
    const release = holdAnswer(DONE);
    await renderPage(<NoticeListPage />, 'Meldungen');
    await screen.findByRole('table');

    await userEvent.selectOptions(screen.getByLabelText('Status'), 'Erledigt');

    expect(screen.queryByRole('table')).toBeNull();
    expect(screen.getByRole('status')).toHaveTextContent('Meldungen werden geladen …');
    release();
    expect(await screen.findByText('Es gibt noch keine erledigten Meldungen.')).toBeVisible();
  });

  it('blättert zur nächsten Seite', async () => {
    const requests = stubServer({ ...officeSession(), [OPEN]: list([notice()], 51) });
    await renderPage(<NoticeListPage />, 'Meldungen');

    await userEvent.click(await screen.findByRole('button', { name: 'Nächste Seite' }));

    await waitFor(() => {
      expect(requests.map(({ call }) => call)).toContain(
        'GET /api/office/notices?status=OPEN&page=1',
      );
    });
  });

  it.each([
    [
      503,
      'READ_NOT_LOGGED',
      'Die Meldungen konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
    ],
    [
      429,
      'USAGE_LIMIT_EXCEEDED',
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    ],
  ])('nennt einen Fehler (%i %s) und lädt auf Wunsch erneut', async (status, code, text) => {
    const answers: Record<string, StubAnswer> = {
      ...officeSession(),
      [OPEN]: { status, body: { status, code } },
    };
    stubServer(answers);
    await renderPage(<NoticeListPage />, 'Meldungen');
    expect(await screen.findByRole('alert')).toHaveTextContent(text);

    answers[OPEN] = list([notice()]);
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    expect(await screen.findByRole('table')).toBeVisible();
    expect(screen.queryByRole('alert')).toBeNull();
  });
});

describe('OfficeMenuLink', () => {
  it('zählt neue Meldungen und liest nach einer Änderung neu', async () => {
    const answers: Record<string, StubAnswer> = {
      ...officeSession(),
      'GET /api/office/notices/count': { status: 200, body: { newItems: 1234 } },
    };
    stubServer(answers);
    await renderPage(
      <>
        <h1>Start</h1>
        <OfficeMenuLink />
      </>,
      'Start',
    );
    expect(await screen.findByRole('link', { name: 'Meldungen (1.234)' })).toBeVisible();

    answers['GET /api/office/notices/count'] = { status: 200, body: { newItems: 0 } };
    window.dispatchEvent(new Event(NOTICES_CHANGED_EVENT));

    expect(await screen.findByRole('link', { name: 'Meldungen' })).toBeVisible();
  });
});
