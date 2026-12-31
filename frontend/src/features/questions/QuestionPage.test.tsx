/** Tests of the page of an own question (050 US1, US2, FR-011 to FR-016; contracts/ui.md). */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ANSWERED, ASKED, details, problem, QUESTION_ID, renderRoutes } from '../../test/questions';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { QuestionDetails } from './questionApi';
import { QuestionPage } from './QuestionPage';

/** Path of the question. */
const PATH = `/api/questions/${QUESTION_ID}`;

/** The answered question. */
const REPLIED = details({ status: 'ANSWERED' }, [ASKED, ANSWERED]);

/** Changeable answers of the server. */
let answers: Record<string, StubAnswer>;

/**
 * Opens the page and waits for the question.
 *
 * @param shown the question
 * @param more further answers
 * @returns the recorded requests
 */
async function open(
  shown: QuestionDetails,
  more: Readonly<Record<string, StubAnswer>> = {},
): Promise<StubRequest[]> {
  answers = { [`GET ${PATH}`]: { status: 200, body: shown }, ...more };
  const requests = stubServer(answers);
  renderRoutes({ '/fragen/:id': <QuestionPage /> }, `/fragen/${QUESTION_ID}`);
  await screen.findByRole('heading', {
    name: shown.question.subject ?? 'Betreff derzeit nicht lesbar',
  });
  return requests;
}

/**
 * Writes a message and sends it.
 *
 * @param text the message
 */
async function write(text: string): Promise<void> {
  await userEvent.type(screen.getByLabelText('Ihre Nachricht'), text);
  await userEvent.click(screen.getByRole('button', { name: 'Nachricht senden' }));
}

/** Closes the question and confirms. */
async function close(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Frage abschließen' }));
  await userEvent.click(
    within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Frage abschließen' }),
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('QuestionPage', () => {
  it('zeigt Mandat, Stand und den Verlauf mit Absender und Zeitpunkt', async () => {
    await open(REPLIED);

    expect(screen.getByText('beantwortet')).toBeVisible();
    expect(screen.getByText('10001')).toBeVisible();
    expect(screen.getByText('Sie, am 12.03.2026, 10:15')).toBeVisible();
    expect(screen.getByText(/Welche Frist gilt\?/).textContent).toBe(ASKED.text);
    expect(screen.getByText('Geschäftsstelle, am 13.03.2026, 09:00')).toBeVisible();
    expect(screen.getByText('Vier Tage.')).toBeVisible();
  });

  it('sagt, wenn Betreff oder Text nicht lesbar sind', async () => {
    await open(details({ subject: null, mandateNumber: null }, [{ ...ASKED, text: null }]));

    expect(screen.getByText('Text derzeit nicht lesbar')).toBeVisible();
    expect(screen.queryByText('Mandat')).toBeNull();
  });

  it('sendet eine Nachricht mit der Zahl der gesehenen Beiträge', async () => {
    const more = { ...ASKED, text: 'Danke, und bei Sturm?' };
    const requests = await open(REPLIED, {
      [`POST ${PATH}/entries`]: { status: 200, body: details({}, [ASKED, ANSWERED, more]) },
    });
    expect(screen.getByLabelText('Ihre Nachricht')).toHaveAccessibleDescription(
      /Geschäftsführer und Schreibkraft lesen diesen Text/,
    );
    await write('Danke, und bei Sturm?');

    expect(await screen.findByText('Ihre Nachricht ist gesendet.')).toBeVisible();
    expect(screen.getByText('Danke, und bei Sturm?')).toBeVisible();
    expect(screen.getByText('wartet auf Antwort')).toBeVisible();
    expect(screen.getByLabelText('Ihre Nachricht')).toHaveValue('');
    expect(requests.at(-1)?.body).toEqual({ text: 'Danke, und bei Sturm?', seenEntries: 2 });
  });

  it('schließt erst nach der Rückfrage ab', async () => {
    const requests = await open(REPLIED, {
      [`POST ${PATH}/completion`]: {
        status: 200,
        body: details({ status: 'CLOSED' }, [ASKED, ANSWERED]),
      },
    });
    await userEvent.click(screen.getByRole('button', { name: 'Frage abschließen' }));
    expect(screen.getByRole('alertdialog')).toHaveTextContent(
      'Danach kann niemand mehr etwas dazu schreiben. Für Weiteres stellen Sie eine neue Frage.',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(requests).toHaveLength(1);

    await close();

    expect(await screen.findByText('Die Frage ist abgeschlossen.')).toBeVisible();
    expect(screen.getByText('abgeschlossen')).toBeVisible();
    expect(screen.queryByLabelText('Ihre Nachricht')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Frage abschließen' })).toBeNull();
    expect(requests.at(-1)?.body).toEqual({ seenEntries: 2 });
  });

  it('lädt einen neuen Beitrag nach und behält die Eingabe', async () => {
    const requests = await open(details(), {
      [`POST ${PATH}/entries`]: problem(409, 'QUESTION_CHANGED'),
    });
    answers[`GET ${PATH}`] = { status: 200, body: REPLIED };
    await write('Noch etwas');

    expect(
      await screen.findByText(
        'Inzwischen gibt es einen neuen Beitrag. Bitte lesen Sie ihn zuerst.',
      ),
    ).toBeVisible();
    expect(await screen.findByText('Vier Tage.')).toBeVisible();
    expect(screen.getByLabelText('Ihre Nachricht')).toHaveValue('Noch etwas');

    answers[`POST ${PATH}/entries`] = { status: 200, body: REPLIED };
    await userEvent.click(screen.getByRole('button', { name: 'Nachricht senden' }));
    await waitFor(() => {
      expect(requests.at(-1)?.body).toEqual({ text: 'Noch etwas', seenEntries: 2 });
    });
  });

  it('behält die Eingabe zum Kopieren, wenn die Frage inzwischen abgeschlossen ist', async () => {
    await open(REPLIED, { [`POST ${PATH}/entries`]: problem(409, 'QUESTION_CLOSED') });
    answers[`GET ${PATH}`] = {
      status: 200,
      body: details({ status: 'CLOSED' }, [ASKED, ANSWERED]),
    };
    await write('Noch etwas');

    expect(await screen.findByText('Die Frage ist inzwischen abgeschlossen.')).toBeVisible();
    expect(await screen.findByText('abgeschlossen')).toBeVisible();
    expect(screen.getByLabelText('Ihre Nachricht')).toHaveValue('Noch etwas');
    expect(screen.queryByRole('button', { name: 'Frage abschließen' })).toBeNull();
  });

  it.each([
    [
      'TOO_MANY_ENTRIES',
      409,
      'Zu dieser Frage gibt es schon 50 Beiträge. Bitte stellen Sie eine neue Frage.',
    ],
    [
      'USAGE_LIMIT_EXCEEDED',
      429,
      'Zu viele Anfragen in kurzer Zeit. Bitte später erneut versuchen.',
    ],
    ['INTERNAL', 500, 'Das hat nicht geklappt. Bitte versuchen Sie es erneut.'],
  ])('nennt den Grund %s', async (code, status, text) => {
    await open(REPLIED, { [`POST ${PATH}/entries`]: problem(status, code) });
    await write('Noch etwas');

    expect(await screen.findByText(text)).toBeVisible();
    expect(screen.getByLabelText('Ihre Nachricht')).toHaveValue('Noch etwas');
  });

  it('nennt auch beim Abschließen den Grund und lädt neu', async () => {
    await open(details(), { [`POST ${PATH}/completion`]: problem(409, 'QUESTION_CHANGED') });
    answers[`GET ${PATH}`] = { status: 200, body: REPLIED };
    await close();

    expect(
      await screen.findByText(
        'Inzwischen gibt es einen neuen Beitrag. Bitte lesen Sie ihn zuerst.',
      ),
    ).toBeVisible();
    expect(await screen.findByText('Vier Tage.')).toBeVisible();
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it('sagt, wenn es die Frage nicht gibt', async () => {
    stubServer({});
    renderRoutes({ '/fragen/:id': <QuestionPage /> }, '/fragen/unbekannt');

    expect(await screen.findByRole('alert')).toHaveTextContent('Diese Frage gibt es nicht.');
    expect(screen.queryByLabelText('Ihre Nachricht')).toBeNull();
  });
});
