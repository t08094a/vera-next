/** Tests of the form for an offer (049 US1, US2, FR-001 to FR-005; contracts/ui.md: „Formular“). */
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { candidate, mandateId, RECIPIENT, transfer, transferSession } from '../../test/transfers';
import type { TransferCandidates } from './transferApi';
import { TransferFormPage } from './TransferFormPage';
import { TransfersPage } from './TransfersPage';

/** The selection. */
const CANDIDATES = 'GET /api/mandates/transfers/candidates';

/** The offer. */
const OFFER = 'POST /api/mandates/transfers';

/** Three mandates; the last two are not settled. */
const MANDATES = [
  candidate('A'),
  candidate('B', { obstacles: ['OPEN_VERSION', 'DRAFT'] }),
  candidate('C', { obstacles: ['OFFERED'] }),
  candidate('D', { status: 'ARCHIVED', policyholderName: null }),
];

/** Changeable answers of the server. */
let answers: Record<string, StubAnswer>;

/** Options of {@link open}. */
interface Options {
  /** State of the navigation. */
  readonly state?: unknown;
  /** End of the renewed login. */
  readonly until?: string | null;
  /** Further answers. */
  readonly more?: Readonly<Record<string, StubAnswer>>;
}

/**
 * Opens the form.
 *
 * @param body the selection
 * @param options see {@link Options}
 * @returns the recorded requests and the router
 */
async function open(
  body: Partial<TransferCandidates> = {},
  options: Options = {},
): Promise<{ requests: StubRequest[]; router: ReturnType<typeof createMemoryRouter> }> {
  answers = {
    ...transferSession(['TRUSTED_PERSON'], options.until),
    [CANDIDATES]: { status: 200, body: { mandates: MANDATES, recipients: [RECIPIENT], ...body } },
    'GET /api/mandates/transfers': { status: 200, body: { transfers: [] } },
    ...options.more,
  };
  const requests = stubServer(answers);
  const router = createMemoryRouter(
    [
      { path: '/mandate/uebergaben', element: <TransfersPage /> },
      { path: '/mandate/uebergaben/neu', element: <TransferFormPage /> },
    ],
    { initialEntries: [{ pathname: '/mandate/uebergaben/neu', state: options.state }] },
  );
  render(
    <SessionProvider>
      <RouterProvider router={router} />
    </SessionProvider>,
  );
  await screen.findByRole('heading', { name: 'Mandate übergeben' });
  await waitFor(() => {
    expect(screen.queryByText('Mandate werden geladen …')).toBeNull();
  });
  return { requests, router };
}

/** Chooses person and reason. */
async function fill(): Promise<void> {
  await userEvent.selectOptions(screen.getByLabelText('Neue Vertrauensperson'), RECIPIENT.id);
  await userEvent.selectOptions(screen.getByLabelText('Grund'), 'Nachfolge');
}

/**
 * The checkbox of a mandate.
 *
 * @param number its number
 * @returns the checkbox
 */
function box(number: number): HTMLElement {
  return screen.getByRole('checkbox', { name: `Mandat ${String(number)} übergeben` });
}

/** Sends the offer. */
async function send(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Übergabe anbieten' }));
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('TransferFormPage', () => {
  it('sperrt ungeklärte Mandate mit Grund und Verweis', async () => {
    await open();

    expect(box(10001)).toBeEnabled();
    expect(box(10002)).toBeDisabled();
    expect(box(10003)).toBeDisabled();
    const row = box(10002).closest('tr');
    expect(row).toHaveTextContent('offene Version, offener Entwurf');
    expect(within(row as HTMLElement).getByRole('link', { name: '10002' })).toHaveAttribute(
      'href',
      `/mandate/${mandateId('B')}`,
    );
    expect(box(10003).closest('tr')).toHaveTextContent('schon angeboten');
    expect(box(10004).closest('tr')).toHaveTextContent('nicht lesbar');
    expect(box(10004).closest('tr')).toHaveTextContent('archiviert');
    expect(screen.getByText('2 Mandate können noch nicht übergeben werden.')).toBeVisible();
    expect(screen.getByText('0 von 2 gewählt')).toBeVisible();
  });

  it('bietet alle übergebbaren Mandate an und kehrt mit einer Meldung zurück', async () => {
    const { requests, router } = await open(
      {},
      { more: { [OFFER]: { status: 201, body: transfer() } } },
    );

    await userEvent.click(screen.getByRole('button', { name: 'Alle wählen' }));
    expect(screen.getByText('2 von 2 gewählt')).toBeVisible();
    await fill();
    await send();

    expect(
      await screen.findByText('Die Übergabe ist angeboten. Bis zur Annahme bleiben Sie zuständig.'),
    ).toBeVisible();
    expect(router.state.location.pathname).toBe('/mandate/uebergaben');
    expect(requests.find(({ call }) => call === OFFER)?.body).toEqual({
      to: RECIPIENT.id,
      reason: 'SUCCESSION',
      mandateIds: [mandateId('A'), mandateId('D')],
    });
  });

  it('hebt die Auswahl auf und verlangt mindestens ein Mandat', async () => {
    const { requests } = await open();
    await userEvent.click(box(10001));
    expect(screen.getByText('1 von 2 gewählt')).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Auswahl aufheben' }));
    expect(box(10001)).not.toBeChecked();
    await fill();

    await send();

    expect(screen.getByText('Bitte mindestens ein Mandat wählen.')).toBeVisible();
    expect(requests.some(({ call }) => call === OFFER)).toBe(false);
  });

  it('wählt das Mandat vor, von dem man kommt, ohne es in die Adresse zu schreiben', async () => {
    const { router } = await open({}, { state: { mandateId: mandateId('A') } });

    expect(box(10001)).toBeChecked();
    expect(box(10004)).not.toBeChecked();
    expect(router.state.location.search).toBe('');
  });

  it('nimmt ein gewähltes Mandat wieder heraus und wählt ein gesperrtes nicht vor', async () => {
    await open({}, { state: { mandateId: mandateId('B') } });

    expect(box(10002)).not.toBeChecked();
    await userEvent.click(box(10001));
    await userEvent.click(box(10001));
    expect(screen.getByText('0 von 2 gewählt')).toBeVisible();
  });

  it('verlangt die erneute Anmeldung', async () => {
    await open({}, { until: null });

    expect(screen.getByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Übergabe anbieten' })).toBeDisabled();
  });

  it('behält die Auswahl, wenn die erneute Anmeldung inzwischen abgelaufen ist', async () => {
    const { requests } = await open(
      {},
      {
        more: {
          [OFFER]: { status: 403, body: { status: 403, code: 'REAUTHENTICATION_REQUIRED' } },
        },
      },
    );
    await userEvent.click(box(10001));
    await fill();
    answers = Object.assign(answers, transferSession(['TRUSTED_PERSON'], null));

    await send();

    expect(
      await screen.findByText(
        'Bitte melden Sie sich zuerst erneut an. Die erneute Anmeldung gilt 5 Minuten.',
      ),
    ).toBeVisible();
    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(box(10001)).toBeChecked();
    expect(requests.filter(({ call }) => call === CANDIDATES)).toHaveLength(1);
  });

  it('begrenzt die Auswahl auf 1.000 Mandate', async () => {
    const mandates = Array.from({ length: 1001 }, (_, index) => ({
      ...candidate('A'),
      id: String(index).padStart(22, 'A'),
      number: 10001 + index,
    }));
    const { requests } = await open({ mandates });
    await userEvent.click(screen.getByRole('button', { name: 'Alle wählen' }));
    await fill();

    await send();

    expect(screen.getByText('Bitte höchstens 1.000 Mandate auf einmal übergeben.')).toBeVisible();
    expect(requests.some(({ call }) => call === OFFER)).toBe(false);
  });

  it.each([
    [
      409,
      { code: 'MANDATE_UNSETTLED' },
      'Zu mindestens einem gewählten Mandat gibt es inzwischen eine offene Version oder einen offenen Entwurf. Die Auswahl wurde neu geladen.',
    ],
    [
      409,
      { code: 'ALREADY_OFFERED' },
      'Mindestens ein gewähltes Mandat ist inzwischen schon angeboten. Die Auswahl wurde neu geladen.',
    ],
    [
      422,
      { code: 'VALIDATION_FAILED', errors: [{ field: 'to', code: 'NOT_ALLOWED' }] },
      'Diese Vertrauensperson kann keine Mandate übernehmen. Die Auswahl wurde neu geladen.',
    ],
    [
      404,
      { code: 'NOT_FOUND' },
      'Mindestens ein gewähltes Mandat ist nicht mehr verfügbar. Die Auswahl wurde neu geladen.',
    ],
  ])('erklärt %i %o und lädt die Auswahl neu', async (status, body, text) => {
    const { requests } = await open(
      {},
      { more: { [OFFER]: { status, body: { status, ...body } } } },
    );
    await userEvent.click(box(10001));
    await fill();
    answers[CANDIDATES] = {
      status: 200,
      body: {
        mandates: [candidate('A', { obstacles: ['OPEN_VERSION'] }), candidate('D')],
        recipients: [RECIPIENT],
      },
    };

    await send();

    expect(await screen.findByText(text)).toBeVisible();
    await waitFor(() => {
      expect(requests.filter(({ call }) => call === CANDIDATES)).toHaveLength(2);
    });
    // What is no longer possible is not chosen any more.
    expect(await screen.findByText('0 von 1 gewählt')).toBeVisible();
  });

  it.each([
    [{ mandates: [] }, 'Sie haben keine Mandate.'],
    [{ recipients: [] }, 'Es gibt keine andere Vertrauensperson, die Mandate übernehmen kann.'],
  ])('zeigt statt des Formulars, warum nichts geht', async (body, text) => {
    await open(body);

    expect(screen.getByText(text)).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Übergabe anbieten' })).toBeNull();
  });

  it('sagt, was übergeht und dass der Zugriff endet', async () => {
    await open();

    expect(
      screen.getByText(
        'Mit dem Mandat gehen alle Angaben über, auch interne Bemerkungen, Schreiben und Dokumente. Nach der Annahme haben Sie keinen Zugriff mehr.',
      ),
    ).toBeVisible();
    expect(screen.getByRole('option', { name: 'Nora Nachfolgerin, 0999 123' })).toBeVisible();
  });

  it('bietet nach einem Ladefehler einen neuen Versuch an', async () => {
    await open(
      {},
      {
        more: {
          [CANDIDATES]: { status: 429, body: { status: 429, code: 'USAGE_LIMIT_EXCEEDED' } },
        },
      },
    );

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    );
    answers[CANDIDATES] = { status: 200, body: { mandates: MANDATES, recipients: [RECIPIENT] } };
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    expect(await screen.findByText('0 von 2 gewählt')).toBeVisible();
  });
});
