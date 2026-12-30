/** Tests of the questions as the office sees them (050 FR-006, FR-007; contracts/ui.md). */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  officeQuestion,
  problem,
  QUESTION_ID,
  questionList,
  renderRoutes,
} from '../../test/questions';
import { stubServer, type StubAnswer } from '../../test/session';
import { OfficeQuestionListPage } from './OfficeQuestionListPage';

/**
 * The request for a list.
 *
 * @param status the state
 * @param page the page
 * @returns method and path
 */
function list(status: string, page = 0): string {
  return `GET /api/office/questions?status=${status}&page=${String(page)}`;
}

/**
 * Shows the page.
 *
 * @param answers the answers of the server
 */
function show(answers: Readonly<Record<string, StubAnswer>>): void {
  stubServer(answers);
  renderRoutes(
    { '/geschaeftsstelle/fragen': <OfficeQuestionListPage /> },
    '/geschaeftsstelle/fragen',
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('OfficeQuestionListPage', () => {
  it('zeigt die wartenden Fragen mit Vertrauensperson, Mandat und Zeitpunkt', async () => {
    show({
      [list('WAITING')]: questionList([
        officeQuestion(),
        officeQuestion({ id: 'b', subject: null, mandateNumber: null }),
      ]),
    });

    const rows = await screen.findAllByRole('row');
    const texts = rows.slice(1).map((row) =>
      within(row)
        .getAllByRole('cell')
        .map((cell) => cell.textContent),
    );
    expect(texts).toEqual([
      ['Hagelschaden melden', 'Verena Vertrauen', '10001', '12.03.2026, 10:15'],
      ['Betreff derzeit nicht lesbar', 'Verena Vertrauen', '–', '12.03.2026, 10:15'],
    ]);
    expect(screen.getByRole('link', { name: 'Hagelschaden melden' })).toHaveAttribute(
      'href',
      `/geschaeftsstelle/fragen/${QUESTION_ID}`,
    );
  });

  it('wechselt den Stand und beginnt wieder auf der ersten Seite', async () => {
    show({
      [list('WAITING')]: questionList([officeQuestion()], { totalItems: 51 }),
      [list('WAITING', 1)]: questionList([officeQuestion({ subject: 'Zweite Seite' })], {
        page: 1,
        totalItems: 51,
      }),
      [list('ANSWERED')]: questionList([]),
      [list('CLOSED')]: questionList([]),
    });
    await userEvent.click(await screen.findByRole('button', { name: 'Nächste Seite' }));
    expect(await screen.findByRole('link', { name: 'Zweite Seite' })).toBeVisible();

    await userEvent.selectOptions(screen.getByLabelText('Stand'), 'Beantwortet');
    expect(await screen.findByText('Es gibt keine beantworteten Fragen.')).toBeVisible();
    expect(screen.queryByRole('table')).toBeNull();

    await userEvent.selectOptions(screen.getByLabelText('Stand'), 'Abgeschlossen');
    expect(await screen.findByText('Es gibt keine abgeschlossenen Fragen.')).toBeVisible();
  });

  it('sagt, wenn keine Frage wartet', async () => {
    show({ [list('WAITING')]: questionList([]) });

    expect(await screen.findByText('Es wartet keine Frage auf eine Antwort.')).toBeVisible();
  });

  it('nennt einen Fehler', async () => {
    show({ [list('WAITING')]: problem(503, 'UNAVAILABLE') });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Fragen konnten nicht geladen werden.',
    );
  });
});
