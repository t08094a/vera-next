/**
 * Tests of the preview of the document of a version (021 FR-013, FR-015; 032 FR-002 to FR-005,
 * FR-025, FR-031; 036 FR-020). Printing and saving are tested in OutputDialog.test.tsx.
 */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GIVEN_PROFILES } from '../../test/outputProfiles';
import { stubLayout, testDocument } from '../../test/preview';
import { stubServer, type StubAnswer } from '../../test/session';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { saveFile } from '../../shared/ui/saveFile';
import { DocumentDownload } from './DocumentDownload';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));
vi.mock('../../shared/ui/saveFile', () => ({ saveFile: vi.fn() }));

/** The request for the document of version 2. */
const CALL = 'GET /api/mandates/m-1/versions/2/document';

/** Name of the button for the preview. */
const VIEW = 'Versicherungsschein ansehen';

/** Refusals of the server and what VERA says (FR-031). */
const REFUSALS: readonly (readonly [string, StubAnswer, string])[] = [
  [
    'beschädigt',
    { status: 409, body: { status: 409, code: 'DOCUMENT_DAMAGED' } },
    'Dokument beschädigt, bitte Administrator informieren.',
  ],
  [
    'nicht vorhanden',
    { status: 404, body: { status: 404, code: 'NOT_FOUND' } },
    'Zu dieser Version ist kein Dokument vorhanden.',
  ],
  [
    'Grenze der Lesezugriffe erreicht',
    { status: 429, body: { status: 429, code: 'USAGE_LIMIT_EXCEEDED' } },
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
  ],
  [
    'Störung',
    { status: 503, body: { status: 503, code: 'UNAVAILABLE' } },
    'Das Dokument konnte nicht geladen werden. Bitte später erneut versuchen.',
  ],
];

/** Renders the buttons for version 2 beside a field with an unsaved input. */
function renderButtons(): void {
  render(
    <main>
      <h1>Mandat</h1>
      <input aria-label="Ort" defaultValue="Musterstadt" />
      <DocumentDownload
        mandateId="m-1"
        mandateNumber={10042}
        number={2}
        label="Dokument herunterladen (PDF)"
      />
    </main>,
  );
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
 * Answers the request for the document.
 *
 * @param answer the answer, by default the document
 * @returns the calls of the document so far
 */
function serve(answer: StubAnswer = { status: 200, body: {} }): () => number {
  const requests = stubServer({
    [CALL]: answer,
    'GET /api/trusted-person/output-profiles': { status: 200, body: GIVEN_PROFILES },
  });
  return () => requests.filter(({ call }) => call === CALL).length;
}

describe('DocumentDownload', () => {
  beforeEach(() => {
    stubLayout({ width: 500, wide: true });
    vi.mocked(saveFile).mockReset();
    vi.mocked(openPreviewDocument).mockReset().mockResolvedValue(testDocument(3));
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt den Versicherungsschein mit Mandatsnummer und Version, ohne ihn zu speichern', async () => {
    const calls = serve();
    renderButtons();
    expect(calls()).toBe(0);

    await press(VIEW);

    const dialog = await screen.findByRole('dialog', { name: 'Versicherungsschein' });
    expect(dialog).toHaveTextContent('Mandat 10042, Version 2');
    expect(await within(dialog).findByRole('region', { name: 'Seiten' })).toBeVisible();
    // A document of VERA: its text may be read out (FR-033).
    expect(vi.mocked(openPreviewDocument).mock.calls[0]?.[1]).toBe('VERA');
    expect(calls()).toBe(1);
    expect(saveFile).not.toHaveBeenCalled();
  });

  it('lässt Eingaben stehen und gibt den Fokus zurück (US1 Szenario 4)', async () => {
    serve();
    renderButtons();
    await userEvent.type(screen.getByLabelText('Ort'), ' am See');
    await press(VIEW);
    await screen.findByRole('region', { name: 'Seiten' });

    await userEvent.keyboard('{Escape}');

    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getByLabelText('Ort')).toHaveValue('Musterstadt am See');
    expect(screen.getByRole('button', { name: VIEW })).toHaveFocus();
  });

  it('öffnet aus der Vorschau dieselbe Auswahl, ohne sie zu schließen (036 FR-020)', async () => {
    const calls = serve();
    renderButtons();
    await press(VIEW);
    const preview = await screen.findByRole('dialog', { name: 'Versicherungsschein' });
    await within(preview).findByRole('region', { name: 'Seiten' });
    expect(within(preview).queryByRole('button', { name: 'Drucken' })).toBeNull();

    await userEvent.click(within(preview).getByRole('button', { name: 'Drucken …' }));
    expect(
      await screen.findByRole('combobox', { name: 'Druckprofil oder Dokument' }),
    ).toBeVisible();
    await userEvent.keyboard('{Escape}');
    await userEvent.click(within(preview).getByRole('button', { name: 'Herunterladen …' }));
    expect(await screen.findByRole('combobox', { name: 'PDF-Profil oder Dokument' })).toBeVisible();
    await press('Abbrechen');

    expect(screen.getAllByRole('dialog')).toEqual([preview]);
    expect(within(preview).getByRole('button', { name: 'Herunterladen …' })).toHaveFocus();
    expect(calls()).toBe(1);
  });

  it.each(REFUSALS)('nennt in der Vorschau den Grund: %s', async (_case, answer, text) => {
    const calls = serve(answer);
    renderButtons();

    await press(VIEW);

    const dialog = await screen.findByRole('dialog', { name: 'Versicherungsschein' });
    expect(await within(dialog).findByRole('alert')).toHaveTextContent(text);
    expect(openPreviewDocument).not.toHaveBeenCalled();

    // Every new attempt is a reading access of its own (FR-025).
    await press('Erneut versuchen');
    await within(dialog).findByRole('alert');
    expect(calls()).toBe(2);
  });
});
