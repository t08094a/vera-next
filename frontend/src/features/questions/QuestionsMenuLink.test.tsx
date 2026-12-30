/** Tests of the menu item „Fragen“ of the office (050 FR-009, contracts/ui.md). */
import { act, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderRoutes } from '../../test/questions';
import { stubServer, type StubAnswer } from '../../test/session';
import { QUESTIONS_CHANGED_EVENT } from './questionApi';
import { QuestionsMenuLink } from './QuestionsMenuLink';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('QuestionsMenuLink', () => {
  it('nennt die Zahl der wartenden Fragen und zählt nach einer Antwort neu', async () => {
    const count = 'GET /api/office/questions/count';
    const answers: Record<string, StubAnswer> = { [count]: { status: 200, body: { waiting: 3 } } };
    const requests = stubServer(answers);
    renderRoutes({ '/': <QuestionsMenuLink /> }, '/');
    expect(await screen.findByRole('link', { name: 'Fragen (3)' })).toHaveAttribute(
      'href',
      '/geschaeftsstelle/fragen',
    );

    answers[count] = { status: 200, body: { waiting: 0 } };
    act(() => {
      window.dispatchEvent(new Event(QUESTIONS_CHANGED_EVENT));
    });

    expect(await screen.findByRole('link', { name: 'Fragen' })).toBeVisible();
    await waitFor(() => {
      expect(requests).toHaveLength(2);
    });
  });
});
