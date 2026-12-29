/**
 * Tests of printing and saving a certificate by profile (036 US1, US2, US4; FR-005, FR-020 to FR-022)
 * and of single documents and annexes (041 US2, US3; FR-022 to FR-025; contracts/ui.md „Dialog“ and „Meldungen im Dialog“).
 */
import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GIVEN_PROFILES, OWN_PROFILES } from '../../test/outputProfiles';
import { testDocument, type TestDocument } from '../../test/preview';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { openPreviewDocument, PreviewError } from '../../shared/preview/previewDocument';
import { PrintError, printDocument } from '../../shared/preview/printDocument';
import { saveFile } from '../../shared/ui/saveFile';
import { DocumentDownload } from './DocumentDownload';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));
vi.mock('../../shared/preview/printDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/printDocument')>()),
  printDocument: vi.fn(),
}));
vi.mock('../../shared/ui/saveFile', () => ({ saveFile: vi.fn() }));

/** The request for the profiles. */
const PROFILES = 'GET /api/trusted-person/output-profiles';

/** The path of the output of version 2. */
const OUTPUT = 'GET /api/mandates/m-1/versions/2/output';

/** Label of the button for the download. */
const DOWNLOAD = 'Dokument herunterladen (PDF)';

/** The answer with a document. */
const FOUND: StubAnswer = { status: 200, body: {} };

/** The opened output. */
let opened: TestDocument;

/**
 * Renders the buttons of version 2 with a stubbed server.
 *
 * @param answers the answers beside the given profiles
 * @returns the recorded requests
 */
function show(answers: Readonly<Record<string, StubAnswer>> = {}): StubRequest[] {
  const requests = stubServer({ [PROFILES]: { status: 200, body: GIVEN_PROFILES }, ...answers });
  render(
    <main>
      <h1>Mandat</h1>
      <DocumentDownload mandateId="m-1" mandateNumber={10042} number={2} label={DOWNLOAD} />
    </main>,
  );
  return requests;
}

/**
 * Presses a button, in the upper dialog if there is one.
 *
 * @param name its name
 */
async function press(name: string): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name }));
}

/**
 * Opens the dialog and waits for its choice.
 *
 * @param button the button
 * @returns the field with the profiles
 */
async function openDialog(button: string): Promise<HTMLElement> {
  await press(button);
  return screen.findByRole('combobox');
}

beforeEach(() => {
  opened = testDocument(3);
  vi.mocked(openPreviewDocument).mockReset().mockResolvedValue(opened);
  vi.mocked(printDocument).mockReset().mockResolvedValue(undefined);
  vi.mocked(saveFile).mockReset();
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Drucken nach Profil', () => {
  it('wählt den Favoriten vor, nennt die Zusammenstellung und druckt einmal', async () => {
    const requests = show({ [`${OUTPUT}?kind=PRINT&profile=complete`]: FOUND });

    const choice = await openDialog('Drucken …');

    const dialog = screen.getByRole('dialog', { name: 'Versicherungsschein drucken' });
    expect(dialog).toHaveTextContent('Mandat 10042, Version 2');
    expect(choice).toHaveAccessibleName('Druckprofil oder Dokument');
    expect(choice).toHaveDisplayValue('Gesamtausdruck (Favorit)');
    expect(within(dialog).getByText('3× Versicherungsschein, 2× Inhalt')).toBeVisible();
    expect(within(dialog).queryByText(/beidseitigen Druck/)).toBeNull();
    expect(within(choice).queryByText(/Versicherungsschein und Inhalt/)).toBeNull();
    expect(requests.map(({ call }) => call)).toEqual([PROFILES]);

    await userEvent.dblClick(within(dialog).getByRole('button', { name: 'Drucken' }));

    await waitFor(() => {
      expect(screen.queryByRole('dialog')).toBeNull();
    });
    expect(printDocument).toHaveBeenCalledTimes(1);
    expect(vi.mocked(printDocument).mock.calls[0]?.[0]).toBe(opened);
    expect(opened.close).toHaveBeenCalled();
    // The browser may still be reading the pages; they stay until it tells the end.
    expect(vi.mocked(printDocument).mock.calls[0]?.[1].signal.aborted).toBe(false);
    expect(requests.map(({ call }) => call)).toEqual([
      PROFILES,
      `${OUTPUT}?kind=PRINT&profile=complete`,
    ]);
    expect(screen.getByRole('button', { name: 'Drucken …' })).toHaveFocus();
  });

  it('druckt ein anderes Profil; die Wahl gilt nur einmal (US1 Szenario 2)', async () => {
    const requests = show({ [`${OUTPUT}?kind=PRINT&profile=single`]: FOUND });

    await userEvent.selectOptions(await openDialog('Drucken …'), 'Einzeldruck');
    expect(screen.getByText('1× Versicherungsschein, 1× Inhalt')).toBeVisible();
    await press('Drucken');
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).toBeNull();
    });

    expect(requests.at(-1)?.call).toBe(`${OUTPUT}?kind=PRINT&profile=single`);
    expect(await openDialog('Drucken …')).toHaveDisplayValue('Gesamtausdruck (Favorit)');
  });

  it('weist bei Leerseiten auf den beidseitigen Druck hin (FR-022)', async () => {
    show({ [PROFILES]: { status: 200, body: OWN_PROFILES } });

    expect(await openDialog('Drucken …')).toHaveDisplayValue('Für das Büro (Favorit)');

    expect(
      screen.getByText('2× Versicherungsschein, 1× Inhalt, mit Leerseiten für beidseitigen Druck'),
    ).toBeVisible();
    expect(screen.getByText('Bitte im Druckdialog den beidseitigen Druck wählen.')).toBeVisible();
  });

  it('nennt den Fortschritt und bricht beim Schließen ab (FR-021)', async () => {
    vi.mocked(printDocument).mockImplementation((_file, { onProgress, signal }) => {
      onProgress(2);
      return new Promise((resolve) => {
        signal.addEventListener('abort', () => {
          resolve();
        });
      });
    });
    show({ [`${OUTPUT}?kind=PRINT&profile=complete`]: FOUND });
    await openDialog('Drucken …');
    await press('Drucken');

    expect(await screen.findByText('Seite 2 von 3 wird für den Druck vorbereitet …')).toBeVisible();
    const signal = vi.mocked(printDocument).mock.calls[0]?.[1].signal;
    await press('Abbrechen');

    expect(screen.queryByRole('dialog')).toBeNull();
    expect(signal?.aborted).toBe(true);
    await waitFor(() => {
      expect(opened.close).toHaveBeenCalled();
    });
  });

  it('öffnet nichts mehr, wenn schon beim Laden abgebrochen wurde', async () => {
    show({ [`${OUTPUT}?kind=PRINT&profile=complete`]: FOUND });
    let finish: (() => void) | undefined;
    vi.mocked(openPreviewDocument).mockReturnValue(
      new Promise((resolve) => {
        /** Opens the document late. */
        finish = () => {
          resolve(opened);
        };
      }),
    );
    await openDialog('Drucken …');
    await press('Drucken');
    await waitFor(() => {
      expect(openPreviewDocument).toHaveBeenCalled();
    });

    await userEvent.keyboard('{Escape}');
    await act(async () => {
      finish?.();
      await Promise.resolve();
    });

    expect(printDocument).not.toHaveBeenCalled();
    expect(opened.close).toHaveBeenCalled();
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('räumt die gedruckten Seiten beim Verlassen der Seite weg', async () => {
    show({ [`${OUTPUT}?kind=PRINT&profile=complete`]: FOUND });
    await openDialog('Drucken …');
    await press('Drucken');
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).toBeNull();
    });

    act(() => {
      window.dispatchEvent(new Event('pagehide'));
    });

    expect(vi.mocked(printDocument).mock.calls[0]?.[1].signal.aborted).toBe(true);
  });

  it.each([
    [
      new PrintError('INCOMPLETE'),
      'Mindestens eine Seite lässt sich nicht vollständig darstellen. Bitte die Datei herunterladen und dort drucken.',
    ],
    [
      new PrintError('NO_PRINTING'),
      'Dieser Browser kann hier nicht drucken. Bitte die Datei herunterladen und dort drucken.',
    ],
    [
      new PreviewError('LIBRARY'),
      'Die Vorschau ist in diesem Browser nicht möglich. Bitte die Datei herunterladen.',
    ],
  ])('nennt, warum nicht gedruckt wird: %s', async (error, text) => {
    vi.mocked(printDocument).mockRejectedValue(error);
    show({ [`${OUTPUT}?kind=PRINT&profile=complete`]: FOUND });
    await openDialog('Drucken …');

    await press('Drucken');

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(screen.getByRole('button', { name: 'Drucken' })).toHaveAttribute(
      'aria-disabled',
      'false',
    );
  });
});

describe('Herunterladen nach Profil', () => {
  it('speichert die Datei des Standardprofils und zeigt nur PDF-Profile (US2)', async () => {
    show({ [`${OUTPUT}?kind=PDF&profile=certificate-and-contents`]: FOUND });

    const choice = await openDialog(DOWNLOAD);

    expect(screen.getByRole('dialog', { name: 'Versicherungsschein als PDF' })).toBeVisible();
    expect(choice).toHaveAccessibleName('PDF-Profil oder Dokument');
    expect(choice).toHaveDisplayValue('Versicherungsschein und Inhalt (Standard)');
    expect(
      within(within(choice).getByRole('group', { name: 'Profile' })).getAllByRole('option'),
    ).toHaveLength(1);

    await press('Herunterladen');

    await waitFor(() => {
      expect(saveFile).toHaveBeenCalledWith(expect.any(Blob), 'Versicherungsschein-10042-V2.pdf');
    });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(openPreviewDocument).not.toHaveBeenCalled();
  });

  it.each([
    [409, 'DOCUMENT_DAMAGED', 'Dokument beschädigt, bitte Administrator informieren.'],
    [404, 'NOT_FOUND', 'Zu dieser Version ist kein Dokument vorhanden.'],
    [
      429,
      'USAGE_LIMIT_EXCEEDED',
      'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
    ],
    [
      503,
      'UNAVAILABLE',
      'Das Dokument konnte nicht geladen werden. Bitte später erneut versuchen.',
    ],
  ])('nennt den Grund einer Ablehnung: %i %s', async (status, code, text) => {
    show({
      [`${OUTPUT}?kind=PDF&profile=certificate-and-contents`]: { status, body: { status, code } },
    });
    await openDialog(DOWNLOAD);

    await press('Herunterladen');

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(saveFile).not.toHaveBeenCalled();
  });
});

describe('Profile im Dialog', () => {
  it('lädt die Auswahl neu, wenn es das Profil nicht mehr gibt', async () => {
    const requests = show({
      [PROFILES]: { status: 200, body: OWN_PROFILES },
      [`${OUTPUT}?kind=PRINT&profile=own-1`]: {
        status: 409,
        body: { status: 409, code: 'PROFILE_NOT_AVAILABLE' },
      },
    });
    await openDialog('Drucken …');

    await press('Drucken');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Dieses Profil gibt es nicht mehr. Bitte ein anderes wählen.',
    );
    await waitFor(() => {
      expect(requests.filter(({ call }) => call === PROFILES)).toHaveLength(2);
    });
    expect(printDocument).not.toHaveBeenCalled();
  });

  it('druckt nichts ohne Profile und bietet einen neuen Versuch an', async () => {
    const answers: Record<string, StubAnswer> = { [PROFILES]: { status: 503, body: {} } };
    const requests = show(answers);
    await press('Drucken …');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Profile konnten nicht geladen werden.',
    );
    expect(screen.queryByRole('button', { name: 'Drucken' })).toBeNull();
    await press('Erneut versuchen');

    await waitFor(() => {
      expect(requests).toHaveLength(2);
    });
  });
});

describe('Einzelnes Dokument und Anlagen (041)', () => {
  it('bietet alle sieben Dokumente neben den Profilen an (FR-023)', async () => {
    show();

    const group = within(await openDialog(DOWNLOAD)).getByRole('group', {
      name: 'Einzelnes Dokument',
    });

    expect(
      within(group)
        .getAllByRole('option')
        .map((option) => option.textContent),
    ).toEqual([
      'Versicherungsschein',
      'Inhalt',
      'Produktinformationsblatt',
      'Beratungsprotokoll',
      'Empfangsbestätigung',
      'Datenschutzinformation',
      'SEPA-Lastschriftmandat',
    ]);
  });

  it('speichert eine einzelne Anlage und benennt sie auch ohne Namen des Servers', async () => {
    const requests = show({ [`${OUTPUT}/RECEIPT`]: FOUND });

    await userEvent.selectOptions(await openDialog(DOWNLOAD), 'Empfangsbestätigung');
    expect(screen.getByText('1× Empfangsbestätigung')).toBeVisible();
    await press('Herunterladen');

    await waitFor(() => {
      expect(saveFile).toHaveBeenCalledWith(expect.any(Blob), 'Empfangsbestätigung-10042-V2.pdf');
    });
    expect(requests.at(-1)?.call).toBe(`${OUTPUT}/RECEIPT`);
  });

  it('druckt eine einzelne Anlage', async () => {
    show({ [`${OUTPUT}/PRIVACY_NOTICE`]: FOUND });

    await userEvent.selectOptions(await openDialog('Drucken …'), 'Datenschutzinformation');
    await press('Drucken');

    await waitFor(() => {
      expect(printDocument).toHaveBeenCalledTimes(1);
    });
  });

  it('weist nur beim SEPA-Lastschriftmandat auf die Einzugsermächtigung hin (FR-022)', async () => {
    show();
    const choice = await openDialog(DOWNLOAD);
    const hint =
      /1× SEPA-Lastschriftmandat\. Das SEPA-Lastschriftmandat erscheint nur bei Einzugsermächtigung\.$/;

    expect(screen.queryByText(hint)).toBeNull();
    await userEvent.selectOptions(choice, 'SEPA-Lastschriftmandat');

    expect(choice).toHaveAccessibleDescription(hint);
  });

  it.each([
    [
      'ANNEX_TEXT_MISSING',
      'Für eine gewählte Anlage ist noch kein Text hinterlegt. Bitte wenden Sie sich an die Administration.',
    ],
    [
      'CREDITOR_MISSING',
      'Für das SEPA-Lastschriftmandat fehlen die Angaben zum Zahlungsempfänger. Bitte wenden Sie sich an die Administration.',
    ],
    ['NO_DIRECT_DEBIT', 'Für dieses Mandat liegt keine Einzugsermächtigung vor.'],
  ])('nennt, warum eine Anlage fehlt: %s (FR-024)', async (code, text) => {
    show({ [`${OUTPUT}/SEPA_MANDATE`]: { status: 409, body: { status: 409, code } } });
    await userEvent.selectOptions(await openDialog(DOWNLOAD), 'SEPA-Lastschriftmandat');

    await press('Herunterladen');

    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    expect(saveFile).not.toHaveBeenCalled();
  });
});
