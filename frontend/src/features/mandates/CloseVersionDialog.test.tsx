/**
 * Tests of the dialog „Version abschließen“ without stored name and phone (spec 023 tasks.md T025;
 * FR-007, FR-012), of the day the documents were handed over (033 US2; FR-006, FR-007, FR-009) and of the note on late reductions (027 US5; FR-013, FR-014).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from '../../app/SessionContext';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { stubServer, type StubAnswer } from '../../test/session';
import { CLOSED_VERSION, MANDATE_ID, testChange, testMandate } from '../../test/mandates';
import { TrustedPersonProvider } from '../settings/TrustedPersonContext';
import { CloseVersionDialog } from './CloseVersionDialog';
import type { Mandate } from './mandateFormValues';

/** The session of a logged in trusted person. */
const SESSION = {
  status: 200,
  body: { step: 'AUTHENTICATED', username: 'vertrauensperson.a', roles: ['TRUSTED_PERSON'] },
};

/** Request that closes the open version. */
const CLOSE = `POST /api/mandates/${MANDATE_ID}/versions/open/close`;

/** Label of the day the documents were handed over. */
const HANDOVER = 'Unterlagen ausgehändigt am';

/**
 * Renders the dialog of version 1 with session and details context.
 *
 * @param handoverDays the most days between handover and closing, if loaded
 * @param mandate the mandate, created here if missing
 * @returns the callback after closing
 */
function renderDialog(
  handoverDays?: number,
  mandate: Mandate = testMandate(),
): (mandate: Mandate) => void {
  const onDone = vi.fn<(mandate: Mandate) => void>();
  renderAbovePage(
    <MemoryRouter>
      <SessionProvider>
        <TrustedPersonProvider>
          <CloseVersionDialog
            mandate={mandate}
            {...(handoverDays === undefined ? {} : { handoverDays })}
            onDone={onDone}
            onCancel={vi.fn()}
          />
        </TrustedPersonProvider>
      </SessionProvider>
    </MemoryRouter>,
  );
  return onDone;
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

    fireEvent.change(await screen.findByLabelText(HANDOVER), { target: { value: '2026-11-20' } });
    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'wenn Sie Ihren Namen und Ihre Telefonnummer in den Einstellungen eingetragen haben',
    );
  });
});

describe('CloseVersionDialog: Aushändigung der Unterlagen (033 US2)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  /**
   * Opens the dialog of version 1 with 20 days.
   *
   * @param answer the answer to the closing
   * @returns the requests sent and the callback after closing
   */
  function open(answer: StubAnswer): {
    requests: ReturnType<typeof stubServer>;
    onDone: (mandate: Mandate) => void;
  } {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      [CLOSE]: answer,
    });
    return { requests, onDone: renderDialog(20) };
  }

  /**
   * An answer that refuses the date.
   *
   * @param code the code of the field error
   * @returns the answer
   */
  function refusal(code: string): StubAnswer {
    return {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [{ field: 'documentsHandedOverOn', code }],
      },
    };
  }

  it('verlangt das Datum ohne Vorbelegung und weist auf die Endgültigkeit hin', async () => {
    const { requests, onDone } = open({ status: 200, body: testMandate() });

    const field = await screen.findByLabelText(HANDOVER);
    expect(field).toHaveValue('');
    expect(field).toBeRequired();
    expect(field).toHaveAccessibleDescription(
      'Nicht in der Zukunft und höchstens 20 Tage zurück. Nach dem Speichern lässt sich das Datum nur noch mit Begründung berichtigen.',
    );

    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Bitte das Datum der Aushändigung eintragen.',
    );
    expect(field).toBeInvalid();
    expect(requests.some(({ call }) => call === CLOSE)).toBe(false);
    expect(onDone).not.toHaveBeenCalled();
  });

  it('sendet das Datum gemeinsam mit dem Abschluss', async () => {
    const { requests, onDone } = open({ status: 200, body: testMandate() });

    fireEvent.change(await screen.findByLabelText(HANDOVER), { target: { value: '2026-11-20' } });
    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    await waitFor(() => {
      expect(onDone).toHaveBeenCalledOnce();
    });
    expect(requests.find(({ call }) => call === CLOSE)?.body).toEqual({
      version: testMandate().version,
      documentsHandedOverOn: '2026-11-20',
    });
  });

  it.each([
    ['REQUIRED', 'Bitte das Datum der Aushändigung eintragen.'],
    ['FORMAT', 'Bitte ein gültiges Datum eintragen.'],
    ['DATE_RANGE', 'Das Datum darf nicht in der Zukunft und höchstens 20 Tage zurück liegen.'],
  ])('zeigt die Ablehnung %s des Servers am Feld', async (code, text) => {
    const { onDone } = open(refusal(code));
    const field = await screen.findByLabelText(HANDOVER);

    fireEvent.change(field, { target: { value: '2026-01-01' } });
    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(field).toBeInvalid();
    expect(field).toHaveValue('2026-01-01');
    expect(screen.getByRole('button', { name: 'Abschließen' })).toBeEnabled();
    expect(onDone).not.toHaveBeenCalled();
  });

  it('fragt bei einem Mandat aus dem Altsystem nicht nach der Aushändigung (FR-013)', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      [CLOSE]: { status: 200, body: testMandate() },
    });
    const onDone = renderDialog(
      20,
      testMandate({
        openVersion: { number: 1, startedAt: '2026-11-29T09:00:00Z', takenOver: true },
      }),
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Abschließen' }));

    await waitFor(() => {
      expect(onDone).toHaveBeenCalledOnce();
    });
    expect(screen.queryByLabelText(HANDOVER)).not.toBeInTheDocument();
    expect(requests.find(({ call }) => call === CLOSE)?.body).toEqual({
      version: testMandate().version,
    });
  });

  it('nennt ohne geladene Einstellung keine Zahl von Tagen', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      [CLOSE]: refusal('DATE_RANGE'),
    });
    renderDialog();
    const field = await screen.findByLabelText(HANDOVER);
    expect(field).toHaveAccessibleDescription(
      'Nicht in der Zukunft. Nach dem Speichern lässt sich das Datum nur noch mit Begründung berichtigen.',
    );

    fireEvent.change(field, { target: { value: '2026-01-01' } });
    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Das Datum darf nicht in der Zukunft und nicht zu weit zurück liegen.',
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
    // The handover belongs to version 1 only (033 FR-006).
    expect(screen.queryByLabelText(HANDOVER)).toBeNull();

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

describe('CloseVersionDialog: Wechsel des Versicherungsnehmers (042 US2)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  /** Version 2 in progress with a farm transfer. */
  const CHANGING = testMandate({
    lastVersion: CLOSED_VERSION,
    openVersion: {
      number: 2,
      startedAt: '2026-11-29T09:00:00Z',
      preview: {
        positions: [],
        groups: [],
        buildings: [],
        values: [
          { field: 'policyholderChange.reason', before: null, after: 'FARM_TRANSFER' },
          { field: 'policyholderChange.effectiveOn', before: null, after: '2026-10-01' },
        ],
        totals: { before: '100.00', after: '100.00' },
      },
    },
    policyholderChanges: [testChange({ closed: false })],
  });

  /**
   * Opens the dialog with the change.
   *
   * @param answer the answer to the closing
   * @returns the requests sent and the callback after closing
   */
  function open(answer: StubAnswer): {
    requests: ReturnType<typeof stubServer>;
    onDone: (mandate: Mandate) => void;
  } {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/trusted-person/details': { status: 200, body: { complete: true, version: 1 } },
      [`GET /api/mandates/${MANDATE_ID}/versions/open/contribution-floors`]: {
        status: 200,
        body: { floors: [] },
      },
      [CLOSE]: answer,
    });
    return { requests, onDone: renderDialog(20, CHANGING) };
  }

  it('nennt den Wechsel und verlangt die Aushändigung an den neuen', async () => {
    const { requests } = open({ status: 200, body: testMandate() });

    const field = await screen.findByLabelText(HANDOVER);
    expect(field).toBeRequired();
    const dialog = screen.getByRole('dialog', { name: 'Version 2 abschließen' });
    expect(dialog).toHaveTextContent('Art: Datenänderung, Wechsel des Versicherungsnehmers');
    expect(dialog).toHaveTextContent('Wechsel des Versicherungsnehmers: – → Hofübergabe');
    expect(dialog).toHaveTextContent('Übergang am: – → 01.10.2026');
    expect(screen.getByRole('note')).toHaveTextContent(
      'Hofübergabe zum 01.10.2026: Mit dem Abschluss löst der neue Versicherungsnehmer Altbauer Hof GbR ab.',
    );

    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Bitte das Datum der Aushändigung eintragen.',
    );
    expect(requests.some(({ call }) => call === CLOSE)).toBe(false);
  });

  it('sendet „gültig ab“ und Aushändigung gemeinsam', async () => {
    const { requests, onDone } = open({ status: 200, body: testMandate() });
    fireEvent.change(await screen.findByLabelText(HANDOVER), { target: { value: '2026-11-20' } });
    fireEvent.change(screen.getByLabelText('Gültig ab'), { target: { value: '2026-12-01' } });

    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    await waitFor(() => {
      expect(onDone).toHaveBeenCalledOnce();
    });
    expect(requests.find(({ call }) => call === CLOSE)?.body).toEqual({
      version: 2,
      validFrom: '2026-12-01',
      documentsHandedOverOn: '2026-11-20',
    });
  });
});
