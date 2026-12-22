/**
 * Tests of the section „Briefkopf und Texte des Versicherungsscheins“ (spec 021 tasks.md T009;
 * FR-011, FR-018).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer } from '../../test/session';
import { LetterheadSection } from './LetterheadSection';

/** Path of the letterhead. */
const PATH = '/api/admin/organisation/letterhead';

/** The defaults of the server. */
const DEFAULTS = {
  website: null,
  managerName: null,
  officeAddress: null,
  officePhone: null,
  chairman: null,
  board: null,
  bankAccountHolder: null,
  bankIban: null,
  bankName: null,
  mutualityText: 'Inhaltsversicherung auf Gegenseitigkeit – der genaue Versicherungsumfang …',
  taxNoticeText: 'Gemäß §35 unserer Satzungen …',
  receiptText: 'Ich bestätige hiermit …',
  version: 0,
};

describe('LetterheadSection', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt die Voreinstellungen und speichert leere Felder als null', async () => {
    const requests = stubServer({
      [`GET ${PATH}`]: { status: 200, body: DEFAULTS },
      [`PUT ${PATH}`]: { status: 200, body: { ...DEFAULTS, chairman: 'Max Vorsitz', version: 1 } },
    });
    render(<LetterheadSection renewed onRenewalNeeded={vi.fn()} />);

    const texts = await screen.findByLabelText(/^Satz zur Inhaltsversicherung/);
    expect(texts).toHaveValue(DEFAULTS.mutualityText);
    await userEvent.type(screen.getByLabelText(/^1\. Vorsitzender/), 'Max Vorsitz');
    await userEvent.click(screen.getByRole('button', { name: 'Briefkopf speichern' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Der Briefkopf wurde gespeichert');
    const sent = requests.find((request) => request.call === `PUT ${PATH}`)?.body as Record<
      string,
      unknown
    >;
    expect(sent.chairman).toBe('Max Vorsitz');
    expect(sent.website).toBeNull();
    expect(sent.version).toBe(0);
  });

  it('zeigt Feldfehler des Servers am Feld und sperrt ohne erneute Anmeldung', async () => {
    stubServer({
      [`GET ${PATH}`]: { status: 200, body: DEFAULTS },
      [`PUT ${PATH}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'bankIban', code: 'INVALID_IBAN' }],
        },
      },
    });
    const { rerender } = render(<LetterheadSection renewed={false} onRenewalNeeded={vi.fn()} />);
    expect(await screen.findByRole('button', { name: 'Briefkopf speichern' })).toBeDisabled();

    rerender(<LetterheadSection renewed onRenewalNeeded={vi.fn()} />);
    await userEvent.type(screen.getByLabelText(/^Bankverbindung: IBAN/), 'DE00');
    await userEvent.click(screen.getByRole('button', { name: 'Briefkopf speichern' }));

    expect(await screen.findByText('Die IBAN entspricht nicht den Regeln.')).toBeVisible();
  });

  it('weist auf fehlende Pflichtangaben hin und markiert sie (021 FR-011, FR-021)', async () => {
    stubServer({ [`GET ${PATH}`]: { status: 200, body: DEFAULTS } });
    render(<LetterheadSection renewed onRenewalNeeded={vi.fn()} />);

    expect(await screen.findByRole('note')).toHaveTextContent('können keine Mandate angelegt');
    expect(screen.getByLabelText('Telefon der Geschäftsstelle *')).toBeVisible();
    expect(screen.getByLabelText('Webadresse des Vereins')).toBeVisible();
  });

  it('lädt das Probedokument mit den eingegebenen Werten, ohne zu speichern (021 FR-020)', async () => {
    const created = vi.fn(() => 'blob:probe');
    Object.assign(URL, { createObjectURL: created, revokeObjectURL: vi.fn() });
    const requests = stubServer({
      [`GET ${PATH}`]: { status: 200, body: DEFAULTS },
      [`POST ${PATH}/sample`]: { status: 200, body: {} },
    });
    render(<LetterheadSection renewed={false} onRenewalNeeded={vi.fn()} />);

    await userEvent.type(await screen.findByLabelText(/^1\. Vorsitzender/), 'Probe');
    await userEvent.click(
      screen.getByRole('button', { name: 'Probedokument herunterladen (PDF)' }),
    );

    await vi.waitFor(() => {
      expect(created).toHaveBeenCalled();
    });
    const sent = requests.find((r) => r.call === `POST ${PATH}/sample`)?.body as {
      chairman: string;
    };
    expect(sent.chairman).toBe('Probe');
    expect(requests.some((r) => r.call === `PUT ${PATH}`)).toBe(false);
  });

  it('meldet einen Kopf, der nicht auf die Seite passt (021 FR-020)', async () => {
    stubServer({
      [`GET ${PATH}`]: { status: 200, body: DEFAULTS },
      [`PUT ${PATH}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'documentHeader', code: 'TOO_LONG_FOR_DOCUMENT' }],
        },
      },
    });
    render(<LetterheadSection renewed onRenewalNeeded={vi.fn()} />);

    await userEvent.click(await screen.findByRole('button', { name: 'Briefkopf speichern' }));

    expect(
      await screen.findByText(/Der Kopf des Versicherungsscheins passt mit diesen Angaben nicht/),
    ).toBeVisible();
  });
});
