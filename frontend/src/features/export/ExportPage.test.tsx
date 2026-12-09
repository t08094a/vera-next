/**
 * Tests of the page „Export“ (005 tasks.md T036; contracts/ui.md, Seite „Export“).
 */
import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import { ExportPage, POLL_MILLISECONDS } from './ExportPage';
import { groupsOfFour } from './PasswordNotice';

/** The password of the answer. */
const PASSWORD = 'ABCD2345EFGH6789JKLMNPQR';

/** A finished export. */
const READY = {
  id: '6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11',
  kind: 'TAX_AUDIT',
  scope: { type: 'ALL' },
  status: 'READY',
  requestedAt: '2041-03-01T09:00:00Z',
  finishedAt: '2041-03-01T09:01:00Z',
  expiresAt: '2041-03-02T09:01:00Z',
  counts: { mandates: 120, history: 0, insuredSumTotal: '1000.00' },
  sha256: 'a'.repeat(64),
};

/** A running export of one trusted person. */
const RUNNING = {
  id: '7f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d12',
  kind: 'TAX_AUDIT',
  scope: { type: 'TRUSTED_PERSON', username: 'vp.b' },
  status: 'RUNNING',
  requestedAt: '2041-03-01T10:00:00Z',
};

/**
 * Answers of the server.
 *
 * @param reauthenticatedUntil end of the renewed login, or null
 * @param exports the own exports
 * @param fullExportEnabled whether the full export is offered
 * @returns the answers
 */
function server(
  reauthenticatedUntil: string | null,
  exports: unknown[] = [],
  fullExportEnabled = false,
): Record<string, StubAnswer> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['EXPORT'], reauthenticatedUntil },
    },
    'GET /api/exports/options': { status: 200, body: { fullExportEnabled } },
    'GET /api/exports/trusted-persons': {
      status: 200,
      body: [
        { accountId: '11111111-1111-4111-8111-111111111111', username: 'vp.a' },
        { accountId: '22222222-2222-4222-8222-222222222222', username: 'vp.b' },
      ],
    },
    'GET /api/exports': { status: 200, body: exports },
  };
}

/** A renewed login that is still valid. */
const RENEWED = '2099-01-01T00:00:00Z';

describe('ExportPage', () => {
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('bietet Art und Umfang an, den Vollexport nur nach Freigabe', async () => {
    stubServer(server(null));
    const user = userEvent.setup();

    await renderPage(<ExportPage />, 'Export');

    expect(screen.getByRole('radio', { name: 'Export für die Finanzbehörde' })).toBeChecked();
    expect(screen.queryByRole('radio', { name: /Vollexport/ })).toBeNull();
    expect(screen.getByRole('radio', { name: 'Alle Mandate' })).toBeChecked();
    expect(screen.getByRole('button', { name: 'Export erzeugen' })).toBeDisabled();
    expect(screen.getByText(/mit 7-Zip und dem Passwort/)).toBeVisible();

    await user.click(screen.getByRole('radio', { name: 'Mandate einer Vertrauensperson' }));
    const select = screen.getByRole('combobox', { name: 'Vertrauensperson' });
    expect(
      within(select)
        .getAllByRole('option')
        .map((option) => option.textContent),
    ).toEqual(['bitte wählen', 'vp.a', 'vp.b']);

    await user.click(screen.getByRole('radio', { name: 'Zeitraum' }));
    expect(screen.getByLabelText('von')).toBeVisible();
    expect(screen.getByLabelText('bis')).toBeVisible();
    expect(screen.getByText(/an mindestens einem Tag des Zeitraums gültig/)).toBeVisible();
  });

  it('zeigt das Passwort einmal in Vierergruppen, kopiert ohne Leerzeichen und vergisst es', async () => {
    const requests = stubServer({
      ...server(RENEWED),
      'POST /api/exports': { status: 202, body: { export: RUNNING, password: PASSWORD } },
    });
    const user = userEvent.setup();
    await renderPage(<ExportPage />, 'Export');

    await user.click(screen.getByRole('radio', { name: 'Mandate einer Vertrauensperson' }));
    await user.selectOptions(screen.getByRole('combobox', { name: 'Vertrauensperson' }), 'vp.b');
    await user.click(screen.getByRole('button', { name: 'Export erzeugen' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('ABCD 2345 EFGH 6789 JKLM NPQR');
    expect(alert).toHaveTextContent('Es wird nur jetzt angezeigt.');
    expect(requests.find((request) => request.call === 'POST /api/exports')?.body).toEqual({
      kind: 'TAX_AUDIT',
      scope: { type: 'TRUSTED_PERSON', accountId: '22222222-2222-4222-8222-222222222222' },
    });
    await user.click(screen.getByRole('button', { name: 'Kopieren' }));
    expect(await navigator.clipboard.readText()).toBe(PASSWORD);
    for (const storage of [localStorage, sessionStorage]) {
      for (let index = 0; index < storage.length; index++) {
        expect(storage.getItem(storage.key(index) ?? '')).not.toContain(PASSWORD);
      }
    }
    expect(window.location.href).not.toContain(PASSWORD);

    await user.click(screen.getByRole('button', { name: 'Passwort notiert' }));
    expect(screen.queryByText(/ABCD 2345/)).toBeNull();
  });

  it('sendet den Zeitraum und den Vollexport nur mit bestätigtem Zweck', async () => {
    const requests = stubServer({
      ...server(RENEWED, [], true),
      'POST /api/exports': { status: 202, body: { export: RUNNING, password: PASSWORD } },
    });
    const user = userEvent.setup();
    await renderPage(<ExportPage />, 'Export');

    await user.click(screen.getByRole('radio', { name: 'Zeitraum' }));
    await user.type(screen.getByLabelText('von'), '2021-01-01');
    await user.type(screen.getByLabelText('bis'), '2025-12-31');
    await user.click(screen.getByRole('button', { name: 'Export erzeugen' }));
    await screen.findByRole('alert');
    expect(requests.find((request) => request.call === 'POST /api/exports')?.body).toEqual({
      kind: 'TAX_AUDIT',
      scope: { type: 'PERIOD', from: '2021-01-01', to: '2025-12-31' },
    });
    await user.click(screen.getByRole('button', { name: 'Passwort notiert' }));

    await user.click(screen.getByRole('radio', { name: 'Vollexport für einen Systemwechsel' }));
    expect(screen.getByText(/einschließlich Kontaktdaten und Bemerkungen/)).toBeVisible();
    expect(screen.queryByRole('radio', { name: 'Alle Mandate' })).toBeNull();
    expect(screen.queryByRole('radio', { name: 'Zeitraum' })).toBeNull();
    await user.click(screen.getByRole('button', { name: 'Export erzeugen' }));
    expect(
      await screen.findByText('Bitte bestätigen Sie den Zweck des Vollexports.'),
    ).toBeVisible();
    expect(requests.filter((request) => request.call === 'POST /api/exports')).toHaveLength(1);

    await user.click(
      screen.getByRole('checkbox', {
        name: 'Ich verwende den Vollexport nur für den Systemwechsel.',
      }),
    );
    await user.click(screen.getByRole('button', { name: 'Export erzeugen' }));
    await waitFor(() => {
      expect(requests.filter((request) => request.call === 'POST /api/exports')).toHaveLength(2);
    });
    expect(requests.filter((request) => request.call === 'POST /api/exports')[1]?.body).toEqual({
      kind: 'FULL',
      scope: { type: 'ALL' },
      purposeConfirmed: true,
    });
  });

  it.each([
    [409, 'EXPORT_RUNNING', 'Es wird bereits ein Export erzeugt.'],
    [429, 'USAGE_LIMIT_EXCEEDED', 'Heute wurden bereits 10 Exporte erzeugt.'],
    [403, 'FULL_EXPORT_DISABLED', 'Der Vollexport ist nicht freigegeben.'],
    [503, 'RESTORE_IN_PROGRESS', 'wegen Wartungsarbeiten vorübergehend nicht möglich'],
  ])('meldet %i %s', async (status, code, text) => {
    stubServer({
      ...server(RENEWED),
      'POST /api/exports': { status, body: { status, code } },
    });
    const user = userEvent.setup();
    await renderPage(<ExportPage />, 'Export');

    await user.click(screen.getByRole('button', { name: 'Export erzeugen' }));

    expect(await screen.findByText(new RegExp(text))).toBeVisible();
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('zeigt eigene Exporte mit Status und Prüfwert und lädt herunter', async () => {
    stubServer(server(null, [RUNNING, READY]));
    await renderPage(<ExportPage />, 'Export');

    const [, running, ready] = await screen.findAllByRole('row');
    if (running === undefined || ready === undefined) {
      throw new Error('rows missing');
    }
    expect(running).toHaveTextContent('Vertrauensperson vp.b');
    expect(running).toHaveTextContent('wird erzeugt …');
    expect(within(running).queryByRole('button')).toBeNull();
    expect(ready).toHaveTextContent('Alle Mandate');
    expect(ready).toHaveTextContent(/bereit bis/);
    expect(ready).toHaveTextContent('120');
    expect(within(ready).getByTitle('a'.repeat(64))).toBeVisible();
    expect(within(ready).getByRole('button', { name: 'Herunterladen' })).toBeVisible();
  });

  it('meldet einen nicht mehr verfügbaren Export beim Herunterladen', async () => {
    stubServer(server(null, [READY]));
    const user = userEvent.setup();
    await renderPage(<ExportPage />, 'Export');

    await user.click(await screen.findByRole('button', { name: 'Herunterladen' }));

    expect(
      await screen.findByText(
        'Dieser Export ist nicht mehr verfügbar. Bitte erzeugen Sie ihn neu.',
      ),
    ).toBeVisible();
  });

  it('fragt alle 5 Sekunden ab, solange ein Export läuft', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const answers = server(null, [RUNNING]);
    const requests = stubServer(answers);
    await renderPage(<ExportPage />, 'Export');
    await screen.findByText('wird erzeugt …');
    /**
     * Counts the queries of the list.
     *
     * @returns the number of queries
     */
    const lists = (): number =>
      requests.filter((request) => request.call === 'GET /api/exports').length;
    const before = lists();

    answers['GET /api/exports'] = {
      status: 200,
      body: [{ ...RUNNING, status: 'FAILED', finishedAt: '2041-03-01T10:01:00Z' }],
    };
    await act(async () => {
      await vi.advanceTimersByTimeAsync(POLL_MILLISECONDS);
    });

    expect(await screen.findByText(/Der Export ist fehlgeschlagen/)).toBeVisible();
    expect(lists()).toBe(before + 1);
    await act(async () => {
      await vi.advanceTimersByTimeAsync(POLL_MILLISECONDS * 2);
    });
    expect(lists()).toBe(before + 1);
  });

  it('teilt das Passwort in Vierergruppen', () => {
    expect(groupsOfFour(PASSWORD)).toBe('ABCD 2345 EFGH 6789 JKLM NPQR');
  });
});
