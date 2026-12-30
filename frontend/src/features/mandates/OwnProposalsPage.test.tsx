/** Tests of „Meine Vorschläge“ and of the notice above the mandate list (048 US1, US2; contracts/ui.md). */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ownProposal, PROPOSAL_ID } from '../../test/proposals';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { OwnProposalsPage } from './OwnProposalsPage';
import { ProposalNotice } from './ProposalNotice';
import type { OwnProposal } from './proposalsApi';

/** Request of the list. */
const LIST = 'GET /api/position-proposals';

/** Request that marks the decisions as seen. */
const SEEN = 'POST /api/position-proposals/seen';

/** Request that withdraws the proposal. */
const WITHDRAW = `DELETE /api/position-proposals/${PROPOSAL_ID}`;

/** Session of a trusted person. */
const SESSION: Readonly<Record<string, StubAnswer>> = {
  'GET /api/auth/session': {
    status: 200,
    body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['TRUSTED_PERSON'] },
  },
};

/**
 * An answer with proposals.
 *
 * @param proposals the proposals
 * @returns the answer
 */
function list(...proposals: readonly OwnProposal[]): StubAnswer {
  return { status: 200, body: { proposals } };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('OwnProposalsPage', () => {
  it('zeigt Stand und Ergebnis und bestätigt die Entscheidungen vor dem Laden', async () => {
    const requests = stubServer({
      ...SESSION,
      [SEEN]: { status: 204 },
      [LIST]: list(
        ownProposal(),
        ownProposal({ id: 'a', title: 'Kran', status: 'ACCEPTED', templateTitle: 'Hofkran' }),
        ownProposal({ id: 'm', title: 'Kram', status: 'MERGED', templateTitle: 'Kran' }),
        ownProposal({
          id: 'r',
          title: 'Dies und das',
          status: 'REJECTED',
          reason: 'Zu ungenau',
          insuredSum: 'householdContents',
          group: 'KITCHEN',
        }),
      ),
    });
    await renderPage(<OwnProposalsPage />, 'Meine Vorschläge');
    const table = await screen.findByRole('table');

    const rows = within(table).getAllByRole('row').slice(1);
    expect(
      rows.map((row) =>
        within(row)
          .getAllByRole('cell')
          .map((cell) => cell.textContent),
      ),
    ).toEqual([
      ['2a) Totes Inventar', '29.12.2026, 10:00', 'offen', '–', 'Zurückziehen'],
      ['2a) Totes Inventar', '29.12.2026, 10:00', 'angenommen', 'Vorlage „Hofkran“', ''],
      ['2a) Totes Inventar', '29.12.2026, 10:00', 'zusammengeführt', 'Vorlage „Kran“', ''],
      ['4. Häusliches Inventar, Küche', '29.12.2026, 10:00', 'abgelehnt', 'Zu ungenau', ''],
    ]);
    const calls = requests.map(({ call }) => call);
    expect(calls.indexOf(SEEN)).toBeLessThan(calls.indexOf(LIST));
  });

  it('erklärt ohne Vorschläge, wie es geht', async () => {
    stubServer({ ...SESSION, [SEEN]: { status: 204 }, [LIST]: list() });
    await renderPage(<OwnProposalsPage />, 'Meine Vorschläge');

    expect(await screen.findByText(/Sie haben noch nichts vorgeschlagen/)).toBeVisible();
  });

  it('zieht einen offenen Vorschlag nach einer Rückfrage zurück', async () => {
    const requests = stubServer({
      ...SESSION,
      [SEEN]: { status: 204 },
      [LIST]: list(ownProposal()),
      [WITHDRAW]: { status: 204 },
    });
    await renderPage(<OwnProposalsPage />, 'Meine Vorschläge');
    await userEvent.click(
      await screen.findByRole('button', { name: 'Vorschlag „Hofkran“ zurückziehen' }),
    );
    expect(requests.some(({ call }) => call === WITHDRAW)).toBe(false);
    const dialog = screen.getByRole('alertdialog', { name: 'Vorschlag zurückziehen' });
    await userEvent.click(within(dialog).getByRole('button', { name: 'Vorschlag zurückziehen' }));

    expect(await screen.findByText('Der Vorschlag „Hofkran“ wurde zurückgezogen.')).toBeVisible();
    expect(requests.filter(({ call }) => call === LIST)).toHaveLength(2);
    expect(screen.getByRole('heading', { name: 'Meine Vorschläge' })).toHaveFocus();
  });

  it.each([
    [409, 'PROPOSAL_DECIDED', 'Über diesen Vorschlag wurde inzwischen entschieden.'],
    [404, 'NOT_FOUND', 'Diesen Vorschlag gibt es nicht mehr.'],
    [500, 'INTERNAL', 'Der Vorschlag konnte nicht zurückgezogen werden. Bitte erneut versuchen.'],
  ])('erklärt eine Ablehnung: %i %s', async (status, code, text) => {
    stubServer({
      ...SESSION,
      [SEEN]: { status: 204 },
      [LIST]: list(ownProposal()),
      [WITHDRAW]: { status, body: { status, code } },
    });
    await renderPage(<OwnProposalsPage />, 'Meine Vorschläge');
    await userEvent.click(await screen.findByRole('button', { name: /zurückziehen$/ }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', {
        name: 'Vorschlag zurückziehen',
      }),
    );

    expect(await screen.findByText(text)).toHaveClass('failure');
  });

  it('bietet nach einem Fehler einen neuen Versuch an', async () => {
    stubServer({ ...SESSION });
    await renderPage(<OwnProposalsPage />, 'Meine Vorschläge');
    expect(await screen.findByRole('alert')).toHaveTextContent('nicht geladen werden');

    stubServer({ ...SESSION, [LIST]: list(ownProposal()) });
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));
    expect(await screen.findByRole('table')).toBeVisible();
  });
});

describe('ProposalNotice', () => {
  it.each([
    [1, 'Über 1 Vorschlag von Ihnen wurde entschieden. Meine Vorschläge ansehen'],
    [3, 'Über 3 Vorschläge von Ihnen wurde entschieden. Meine Vorschläge ansehen'],
  ])('meldet %i neue Entscheidungen mit Verweis', async (unseen, text) => {
    stubServer({ 'GET /api/position-proposals/unseen-count': { status: 200, body: { unseen } } });
    render(<ProposalNotice />, { wrapper: MemoryRouter });

    const link = await screen.findByRole('link', { name: 'Meine Vorschläge ansehen' });
    expect(link).toHaveAttribute('href', '/vorschlaege');
    expect(link.parentElement).toHaveTextContent(text);
  });

  it('zeigt ohne neue Entscheidung nur den Verweis', async () => {
    const requests = stubServer({
      'GET /api/position-proposals/unseen-count': { status: 200, body: { unseen: 0 } },
    });
    render(<ProposalNotice />, { wrapper: MemoryRouter });
    await vi.waitFor(() => {
      expect(requests).toHaveLength(1);
    });
    expect(screen.getByRole('link', { name: 'Meine Vorschläge' })).toHaveAttribute(
      'href',
      '/vorschlaege',
    );
    expect(screen.queryByText(/entschieden/)).not.toBeInTheDocument();
  });
});
