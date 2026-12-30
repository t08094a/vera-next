/** Tests of the form „Frage an die Geschäftsstelle“ (050 FR-001 to FR-005, FR-016; contracts/ui.md). */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { LIST, listLine, listPage } from '../../test/mandateList';
import { details, problem, QUESTION_ID, renderRoutes } from '../../test/questions';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { QuestionFormPage } from './QuestionFormPage';
import { QuestionPage } from './QuestionPage';

/** The request of the form. */
const ASK = 'POST /api/questions';

/**
 * Shows the form.
 *
 * @param answers the answers of the server
 * @returns router and recorded requests
 */
function show(answers: Readonly<Record<string, StubAnswer>> = {}): {
  router: ReturnType<typeof renderRoutes>;
  requests: StubRequest[];
} {
  const requests = stubServer({
    [ASK]: { status: 201, body: details() },
    [`GET /api/questions/${QUESTION_ID}`]: { status: 200, body: details() },
    ...answers,
  });
  const router = renderRoutes(
    { '/fragen/neu': <QuestionFormPage />, '/fragen/:id': <QuestionPage /> },
    '/fragen/neu',
  );
  return { router, requests };
}

/**
 * The bodies of the sent questions.
 *
 * @param requests the recorded requests
 * @returns the bodies
 */
function sent(requests: readonly StubRequest[]): unknown[] {
  return requests.filter(({ call }) => call === ASK).map(({ body }) => body);
}

/**
 * Fills in subject and text.
 *
 * @param subject the subject
 * @param text the text
 */
async function fill(subject: string, text: string): Promise<void> {
  await userEvent.type(screen.getByLabelText('Betreff'), subject);
  await userEvent.type(screen.getByLabelText('Frage'), text);
}

/** Sends the form. */
async function send(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Frage senden' }));
}

/** Says that the question concerns a mandate. */
async function concernsMandate(): Promise<void> {
  await userEvent.click(screen.getByRole('checkbox', { name: 'Die Frage betrifft ein Mandat' }));
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('QuestionFormPage', () => {
  it('sendet die Frage und bestätigt den Eingang auf ihrer Seite', async () => {
    const { router, requests } = show();
    await fill(' Hagelschaden melden ', 'Welche Frist gilt?');
    await send();

    expect(
      await screen.findByText('Ihre Frage ist bei der Geschäftsstelle eingegangen.'),
    ).toBeVisible();
    expect(router.state.location.pathname).toBe(`/fragen/${QUESTION_ID}`);
    expect(sent(requests)).toEqual([
      { subject: 'Hagelschaden melden', text: 'Welche Frist gilt?', mandateId: null },
    ]);
  });

  it('sagt, wer den Text liest, und zählt die Zeichen', async () => {
    show();
    await userEvent.type(screen.getByLabelText('Frage'), 'Vier');

    expect(screen.getByLabelText('Frage')).toHaveAccessibleDescription(
      /Geschäftsführer und Schreibkraft lesen diesen Text\. Bitte nennen Sie Angaben zu Mitgliedern nur, wenn sie nötig sind\./,
    );
    expect(screen.getByText('4 von 2.000 Zeichen')).toBeVisible();
  });

  it('nennt alle fehlenden Angaben und führt zum ersten Feld', async () => {
    const { requests } = show({ [LIST]: listPage([listLine(10001)]) });
    await concernsMandate();
    await send();

    expect(screen.getByText('Bitte einen Betreff eintragen.')).toBeVisible();
    expect(screen.getByText('Bitte ein Mandat wählen.')).toBeVisible();
    expect(screen.getByText('Bitte einen Text eintragen.')).toBeVisible();
    expect(screen.getByLabelText('Betreff')).toHaveFocus();
    expect(sent(requests)).toEqual([]);
  });

  it.each(['ab', 'x'.repeat(121)])('weist einen Betreff mit falscher Länge ab', async (subject) => {
    const { requests } = show();
    await fill(subject, 'Text');
    await send();

    expect(screen.getByLabelText('Betreff')).toHaveAccessibleDescription(
      'Der Betreff muss 3 bis 120 Zeichen lang sein.',
    );
    expect(sent(requests)).toEqual([]);
  });

  it('führt ohne Text zum Textfeld', async () => {
    show();
    await userEvent.type(screen.getByLabelText('Betreff'), 'Frage');
    await send();

    expect(screen.getByLabelText('Frage')).toHaveFocus();
  });

  it('sendet das gewählte Mandat mit', async () => {
    const { requests } = show({ [LIST]: listPage([listLine(10001), listLine(10002)]) });
    await concernsMandate();
    await userEvent.selectOptions(
      await screen.findByLabelText('Mandat'),
      '10002, Versicherungsnehmer 10002',
    );
    await fill('Frage', 'Text');
    await send();

    await waitFor(() => {
      expect(sent(requests)).toEqual([{ subject: 'Frage', text: 'Text', mandateId: 'id-10002' }]);
    });
  });

  it('sendet kein Mandat, wenn die Frage doch keines betrifft', async () => {
    const { requests } = show({ [LIST]: listPage([listLine(10001)]) });
    await concernsMandate();
    await userEvent.selectOptions(await screen.findByLabelText('Mandat'), 'id-10001');
    await concernsMandate();
    await fill('Frage', 'Text');
    await send();

    await waitFor(() => {
      expect(sent(requests)).toEqual([{ subject: 'Frage', text: 'Text', mandateId: null }]);
    });
  });

  it.each([
    ['subject', 'INVALID_CHARACTERS', 'Betreff', 'Der Betreff enthält unzulässige Zeichen.'],
    ['text', 'INVALID_CHARACTERS', 'Frage', 'Der Text enthält unzulässige Zeichen.'],
    [
      'mandateId',
      'NOT_ALLOWED',
      'Mandat',
      'Zu diesem Mandat können Sie keine Frage stellen. Möglich sind eigene Mandate mit mindestens einer abgeschlossenen Version.',
    ],
  ])('zeigt eine Abweisung des Servers am Feld %s', async (field, code, label, text) => {
    show({
      [ASK]: problem(422, 'VALIDATION_FAILED', [{ field, code }]),
      [LIST]: listPage([listLine(10001)]),
    });
    await concernsMandate();
    await userEvent.selectOptions(await screen.findByLabelText('Mandat'), 'id-10001');
    await fill('Frage', 'Text');
    await send();

    expect(await screen.findByText(text)).toBeVisible();
    expect(screen.getByLabelText(label)).toHaveAccessibleDescription(new RegExp(text.slice(0, 20)));
    expect(screen.getByLabelText(label)).toHaveFocus();
    expect(screen.getByLabelText('Frage')).toHaveValue('Text');
  });

  it.each([
    [
      problem(429, 'USAGE_LIMIT_EXCEEDED'),
      'Zu viele Anfragen in kurzer Zeit. Bitte später erneut versuchen.',
    ],
    [problem(500, 'INTERNAL'), 'Das hat nicht geklappt. Bitte versuchen Sie es erneut.'],
  ])('nennt einen anderen Fehler und behält die Eingaben', async (answer, text) => {
    show({ [ASK]: answer });
    await fill('Frage', 'Text');
    await send();

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(screen.getByLabelText('Betreff')).toHaveValue('Frage');
    expect(screen.getByRole('button', { name: 'Frage senden' })).toBeEnabled();
  });
});
