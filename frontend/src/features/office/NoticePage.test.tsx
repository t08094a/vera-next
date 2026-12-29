/** Tests of a notice: changes, termination, certificate and handling (046 US1, US2; contracts/ui.md). */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { details, NOTICE_ID, officeSession, TRANSFERRED } from '../../test/officeNotices';
import { renderNotice } from '../../test/renderNotice';
import { stubLayout, testDocument } from '../../test/preview';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { OfficeNoticeDetails } from './officeApi';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));

/** The request for the notice. */
const NOTICE = `GET /api/office/notices/${NOTICE_ID}`;

/** The request that marks it as done. */
const COMPLETE = `POST /api/office/notices/${NOTICE_ID}/completion`;

/** When and by whom it was seen. */
const SEEN = { by: 'gf.a', at: '2026-11-29T10:00:00Z' };

/** Progress of a seen notice. */
const SEEN_PROGRESS = { status: 'SEEN', query: null, seen: SEEN, done: null } as const;

/** Progress of a done notice. */
const DONE_PROGRESS = { ...SEEN_PROGRESS, status: 'DONE', done: SEEN } as const;

/** Values of a mandate that is not available. */
const WITHOUT = { policyholderName: null, trustedPerson: null, totalSum: null } as const;

/** Changeable answers of the server. */
let answers: Record<string, StubAnswer>;

/**
 * Opens the notice.
 *
 * @param body the notice
 * @param role role of the account
 * @returns the recorded requests
 */
async function open(
  body: OfficeNoticeDetails,
  role: 'OFFICE_MANAGER' | 'OFFICE_CLERK' = 'OFFICE_MANAGER',
): Promise<StubRequest[]> {
  answers = { ...officeSession(role), [NOTICE]: { status: 200, body } };
  const requests = stubServer(answers);
  await renderNotice(NOTICE_ID);
  await screen.findByRole('heading', { name: 'Bearbeitung' });
  return requests;
}

/**
 * The section with a heading.
 *
 * @param name the heading
 * @returns the section
 */
function section(name: string): HTMLElement {
  const found = screen.getByRole('heading', { name }).closest('section');
  if (found === null) {
    throw new Error(`No section ${name}`);
  }
  return found;
}

/**
 * Presses a button.
 *
 * @param name its name
 */
async function press(name: string): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name }));
}

beforeEach(() => {
  stubLayout({ width: 500, wide: true });
  vi.mocked(openPreviewDocument).mockReset().mockResolvedValue(testDocument(1));
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('NoticePage: Inhalt', () => {
  it('zeigt Summen vorher und nachher und die Zahl der Positionen, keine einzelnen', async () => {
    await open(details());

    expect(screen.getByRole('heading', { level: 1, name: 'Erhöhung, Mandat 10001' })).toBeVisible();
    const changes = section('Änderungen');
    expect(changes).toHaveTextContent('2, gültig ab 01.12.2026');
    expect(changes).toHaveTextContent('Gesamtsumme vorher3.000,00 €');
    expect(changes).toHaveTextContent('Gesamtsumme nachher3.400,00 €');
    expect(changes).toHaveTextContent('1 neu, 2 geändert, 0 entfernt');
    expect(within(changes).getByRole('row', { name: /1\. Erntewerte/ })).toHaveTextContent(
      '1.000,00 €1.400,00 €',
    );
    expect(changes).not.toHaveTextContent('Wechsel des Versicherungsnehmers');
    expect(screen.queryByRole('heading', { name: 'Kündigung' })).toBeNull();
  });

  it('nennt bei Version 1 nur die Summen und einen Wechsel des Versicherungsnehmers', async () => {
    const { version } = details();
    if (version === null) {
      throw new Error('No version');
    }
    await open(
      details(
        { kind: 'NEW_MANDATE' },
        {
          version: {
            ...version,
            totalSumBefore: null,
            policyholderChanged: true,
            sums: [{ field: 'deadStock', before: null, after: '5.00' }],
          },
        },
      ),
    );

    const changes = section('Änderungen');
    expect(changes).not.toHaveTextContent('vorher');
    expect(within(changes).getAllByRole('columnheader')).toHaveLength(2);
    expect(changes).toHaveTextContent('Wechsel des Versicherungsnehmers');
  });

  it('sagt bei einer aufgehobenen Version, dass sie nicht mehr gilt', async () => {
    const { version } = details();
    const text = 'Diese Version ist am 05.12.2026 aufgehoben worden und gilt nicht mehr.';
    const lifted = version === null ? null : { ...version, liftedAt: '2026-12-04T23:30:00Z' };
    await open(details({ kind: 'DECREASE' }, { version: lifted }));

    expect(section('Änderungen')).toHaveTextContent(text);
  });

  it('sagt, wenn keine Summe geändert ist', async () => {
    const { version } = details();
    await open(
      details(
        { kind: 'DATA_CHANGE' },
        { version: version === null ? null : { ...version, sums: [] } },
      ),
    );

    expect(section('Änderungen')).toHaveTextContent('Die Versicherungssummen sind unverändert.');
  });

  it.each([
    ['ORDINARY', '2026-11-20', 'ArtKündigungEingegangen am20.11.2026Vertragsende31.12.2026'],
    ['NON_PAYMENT', null, 'ArtAusschluss wegen NichtzahlungVertragsende31.12.2026'],
  ] as const)('zeigt die geltende Kündigung: %s', async (kind, receivedOn, text) => {
    await open(
      details(
        { kind: 'TERMINATED' },
        { version: null, termination: { kind, receivedOn, endsOn: '2026-12-31' } },
      ),
    );

    expect(section('Kündigung')).toHaveTextContent(text);
  });

  it('sagt bei aufgehobener Kündigung, dass keine gilt', async () => {
    await open(details({ kind: 'TERMINATION_LIFTED' }, { version: null }));

    expect(section('Kündigung')).toHaveTextContent('Es gilt keine Kündigung.');
  });

  it.each([
    ['UNAVAILABLE', 'INCREASE', 'Mandat nicht mehr verfügbar.'],
    ['UNREADABLE', 'INCREASE', 'Mandat derzeit nicht lesbar.'],
    [
      'UNAVAILABLE',
      'MANDATE_REMOVED',
      'Das Mandat wurde nach einem Widerspruch oder als Fehlanlage gelöscht. Der Versicherungsschein ist nicht mehr gültig.',
    ],
  ] as const)('zeigt ohne Mandat (%s, %s) nur den Hinweis', async (mandateState, kind, text) => {
    await open(
      details(
        { mandateState, kind, mandateNumber: null, ...WITHOUT },
        { version: null, certificate: false },
      ),
    );

    expect(screen.getByText(text)).toBeVisible();
    expect(screen.queryByRole('heading', { name: 'Versicherungsschein' })).toBeNull();
    expect(screen.queryByLabelText('Rückfrage an die Vertrauensperson')).toBeNull();
    expect(screen.getByRole('button', { name: 'Als erledigt markieren' })).toBeVisible();
  });

  it('öffnet den Versicherungsschein in der Vorschau erst auf Klick', async () => {
    const certificate = `${NOTICE}/certificate`;
    const requests = await open(details());
    answers[certificate] = { status: 200, body: {} };
    expect(requests.map(({ call }) => call)).not.toContain(certificate);

    await press('Versicherungsschein ansehen');

    const dialog = await screen.findByRole('dialog', { name: 'Versicherungsschein' });
    expect(dialog).toHaveTextContent('Mandat 10001, Version 2');
    expect(await within(dialog).findByRole('region', { name: 'Seiten' })).toBeVisible();
    expect(requests.map(({ call }) => call)).toContain(certificate);
  });

  it('zeigt unterschriebene Versicherungsscheine als fremde Datei in der Vorschau', async () => {
    const signed = `${NOTICE}/signed-certificates/SSSSSSSSSSSSSSSSSSSSSS`;
    const requests = await open(
      details(
        {},
        {
          signedCertificates: [
            {
              id: 'SSSSSSSSSSSSSSSSSSSSSS',
              mediaType: 'application/pdf',
              bytes: 2_500_000,
              storedAt: '2026-12-04T23:30:00Z',
            },
          ],
        },
      ),
    );
    answers[signed] = { status: 200, body: {} };
    expect(section('Versicherungsschein')).toHaveTextContent('abgelegt am 05.12.2026');

    await press('Unterschriebener Versicherungsschein (PDF, 2,4 MB)');

    const dialog = await screen.findByRole('dialog', {
      name: 'Unterschriebener Versicherungsschein',
    });
    expect(dialog).toHaveTextContent('Mandat 10001, Version 2');
    expect(await within(dialog).findByRole('region', { name: 'Seiten' })).toBeVisible();
    expect(requests.map(({ call }) => call)).toContain(signed);
  });

  it('nennt keinen unterschriebenen Versicherungsschein, solange keiner abgelegt ist', async () => {
    await open(details());

    expect(section('Versicherungsschein')).toHaveTextContent(
      'Noch kein unterschriebener Versicherungsschein abgelegt.',
    );
  });

  it.each([
    [404, 'NOT_FOUND', 'Diese Meldung gibt es nicht.'],
    [
      503,
      'READ_NOT_LOGGED',
      'Die Meldung konnte nicht geladen werden. Bitte versuchen Sie es erneut.',
    ],
  ])('nennt einen Fehler beim Laden (%i)', async (status, code, text) => {
    answers = { ...officeSession(), [NOTICE]: { status, body: { status, code } } };
    stubServer(answers);
    await renderNotice(NOTICE_ID);
    expect(await screen.findByRole('alert')).toHaveTextContent(text);

    answers[NOTICE] = { status: 200, body: details() };
    await press('Erneut versuchen');

    expect(await screen.findByRole('heading', { name: 'Änderungen' })).toBeVisible();
    expect(screen.getByRole('link', { name: 'Zurück zu den Meldungen' })).toHaveAttribute(
      'href',
      '/geschaeftsstelle',
    );
  });
});

describe('NoticePage: Bearbeitung', () => {
  it('erledigt die Meldung und öffnet sie wieder', async () => {
    await open(details({ progress: SEEN_PROGRESS }));
    expect(section('Bearbeitung')).toHaveTextContent('Gesehen am 29.11.2026, 11:00 von gf.a');

    answers[COMPLETE] = { status: 200, body: DONE_PROGRESS };
    answers[NOTICE] = { status: 200, body: details({ progress: DONE_PROGRESS }) };
    await press('Als erledigt markieren');

    expect(await screen.findByText('Die Meldung ist erledigt.')).toBeVisible();
    await screen.findByRole('button', { name: 'Wieder öffnen' });
    expect(section('Bearbeitung')).toHaveTextContent('Erledigt am 29.11.2026, 11:00 von gf.a');
    expect(screen.queryByLabelText('Rückfrage an die Vertrauensperson')).toBeNull();

    answers[COMPLETE.replace('POST', 'DELETE')] = { status: 200, body: SEEN_PROGRESS };
    answers[NOTICE] = { status: 200, body: details({ progress: SEEN_PROGRESS }) };
    await press('Wieder öffnen');

    expect(await screen.findByText('Die Meldung ist wieder offen.')).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Als erledigt markieren' })).toBeVisible();
  });

  it('sagt, wenn jemand anderes schneller war', async () => {
    await open(details({ progress: SEEN_PROGRESS }));
    const done = { ...DONE_PROGRESS, done: { ...SEEN, by: 'gf.b' } };
    answers[COMPLETE] = { status: 200, body: done };

    await press('Als erledigt markieren');

    expect(await screen.findByText('Die Meldung war schon erledigt.')).toBeVisible();
  });

  it('lädt neu, wenn eine Antwort noch nicht gelesen ist', async () => {
    const requests = await open(details({ progress: SEEN_PROGRESS }));
    answers[COMPLETE] = { status: 409, body: { status: 409, code: 'NOTICE_UNREAD' } };

    await press('Als erledigt markieren');

    expect(
      await screen.findByText('Es gibt eine neue Antwort. Bitte lesen Sie sie zuerst.'),
    ).toBeVisible();
    await waitFor(() => {
      expect(requests.filter(({ call }) => call === NOTICE)).toHaveLength(2);
    });
  });

  it('meldet eine Störung und lässt die Meldung stehen', async () => {
    await open(details({ progress: SEEN_PROGRESS }));
    answers[COMPLETE] = { status: 500, body: { status: 500, code: 'INTERNAL_ERROR' } };

    await press('Als erledigt markieren');

    expect(
      await screen.findByText('Das hat nicht geklappt. Bitte versuchen Sie es erneut.'),
    ).toBeVisible();
    expect(screen.getByRole('button', { name: 'Als erledigt markieren' })).toBeEnabled();
  });

  it('zeigt eine Übergabe mit beiden Personen, Grund und Nummern, ohne Rückfrage (049)', async () => {
    await open(details(TRANSFERRED, { version: null, certificate: false }));

    expect(screen.getByRole('heading', { level: 1, name: 'Übergabe, 3 Mandate' })).toBeVisible();
    const main = document.body;
    expect(main).toHaveTextContent('Bisherige VertrauenspersonVerena Vertrauen');
    expect(main).toHaveTextContent('Neue VertrauenspersonNora Nachfolgerin');
    expect(main).toHaveTextContent('GrundNachfolge');
    expect(main).toHaveTextContent('3 Mandate: 10001, 10002, 10003');
    expect(main).not.toHaveTextContent('nicht mehr verfügbar');
    expect(screen.queryByRole('heading', { name: 'Rückfragen' })).toBeNull();
    expect(screen.queryByLabelText('Rückfrage an die Vertrauensperson')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Versicherungsschein ansehen' })).toBeNull();
    expect(screen.getByRole('button', { name: 'Als erledigt markieren' })).toBeEnabled();
  });

  it('zeigt der Schreibkraft keine Aktionen (FR-001)', async () => {
    await open(details(), 'OFFICE_CLERK');

    expect(section('Bearbeitung')).toHaveTextContent('Noch nicht gesehen.');
    expect(screen.queryByRole('button', { name: 'Als erledigt markieren' })).toBeNull();
    expect(screen.queryByLabelText('Rückfrage an die Vertrauensperson')).toBeNull();
    expect(screen.getByRole('button', { name: 'Versicherungsschein ansehen' })).toBeVisible();
  });
});
