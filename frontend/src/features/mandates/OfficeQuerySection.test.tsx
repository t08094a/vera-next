/** Tests of the queries on the mandate page (046 US3, FR-021, FR-022; contracts/ui.md). */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { MandateQuery } from './officeQueryApi';
import { OfficeQuerySection } from './OfficeQuerySection';

/** The request for the queries. */
const LIST = 'GET /api/mandates/m-1/queries';

/** The request with the answer. */
const ANSWER = 'POST /api/mandates/m-1/queries/q-1/answer';

/** Label of the field. */
const FIELD = 'Ihre Antwort';

/** An open query. */
const OPEN: MandateQuery = {
  id: 'q-1',
  question: 'Stimmt die Summe?',
  askedAt: '2026-11-29T10:00:00Z',
  status: 'OPEN',
  answer: null,
  answeredAt: null,
};

/** The same query with its answer. */
const ANSWERED: MandateQuery = {
  ...OPEN,
  status: 'ANSWERED',
  answer: 'Ja.',
  answeredAt: '2026-11-30T10:00:00Z',
};

/** Changeable answers of the server. */
let answers: Record<string, StubAnswer>;

/**
 * Renders the section.
 *
 * @param queries the queries of the mandate
 * @returns the recorded requests
 */
function show(...queries: MandateQuery[]): StubRequest[] {
  answers = { [LIST]: { status: 200, body: { queries } } };
  const requests = stubServer(answers);
  render(<OfficeQuerySection mandateId="m-1" />);
  return requests;
}

/**
 * Types an answer and sends it.
 *
 * @param text the text
 */
async function reply(text: string): Promise<void> {
  await userEvent.type(await screen.findByLabelText(FIELD), text);
  await userEvent.click(screen.getByRole('button', { name: 'Antwort senden' }));
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('OfficeQuerySection', () => {
  it('sendet die Antwort und zeigt sie ohne Feld', async () => {
    const requests = show(OPEN);
    expect(
      await screen.findByRole('region', { name: 'Rückfragen der Geschäftsstelle' }),
    ).toHaveTextContent('Rückfrage vom 29.11.2026, 11:00Stimmt die Summe?');
    answers[ANSWER] = { status: 200, body: { queries: [ANSWERED] } };

    await reply('Ja.');

    expect(await screen.findByText('Die Antwort ist gesendet.')).toBeVisible();
    expect(screen.getByText('Antwort vom 30.11.2026, 11:00')).toBeVisible();
    expect(screen.queryByLabelText(FIELD)).toBeNull();
    expect(requests.find(({ call }) => call === ANSWER)?.body).toEqual({ text: 'Ja.' });
  });

  it('zeigt eine Rückfrage, die ohne Antwort geschlossen wurde', async () => {
    show({ ...OPEN, status: 'CLOSED' });

    expect(await screen.findByText('ohne Antwort geschlossen')).toBeVisible();
    expect(screen.queryByLabelText(FIELD)).toBeNull();
  });

  it('lädt neu, wenn die Rückfrage inzwischen geschlossen ist', async () => {
    show(OPEN);
    await screen.findByLabelText(FIELD);
    answers[ANSWER] = { status: 409, body: { status: 409, code: 'QUERY_NOT_OPEN' } };
    answers[LIST] = { status: 200, body: { queries: [{ ...OPEN, status: 'CLOSED' }] } };

    await reply('Ja.');

    expect(await screen.findByText('Die Rückfrage ist inzwischen geschlossen.')).toBeVisible();
    await waitFor(() => {
      expect(screen.queryByLabelText(FIELD)).toBeNull();
    });
  });

  it.each([
    [
      500,
      'INTERNAL_ERROR',
      'Die Antwort konnte nicht gesendet werden. Bitte versuchen Sie es erneut.',
    ],
    [
      429,
      'USAGE_LIMIT_EXCEEDED',
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    ],
  ])('behält den Text nach einem Fehler (%i)', async (status, code, text) => {
    show(OPEN);
    await screen.findByLabelText(FIELD);
    answers[ANSWER] = { status, body: { status, code } };

    await reply('Ja.');

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(screen.getByLabelText(FIELD)).toHaveValue('Ja.');
  });

  it('meldet, wenn die Rückfragen nicht geladen werden konnten', async () => {
    answers = { [LIST]: { status: 503, body: { status: 503, code: 'READ_NOT_LOGGED' } } };
    stubServer(answers);
    render(<OfficeQuerySection mandateId="m-1" />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Rückfragen der Geschäftsstelle konnten nicht geladen werden.',
    );
  });
});
