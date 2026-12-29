/**
 * Tests of the section „Wechsel des Versicherungsnehmers“ (042 US1, US2, US3; FR-006, FR-010,
 * FR-011, FR-016; contracts/ui.md).
 */
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { CLOSED_VERSION, MANDATE_ID, testChange, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import { PolicyholderChangeSection } from './PolicyholderChangeSection';

/** Request that withdraws the change. */
const WITHDRAW = `POST /api/mandates/${MANDATE_ID}/policyholder-change/withdrawal`;

/** Request that revokes a direct debit authorisation. */
const REVOKE = `POST /api/mandates/${MANDATE_ID}/direct-debit/revocation`;

/** Path of the correction of the handover. */
const CORRECTION = `/api/mandates/${MANDATE_ID}/handover/correction`;

/** A mandate with a closed farm transfer in version 2. */
const TRANSFERRED = testMandate({
  lastVersion: { ...CLOSED_VERSION, number: 2 },
  policyholderChanges: [testChange({ documentsHandedOverOn: '2026-11-20' })],
  acquirerTerminationUntil: '2026-11-01',
});

/** The same mandate while the previous policyholder still has an authorisation. */
const DEBITED = {
  ...TRANSFERRED,
  policyholderChanges: [testChange({ previousDirectDebit: true })],
};

/** A mandate with an open farm transfer in version 2. */
const OPEN = testMandate({
  lastVersion: CLOSED_VERSION,
  policyholderChanges: [testChange({ closed: false })],
});

/**
 * Renders the section.
 *
 * @param mandate the mandate
 * @returns the callback of changes
 */
function renderSection(mandate: Mandate): ReturnType<typeof vi.fn> {
  const onChanged = vi.fn();
  render(<PolicyholderChangeSection mandate={mandate} onChanged={onChanged} />);
  return onChanged;
}

describe('PolicyholderChangeSection (042)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('erscheint ohne Wechsel nicht', () => {
    renderSection(testMandate());

    expect(screen.queryByRole('region')).toBeNull();
  });

  it('zeigt jeden Wechsel, den neuesten zuerst, und die Frist nur beim letzten', () => {
    renderSection({
      ...TRANSFERRED,
      policyholderChanges: [
        testChange({ reason: 'INHERITANCE', effectiveOn: '2026-05-01', knownOn: null }),
        testChange({
          versionNumber: 3,
          knownOn: '2026-10-15',
          previousPolicyholder: 'Erbengemeinschaft Hof',
          documentsHandedOverOn: '2026-11-20',
        }),
      ],
      acquirerTerminationUntil: '2026-11-15',
    });

    const region = screen.getByRole('region', { name: 'Wechsel des Versicherungsnehmers' });
    expect(screen.getAllByRole('heading', { level: 3 }).map((h) => h.textContent)).toEqual([
      'Hofübergabe zum 01.10.2026',
      'Erbfall zum 01.05.2026',
    ]);
    expect(region).toHaveTextContent('Erbengemeinschaft Hof');
    expect(region).toHaveTextContent('Erwerber wusste davon seit15.10.2026');
    expect(region).toHaveTextContent('ausgehändigt am20.11.2026');
    expect(region).toHaveTextContent('ausgehändigt am–');
    expect(screen.getAllByText('Kündigung durch den Erwerber möglich bis')).toHaveLength(1);
    expect(region).toHaveTextContent('möglich bis15.11.2026');
    expect(screen.queryByRole('button', { name: /zurücknehmen/ })).toBeNull();
  });

  it('nimmt einen offenen Wechsel erst nach der Nachfrage zurück', async () => {
    const withdrawn = testMandate({ version: 3 });
    const requests = stubServer({ [WITHDRAW]: { status: 200, body: withdrawn } });
    const onChanged = renderSection(OPEN);
    expect(screen.getByRole('note')).toHaveTextContent(
      'Der Wechsel gilt erst, wenn Version 2 abgeschlossen ist.',
    );

    await userEvent.click(screen.getByRole('button', { name: 'Wechsel zurücknehmen …' }));
    expect(screen.getByRole('alertdialog')).toHaveTextContent(
      'Der bisherige Versicherungsnehmer Altbauer Hof GbR steht wieder im Mandat',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(requests).toHaveLength(0);

    await userEvent.click(screen.getByRole('button', { name: 'Wechsel zurücknehmen …' }));
    await userEvent.click(screen.getByRole('button', { name: 'Wechsel zurücknehmen' }));

    await waitFor(() => {
      expect(onChanged).toHaveBeenCalledExactlyOnceWith(withdrawn);
    });
    expect(requests).toEqual([{ call: WITHDRAW, body: { version: 2, confirmed: true } }]);
  });

  it('nennt den Grund, wenn sich der Wechsel nicht zurücknehmen lässt', async () => {
    stubServer({ [WITHDRAW]: { status: 409, body: { code: 'NO_POLICYHOLDER_CHANGE' } } });
    const onChanged = renderSection(OPEN);

    await userEvent.click(screen.getByRole('button', { name: 'Wechsel zurücknehmen …' }));
    await userEvent.click(screen.getByRole('button', { name: 'Wechsel zurücknehmen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/keinen Wechsel/);
    expect(onChanged).not.toHaveBeenCalled();
  });

  it('bietet nach einer Kündigung des Erwerbers keine Rücknahme an (FR-016)', () => {
    renderSection({
      ...OPEN,
      termination: { number: 1, kind: 'ACQUIRER_YEAR_END', endsOn: '2026-12-31' },
    });

    expect(screen.queryByRole('button')).toBeNull();
  });

  it('berichtigt die Aushändigung des Wechsels, ohne vom Widerspruch zu sprechen (FR-010)', async () => {
    const corrected = { ...TRANSFERRED, version: 3 };
    const requests = stubServer({
      [`GET ${CORRECTION}?versionNumber=2`]: {
        status: 200,
        body: {
          earliest: '2026-11-09',
          latest: '2026-11-29',
          today: '2026-11-29',
          objectionPeriodDays: 20,
        },
      },
      [`POST ${CORRECTION}`]: { status: 200, body: corrected },
    });
    const onChanged = renderSection(TRANSFERRED);

    await userEvent.click(
      screen.getByRole('button', { name: 'Aushändigung von Version 2 berichtigen' }),
    );
    const date = await screen.findByLabelText('Unterlagen ausgehändigt am');
    expect(screen.getByRole('dialog')).toHaveTextContent('Bisher: 20.11.2026');
    expect(date).toHaveAccessibleDescription(/an dem Version 2 abgeschlossen wurde/);
    fireEvent.change(date, { target: { value: '2026-11-21' } });
    fireEvent.change(screen.getByLabelText('Begründung'), { target: { value: 'Tippfehler' } });
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
    expect(screen.getByRole('alertdialog')).not.toHaveTextContent('Widerspruch');
    await userEvent.click(screen.getByRole('button', { name: 'Datum berichtigen' }));

    await waitFor(() => {
      expect(onChanged).toHaveBeenCalledExactlyOnceWith(corrected);
    });
    expect(requests.at(-1)?.body).toEqual({
      version: 2,
      confirmed: true,
      versionNumber: 2,
      documentsHandedOverOn: '2026-11-21',
      reason: 'Tippfehler',
    });
  });

  it('schließt die Berichtigung beim Abbrechen', async () => {
    stubServer({});
    renderSection(TRANSFERRED);
    await userEvent.click(
      screen.getByRole('button', { name: 'Aushändigung von Version 2 berichtigen' }),
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Schließen' }));

    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('widerruft die Einzugsermächtigung des bisherigen erst nach der Nachfrage (FR-014)', async () => {
    const revoked = { ...TRANSFERRED, version: 3 };
    const requests = stubServer({ [REVOKE]: { status: 200, body: revoked } });
    const onChanged = renderSection(DEBITED);
    const button = {
      name: 'Einzugsermächtigung des bisherigen widerrufen: Altbauer Hof GbR',
    };

    await userEvent.click(screen.getByRole('button', button));
    const question = screen.getByRole('alertdialog');
    expect(question).toHaveTextContent('Altbauer Hof GbR');
    expect(question).toHaveTextContent('auch nicht für die Jahre, für die er noch zahlt');
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(requests).toHaveLength(0);

    await userEvent.click(screen.getByRole('button', button));
    await userEvent.click(screen.getByRole('button', { name: 'Einzugsermächtigung widerrufen' }));

    await waitFor(() => {
      expect(onChanged).toHaveBeenCalledExactlyOnceWith(revoked);
    });
    expect(requests).toEqual([
      { call: REVOKE, body: { version: 2, confirmed: true, versionNumber: 2 } },
    ]);
  });

  it('nennt den Grund, wenn der Widerruf scheitert, und bietet ihn nach der Kürzung nicht an', async () => {
    stubServer({ [REVOKE]: { status: 409, body: { code: 'NO_DIRECT_DEBIT' } } });
    const onChanged = renderSection(DEBITED);
    await userEvent.click(screen.getByRole('button', { name: /des bisherigen widerrufen/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Einzugsermächtigung widerrufen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('keine Einzugsermächtigung mehr');
    expect(onChanged).not.toHaveBeenCalled();

    cleanup();
    renderSection({ ...DEBITED, status: 'ARCHIVED', retentionReduced: true });
    expect(screen.queryByRole('button', { name: /des bisherigen widerrufen/ })).toBeNull();
  });

  it('zeigt nach Ablauf der Aufbewahrungsfrist keine Aushändigung', () => {
    renderSection({ ...TRANSFERRED, status: 'ARCHIVED', retentionReduced: true });

    expect(screen.queryByText('Unterlagen des Wechsels ausgehändigt am')).toBeNull();
    expect(screen.queryByRole('button')).toBeNull();
  });
});
