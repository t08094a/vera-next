/**
 * Tests of the section „Briefkopf und Texte des Versicherungsscheins“ (spec 021 tasks.md T009;
 * FR-011, FR-018) and of the preview of the sample certificate (spec 032 US5).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { stubLayout, testDocument } from '../../test/preview';
import { stubServer } from '../../test/session';
import { LetterheadSection } from './LetterheadSection';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));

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

  it('zeigt das Probedokument mit den eingegebenen Werten, ohne zu speichern (032 US5)', async () => {
    stubLayout({ width: 500, wide: true });
    vi.mocked(openPreviewDocument).mockResolvedValue(testDocument(2));
    const requests = stubServer({
      [`GET ${PATH}`]: { status: 200, body: DEFAULTS },
      [`POST ${PATH}/sample`]: { status: 200, body: {} },
    });
    render(<LetterheadSection renewed={false} onRenewalNeeded={vi.fn()} />);

    await userEvent.type(await screen.findByLabelText(/^1\. Vorsitzender/), 'Probe');
    const view = screen.getByRole('button', { name: 'Probedokument ansehen' });
    await userEvent.click(view);

    const dialog = await screen.findByRole('dialog', { name: 'Probedokument (erfundene Daten)' });
    expect(dialog.closest('form')).toBeNull();
    expect(openPreviewDocument).toHaveBeenCalledWith(
      expect.any(Blob),
      'VERA',
      expect.any(AbortSignal),
    );
    const sent = requests.filter((r) => r.call === `POST ${PATH}/sample`);
    expect(sent.map((r) => (r.body as { chairman: string }).chairman)).toEqual(['Probe']);
    expect(requests.some((r) => r.call === `PUT ${PATH}`)).toBe(false);

    await userEvent.click(screen.getByRole('button', { name: 'Schließen' }));
    expect(view).toHaveFocus();
    expect(screen.getByLabelText(/^1\. Vorsitzender/)).toHaveValue('Probe');
  });

  it('zeigt bei ungültigen Angaben die Fehler am Feld und keine Vorschau (032 US5)', async () => {
    stubServer({
      [`GET ${PATH}`]: { status: 200, body: DEFAULTS },
      [`POST ${PATH}/sample`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'bankIban', code: 'INVALID_IBAN' }],
        },
      },
    });
    render(<LetterheadSection renewed onRenewalNeeded={vi.fn()} />);

    const view = await screen.findByRole('button', { name: 'Probedokument ansehen' });
    await userEvent.click(view);

    expect(await screen.findByText('Die IBAN entspricht nicht den Regeln.')).toBeVisible();
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(view).toHaveAttribute('aria-disabled', 'false');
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
