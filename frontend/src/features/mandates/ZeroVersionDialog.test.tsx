/**
 * Tests of setting a terminated mandate to 0,00 € (045 tasks.md T012, T019, T022; FR-001, FR-002,
 * FR-004 to FR-007, FR-014 to FR-017; contracts/ui.md): the dialog with its consequences, and what
 * certificate, termination, corrections and versions say about it.
 */
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, MemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { CLOSED_VERSION, MANDATE_ID, testMandate } from '../../test/mandates';
import { holdAnswer, stubServer, type StubAnswer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import { MandateVersionPage } from './MandateVersionPage';
import { policyholderChangeable } from './policyholderChangeApi';
import { RevocationDialog } from './RevocationDialog';
import { TerminationSection } from './TerminationSection';
import { VersionBar } from './VersionBar';
import { VersionHistory } from './VersionHistory';
import type { VersionListEntry } from './versionsApi';
import { ZeroVersionDialog } from './ZeroVersionDialog';

/** Path of the mandate. */
const BASE = `/api/mandates/${MANDATE_ID}`;

/** Path of the possible days. */
const OPTIONS = `GET ${BASE}/zero-version`;

/** Path of the step. */
const ZERO = `POST ${BASE}/zero-version`;

/** Today of the tests. */
const TODAY = new Date(2026, 10, 29);

/** The label of the button that opens the dialog. */
const OPEN = 'Auf 0,00 € setzen …';

/** The label of the button that confirms. */
const CONFIRM = 'Auf 0,00 € setzen';

/** An ordinary termination to the end of the next year. */
const TERMINATION = {
  number: 1,
  kind: 'ORDINARY',
  receivedOn: '2026-11-20',
  endsOn: '2027-12-31',
  letter: null,
} as const;

/** The terminated mandate with version 1 closed. */
const TERMINATED = testMandate({ termination: TERMINATION, lastVersion: CLOSED_VERSION });

/** The version of 0,00 € and the one before. */
const ZERO_VERSION = {
  number: 2,
  validFrom: '2027-01-15',
  previousNumber: 1,
  previousValidFrom: '2026-01-01',
} as const;

/** The mandate after the step. */
const ZEROED = testMandate({
  version: 3,
  termination: TERMINATION,
  totalSumNew: '0.00',
  totalSumPrevious: '100.00',
  zeroVersion: ZERO_VERSION,
  lastVersion: {
    number: 2,
    validFrom: '2027-01-15',
    closedAt: '2026-11-29T09:00:00Z',
    kind: 'DECREASE',
  },
});

/** The revocation of the termination that lifted version 2. */
const REVOKED = {
  number: 1,
  kind: 'ORDINARY',
  receivedOn: '2026-11-20',
  endsOn: '2027-12-31',
  letter: null,
  end: 'REVOKED',
  revokedOn: '2026-12-05',
  revocationLetter: null,
} as const;

/** The sentence about lifting version 2. */
const LIFTED =
  'Version 2 (0,00 €) wird aufgehoben. Version 1 gilt wieder ab 01.01.2026, mit allen Positionen. Der volle Beitrag ist wieder fällig.';

/**
 * The answer with the possible days until the end of February and the cutoffs of two years.
 *
 * @param sumAtCutoff the total at the cutoff of 2026
 * @returns the answer
 */
function options(sumAtCutoff: string | null = '100.00'): StubAnswer {
  return {
    status: 200,
    body: {
      earliest: '2026-11-29',
      latest: '2027-11-29',
      floors: [
        {
          fiscalYear: '2026',
          start: '2026-01-01',
          end: '2026-12-31',
          reductionCutoff: '2026-02-28',
          sumAtCutoff,
        },
        {
          fiscalYear: '2027',
          start: '2027-01-01',
          end: '2027-12-31',
          reductionCutoff: '2027-02-28',
          sumAtCutoff: '100.00',
        },
      ],
    },
  };
}

/** Callbacks of a rendered dialog. */
interface Callbacks {
  readonly done: (mandate: Mandate) => void;
  readonly cancel: () => void;
}

/**
 * Renders the dialog above a page.
 *
 * @returns the callbacks
 */
function renderDialog(): Callbacks {
  const callbacks = { done: vi.fn(), cancel: vi.fn() };
  renderAbovePage(
    <ZeroVersionDialog mandate={TERMINATED} onDone={callbacks.done} onCancel={callbacks.cancel} />,
  );
  return callbacks;
}

/**
 * Enters a day into the loaded dialog.
 *
 * @param day the ISO date
 */
async function enter(day: string): Promise<void> {
  fireEvent.change(await screen.findByLabelText('Gültig ab'), { target: { value: day } });
}

/**
 * Presses a button.
 *
 * @param name its name
 */
async function press(name: string): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name }));
}

/**
 * Renders the section „Kündigung“.
 *
 * @param mandate the mandate
 * @returns the callback for changes
 */
function renderSection(mandate: Mandate): (mandate: Mandate) => void {
  const changed = vi.fn();
  render(<TerminationSection mandate={mandate} today={TODAY} onChanged={changed} />);
  return changed;
}

/**
 * A closed version of 0,00 € that was lifted.
 *
 * @param liftedReason why
 * @returns the entry
 */
function lifted(liftedReason: 'REVOKED' | 'RECORDED_IN_ERROR'): VersionListEntry {
  return {
    number: 2,
    status: 'LIFTED',
    liftedAt: '2026-12-05T23:30:00Z',
    liftedReason,
    startedAt: '2026-11-29T09:00:00Z',
    closedAt: '2026-11-29T09:00:00Z',
    validFrom: '2027-01-15',
    kind: 'DECREASE',
    totalSumNew: '0.00',
    totalSumPrevious: '100.00',
    summary: {
      positions: [],
      groups: [],
      buildings: [],
      values: [],
      totals: { before: '100.00', after: '0.00' },
    },
  };
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('ZeroVersionDialog', () => {
  it('nennt Mandat, Tage und Folgen und beginnt mit dem frühesten Tag', async () => {
    stubServer({ [OPTIONS]: options() });
    renderDialog();

    const dialog = screen.getByRole('dialog', { name: 'Mandat auf 0,00 € setzen' });
    expectPageLocked(dialog);
    expect(screen.getByRole('button', { name: CONFIRM })).toBeDisabled();
    const day = await screen.findByLabelText('Gültig ab');
    expect(day).toHaveValue('2026-11-29');
    expect(day).toHaveAccessibleDescription('von 29.11.2026 bis 29.11.2027');
    expect(dialog).toHaveTextContent('10042');
    expect(dialog).toHaveTextContent('Erika Mustermann');
    expect(dialog).toHaveTextContent('Ab dem 29.11.2026 besteht kein Versicherungsschutz mehr.');
    expect(dialog).toHaveTextContent(
      'Alle Positionen und Einzelwerte werden aus dem Mandat entfernt. Nimmt das Mitglied die Kündigung zurück, sind sie wieder da.',
    );
    expect(dialog).toHaveTextContent('auszudrucken und vom Mitglied zu unterschreiben');
  });

  it('sagt je Tag, ob der Beitrag trotzdem fällig ist', async () => {
    stubServer({ [OPTIONS]: options() });
    renderDialog();
    const dialog = screen.getByRole('dialog');

    await enter('2026-12-31');
    expect(dialog).toHaveTextContent(
      'Der Beitrag für 2026 ist trotzdem fällig: Die Version gilt erst nach dem Stichtag 28.02.2026.',
    );
    await enter('2027-02-28');
    expect(dialog).toHaveTextContent('Für 2027 ist kein Beitrag fällig (Stichtag 28.02.2027).');
    expect(dialog).not.toHaveTextContent('trotzdem');
    await enter('2027-03-01');
    expect(dialog).toHaveTextContent(
      'Der Beitrag für 2027 ist trotzdem fällig: Die Version gilt erst nach dem Stichtag 28.02.2027.',
    );
    await enter('2028-01-01');
    expect(dialog).not.toHaveTextContent('Stichtag');
    await enter('');
    expect(dialog).not.toHaveTextContent('Versicherungsschutz mehr');
  });

  it('nennt keinen Beitrag, wenn am Stichtag noch keine Version galt', async () => {
    stubServer({ [OPTIONS]: options(null) });
    renderDialog();

    await enter('2026-12-01');

    expect(screen.getByRole('dialog')).toHaveTextContent('Für 2026 ist kein Beitrag fällig');
  });

  it('setzt nach der Bestätigung auf 0,00 € und lässt sich dabei nicht abbrechen', async () => {
    const requests = stubServer({ [OPTIONS]: options(), [ZERO]: { status: 200, body: ZEROED } });
    const release = holdAnswer(ZERO);
    const { done, cancel } = renderDialog();
    await enter('2027-01-15');

    await press(CONFIRM);
    expect(screen.getByRole('status')).toHaveTextContent('Wird gespeichert');
    fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' });
    expect(cancel).not.toHaveBeenCalled();
    release();

    await waitFor(() => {
      expect(done).toHaveBeenCalledWith(ZEROED);
    });
    expect(requests.at(-1)?.body).toEqual({
      version: 2,
      confirmed: true,
      validFrom: '2027-01-15',
    });
  });

  it('bricht mit Escape und „Abbrechen“ ab', async () => {
    const requests = stubServer({ [OPTIONS]: options() });
    const { cancel } = renderDialog();
    await screen.findByLabelText('Gültig ab');

    fireEvent.keyDown(screen.getByRole('dialog'), { key: 'a' });
    expect(cancel).not.toHaveBeenCalled();
    fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' });
    await press('Abbrechen');

    expect(cancel).toHaveBeenCalledTimes(2);
    expect(requests).toHaveLength(1);
  });

  it.each([
    [{ status: 422, errors: [{ field: 'validFrom', code: 'REQUIRED' }] }, 'Bitte angeben, ab wann'],
    [{ status: 422, errors: [{ field: 'validFrom', code: 'DATE_RANGE' }] }, 'nicht möglich'],
    [{ status: 409, code: 'CONTRACT_ENDED' }, 'nichts mehr auf 0,00 € zu setzen'],
    [{ status: 409, code: 'VERSION_ALREADY_OPEN' }, 'zuerst abschließen oder verwerfen'],
    [{ status: 409, code: 'STALE_VERSION' }, 'inzwischen geändert'],
    [{ status: 409, code: 'TRUSTED_PERSON_INCOMPLETE' }, 'Ihren Namen und Ihre Telefonnummer'],
  ])('zeigt eine Ablehnung im Dialog: %j', async (body, message) => {
    const requests = stubServer({
      [OPTIONS]: options(),
      [ZERO]: { status: body.status, body: { code: 'VALIDATION_FAILED', ...body } },
    });
    const { done } = renderDialog();
    await enter('');

    await press(CONFIRM);

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(requests.at(-1)?.body).toMatchObject({ validFrom: null });
    expect(done).not.toHaveBeenCalled();
    expect(screen.getByRole('button', { name: CONFIRM })).toBeEnabled();
  });

  it('sagt, warum es keine möglichen Tage gibt', async () => {
    stubServer({ [OPTIONS]: { status: 409, body: { status: 409, code: 'ZEROED' } } });
    renderDialog();

    expect(await screen.findByRole('alert')).toHaveTextContent('schon auf 0,00 € gesetzt');
    expect(screen.queryByLabelText('Gültig ab')).toBeNull();
    expect(screen.getByRole('button', { name: CONFIRM })).toBeDisabled();
  });
});

describe('Abschnitt „Kündigung“ (045)', () => {
  it('setzt das gekündigte Mandat auf 0,00 €', async () => {
    stubServer({ [OPTIONS]: options(), [ZERO]: { status: 200, body: ZEROED } });
    const changed = renderSection(TERMINATED);

    await press(OPEN);
    await press('Abbrechen');
    expect(screen.queryByRole('dialog')).toBeNull();
    await press(OPEN);
    await screen.findByLabelText('Gültig ab');
    await press(CONFIRM);

    await waitFor(() => {
      expect(changed).toHaveBeenCalledWith(ZEROED);
    });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('verweist bei offener Version auf Abschließen oder Verwerfen', () => {
    renderSection({
      ...TERMINATED,
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z' },
    });

    expect(screen.getByText(/zuerst die offene Version abschließen/)).toBeVisible();
    expect(screen.queryByRole('button', { name: OPEN })).toBeNull();
  });

  it.each<[string, Partial<Mandate>]>([
    ['archiviert', { status: 'ARCHIVED' }],
    ['schon auf 0,00 € gesetzt', { zeroVersion: ZERO_VERSION }],
    ['ohne Versicherungssumme', { totalSumNew: '0.00' }],
    ['Vertrag schon beendet', { termination: { ...TERMINATION, endsOn: '2026-11-28' } }],
    [
      'Erwerber mit sofortiger Wirkung',
      { termination: { ...TERMINATION, kind: 'ACQUIRER_IMMEDIATE' } },
    ],
  ])('bietet das Setzen nicht an: %s', (_, extra) => {
    renderSection({ ...TERMINATED, ...extra });

    expect(screen.queryByRole('button', { name: OPEN })).toBeNull();
    expect(screen.queryByText(/Zum Setzen auf 0,00 €/)).toBeNull();
  });

  it('nennt Tag und Version und beim Entfernen der Kündigung die Folgen', async () => {
    renderSection(ZEROED);

    expect(screen.getByRole('region', { name: 'Kündigung' })).toHaveTextContent(
      'Auf 0,00 € gesetztab 15.01.2027 (Version 2)',
    );
    await press('Kündigung irrtümlich erfasst');
    expect(screen.getByRole('alertdialog')).toHaveTextContent(LIFTED);
  });

  it.each([
    [
      true,
      'Version 2 (0,00 €) gilt wieder ab 15.01.2027. Ab dann besteht kein Versicherungsschutz.',
    ],
    [
      false,
      'Version 2 bleibt aufgehoben, weil es schon eine spätere Version gibt. Das Mandat lässt sich erneut auf 0,00 € setzen.',
    ],
  ])('sagt vor dem Aufheben der Rücknahme, was gilt: %s', async (appliesAgain, sentence) => {
    renderSection(
      testMandate({
        pastTerminations: [REVOKED],
        revocationUndo: {
          archivesImmediately: false,
          zeroVersion: { number: 2, validFrom: '2027-01-15', appliesAgain },
        },
      }),
    );

    await press('Rücknahme irrtümlich erfasst');

    expect(screen.getByRole('alertdialog')).toHaveTextContent(sentence);
  });
});

describe('Hinweise auf 0,00 € (045)', () => {
  it('sagt vor der Rücknahme, dass die vorige Version wieder gilt', () => {
    stubServer({});
    const { rerender } = render(
      <RevocationDialog mandate={ZEROED} onDone={vi.fn()} onCancel={vi.fn()} />,
    );
    expect(screen.getByText(LIFTED)).toBeVisible();

    rerender(<RevocationDialog mandate={TERMINATED} onDone={vi.fn()} onCancel={vi.fn()} />);
    expect(screen.queryByText(LIFTED)).toBeNull();
  });

  it('nennt am Versicherungsschein das Ende des Schutzes und bietet keine neue Version an', () => {
    render(<VersionBar mandate={ZEROED} today={TODAY} onChanged={vi.fn()} />);

    const bar = screen.getByRole('region', { name: 'Version des Versicherungsscheins' });
    expect(bar).toHaveTextContent(
      'Auf 0,00 € gesetzt. Ab dem 15.01.2027 besteht kein Versicherungsschutz mehr.',
    );
    expect(bar).toHaveTextContent('Version 2 gilt ab 15.01.2027; bis dahin gilt die vorige');
    expect(bar).toHaveTextContent('erst nach einer Rücknahme der Kündigung möglich');
    expect(within(bar).queryByRole('button', { name: /aktualisieren/ })).toBeNull();
    expect(policyholderChangeable(ZEROED)).toBe(false);
    expect(policyholderChangeable(TERMINATED)).toBe(true);
  });

  it('kennzeichnet aufgehobene Versionen mit Tag und Grund', async () => {
    stubServer({
      [`GET ${BASE}/versions`]: {
        status: 200,
        body: { items: [lifted('REVOKED'), { ...lifted('RECORDED_IN_ERROR'), number: 3 }] },
      },
      [`GET ${BASE}/history`]: { status: 200, body: { items: [] } },
    });
    render(
      <MemoryRouter>
        <VersionHistory mandate={testMandate()} />
      </MemoryRouter>,
    );

    // The day counts in Europe/Berlin, where it is already the 6th.
    expect(
      await screen.findByText(/aufgehoben am 06.12.2026 \(Rücknahme der Kündigung\)/),
    ).toBeVisible();
    expect(
      screen.getByText(/aufgehoben am 06.12.2026 \(Kündigung irrtümlich erfasst\)/),
    ).toBeVisible();
  });

  it('sagt auf der Seite einer aufgehobenen Version, dass sie nicht mehr gilt', async () => {
    stubServer({
      [`GET ${BASE}/versions/2`]: {
        status: 200,
        body: {
          mandateNumber: 10042,
          version: lifted('REVOKED'),
          content: testMandate().content,
          positions: [],
          positionGroups: [],
          buildings: [],
          depreciation: null,
        },
      },
    });
    const router = createMemoryRouter(
      [{ path: '/mandate/:id/version/:number', element: <MandateVersionPage /> }],
      { initialEntries: [`/mandate/${MANDATE_ID}/version/2`] },
    );
    render(<RouterProvider router={router} />);

    expect(await screen.findByText('Diese Version gilt nicht mehr')).toBeVisible();
    expect(screen.getByText(/aufgehoben am 06.12.2026/)).toBeVisible();
  });
});
