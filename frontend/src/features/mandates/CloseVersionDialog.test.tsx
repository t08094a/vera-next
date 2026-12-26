/**
 * Tests of the dialog „Version abschließen“ without stored name and phone (spec 023 tasks.md T025;
 * FR-007, FR-012) and of the note on late reductions (027 US5; FR-013, FR-014).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { stubServer, type StubAnswer } from '../../test/session';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { TrustedPersonProvider } from '../settings/TrustedPersonContext';
import { CloseVersionDialog } from './CloseVersionDialog';

/** The session of a logged in trusted person. */
const SESSION = {
  status: 200,
  body: { step: 'AUTHENTICATED', username: 'vertrauensperson.a', roles: ['TRUSTED_PERSON'] },
};

/**
 * Renders the dialog of version 1 with session and details context.
 */
function renderDialog(): void {
  renderAbovePage(
    <MemoryRouter>
      <SessionProvider>
        <TrustedPersonProvider>
          <CloseVersionDialog mandate={testMandate()} onDone={vi.fn()} onCancel={vi.fn()} />
        </TrustedPersonProvider>
      </SessionProvider>
    </MemoryRouter>,
  );
}

describe('CloseVersionDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('sperrt den Abschluss ohne Name und Telefon und verweist auf die Einstellungen', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: false, version: 0 } },
    });
    renderDialog();

    expect(
      await screen.findByText(/bis dahin lässt sich die Version nicht abschließen/),
    ).toBeVisible();
    expect(screen.getByRole('link', { name: 'Einstellungen' })).toHaveAttribute(
      'href',
      '/einstellungen',
    );
    expect(screen.getByRole('button', { name: 'Abschließen' })).toBeDisabled();
  });

  it('steht über der gesperrten Seite und beginnt bei der Überschrift (031 FR-011)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
    });
    renderDialog();

    const dialog = screen.getByRole('dialog', { name: 'Version 1 abschließen' });
    expectPageLocked(dialog);
    expect(screen.getByRole('heading', { name: 'Version 1 abschließen' })).toHaveFocus();
    // Nothing gets lost by closing (031 FR-012).
    expect(await screen.findByRole('button', { name: 'Abschließen' })).toHaveClass('primary', {
      exact: true,
    });
  });

  it('erklärt die Ablehnung TRUSTED_PERSON_INCOMPLETE des Servers', async () => {
    const answers = {
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      [`POST /api/mandates/${testMandate().id}/versions/open/close`]: {
        status: 409,
        body: { status: 409, code: 'TRUSTED_PERSON_INCOMPLETE' },
      },
    };
    stubServer(answers);
    renderDialog();

    await userEvent.click(await screen.findByRole('button', { name: 'Abschließen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'wenn Sie Ihren Namen und Ihre Telefonnummer in den Einstellungen eingetragen haben',
    );
  });
});

describe('CloseVersionDialog: Hinweis bei später Reduzierung (027 US5)', () => {
  /** Path of the totals at the cutoffs. */
  const FLOORS = `GET /api/mandates/${MANDATE_ID}/versions/open/contribution-floors`;

  /** Totals at the cutoffs as in example B. */
  const ANSWER: StubAnswer = {
    status: 200,
    body: {
      floors: [
        {
          fiscalYear: '2026',
          start: '2026-01-01',
          end: '2026-12-31',
          reductionCutoff: '2026-02-28',
          sumAtCutoff: '150000.00',
        },
        {
          fiscalYear: '2027',
          start: '2027-01-01',
          end: '2027-12-31',
          reductionCutoff: '2027-02-28',
          sumAtCutoff: '150000.00',
        },
      ],
    },
  };

  /** Beginning of the note. */
  const NOTE = /^Der Beitrag für/;

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  /**
   * Opens the dialog of version 2 on 2026-06-01.
   *
   * @param total the total of the open version
   * @param answer the answer with the totals at the cutoffs
   * @returns the requests sent
   */
  function open(total: string, answer: StubAnswer = ANSWER): ReturnType<typeof stubServer> {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      [FLOORS]: answer,
    });
    const mandate = testMandate({
      openVersion: {
        number: 2,
        startedAt: '2026-06-01T09:00:00Z',
        preview: {
          positions: [{ id: 'p-1', change: 'REMOVED', title: 'Pflug', fields: [] }],
          groups: [],
          buildings: [],
          values: [],
          totals: { before: '150000.00', after: total },
        },
      },
    });
    render(
      <MemoryRouter>
        <SessionProvider>
          <TrustedPersonProvider>
            <CloseVersionDialog
              mandate={mandate}
              today={new Date(2026, 5, 1)}
              onDone={vi.fn()}
              onCancel={vi.fn()}
            />
          </TrustedPersonProvider>
        </SessionProvider>
      </MemoryRouter>,
    );
    return requests;
  }

  /**
   * Enters another valid-from date.
   *
   * @param value the date
   */
  function enter(value: string): void {
    fireEvent.change(screen.getByLabelText('Gültig ab'), { target: { value } });
  }

  it('nennt Jahr, Stichtag und Stand und folgt dem eingegebenen Datum', async () => {
    const requests = open('120000.00');

    const note = await screen.findByText(NOTE);
    expect(note).toHaveTextContent(
      'Der Beitrag für 2026 sinkt durch diese Reduzierung nicht unter den Stand vom 28.02.2026: Es zählen weiter mindestens 150.000,00 €. Reduzierungen senken den Beitrag nur, wenn sie bis zum Stichtag gelten.',
    );
    expect(note).toHaveAttribute('role', 'note');
    expect(note.closest('[aria-live="polite"]')).not.toBeNull();
    expect(screen.getByRole('button', { name: 'Abschließen' })).toBeEnabled();

    enter('2027-02-28');
    expect(screen.queryByText(NOTE)).toBeNull();
    enter('2027-03-01');
    expect(screen.getByText(NOTE)).toHaveTextContent('für 2027');
    enter('');
    expect(screen.queryByText(NOTE)).toBeNull();
    enter('2028-03-01');
    expect(screen.queryByText(NOTE)).toBeNull();
    expect(requests.filter((request) => request.call === FLOORS)).toHaveLength(1);
  });

  it.each(['150000.00', '160000.00'])(
    'schweigt bei gleicher oder höherer Summe: %s',
    async (total) => {
      const requests = open(total);

      await waitFor(() => {
        expect(requests.some((request) => request.call === FLOORS)).toBe(true);
      });
      // The date change renders again after the answer has arrived.
      await screen.findByRole('button', { name: 'Abschließen' });
      enter('2026-07-01');
      expect(screen.queryByText(NOTE)).toBeNull();
    },
  );

  it('schweigt ohne Stand am Stichtag', async () => {
    const requests = open('120000.00', {
      status: 200,
      body: {
        floors: [
          {
            fiscalYear: '2026',
            start: '2026-01-01',
            end: '2026-12-31',
            reductionCutoff: '2026-02-28',
            sumAtCutoff: null,
          },
        ],
      },
    });

    await waitFor(() => {
      expect(requests.some((request) => request.call === FLOORS)).toBe(true);
    });
    enter('2026-07-01');
    expect(screen.queryByText(NOTE)).toBeNull();
  });

  it('lässt sich auch ohne ermittelten Stand abschließen', async () => {
    const requests = open('120000.00', { status: 503, body: { status: 503, code: 'X' } });

    await waitFor(() => {
      expect(requests.some((request) => request.call === FLOORS)).toBe(true);
    });
    expect(screen.queryByText(NOTE)).toBeNull();
    expect(screen.queryByRole('alert')).toBeNull();
    expect(screen.getByRole('button', { name: 'Abschließen' })).toBeEnabled();
  });
});
