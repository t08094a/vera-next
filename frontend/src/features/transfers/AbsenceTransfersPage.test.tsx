/** Tests of the transfer after an absence (049 US4, FR-013 to FR-017; contracts/ui.md). */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import {
  absenceTransfer,
  candidate,
  LOCKED_PERSON,
  mandateId,
  RECIPIENT,
  TRANSFER_ID,
  transferSession,
} from '../../test/transfers';
import { AdminAbsencePage, OfficeAbsencePage } from './AbsenceTransfersPage';

/** Locked people and transfers. */
const LIST = 'GET /api/absence-transfers';

/** The mandates of the locked person. */
const CANDIDATES = `GET /api/absence-transfers/candidates?from=${LOCKED_PERSON.id}`;

/** The offer. */
const OFFER = 'POST /api/absence-transfers';

/** The heading. */
const TITLE = 'Mandate bei Ausfall übergeben';

/** The selection of a locked person. */
const SELECTION: StubAnswer = {
  status: 200,
  body: {
    mandates: [
      candidate('A', { obstacles: ['OPEN_VERSION', 'DRAFT'] }),
      candidate('B', { obstacles: ['OFFERED'] }),
    ],
    recipients: [RECIPIENT],
  },
};

/** Changeable answers of the server. */
let answers: Record<string, StubAnswer>;

/**
 * Opens a page.
 *
 * @param page the page
 * @param role the role of the account
 * @param more further answers
 * @returns the recorded requests
 */
async function open(
  page: React.JSX.Element,
  role: 'OFFICE_MANAGER' | 'ADMINISTRATOR',
  more: Readonly<Record<string, StubAnswer>> = {},
): Promise<StubRequest[]> {
  answers = {
    ...transferSession([role]),
    [LIST]: { status: 200, body: { persons: [LOCKED_PERSON], transfers: [] } },
    [CANDIDATES]: SELECTION,
    ...more,
  };
  const requests = stubServer(answers);
  await renderPage(page, TITLE);
  await waitFor(() => {
    expect(screen.queryByText('Übergaben werden geladen …')).toBeNull();
  });
  return requests;
}

/** Chooses the locked person. */
async function choosePerson(): Promise<void> {
  await userEvent.selectOptions(
    screen.getByLabelText('Gesperrte Vertrauensperson'),
    'Verena Vertrauen (2 Mandate)',
  );
  await screen.findByRole('region', { name: 'Mandate zur Übergabe' });
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('AbsenceTransfersPage', () => {
  it('erklärt den Weg, wenn niemand gesperrt ist', async () => {
    await open(<OfficeAbsencePage />, 'OFFICE_MANAGER', {
      [LIST]: { status: 200, body: { persons: [], transfers: [] } },
    });

    expect(screen.getByText('Zurzeit gibt es kein gesperrtes Konto mit Mandaten.')).toBeVisible();
    expect(screen.getByText(/sperrt ein Administrator ihr Konto/)).toBeVisible();
    expect(screen.queryByRole('combobox')).toBeNull();
  });

  it('zeigt offene Versionen und Entwürfe als Hinweis und übergibt trotzdem', async () => {
    const requests = await open(<OfficeAbsencePage />, 'OFFICE_MANAGER', {
      [OFFER]: { status: 201, body: absenceTransfer() },
    });
    await choosePerson();

    const row = screen.getByRole('checkbox', { name: 'Mandat 10001 übergeben' }).closest('tr');
    expect(row).toHaveTextContent('offene Version geht mit über, offener Entwurf wird gelöscht');
    expect(row).toHaveTextContent('Mitglied A');
    expect(within(row as HTMLElement).queryByRole('link')).toBeNull();
    expect(screen.getByRole('checkbox', { name: 'Mandat 10002 übergeben' })).toBeDisabled();
    await userEvent.click(screen.getByRole('button', { name: 'Alle wählen' }));
    await userEvent.selectOptions(screen.getByLabelText('Neue Vertrauensperson'), RECIPIENT.id);
    expect(screen.getByLabelText('Grund')).toHaveValue('ABSENCE');
    answers[LIST] = {
      status: 200,
      body: { persons: [LOCKED_PERSON], transfers: [absenceTransfer()] },
    };
    await userEvent.click(screen.getByRole('button', { name: 'Übergabe anbieten' }));

    expect(
      await screen.findByText(
        'Die Übergabe ist angeboten. Sie wirkt, sobald die neue Vertrauensperson sie annimmt.',
      ),
    ).toBeVisible();
    expect(requests.find(({ call }) => call === OFFER)?.body).toEqual({
      from: LOCKED_PERSON.id,
      to: RECIPIENT.id,
      reason: 'ABSENCE',
      mandateIds: [mandateId('A')],
    });
    expect(await screen.findByRole('region', { name: 'Tabelle der Übergaben' })).toHaveTextContent(
      'offen',
    );
    expect(screen.queryByRole('region', { name: 'Mandate zur Übergabe' })).toBeNull();
  });

  it('zeigt einem Administrator keine Namen von Versicherungsnehmern', async () => {
    await open(<AdminAbsencePage />, 'ADMINISTRATOR', {
      [CANDIDATES]: {
        status: 200,
        body: {
          mandates: [candidate('A', { policyholderName: null })],
          recipients: [RECIPIENT],
        },
      },
    });

    expect(screen.getByRole('navigation', { name: 'Verwaltung' })).toBeVisible();
    await choosePerson();
    expect(screen.queryByRole('columnheader', { name: 'Versicherungsnehmer' })).toBeNull();
    expect(screen.queryByText('nicht lesbar')).toBeNull();
  });

  it('zieht ein offenes Angebot nach der Rückfrage zurück', async () => {
    const withdrawn = absenceTransfer({ status: 'WITHDRAWN', decidedAt: '2026-11-29T10:00:00Z' });
    await open(<OfficeAbsencePage />, 'OFFICE_MANAGER', {
      [LIST]: { status: 200, body: { persons: [], transfers: [absenceTransfer()] } },
      [`POST /api/absence-transfers/${TRANSFER_ID}/withdrawal`]: { status: 200, body: withdrawn },
    });
    await userEvent.click(screen.getByRole('button', { name: /^Zurückziehen/ }));
    answers[LIST] = { status: 200, body: { persons: [], transfers: [withdrawn] } };

    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Zurückziehen' }),
    );

    expect(await screen.findByText('Die Übergabe ist zurückgezogen.')).toBeVisible();
    expect(await screen.findByText('zurückgezogen')).toBeVisible();
    expect(screen.queryByRole('button', { name: /^Zurückziehen/ })).toBeNull();
  });

  it('erklärt, wenn das Konto inzwischen entsperrt ist, und lädt neu', async () => {
    const requests = await open(<OfficeAbsencePage />, 'OFFICE_MANAGER', {
      [CANDIDATES]: { status: 409, body: { status: 409, code: 'PERSON_NOT_LOCKED' } },
    });
    await userEvent.selectOptions(
      screen.getByLabelText('Gesperrte Vertrauensperson'),
      LOCKED_PERSON.id,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Das Konto der bisherigen Vertrauensperson ist nicht mehr gesperrt. Sie muss die Mandate selbst übergeben.',
    );
    expect(requests.filter(({ call }) => call === LIST).length).toBeGreaterThan(0);
  });

  it('zeigt einen Ladefehler mit neuem Versuch', async () => {
    await open(<OfficeAbsencePage />, 'OFFICE_MANAGER', { [LIST]: { status: 500, body: {} } });

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Die Übergaben konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
    );
    answers[LIST] = { status: 200, body: { persons: [], transfers: [] } };
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    expect(await screen.findByText(/kein gesperrtes Konto/)).toBeVisible();
  });
});
