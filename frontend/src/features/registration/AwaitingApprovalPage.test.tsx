/**
 * Tests of the hint for accounts waiting for approval (002 tasks.md T058; US4; FR-014;
 * contracts/ui.md: Routen).
 */
import { screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer } from '../../test/session';
import { AwaitingApprovalPage } from './AwaitingApprovalPage';

/** Session of a pending account. */
const PENDING = {
  'GET /api/auth/session': {
    status: 200,
    body: { step: 'AWAITING_APPROVAL', username: 'vp-abcdefgh', roles: ['TRUSTED_PERSON'] },
  },
};

describe('AwaitingApprovalPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('nennt die ausstehende Freigabe, die Benutzerkennung und die Zugangsverwaltung', async () => {
    stubServer(PENDING);

    await renderPage(<AwaitingApprovalPage />, 'Freigabe ausstehend');

    expect(screen.getByText(/wartet auf die Freigabe durch den Administrator/)).toBeVisible();
    expect(screen.getByText('vp-abcdefgh')).toBeVisible();
    expect(screen.getByRole('link', { name: 'Zugang verwalten' })).toHaveAttribute(
      'href',
      '/konto',
    );
  });

  it('fragt den Stand erneut ab, wenn der Tab wieder sichtbar wird', async () => {
    const requests = stubServer(PENDING);
    await renderPage(<AwaitingApprovalPage />, 'Freigabe ausstehend');
    const before = requests.filter((r) => r.call === 'GET /api/auth/session').length;

    document.dispatchEvent(new Event('visibilitychange'));

    await waitFor(() => {
      expect(requests.filter((r) => r.call === 'GET /api/auth/session').length).toBeGreaterThan(
        before,
      );
    });
  });
});
