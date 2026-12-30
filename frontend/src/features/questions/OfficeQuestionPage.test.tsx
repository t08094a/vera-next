/** Tests of the page of a question for the office (050 US1, US2, FR-007, FR-008; contracts/ui.md). */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { officeSession } from '../../test/officeNotices';
import { ANSWERED, ASKED, officeDetails, problem, QUESTION_ID } from '../../test/questions';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { OfficeQuestionPage } from './OfficeQuestionPage';
import { QUESTIONS_CHANGED_EVENT, type OfficeQuestionDetails } from './questionApi';

/** Path of the question. */
const PATH = `/api/office/questions/${QUESTION_ID}`;

/** The answer with the account that wrote it. */
const BY_MANAGER = { ...ANSWERED, writtenBy: 'gf.a' };

/** The answered question. */
const REPLIED = officeDetails({ status: 'ANSWERED' }, [ASKED, BY_MANAGER]);

/**
 * Opens the page and waits for the question.
 *
 * @param shown the question
 * @param role the role of the account
 * @param more further answers
 * @returns the recorded requests
 */
async function open(
  shown: OfficeQuestionDetails,
  role: 'OFFICE_MANAGER' | 'OFFICE_CLERK' = 'OFFICE_MANAGER',
  more: Readonly<Record<string, StubAnswer>> = {},
): Promise<StubRequest[]> {
  const requests = stubServer({
    ...officeSession(role),
    [`GET ${PATH}`]: { status: 200, body: shown },
    ...more,
  });
  render(
    <MemoryRouter initialEntries={[`/geschaeftsstelle/fragen/${QUESTION_ID}`]}>
      <SessionProvider>
        <Routes>
          <Route path="/geschaeftsstelle/fragen/:id" element={<OfficeQuestionPage />} />
        </Routes>
      </SessionProvider>
    </MemoryRouter>,
  );
  await screen.findByRole('heading', { name: 'Hagelschaden melden' });
  return requests;
}

/** Sends an answer. */
async function answer(): Promise<void> {
  await userEvent.type(await screen.findByLabelText('Antwort'), 'Vier Tage.');
  await userEvent.click(screen.getByRole('button', { name: 'Antwort senden' }));
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('OfficeQuestionPage', () => {
  it('zeigt Vertrauensperson, Telefon und wer geantwortet hat', async () => {
    await open(REPLIED);

    expect(screen.getByText('Verena Vertrauen')).toBeVisible();
    expect(screen.getByText('0999 123')).toBeVisible();
    expect(screen.getByText('Vertrauensperson, am 12.03.2026, 10:15')).toBeVisible();
    expect(screen.getByText('Geschäftsstelle (gf.a), am 13.03.2026, 09:00')).toBeVisible();
  });

  it('sendet die Antwort und lässt das Menü neu zählen', async () => {
    const changed = vi.fn();
    window.addEventListener(QUESTIONS_CHANGED_EVENT, changed);
    const requests = await open(officeDetails(), 'OFFICE_MANAGER', {
      [`POST ${PATH}/entries`]: { status: 200, body: REPLIED },
    });
    expect(await screen.findByLabelText('Antwort')).toHaveAccessibleDescription(
      /Die Vertrauensperson und alle in der Geschäftsstelle lesen diesen Text\. Bitte nennen Sie Angaben zu Mitgliedern nur, wenn sie nötig sind\./,
    );
    expect(screen.queryByRole('button', { name: 'Frage abschließen' })).toBeNull();
    await answer();

    expect(await screen.findByText('Die Antwort ist gesendet.')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Frage abschließen' })).toBeVisible();
    expect(requests.at(-1)?.body).toEqual({ text: 'Vier Tage.', seenEntries: 1 });
    expect(changed).toHaveBeenCalledOnce();
    window.removeEventListener(QUESTIONS_CHANGED_EVENT, changed);
  });

  it('schließt nach einer Antwort ab', async () => {
    await open(REPLIED, 'OFFICE_MANAGER', {
      [`POST ${PATH}/completion`]: {
        status: 200,
        body: officeDetails({ status: 'CLOSED' }, [ASKED, BY_MANAGER]),
      },
    });
    await userEvent.click(await screen.findByRole('button', { name: 'Frage abschließen' }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Frage abschließen' }),
    );

    expect(await screen.findByText('Die Frage ist abgeschlossen.')).toBeVisible();
    expect(screen.queryByLabelText('Antwort')).toBeNull();
  });

  it('lässt auch die Schreibkraft antworten und abschließen', async () => {
    await open(REPLIED, 'OFFICE_CLERK');

    expect(screen.getByText('Vier Tage.')).toBeVisible();
    expect(screen.getByLabelText('Antwort')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Frage abschließen' })).toBeVisible();
  });

  it('verweist bei 50 Beiträgen nicht auf eine neue Frage', async () => {
    await open(REPLIED, 'OFFICE_MANAGER', {
      [`POST ${PATH}/entries`]: problem(409, 'TOO_MANY_ENTRIES'),
    });
    await answer();

    expect(
      await screen.findByText(
        'Zu dieser Frage gibt es schon 50 Beiträge. Weitere sind nicht möglich.',
      ),
    ).toBeVisible();
  });
});
