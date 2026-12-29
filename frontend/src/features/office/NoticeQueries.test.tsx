/** Tests of the queries on a notice (046 US3, FR-020, FR-023; contracts/ui.md: „Rückfragen“). */
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { details, NOTICE_ID, officeSession } from '../../test/officeNotices';
import { renderNotice } from '../../test/renderNotice';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { OfficeNoticeDetails } from './officeApi';

/** The request for the notice. */
const NOTICE = `GET /api/office/notices/${NOTICE_ID}`;

/** The request that sends a query. */
const ASK = `POST /api/office/notices/${NOTICE_ID}/queries`;

/** Label of the field. */
const FIELD = 'Rückfrage an die Vertrauensperson';

/** Progress of a seen notice. */
const PROGRESS = { status: 'SEEN', query: null, seen: null, done: null } as const;

/** An open query. */
const QUESTION: OfficeNoticeDetails['queries'][number] = {
  question: 'Stimmt die Summe?\nBitte prüfen.',
  askedBy: 'gf.a',
  askedAt: '2026-11-29T10:00:00Z',
  status: 'OPEN',
  answer: null,
  answeredAt: null,
};

/** Changeable answers of the server. */
let answers: Record<string, StubAnswer>;

/**
 * Opens the notice.
 *
 * @param body the notice
 * @returns the recorded requests
 */
async function open(body: OfficeNoticeDetails): Promise<StubRequest[]> {
  answers = { ...officeSession(), [NOTICE]: { status: 200, body } };
  const requests = stubServer(answers);
  await renderNotice(NOTICE_ID);
  await screen.findByRole('heading', { name: 'Rückfragen' });
  return requests;
}

/**
 * Types a text and sends it.
 *
 * @param text the text
 */
async function send(text: string): Promise<void> {
  await userEvent.type(screen.getByLabelText(FIELD), text);
  await userEvent.click(screen.getByRole('button', { name: 'Rückfrage senden' }));
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('NoticeQueries', () => {
  it('sendet eine Rückfrage und zeigt sie danach als offen, ohne Feld', async () => {
    const requests = await open(details({ progress: PROGRESS }));
    expect(screen.getByText('Es gibt keine Rückfragen.')).toBeVisible();
    expect(screen.getByLabelText(FIELD)).toHaveAccessibleDescription(
      'Die zuständige Vertrauensperson liest diesen Text. 0 von 2.000 Zeichen',
    );
    answers[ASK] = { status: 200, body: { ...PROGRESS, query: 'OPEN' } };
    answers[NOTICE] = {
      status: 200,
      body: details({ progress: { ...PROGRESS, query: 'OPEN' } }, { queries: [QUESTION] }),
    };

    await send(' Stimmt die Summe? ');

    expect(await screen.findByText('Die Rückfrage ist gesendet.')).toBeVisible();
    expect(await screen.findByText('Rückfrage vom 29.11.2026, 11:00 von gf.a')).toBeVisible();
    expect(screen.getByText('noch offen')).toBeVisible();
    expect(screen.queryByLabelText(FIELD)).toBeNull();
    expect(
      screen.getByText('Die offene Rückfrage wird dabei ohne Antwort geschlossen.'),
    ).toBeVisible();
    expect(requests.find(({ call }) => call === ASK)?.body).toEqual({ text: 'Stimmt die Summe?' });
  });

  it('zeigt Antworten und geschlossene Rückfragen', async () => {
    await open(
      details(
        { progress: { ...PROGRESS, query: 'ANSWERED' } },
        {
          queries: [
            {
              ...QUESTION,
              askedBy: null,
              status: 'ANSWERED',
              answer: 'Ja.',
              answeredAt: '2026-11-30T10:00:00Z',
            },
            { ...QUESTION, askedAt: '2026-11-28T10:00:00Z', status: 'CLOSED' },
          ],
        },
      ),
    );

    expect(screen.getByText('Rückfrage vom 29.11.2026, 11:00')).toBeVisible();
    expect(screen.getByText('Antwort der Vertrauensperson vom 30.11.2026, 11:00')).toBeVisible();
    expect(screen.getByText('Ja.')).toBeVisible();
    expect(screen.getByText('ohne Antwort geschlossen')).toBeVisible();
    expect(screen.getByLabelText(FIELD)).toBeVisible();
  });

  it('sendet keinen leeren und keinen zu langen Text', async () => {
    const requests = await open(details({ progress: PROGRESS }));
    await userEvent.click(screen.getByRole('button', { name: 'Rückfrage senden' }));
    const field = screen.getByLabelText(FIELD);
    expect(screen.getByRole('alert')).toHaveTextContent('Bitte einen Text eintragen.');
    expect(field).toHaveFocus();
    expect(field).toBeInvalid();

    await userEvent.click(field);
    await userEvent.paste('ä'.repeat(2001));
    expect(screen.getByText('2.001 von 2.000 Zeichen')).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Rückfrage senden' }));

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Der Text darf höchstens 2.000 Zeichen lang sein.',
    );
    expect(requests.map(({ call }) => call)).not.toContain(ASK);
  });

  it('behält den Text, wenn der Server ihn ablehnt', async () => {
    await open(details({ progress: PROGRESS }));
    answers[ASK] = {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [{ field: 'text', code: 'INVALID_CHARACTERS' }],
      },
    };

    await send('Frage');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Der Text enthält unzulässige Zeichen.',
    );
    expect(screen.getByLabelText(FIELD)).toHaveValue('Frage');
  });

  it.each([
    [
      'QUERY_OPEN',
      'Zu dieser Meldung ist schon eine Rückfrage offen. Bitte die Seite neu laden.',
      1,
    ],
    ['NOTICE_DONE', 'Die Meldung ist inzwischen erledigt. Bitte die Seite neu laden.', 1],
    [
      'TOO_MANY_QUERIES',
      'Zu dieser Meldung gibt es bereits 20 Rückfragen. Weitere sind nicht möglich.',
      1,
    ],
    ['MANDATE_NOT_AVAILABLE', 'Das Mandat ist nicht mehr verfügbar.', 1],
    ['NOTICE_UNREAD', 'Es gibt eine neue Antwort. Bitte lesen Sie sie zuerst.', 2],
  ])('erklärt den Konflikt %s und behält den Text', async (code, text, reads) => {
    const requests = await open(details({ progress: PROGRESS }));
    answers[ASK] = { status: 409, body: { status: 409, code } };

    await send('Frage');

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    await waitFor(() => {
      expect(requests.filter(({ call }) => call === NOTICE)).toHaveLength(reads);
    });
    expect(screen.getByLabelText(FIELD)).toHaveValue('Frage');
  });
});
