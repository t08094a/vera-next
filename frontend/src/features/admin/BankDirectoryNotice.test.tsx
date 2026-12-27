/**
 * Tests of the notice about the bank sort code directory (007 tasks.md T054, contracts/ui.md,
 * FR-017, risk R-20).
 */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import { AdminNav } from './AdminNav';
import { BankDirectoryNotice } from './BankDirectoryNotice';
import type { BankDirectoryNotice as Notice } from './bankDirectoryNoticeApi';

const NOTICES = 'GET /api/admin/bank-directory/notices';

const CHANGED: Notice = {
  id: '0123456789abcdef01234567',
  kind: 'CHANGED',
  createdAt: '2027-03-01T04:30:00Z',
  lastOccurredAt: '2027-03-01T04:30:00Z',
  occurrences: 1,
  reason: null,
  validFrom: '2027-03-08',
  validUntil: '2027-06-06',
  changedCount: 22,
  changes: [
    { bankCode: '10000000', field: 'BIC', before: 'MARKDEF1100', after: 'EVILDEFFXXX' },
    { bankCode: '76026000', field: 'BIC', before: '', after: '<b>NORSDE51XXX</b>' },
  ],
};

const REJECTED: Notice = {
  id: '0123456789abcdef01234566',
  kind: 'REJECTED',
  createdAt: '2027-02-20T04:30:00Z',
  lastOccurredAt: '2027-02-22T04:30:00Z',
  occurrences: 3,
  reason: 'PAGE_CHANGED',
  validFrom: null,
  validUntil: null,
  changedCount: null,
  changes: [],
};

describe('BankDirectoryNotice', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('nennt geänderte Einträge mit altem und neuem Wert, nur als Text', async () => {
    stubServer({ [NOTICES]: { status: 200, body: { notices: [CHANGED] } } });

    render(<BankDirectoryNotice />);

    const note = await screen.findByRole('note', {
      name: 'Hinweis zum Bankleitzahlenverzeichnis der Bundesbank',
    });
    expect(note).toHaveTextContent(
      'Am 01.03.2027, 05:30 hat VERA eine neue Fassung (gültig ab 08.03.2027) übernommen, die Angaben bekannter Banken ändert (22 Änderungen).',
    );
    const items = within(note).getAllByRole('listitem');
    expect(items[0]).toHaveTextContent('10000000: BIC MARKDEF1100 → EVILDEFFXXX');
    expect(items[1]).toHaveTextContent('76026000: BIC (leer) → <b>NORSDE51XXX</b>');
    expect(items[2]).toHaveTextContent('und 20 weitere');
    expect(note.querySelector('b')).toBeNull();
  });

  it('nennt den Grund einer Ablehnung und ihre Wiederholungen', async () => {
    stubServer({ [NOTICES]: { status: 200, body: { notices: [REJECTED] } } });

    render(<BankDirectoryNotice />);

    expect(await screen.findByRole('note')).toHaveTextContent(
      'Am 20.02.2027, 05:30 hat VERA eine neue Fassung abgelehnt: die Download-Seite der Bundesbank hat sich verändert. Die bisherige Fassung bleibt in Gebrauch. Seitdem 3-mal, zuletzt am 22.02.2027, 05:30.',
    );
  });

  it('bestätigt bis zum neuesten Hinweis und blendet ihn aus', async () => {
    const requests = stubServer({
      [NOTICES]: { status: 200, body: { notices: [CHANGED, REJECTED] } },
      'POST /api/admin/bank-directory/notices/review': { status: 204 },
    });

    render(<BankDirectoryNotice />);
    await userEvent.click(await screen.findByRole('button', { name: 'Zur Kenntnis genommen' }));

    expect(requests).toContainEqual({
      call: 'POST /api/admin/bank-directory/notices/review',
      body: { upTo: CHANGED.id },
    });
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Danke. Der Hinweis wird bis zur nächsten auffälligen Änderung nicht mehr angezeigt.',
    );
    expect(screen.queryByRole('note')).toBeNull();
  });

  it('meldet eine gescheiterte Bestätigung und lässt den Hinweis stehen', async () => {
    stubServer({ [NOTICES]: { status: 200, body: { notices: [REJECTED] } } });

    render(<BankDirectoryNotice />);
    await userEvent.click(await screen.findByRole('button', { name: 'Zur Kenntnis genommen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Bestätigung hat nicht geklappt.',
    );
    expect(screen.getByRole('note')).toBeVisible();
  });

  it('zeigt in der Verwaltung nichts ohne Hinweise oder bei Fehlern', async () => {
    const requests = stubServer({ [NOTICES]: { status: 500, body: { status: 500 } } });

    render(
      <MemoryRouter>
        <AdminNav attention={false} />
      </MemoryRouter>,
    );

    await vi.waitFor(() => {
      expect(requests.map((request) => request.call)).toContain(NOTICES);
    });
    expect(screen.queryByRole('note')).toBeNull();
  });

  it('zeigt den Hinweis unter der Navigation, nicht in ihr (031 FR-007)', async () => {
    stubServer({ [NOTICES]: { status: 200, body: { notices: [REJECTED] } } });

    render(
      <MemoryRouter>
        <AdminNav attention={false} />
      </MemoryRouter>,
    );

    const note = await screen.findByRole('note');
    expect(note).toHaveTextContent('Hinweis zum Bankleitzahlenverzeichnis der Bundesbank');
    const navigation = screen.getByRole('navigation', { name: 'Verwaltung' });
    expect(navigation).not.toContainElement(note);
    expect(navigation.compareDocumentPosition(note)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
  });
});
