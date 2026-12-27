/**
 * Tests of the section „Logos“ (spec 022 tasks.md T022, T026, T029; FR-001 to FR-008) and of the preview
 * of the sample certificate (spec 032 US5).
 */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { stubLayout, testDocument } from '../../test/preview';
import { stubServer, type StubAnswer } from '../../test/session';
import { LogoSection } from './LogoSection';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));

/** Path of the logos. */
const LOGOS = '/api/admin/organisation/logos';

/** Logos without any stored one. */
const EMPTY = {
  program: { version: 0 },
  certificate: { version: 0 },
  settings: { maxBytes: 1_000_000, version: 0 },
};

/** A stored certificate logo. */
const STORED = {
  ...EMPTY,
  certificate: {
    type: 'SVG',
    width: 300,
    height: 120,
    bytes: 900,
    sha256: 'c'.repeat(64),
    version: 1,
    lastChangedAt: '2026-12-22T10:00:00Z',
    lastChangedBy: 'admin.a',
  },
};

/** The stored letterhead used by the sample certificate. */
const LETTERHEAD = {
  website: null,
  managerName: 'Gerda',
  officeAddress: 'Weg 1',
  officePhone: '0123',
  chairman: 'Max',
  board: null,
  bankAccountHolder: 'Verein',
  bankIban: 'DE89370400440532013000',
  bankName: 'Bank',
  mutualityText: 'a',
  taxNoticeText: 'b',
  receiptText: 'c',
  version: 3,
};

/** A successful check of a PNG. */
const CHECKED: StubAnswer = {
  status: 200,
  body: { type: 'PNG', width: 300, height: 120, bytes: 4 },
};

/**
 * The panel of one usage.
 *
 * @param title the legend
 * @returns the panel
 */
async function panel(title: string): Promise<HTMLElement> {
  const legend = await screen.findByText(title);
  return legend.closest('fieldset') as HTMLElement;
}

/**
 * A PNG file.
 *
 * @returns the file
 */
function png(): File {
  return new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], 'logo.png', { type: 'image/png' });
}

describe('LogoSection', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('prüft die Datei, zeigt die Vorschau und speichert erst auf Wunsch (FR-001)', async () => {
    const requests = stubServer({
      [`GET ${LOGOS}`]: { status: 200, body: EMPTY },
      [`POST ${LOGOS}/certificate/check`]: CHECKED,
      [`PUT ${LOGOS}/certificate?version=0`]: {
        status: 200,
        body: { ...STORED, certificate: { ...STORED.certificate, type: 'PNG' } },
      },
    });
    render(<LogoSection renewed onRenewalNeeded={vi.fn()} />);

    const certificate = await panel('Logo für den Versicherungsschein');
    expect(within(certificate).getByText('Kein Logo.')).toBeVisible();
    await userEvent.upload(within(certificate).getByLabelText(/^Datei auswählen/), png());

    const preview = await within(certificate).findByRole('img', { name: /^Vorschau/ });
    expect(preview.getAttribute('src')).toMatch(/^data:image\/png;base64,/);
    expect(requests.some((r) => r.call.startsWith('PUT'))).toBe(false);
    // Nothing is replaced yet; the stored logo would get lost (031 FR-012).
    expect(within(certificate).getByRole('button', { name: 'Logo speichern' })).toHaveClass(
      'primary',
    );
    await userEvent.click(within(certificate).getByRole('button', { name: 'Logo speichern' }));

    expect(await within(certificate).findByRole('status')).toHaveTextContent(
      'Das Logo wurde gespeichert.',
    );
    expect(requests.map((r) => r.call)).toContain(`PUT ${LOGOS}/certificate?version=0`);
    for (const name of ['Logo speichern', 'Logo entfernen']) {
      expect(within(certificate).getByRole('button', { name })).toHaveClass('danger');
    }
  });

  it('zeigt den Grund einer Ablehnung am Feld, ohne Vorschau (FR-002, FR-003)', async () => {
    stubServer({
      [`GET ${LOGOS}`]: { status: 200, body: EMPTY },
      [`POST ${LOGOS}/program/check`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'logo', code: 'TEXT_NOT_ALLOWED' }],
        },
      },
    });
    render(<LogoSection renewed onRenewalNeeded={vi.fn()} />);

    const program = await panel('Logo für die Programmoberfläche');
    const svg = new File(['<svg/>'], 'logo.svg', { type: 'image/svg+xml' });
    await userEvent.upload(within(program).getByLabelText(/^Datei auswählen/), svg);

    expect(await within(program).findByText('Text im SVG bitte in Pfade umwandeln.')).toBeVisible();
    expect(within(program).queryByRole('img')).toBeNull();
    expect(within(program).getByRole('button', { name: 'Logo speichern' })).toBeDisabled();
  });

  it('weist andere Dateitypen ab, ohne sie zu senden', async () => {
    const requests = stubServer({ [`GET ${LOGOS}`]: { status: 200, body: EMPTY } });
    render(<LogoSection renewed onRenewalNeeded={vi.fn()} />);

    const program = await panel('Logo für die Programmoberfläche');
    const pdf = new File(['%PDF'], 'logo.pdf', { type: 'application/pdf' });
    await userEvent.upload(within(program).getByLabelText(/^Datei auswählen/), pdf, {
      applyAccept: false,
    });

    expect(await within(program).findByText('Nur PNG oder SVG.')).toBeVisible();
    expect(requests.some((r) => r.call.includes('/check'))).toBe(false);
  });

  it('lädt das Probedokument mit der ausgewählten Datei, ohne zu speichern (FR-004)', async () => {
    const created = vi.fn(() => 'blob:probe');
    Object.assign(URL, { createObjectURL: created, revokeObjectURL: vi.fn() });
    const requests = stubServer({
      [`GET ${LOGOS}`]: { status: 200, body: EMPTY },
      [`POST ${LOGOS}/certificate/check`]: CHECKED,
      'GET /api/admin/organisation/letterhead': { status: 200, body: LETTERHEAD },
      'POST /api/admin/organisation/letterhead/sample': { status: 200, body: {} },
    });
    render(<LogoSection renewed={false} onRenewalNeeded={vi.fn()} />);

    const certificate = await panel('Logo für den Versicherungsschein');
    await userEvent.upload(within(certificate).getByLabelText(/^Datei auswählen/), png());
    await within(certificate).findByRole('img', { name: /^Vorschau/ });
    await userEvent.click(
      within(certificate).getByRole('button', {
        name: 'Probedokument mit diesem Logo herunterladen (PDF)',
      }),
    );

    await vi.waitFor(() => {
      expect(created).toHaveBeenCalled();
    });
    const sent = requests.find((r) => r.call === 'POST /api/admin/organisation/letterhead/sample')
      ?.body as {
      chairman: string;
      version: number;
      certificateLogo: { type: string; content: string };
    };
    expect(sent.chairman).toBe('Max');
    expect(sent.version).toBe(3);
    expect(sent.certificateLogo.type).toBe('PNG');
    expect(sent.certificateLogo.content).toBe('iVBORw==');
    expect(requests.some((r) => r.call.startsWith('PUT'))).toBe(false);
  });

  it('zeigt das Probedokument mit der ausgewählten Datei, ohne zu speichern (032 US5)', async () => {
    stubLayout({ width: 500, wide: true });
    vi.mocked(openPreviewDocument).mockResolvedValue(testDocument(2));
    const requests = stubServer({
      [`GET ${LOGOS}`]: { status: 200, body: EMPTY },
      [`POST ${LOGOS}/certificate/check`]: CHECKED,
      'GET /api/admin/organisation/letterhead': { status: 200, body: LETTERHEAD },
      'POST /api/admin/organisation/letterhead/sample': { status: 200, body: {} },
    });
    render(<LogoSection renewed={false} onRenewalNeeded={vi.fn()} />);

    const certificate = await panel('Logo für den Versicherungsschein');
    const view = within(certificate).getByRole('button', {
      name: 'Probedokument mit diesem Logo ansehen',
    });
    expect(view).toBeDisabled();
    await userEvent.upload(within(certificate).getByLabelText(/^Datei auswählen/), png());
    await within(certificate).findByRole('img', { name: /^Vorschau/ });
    await userEvent.click(view);

    expect(
      await screen.findByRole('dialog', { name: 'Probedokument (erfundene Daten)' }),
    ).toBeVisible();
    const sent = requests.filter((r) => r.call.endsWith('/letterhead/sample'));
    expect(sent).toHaveLength(1);
    expect(sent[0]?.body).toMatchObject({
      chairman: 'Max',
      certificateLogo: { type: 'PNG', content: 'iVBORw==' },
    });
    expect(requests.some((r) => r.call.startsWith('PUT'))).toBe(false);

    await userEvent.click(screen.getByRole('button', { name: 'Schließen' }));
    expect(view).toHaveFocus();
  });

  it('zeigt eine Ablehnung am Feld und keine Vorschau (032 US5)', async () => {
    stubServer({
      [`GET ${LOGOS}`]: { status: 200, body: EMPTY },
      [`POST ${LOGOS}/certificate/check`]: CHECKED,
      'GET /api/admin/organisation/letterhead': { status: 200, body: LETTERHEAD },
      'POST /api/admin/organisation/letterhead/sample': {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'documentHeader', code: 'TOO_LONG_FOR_DOCUMENT' }],
        },
      },
    });
    render(<LogoSection renewed onRenewalNeeded={vi.fn()} />);

    const certificate = await panel('Logo für den Versicherungsschein');
    const field = within(certificate).getByLabelText(/^Datei auswählen/);
    await userEvent.upload(field, png());
    await within(certificate).findByRole('img', { name: /^Vorschau/ });
    await userEvent.click(
      within(certificate).getByRole('button', { name: 'Probedokument mit diesem Logo ansehen' }),
    );

    await vi.waitFor(() => {
      expect(within(certificate).getByLabelText(/^Datei auswählen/)).toBeInvalid();
    });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('zeigt das gespeicherte Logo und entfernt es (FR-001)', async () => {
    const requests = stubServer({
      [`GET ${LOGOS}`]: { status: 200, body: STORED },
      [`DELETE ${LOGOS}/certificate?version=1`]: {
        status: 200,
        body: { ...EMPTY, certificate: { version: 2 } },
      },
    });
    render(<LogoSection renewed onRenewalNeeded={vi.fn()} />);

    const certificate = await panel('Logo für den Versicherungsschein');
    const stored = within(certificate).getByRole('img', { name: /^Gespeichertes/ });
    expect(stored).toHaveAttribute('src', `${LOGOS}/certificate?v=${'c'.repeat(64)}`);
    await userEvent.click(within(certificate).getByRole('button', { name: 'Logo entfernen' }));

    expect(await within(certificate).findByText('Kein Logo.')).toBeVisible();
    expect(requests.map((r) => r.call)).toContain(`DELETE ${LOGOS}/certificate?version=1`);
  });

  it('sperrt Speichern und Entfernen ohne erneute Anmeldung', async () => {
    stubServer({ [`GET ${LOGOS}`]: { status: 200, body: STORED } });
    render(<LogoSection renewed={false} onRenewalNeeded={vi.fn()} />);

    const certificate = await panel('Logo für den Versicherungsschein');
    expect(within(certificate).getByRole('button', { name: 'Logo speichern' })).toBeDisabled();
    expect(within(certificate).getByRole('button', { name: 'Logo entfernen' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Höchstgröße speichern' })).toBeDisabled();
  });

  it('speichert die Höchstgröße in Byte und prüft den Bereich (FR-008)', async () => {
    const requests = stubServer({
      [`GET ${LOGOS}`]: { status: 200, body: EMPTY },
      'PUT /api/admin/organisation/logo-settings': {
        status: 200,
        body: { ...EMPTY, settings: { maxBytes: 500_000, version: 1 } },
      },
    });
    render(<LogoSection renewed onRenewalNeeded={vi.fn()} />);

    const field = await screen.findByLabelText('Höchstgröße für Logos (MB)');
    expect(field).toHaveValue('1,0');
    await userEvent.clear(field);
    await userEvent.type(field, '3');
    await userEvent.click(screen.getByRole('button', { name: 'Höchstgröße speichern' }));
    expect(await screen.findByText('Bitte einen Wert von 0,1 bis 2,0 MB eingeben.')).toBeVisible();
    expect(requests.some((r) => r.call.startsWith('PUT'))).toBe(false);

    await userEvent.clear(field);
    await userEvent.type(field, '0,5');
    await userEvent.click(screen.getByRole('button', { name: 'Höchstgröße speichern' }));

    expect(await screen.findByText(/Die Höchstgröße wurde gespeichert/)).toBeVisible();
    const sent = requests.find((r) => r.call === 'PUT /api/admin/organisation/logo-settings')
      ?.body as { maxBytes: number; version: number };
    expect(sent).toEqual({ maxBytes: 500_000, version: 0 });
  });
});
