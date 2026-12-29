/**
 * Tests of the section „Kündigung“ with letters and corrections (030 tasks.md T017, T032, T036,
 * T039; FR-004 to FR-008, FR-010 to FR-015; contracts/ui.md), and of the preview of the letters (032
 * tasks.md T036).
 */
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubLayout, testDocument } from '../../test/preview';
import { holdAnswer, stubServer } from '../../test/session';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { saveFile } from '../../shared/ui/saveFile';
import type { Mandate } from './mandateFormValues';
import { TerminationSection } from './TerminationSection';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));
vi.mock('../../shared/ui/saveFile', () => ({ saveFile: vi.fn() }));

/** Path of the mandate. */
const PATH = `/api/mandates/${MANDATE_ID}`;

/** A letter stored before the archiving. */
const LETTER = {
  mediaType: 'application/pdf',
  bytes: 419_431,
  storedAt: '2026-11-29T10:00:00Z',
  removableUntil: null,
} as const;

/** The termination that counts. */
const CURRENT = {
  number: 3,
  kind: 'ACQUIRER_YEAR_END',
  receivedOn: '2026-10-05',
  endsOn: '2026-12-31',
  letter: LETTER,
} as const;

/** An earlier termination that was revoked. */
const REVOKED = {
  number: 1,
  kind: 'ORDINARY',
  receivedOn: '2026-03-10',
  endsOn: '2025-12-31',
  letter: null,
  end: 'REVOKED',
  revokedOn: '2026-05-02',
  revocationLetter: { ...LETTER, mediaType: 'image/jpeg' },
} as const;

/** An earlier termination that an exclusion replaced. */
const EXCLUDED = {
  number: 2,
  kind: 'ORDINARY',
  receivedOn: '2026-06-01',
  endsOn: '2026-12-31',
  letter: null,
  end: 'EXCLUDED',
  revokedOn: null,
  revocationLetter: null,
} as const;

/**
 * Renders the section.
 *
 * @param mandate the mandate
 * @returns the callback for changes
 */
function renderSection(mandate: Mandate): (mandate: Mandate) => void {
  const changed = vi.fn();
  render(<TerminationSection mandate={mandate} onChanged={changed} />);
  return changed;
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
 * The open confirmation.
 *
 * @returns the dialog
 */
function confirmation(): HTMLElement {
  return screen.getByRole('alertdialog');
}

describe('TerminationSection', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('fehlt ohne Kündigung', () => {
    renderSection(testMandate());

    expect(screen.queryByRole('region', { name: 'Kündigung' })).toBeNull();
  });

  it('zeigt die geltende und alle früheren Kündigungen, neueste zuerst', () => {
    renderSection(testMandate({ termination: CURRENT, pastTerminations: [REVOKED, EXCLUDED] }));

    const section = screen.getByRole('region', { name: 'Kündigung' });
    expect(
      within(section)
        .getAllByRole('heading', { level: 3 })
        .map((heading) => heading.textContent),
    ).toEqual([
      'Kündigung durch den Erwerber zum Jahresende',
      'Kündigung, durch Ausschluss ersetzt',
      'Kündigung, zurückgenommen',
    ]);
    expect(section).toHaveTextContent('Eingegangen am05.10.2026');
    expect(section).toHaveTextContent('Vertragsende31.12.2026');
    expect(section).toHaveTextContent('Damaliges Vertragsende31.12.2025');
    expect(section).toHaveTextContent('Rücknahme eingegangen am02.05.2026');
    expect(screen.getByRole('button', { name: 'Kündigungsschreiben (PDF, 0,4 MB)' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Rücknahmeschreiben (Bild, 0,4 MB)' })).toBeVisible();
    expect(screen.getAllByText('Schreiben nicht hinterlegt')).toHaveLength(2);
  });

  it('zeigt beim Ausschluss nur Art und Vertragsende', () => {
    renderSection(
      testMandate({
        status: 'ARCHIVED',
        termination: { ...CURRENT, kind: 'NON_PAYMENT', receivedOn: null, letter: null },
      }),
    );

    const section = screen.getByRole('region', { name: 'Kündigung' });
    expect(section).toHaveTextContent('Ausschluss wegen Nichtzahlung');
    expect(section).not.toHaveTextContent('Eingegangen am');
    expect(section).not.toHaveTextContent('Schreiben');
    expect(within(section).queryAllByRole('button')).toEqual([]);
  });

  describe('Berichtigungen', () => {
    it('entfernt eine irrtümlich erfasste Kündigung erst nach der Nachfrage', async () => {
      const answer = testMandate({ version: 3 });
      const requests = stubServer({
        [`POST ${PATH}/termination/error`]: { status: 200, body: answer },
      });
      const changed = renderSection(testMandate({ termination: CURRENT }));

      await press('Kündigung irrtümlich erfasst');
      expect(confirmation()).toHaveTextContent('10042');
      expect(confirmation()).toHaveTextContent('Erika Mustermann');
      expect(confirmation()).toHaveTextContent(
        'Die Kündigung und ihr Schreiben werden aus dem Mandat entfernt.',
      );
      expect(confirmation()).toHaveTextContent('bitte „Kündigung zurücknehmen“ verwenden');
      await press('Abbrechen');
      expect(requests).toEqual([]);

      await press('Kündigung irrtümlich erfasst');
      await press('Kündigung entfernen');
      await waitFor(() => {
        expect(changed).toHaveBeenCalledWith(answer);
      });
    });

    it('hebt die letzte Rücknahme auf und warnt vor sofortiger Archivierung', async () => {
      const requests = stubServer({
        [`POST ${PATH}/termination/revocation/error`]: {
          status: 409,
          body: { status: 409, code: 'NOT_REVOKED' },
        },
      });
      const changed = renderSection(
        testMandate({
          pastTerminations: [
            { ...REVOKED, revocationLetter: null },
            { ...REVOKED, number: 2 },
          ],
          revocationUndo: { archivesImmediately: true },
        }),
      );

      await press('Rücknahme irrtümlich erfasst');
      expect(confirmation()).toHaveTextContent(
        'Die Kündigung gilt wieder, mit Vertragsende 31.12.2025.',
      );
      expect(confirmation()).toHaveTextContent('Das Rücknahmeschreiben wird gelöscht.');
      expect(confirmation()).toHaveTextContent('Das Mandat wird sofort und endgültig archiviert.');
      await press('Rücknahme aufheben');

      expect(await screen.findByRole('alert')).toHaveTextContent('keine Rücknahme');
      expect(requests.map((request) => request.body)).toEqual([
        { version: 2, confirmed: true, archivesImmediately: true },
      ]);
      expect(changed).not.toHaveBeenCalled();
    });

    it('archiviert nicht, wenn die Nachfrage davor nicht gewarnt hat', async () => {
      const requests = stubServer({
        [`POST ${PATH}/termination/revocation/error`]: {
          status: 409,
          body: { status: 409, code: 'WOULD_ARCHIVE' },
        },
      });
      renderSection(
        testMandate({
          pastTerminations: [REVOKED],
          revocationUndo: { archivesImmediately: false },
        }),
      );

      await press('Rücknahme irrtümlich erfasst');
      expect(confirmation()).not.toHaveTextContent('archiviert');
      await press('Rücknahme aufheben');

      expect(await screen.findByRole('alert')).toHaveTextContent('Es wurde nichts geändert.');
      expect(requests[0]?.body).toHaveProperty('archivesImmediately', false);
    });

    it('bietet keine Berichtigung, wo keine möglich ist', () => {
      renderSection(
        testMandate({ status: 'ARCHIVED', termination: CURRENT, pastTerminations: [REVOKED] }),
      );

      expect(screen.queryByRole('button', { name: /irrtümlich erfasst/ })).toBeNull();
    });
  });

  describe('Schreiben', () => {
    /** Path of the letter of the current termination. */
    const LETTER_PATH = `${PATH}/terminations/3/letters/termination`;

    /** Name of the button that opens the letter. */
    const VIEW = 'Kündigungsschreiben (PDF, 0,4 MB)';

    /** Name of the button for the download without a preview. */
    const DOWNLOAD = 'Kündigungsschreiben herunterladen';

    /**
     * The open preview.
     *
     * @param name its heading
     * @returns the dialog
     */
    function preview(name = 'Kündigungsschreiben'): Promise<HTMLElement> {
      return screen.findByRole('dialog', { name });
    }

    beforeEach(() => {
      stubLayout({ width: 500, wide: true });
      vi.mocked(saveFile).mockReset();
      vi.mocked(openPreviewDocument).mockReset().mockResolvedValue(testDocument(2));
    });

    it('zeigt das Schreiben mit Angaben aus VERA, ohne es zu speichern (032 FR-002, FR-004)', async () => {
      const requests = stubServer({ [`GET ${LETTER_PATH}`]: { status: 200, body: {} } });
      const mandate = testMandate({ termination: CURRENT });
      renderSection(mandate);
      expect(requests).toEqual([]);

      await press(VIEW);

      const dialog = await preview();
      const details = `Mandat ${String(mandate.mandateNumber)}, eingegangen am 05.10.2026`;
      expect(within(dialog).getByText(details)).toBeVisible();
      // A file from someone else: its text is not read, and VERA says so (032 FR-021, FR-033).
      expect(
        await within(dialog).findByText(
          `Kündigungsschreiben, ${details}, Seite 1 von 2. ` +
            'Der Text eingescannter Schreiben kann nicht vorgelesen werden.',
        ),
      ).toBeInTheDocument();
      expect(vi.mocked(openPreviewDocument).mock.calls[0]?.[1]).toBe('FOREIGN');
      expect(requests).toHaveLength(1);
      expect(saveFile).not.toHaveBeenCalled();
    });

    it('nennt beim Rücknahmeschreiben den Eingang der Rücknahme', async () => {
      const path = `${PATH}/terminations/1/letters/revocation`;
      stubServer({ [`GET ${path}`]: { status: 200, body: {} } });
      renderSection(testMandate({ termination: null, pastTerminations: [REVOKED] }));

      await press('Rücknahmeschreiben (Bild, 0,4 MB)');

      expect(
        within(await preview('Rücknahmeschreiben')).getByText(/, eingegangen am 02\.05\.2026$/),
      ).toBeVisible();
    });

    it('lädt daneben ohne Vorschau herunter und meldet ein fehlendes (032 FR-002)', async () => {
      const requests = stubServer({ [`GET ${LETTER_PATH}`]: { status: 200, body: {} } });
      const mandate = testMandate({ termination: CURRENT });
      renderSection(mandate);

      await press(DOWNLOAD);

      await waitFor(() => {
        expect(saveFile).toHaveBeenCalledWith(
          expect.any(Blob),
          `Kündigungsschreiben-${String(mandate.mandateNumber)}`,
        );
      });
      expect(requests).toHaveLength(1);
      expect(screen.queryByRole('dialog')).toBeNull();
      vi.unstubAllGlobals();
      stubServer({});
      await press(DOWNLOAD);

      expect(await screen.findByRole('alert')).toHaveTextContent('nicht mehr hinterlegt');
    });

    it.each([
      [429, 'USAGE_LIMIT_EXCEEDED', 'Zu viele Abrufe in kurzer Zeit.'],
      [404, 'NOT_FOUND', 'nicht mehr hinterlegt'],
      // Without the entry in the log there is no letter (032 FR-025).
      [503, 'AUDIT_UNAVAILABLE', 'Bitte später erneut versuchen.'],
    ])(
      'nennt bei %i in der Vorschau und beim Herunterladen denselben Grund (032 FR-031)',
      async (status, code, reason) => {
        stubServer({ [`GET ${LETTER_PATH}`]: { status, body: { status, code } } });
        renderSection(testMandate({ termination: CURRENT }));

        await press(DOWNLOAD);
        expect(await screen.findByRole('alert')).toHaveTextContent(reason);
        const text = screen.getByRole('alert').textContent;
        await press(VIEW);

        const dialog = await preview();
        expect(await within(dialog).findByRole('alert')).toHaveTextContent(text);
        expect(openPreviewDocument).not.toHaveBeenCalled();
        expect(saveFile).not.toHaveBeenCalled();
      },
    );

    it('bietet am archivierten Mandat nur Ansehen und Herunterladen', () => {
      renderSection(testMandate({ status: 'ARCHIVED', termination: CURRENT }));

      expect(screen.getByRole('button', { name: VIEW })).toBeVisible();
      expect(screen.getByRole('button', { name: DOWNLOAD })).toBeVisible();
      expect(screen.queryByRole('button', { name: /ersetzen|entfernen/ })).toBeNull();
    });

    it('ersetzt und entfernt nur nach Nachfrage', async () => {
      const replaced = testMandate({ version: 3 });
      const requests = stubServer({
        [`PUT ${LETTER_PATH}?version=2`]: { status: 200, body: replaced },
        [`DELETE ${LETTER_PATH}?version=2`]: { status: 200, body: replaced },
      });
      const changed = renderSection(testMandate({ termination: CURRENT }));

      await press('Kündigungsschreiben ersetzen');
      expect(confirmation()).toHaveTextContent('Die bisherige Datei wird gelöscht.');
      expect(screen.getByRole('button', { name: 'Abbrechen' })).toHaveFocus();
      expect(screen.getByRole('button', { name: 'Schreiben speichern' })).toBeDisabled();
      expect(screen.getByRole('button', { name: 'Schreiben speichern' })).toHaveClass('danger');
      await userEvent.upload(
        screen.getByLabelText('Kündigungsschreiben'),
        new File(['%PDF'], 'neu.pdf', { type: 'application/pdf' }),
      );
      await screen.findByText('Gewählt: neu.pdf');
      await press('Schreiben speichern');
      await waitFor(() => {
        expect(changed).toHaveBeenCalledTimes(1);
      });
      expect(screen.queryByRole('alertdialog')).toBeNull();

      await press('Kündigungsschreiben entfernen');
      expect(confirmation()).toHaveTextContent('Die bisherige Datei wird gelöscht.');
      await userEvent.keyboard('{Enter}');
      expect(requests).toHaveLength(1);
      await press('Kündigungsschreiben entfernen');
      await press('Schreiben entfernen');
      await waitFor(() => {
        expect(changed).toHaveBeenCalledTimes(2);
      });
    });

    it('lässt sich während des Hochladens nicht abbrechen', async () => {
      const store = `PUT ${LETTER_PATH}?version=2`;
      stubServer({ [store]: { status: 200, body: testMandate({ version: 3 }) } });
      const release = holdAnswer(store);
      const changed = renderSection(testMandate({ termination: CURRENT }));

      await press('Kündigungsschreiben ersetzen');
      await userEvent.upload(
        screen.getByLabelText('Kündigungsschreiben'),
        new File(['%PDF'], 'neu.pdf', { type: 'application/pdf' }),
      );
      await screen.findByText('Gewählt: neu.pdf');
      await press('Schreiben speichern');
      fireEvent.keyDown(confirmation(), { key: 'Escape' });
      fireEvent.keyDown(confirmation(), { key: 'Enter' });

      expect(confirmation()).toHaveTextContent('Wird gespeichert …');
      expect(screen.getByRole('button', { name: 'Abbrechen' })).toBeDisabled();
      release();
      await waitFor(() => {
        expect(changed).toHaveBeenCalledOnce();
      });
      expect(screen.queryByRole('alertdialog')).toBeNull();
    });

    it('zeigt eine Ablehnung am Feld und lässt die Nachfrage offen', async () => {
      stubServer({
        [`PUT ${LETTER_PATH}?version=2`]: {
          status: 422,
          body: {
            status: 422,
            code: 'VALIDATION_FAILED',
            errors: [{ field: 'letter', code: 'PAGES' }],
          },
        },
      });
      renderSection(testMandate({ termination: { ...CURRENT, letter: null } }));

      await press('Kündigungsschreiben hinzufügen');
      await userEvent.upload(
        screen.getByLabelText('Kündigungsschreiben'),
        new File(['%PDF'], 'lang.pdf', { type: 'application/pdf' }),
      );
      await screen.findByText('Gewählt: lang.pdf');
      // Adding deletes nothing, unlike replacing (031 FR-012).
      expect(screen.getByRole('button', { name: 'Schreiben speichern' })).toHaveClass('primary');
      await press('Schreiben speichern');

      expect(await screen.findByRole('alert')).toHaveTextContent('mehr als 20 Seiten');
      expect(confirmation()).toBeVisible();
    });

    it('reicht am archivierten Mandat nur Fehlendes nach und warnt vorher', async () => {
      const requests = stubServer({
        [`PUT ${LETTER_PATH}?version=2&confirmed=true`]: { status: 200, body: testMandate() },
      });
      renderSection(
        testMandate({
          status: 'ARCHIVED',
          termination: { ...CURRENT, letter: null },
          pastTerminations: [{ ...EXCLUDED, letter: LETTER }],
        }),
      );
      expect(screen.queryByRole('button', { name: /ersetzen|entfernen/ })).toBeNull();

      await press('Kündigungsschreiben hinzufügen');
      expect(confirmation()).toHaveTextContent(
        'Das Schreiben lässt sich danach nicht ersetzen und nur 24 Stunden lang entfernen.',
      );
      expect(confirmation()).toHaveTextContent('Erika Mustermann');
      await userEvent.upload(
        screen.getByLabelText('Kündigungsschreiben'),
        new File(['%PDF'], 'spaet.pdf', { type: 'application/pdf' }),
      );
      expect(await screen.findByText('Gewählt: spaet.pdf')).toBeVisible();
      await press('Schreiben speichern');

      await waitFor(() => {
        expect(requests).toHaveLength(1);
      });
    });

    it('nennt, bis wann ein nachgereichtes Schreiben entfernbar ist', () => {
      renderSection(
        testMandate({
          status: 'ARCHIVED',
          termination: {
            ...CURRENT,
            letter: { ...LETTER, removableUntil: '2026-12-27T13:05:00Z' },
          },
        }),
      );

      expect(screen.getByText(/möglich bis 27\.12\.2026, 14:05 Uhr/)).toBeVisible();
      expect(screen.getByRole('button', { name: 'Kündigungsschreiben entfernen' })).toBeVisible();
      expect(screen.queryByRole('button', { name: 'Kündigungsschreiben ersetzen' })).toBeNull();
    });

    it('bietet nach dem 31.12. X+3 kein Nachreichen mehr', () => {
      renderSection(
        testMandate({
          status: 'ARCHIVED',
          lettersAddable: false,
          termination: { ...CURRENT, letter: null },
        }),
      );

      expect(screen.getByText('Schreiben nicht hinterlegt')).toBeVisible();
      expect(screen.queryAllByRole('button')).toEqual([]);
    });
  });
});
