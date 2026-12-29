/** Tests of the notice of open queries above the mandate list (046 FR-021; contracts/ui.md). */
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer, type StubAnswer } from '../../test/session';
import { OfficeQueryNotice } from './OfficeQueryNotice';

/** The request for the open queries. */
const CALL = 'GET /api/mandates/queries';

/**
 * Renders the notice.
 *
 * @param answer the answer of the server
 */
function show(answer: StubAnswer): void {
  stubServer({ [CALL]: answer });
  render(
    <MemoryRouter>
      <h1>Meine Mandate</h1>
      <OfficeQueryNotice />
    </MemoryRouter>,
  );
}

/**
 * An answer with mandates.
 *
 * @param numbers the mandate numbers
 * @returns the answer
 */
function mandates(...numbers: number[]): StubAnswer {
  return {
    status: 200,
    body: {
      mandates: numbers.map((number) => ({
        mandateId: `id-${String(number)}`,
        mandateNumber: number,
        policyholderName: 'Erika Beispiel',
        askedAt: '2026-11-29T10:00:00Z',
      })),
    },
  };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('OfficeQueryNotice', () => {
  it('verweist auf das Mandat mit offener Rückfrage', async () => {
    show(mandates(10001));

    expect(
      await screen.findByText('Die Geschäftsstelle hat eine Rückfrage zu 1 Mandat.'),
    ).toBeVisible();
    expect(screen.getByRole('link', { name: '10001, Erika Beispiel' })).toHaveAttribute(
      'href',
      '/mandate/id-10001',
    );
  });

  it('zählt mehrere Mandate', async () => {
    show(mandates(10001, 10002, 10003));

    expect(
      await screen.findByText('Die Geschäftsstelle hat Rückfragen zu 3 Mandaten.'),
    ).toBeVisible();
    expect(screen.getAllByRole('link')).toHaveLength(3);
  });

  it('meldet, wenn Rückfragen nicht geladen werden konnten', async () => {
    show({ status: 503, body: { status: 503, code: 'READ_NOT_LOGGED' } });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ob es Rückfragen der Geschäftsstelle gibt, konnte nicht geladen werden.',
    );
  });
});
