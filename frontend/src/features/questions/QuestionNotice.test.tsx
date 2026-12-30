/** Tests of the notice above the mandate list (050 FR-014, contracts/ui.md: „Wege zur Frage“). */
import { screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { problem, renderRoutes } from '../../test/questions';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { QuestionNotice } from './QuestionNotice';

/**
 * Shows the notice.
 *
 * @param answer the answer to the number
 * @returns the recorded requests
 */
function show(answer: StubAnswer): StubRequest[] {
  const requests = stubServer({ 'GET /api/questions/count': answer });
  renderRoutes({ '/mandate': <QuestionNotice /> }, '/mandate');
  return requests;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('QuestionNotice', () => {
  it.each([
    [1, 'Die Geschäftsstelle hat Ihre Frage beantwortet oder abgeschlossen.'],
    [2, 'Zu 2 Ihrer Fragen gibt es Neues von der Geschäftsstelle.'],
  ])('nennt Neues zu %i Fragen mit dem Weg dorthin', async (unread, text) => {
    show({ status: 200, body: { unread } });

    expect(await screen.findByText(text)).toBeVisible();
    expect(screen.getByRole('link', { name: 'Fragen ansehen' })).toHaveAttribute('href', '/fragen');
  });

  it('zeigt ohne Neues nichts', async () => {
    const requests = show({ status: 200, body: { unread: 0 } });

    await waitFor(() => {
      expect(requests).toHaveLength(1);
    });
    expect(document.body).toHaveTextContent('');
  });

  it('sagt, wenn sich die Zahl nicht laden lässt', async () => {
    show(problem(503, 'RESTORE_IN_PROGRESS'));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ob es Antworten auf Ihre Fragen gibt, konnte nicht geladen werden.',
    );
  });
});
