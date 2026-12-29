/**
 * Tests of the correction of the handover (039 tasks.md T011; FR-001 to FR-005, FR-007).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { expectPageLocked, renderAbovePage } from '../../test/behindDialog';
import { MANDATE_ID, testChange, testMandate } from '../../test/mandates';
import { stubServer, type StubAnswer } from '../../test/session';
import { HandoverCorrectionDialog } from './HandoverCorrectionDialog';
import type { Mandate } from './mandateFormValues';

/** Path of both requests. */
const PATH = `/api/mandates/${MANDATE_ID}/handover/correction`;

/** Request of the allowed days of version 1. */
const GET_RANGE = `GET ${PATH}?versionNumber=1`;

/** A mandate whose version 1 was closed on 29 November with a wrong date. */
const MANDATE = testMandate({ documentsHandedOverOn: '2026-11-09' });

/** A termination that counts. */
const TERMINATED = {
  number: 1,
  kind: 'ORDINARY',
  endsOn: '2026-12-31',
  receivedOn: '2026-11-29',
  letter: null,
} as const;

/**
 * The answer with the allowed days.
 *
 * @param today today of the server
 * @returns the answer
 */
function range(today = '2026-11-29'): StubAnswer {
  return {
    status: 200,
    body: { earliest: '2026-11-09', latest: '2026-11-29', today, objectionPeriodDays: 20 },
  };
}

/**
 * The refusal of a correction.
 *
 * @param errors field and code of every error
 * @returns the answer
 */
function refusal(...errors: readonly (readonly [string, string])[]): StubAnswer {
  return {
    status: 422,
    body: {
      code: 'VALIDATION_FAILED',
      errors: errors.map(([field, code]) => ({ field, code })),
    },
  };
}

/**
 * Renders the dialog.
 *
 * @param mandate the mandate
 * @returns the callbacks
 */
function renderDialog(mandate: Mandate = MANDATE): {
  readonly done: ReturnType<typeof vi.fn>;
  readonly cancel: ReturnType<typeof vi.fn>;
} {
  const done = vi.fn();
  const cancel = vi.fn();
  render(<HandoverCorrectionDialog mandate={mandate} onDone={done} onCancel={cancel} />);
  return { done, cancel };
}

/**
 * Fills in both fields and presses „Weiter“.
 *
 * @param date the date
 * @param reason the reason
 */
async function goOn(date: string, reason = 'Tippfehler'): Promise<void> {
  fireEvent.change(await screen.findByLabelText('Unterlagen ausgehändigt am'), {
    target: { value: date },
  });
  fireEvent.change(screen.getByLabelText('Begründung'), { target: { value: reason } });
  await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
}

describe('HandoverCorrectionDialog', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('nennt Mandat, bisheriges Datum und erlaubten Zeitraum; die Felder sind leer', async () => {
    stubServer({ [GET_RANGE]: range() });
    renderDialog();

    const date = await screen.findByLabelText('Unterlagen ausgehändigt am');

    const dialog = screen.getByRole('dialog', { name: 'Aushändigung berichtigen' });
    expect(dialog).toHaveTextContent('10042');
    expect(dialog).toHaveTextContent('Erika Mustermann');
    expect(dialog).toHaveTextContent('Bisher: 09.11.2026');
    expect(date).toHaveValue('');
    expect(date).toBeRequired();
    expect(date).toHaveAccessibleDescription(
      'Erlaubt sind 09.11.2026 bis 29.11.2026, der Tag, an dem Version 1 abgeschlossen wurde.',
    );
    expect(screen.getByLabelText('Begründung')).toBeRequired();
    expect(screen.getByLabelText('Begründung')).toHaveAccessibleDescription(
      /Änderungsprotokoll. Bitte nur angeben, was für die Berichtigung nötig ist/,
    );
  });

  it('speichert erst nach der Nachfrage mit beiden Daten und der Folge', async () => {
    const corrected = testMandate({ documentsHandedOverOn: '2026-11-12', version: 3 });
    const requests = stubServer({
      [GET_RANGE]: range(),
      [`POST ${PATH}`]: { status: 200, body: corrected },
    });
    const { done } = renderDialog();

    await goOn('2026-11-12');

    const question = screen.getByRole('alertdialog');
    expect(question).toHaveTextContent('10042');
    expect(question).toHaveTextContent('von 09.11.2026 auf 12.11.2026');
    expect(question).toHaveTextContent('bis 02.12.2026 erfassen, bisher bis 29.11.2026');
    expect(question).toHaveTextContent('Begründung stehen danach im Änderungsprotokoll');
    expect(requests).toHaveLength(1);
    await userEvent.click(screen.getByRole('button', { name: 'Datum berichtigen' }));
    await waitFor(() => {
      expect(done).toHaveBeenCalledExactlyOnceWith(corrected);
    });
    expect(requests[1]?.body).toEqual({
      version: 2,
      confirmed: true,
      versionNumber: 1,
      documentsHandedOverOn: '2026-11-12',
      reason: 'Tippfehler',
    });
    expect(localStorage).toHaveLength(0);
    expect(sessionStorage).toHaveLength(0);
  });

  it.each([
    [
      'wieder möglich',
      {},
      '2026-12-01',
      '2026-11-12',
      'Ein Widerspruch lässt sich wieder erfassen, und zwar bis 02.12.2026. Bisher war das seit Ablauf des 29.11.2026 nicht mehr möglich.',
    ],
    [
      'letzter Tag beider Fristen',
      {},
      '2026-11-29',
      '2026-11-10',
      'Ein Widerspruch lässt sich bis 30.11.2026 erfassen, bisher bis 29.11.2026.',
    ],
    [
      'nicht mehr möglich',
      { documentsHandedOverOn: '2026-11-12' },
      '2026-12-02',
      '2026-11-11',
      'Ein Widerspruch lässt sich danach nicht mehr erfassen. Die Frist endet dann am 01.12.2026, bisher am 02.12.2026.',
    ],
    [
      'weiterhin abgelaufen',
      {},
      '2027-06-01',
      '2026-11-12',
      'Ein Widerspruch lässt sich weiterhin nicht erfassen, die Frist ist auch mit dem neuen Datum abgelaufen.',
    ],
    [
      'gekündigt',
      { termination: TERMINATED },
      '2026-11-29',
      '2026-11-12',
      'Ein Widerspruch lässt sich weiterhin nicht erfassen, weil das Mandat gekündigt ist.',
    ],
    [
      'Versicherungsnehmer gewechselt (042 FR-009)',
      { policyholderChanges: [testChange()] },
      '2026-11-29',
      '2026-11-12',
      'Ein Widerspruch lässt sich weiterhin nicht erfassen, weil der Versicherungsnehmer gewechselt hat.',
    ],
    [
      'archiviert',
      { status: 'ARCHIVED' as const, termination: TERMINATED },
      '2027-01-01',
      '2026-11-12',
      'Ein Widerspruch lässt sich weiterhin nicht erfassen, weil das Mandat archiviert ist.',
    ],
  ])('nennt die Folge für den Widerspruch: %s', async (_, change, today, date, sentence) => {
    stubServer({ [GET_RANGE]: range(today) });
    renderDialog({ ...MANDATE, ...change });

    await goOn(date);

    expect(screen.getByRole('alertdialog')).toHaveTextContent(sentence);
  });

  it.each([
    ['', 'Tippfehler', 'Unterlagen ausgehändigt am', 'Bitte das Datum der Aushändigung eintragen.'],
    [
      '2026-11-08',
      'Tippfehler',
      'Unterlagen ausgehändigt am',
      'Das Datum muss zwischen 09.11.2026 und 29.11.2026 liegen.',
    ],
    [
      '2026-11-30',
      'Tippfehler',
      'Unterlagen ausgehändigt am',
      'Das Datum muss zwischen 09.11.2026 und 29.11.2026 liegen.',
    ],
    [
      '2026-11-09',
      'Tippfehler',
      'Unterlagen ausgehändigt am',
      'Dieses Datum ist schon gespeichert.',
    ],
    ['2026-11-12', '  ', 'Begründung', 'Bitte eine Begründung eintragen.'],
    [
      '2026-11-12',
      '😀'.repeat(501),
      'Begründung',
      'Die Begründung darf höchstens 500 Zeichen lang sein.',
    ],
  ])('fragt nicht nach, solange etwas fehlt: %s %s', async (date, reason, field, message) => {
    const requests = stubServer({ [GET_RANGE]: range() });
    renderDialog();

    await goOn(date, reason);

    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(screen.getByRole('alert')).toHaveTextContent(message);
    expect(screen.getByLabelText(field)).toHaveFocus();
    expect(screen.getByLabelText(field)).toBeInvalid();
    expect(screen.getByLabelText(field)).toHaveAccessibleDescription(new RegExp(message, 'u'));
    expect(requests).toHaveLength(1);
  });

  it('meldet beide Felder zusammen und setzt den Fokus auf das erste', async () => {
    stubServer({ [GET_RANGE]: range() });
    renderDialog();

    await goOn('', '');

    expect(screen.getAllByRole('alert')).toHaveLength(2);
    expect(screen.getByLabelText('Unterlagen ausgehändigt am')).toHaveFocus();
  });

  it.each([
    [[['documentsHandedOverOn', 'FORMAT']], 'Bitte ein gültiges Datum eintragen.'],
    [[['documentsHandedOverOn', 'NOT_CHANGED']], 'Dieses Datum ist schon gespeichert.'],
    [[['reason', 'INVALID_CHARACTERS']], 'Die Begründung enthält unzulässige Zeichen.'],
  ] as const)(
    'zeigt Meldungen des Servers am Feld und behält die Eingaben: %o',
    async (errors, message) => {
      stubServer({ [GET_RANGE]: range(), [`POST ${PATH}`]: refusal(...errors) });
      const { done } = renderDialog();
      await goOn('2026-11-12');

      await userEvent.click(screen.getByRole('button', { name: 'Datum berichtigen' }));

      expect(await screen.findByRole('alert')).toHaveTextContent(message);
      expect(
        screen.getByLabelText(
          errors[0][0] === 'reason' ? 'Begründung' : 'Unterlagen ausgehändigt am',
        ),
      ).toHaveFocus();
      expect(screen.getByLabelText('Unterlagen ausgehändigt am')).toHaveValue('2026-11-12');
      expect(screen.getByLabelText('Begründung')).toHaveValue('Tippfehler');
      expect(done).not.toHaveBeenCalled();
    },
  );

  it.each([
    [409, 'STALE_VERSION', /inzwischen geändert/],
    [409, 'HANDOVER_NOT_CORRECTABLE', /kein Datum der Aushändigung gespeichert/],
    [429, 'USAGE_LIMIT_EXCEEDED', /bereits 20 Änderungen/],
  ])('nennt andere Ablehnungen und behält die Eingaben: %d %s', async (status, code, message) => {
    stubServer({ [GET_RANGE]: range(), [`POST ${PATH}`]: { status, body: { code } } });
    renderDialog();
    await goOn('2026-11-12');

    await userEvent.click(screen.getByRole('button', { name: 'Datum berichtigen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(screen.getByLabelText('Begründung')).toHaveValue('Tippfehler');
  });

  it('zeigt ohne Zeitraum nur die Meldung und „Schließen“', async () => {
    stubServer({
      [GET_RANGE]: { status: 409, body: { code: 'HANDOVER_NOT_CORRECTABLE' } },
    });
    const { cancel } = renderDialog();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Für dieses Mandat ist kein Datum der Aushändigung gespeichert, das sich berichtigen lässt.',
    );
    expect(screen.queryByLabelText('Begründung')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Weiter' })).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Schließen' }));
    expect(cancel).toHaveBeenCalledOnce();
  });

  it('ändert beim Abbrechen nichts, auch nicht bei der Nachfrage', async () => {
    const requests = stubServer({ [GET_RANGE]: range() });
    const { cancel, done } = renderDialog();
    await goOn('2026-11-12');

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(cancel).toHaveBeenCalledOnce();
    expect(done).not.toHaveBeenCalled();
    expect(requests).toHaveLength(1);
  });

  it('sperrt die Seite in beiden Schritten; die Berichtigung ist nicht endgültig (031)', async () => {
    stubServer({ [GET_RANGE]: range() });
    renderAbovePage(
      <HandoverCorrectionDialog mandate={MANDATE} onDone={vi.fn()} onCancel={vi.fn()} />,
    );

    expectPageLocked(screen.getByRole('dialog', { name: 'Aushändigung berichtigen' }));
    await goOn('2026-11-12');
    expectPageLocked(screen.getByRole('alertdialog'));
    expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
    expect(screen.getByRole('button', { name: 'Datum berichtigen' })).toHaveClass('primary');
  });
});
