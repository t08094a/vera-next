/** Tests of the page „Meine Fragen“ (050 FR-004, FR-014; contracts/ui.md). */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { problem, question, QUESTION_ID, questionList, renderRoutes } from '../../test/questions';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { QuestionListPage } from './QuestionListPage';

/** The first page of the list. */
const LIST = 'GET /api/questions?page=0';

/**
 * Shows the page.
 *
 * @param answers the answers of the server
 * @returns the recorded requests
 */
function show(answers: Readonly<Record<string, StubAnswer>>): StubRequest[] {
  const requests = stubServer(answers);
  renderRoutes({ '/fragen': <QuestionListPage /> }, '/fragen');
  return requests;
}

/**
 * The texts of a row.
 *
 * @param row the row
 * @returns the text of each cell
 */
function cells(row: HTMLElement | undefined): (string | null)[] {
  return row === undefined
    ? []
    : within(row)
        .getAllByRole('cell')
        .map((cell) => cell.textContent);
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('QuestionListPage', () => {
  it('zeigt Betreff, Mandat, letzte Änderung und Stand, bei Neuem ein Zeichen', async () => {
    show({
      [LIST]: questionList([
        question({ status: 'ANSWERED', unread: true, changedAt: '2026-03-13T08:00:00Z' }),
        question({ id: 'b', subject: null, mandateNumber: null, status: 'CLOSED' }),
        question({ id: 'c', subject: 'Offen' }),
      ]),
    });

    const [, first, second, third] = await screen.findAllByRole('row');
    expect(cells(first)).toEqual([
      'Hagelschaden melden neu',
      '10001',
      '13.03.2026, 09:00',
      'beantwortet',
    ]);
    expect(cells(second)).toEqual([
      'Betreff derzeit nicht lesbar',
      '–',
      '12.03.2026, 10:15',
      'abgeschlossen',
    ]);
    expect(cells(third)).toEqual(['Offen', '10001', '12.03.2026, 10:15', 'wartet auf Antwort']);
    expect(screen.getByRole('link', { name: 'Hagelschaden melden' })).toHaveAttribute(
      'href',
      `/fragen/${QUESTION_ID}`,
    );
  });

  it('führt zum Formular und sagt, wenn es keine Fragen gibt', async () => {
    show({ [LIST]: questionList([]) });

    expect(await screen.findByText('Sie haben noch keine Frage gestellt.')).toBeVisible();
    expect(screen.getByRole('link', { name: 'Frage stellen' })).toHaveAttribute(
      'href',
      '/fragen/neu',
    );
  });

  it('blättert in langen Listen', async () => {
    show({
      [LIST]: questionList([question()], { totalItems: 51 }),
      'GET /api/questions?page=1': questionList([question({ id: 'z', subject: 'Letzte Frage' })], {
        page: 1,
        totalItems: 51,
      }),
    });

    await userEvent.click(await screen.findByRole('button', { name: 'Nächste Seite' }));

    expect(await screen.findByRole('link', { name: 'Letzte Frage' })).toBeVisible();
    expect(screen.getByText('Seite 2 von 2')).toBeVisible();
  });

  it.each([
    [problem(500, 'INTERNAL'), 'Die Fragen konnten nicht geladen werden.'],
    [
      problem(429, 'USAGE_LIMIT_EXCEEDED'),
      'Zu viele Anfragen in kurzer Zeit. Bitte später erneut versuchen.',
    ],
  ])('nennt einen Fehler und lädt auf Wunsch erneut', async (answer, text) => {
    const answers: Record<string, StubAnswer> = { [LIST]: answer };
    show(answers);
    expect(await screen.findByRole('alert')).toHaveTextContent(text);

    answers[LIST] = questionList([question()]);
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    expect(await screen.findByRole('table')).toBeVisible();
    expect(screen.queryByRole('alert')).toBeNull();
  });
});
