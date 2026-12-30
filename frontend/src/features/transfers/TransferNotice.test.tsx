/** Tests of the notice above the mandate list (049 FR-006, contracts/ui.md: „Mandatsliste“). */
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { TransferNotice } from './TransferNotice';

/**
 * Shows the notice.
 *
 * @param answer the answer to the number
 * @returns the recorded requests
 */
function show(answer: StubAnswer): StubRequest[] {
  const requests = stubServer({ 'GET /api/mandates/transfers/count': answer });
  render(
    <MemoryRouter>
      <TransferNotice />
    </MemoryRouter>,
  );
  return requests;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('TransferNotice', () => {
  it.each([
    [1, 'Ihnen wird die Übergabe von Mandaten angeboten.'],
    [2, 'Es warten 2 Übergaben auf Ihre Entscheidung.'],
  ])('nennt %i wartende Angebote mit dem Weg dorthin', async (incoming, text) => {
    show({ status: 200, body: { incoming } });

    expect(await screen.findByText(text)).toBeVisible();
    expect(screen.getByRole('link', { name: 'Übergaben ansehen' })).toHaveAttribute(
      'href',
      '/mandate/uebergaben',
    );
  });

  it('zeigt ohne Angebote nichts', async () => {
    const requests = show({ status: 200, body: { incoming: 0 } });

    await waitFor(() => {
      expect(requests).toHaveLength(1);
    });
    expect(document.body).toHaveTextContent('');
  });

  it('sagt, wenn sich die Zahl nicht laden lässt', async () => {
    show({ status: 503, body: { status: 503, code: 'RESTORE_IN_PROGRESS' } });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ob Ihnen Mandate angeboten werden, konnte nicht geladen werden.',
    );
  });
});
