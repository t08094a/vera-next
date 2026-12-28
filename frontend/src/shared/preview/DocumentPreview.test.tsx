/**
 * Tests of the preview dialog (032 FR-004, FR-006 to FR-008, FR-010, FR-014, FR-023, FR-030 to FR-034;
 * contracts/ui.md „Dialog“, „Screenreader“ and „Meldungen“).
 */
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { stubLayout, testDocument, type TestLayout } from '../../test/preview';
import { saveFile } from '../ui/saveFile';
import { DocumentPreview } from './DocumentPreview';
import { PreviewError, type PreviewDocument } from './previewDocument';
import type { PreviewFile, PreviewRequest, PreviewState } from './previewRequest';
import { PrintError, printDocument, type PrintOptions } from './printDocument';

vi.mock('../ui/saveFile', () => ({ saveFile: vi.fn() }));
vi.mock('./printDocument', async (original) => ({
  ...(await original<typeof import('./printDocument')>()),
  printDocument: vi.fn(),
}));

/** A certificate, invented. */
const REQUEST: PreviewRequest = {
  title: 'Versicherungsschein',
  details: ['Mandat 12345', 'Version 3'],
  origin: 'VERA',
  load: vi.fn(),
  describeProblem: vi.fn(),
};

/** A letter, invented. */
const LETTER: PreviewRequest = {
  ...REQUEST,
  title: 'Kündigungsschreiben',
  details: ['Mandat 12345', 'eingegangen am 10.03.2026'],
  origin: 'FOREIGN',
};

/** The loaded file. */
const FILE: PreviewFile = {
  blob: new Blob(['%PDF']),
  fileName: 'Versicherungsschein-12345-V3.pdf',
};

/** The layout of the test. */
let layout: TestLayout;

const onRetry = vi.fn();
const onClose = vi.fn();
const onProblem = vi.fn();

/**
 * The dialog in a state.
 *
 * @param state the state
 * @param request what is shown
 * @returns the dialog
 */
function dialog(state: PreviewState, request = REQUEST): React.JSX.Element {
  return (
    <DocumentPreview
      request={request}
      state={state}
      onRetry={onRetry}
      onClose={onClose}
      onProblem={onProblem}
    />
  );
}

/**
 * Shows an open document and waits for its pages.
 *
 * @param file the document
 * @param request what is shown
 */
async function showReady(file: PreviewDocument, request = REQUEST): Promise<void> {
  render(dialog({ status: 'READY', file: FILE, document: file }, request));
  await screen.findAllByRole('group', { name: /^Seite/ });
}

/**
 * Finds a button.
 *
 * @param name its name
 * @returns the button
 */
function button(name: string): HTMLElement {
  return screen.getByRole('button', { name });
}

/**
 * The field for the page.
 *
 * @returns the field
 */
function pageField(): HTMLElement {
  return screen.getByRole('textbox', { name: 'Seite' });
}

beforeEach(() => {
  layout = stubLayout({ width: 500, wide: true });
  [onRetry, onClose, onProblem, vi.mocked(saveFile)].forEach((mock) => mock.mockReset());
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Zustände', () => {
  it('nennt Art und Angaben und sagt das Laden an (FR-004, FR-032)', () => {
    render(dialog({ status: 'LOADING' }));

    const box = screen.getByRole('dialog', { name: 'Versicherungsschein' });
    expect(box).toHaveClass('modal-large');
    expect(within(box).getByText('Mandat 12345, Version 3')).toBeVisible();
    expect(screen.getByRole('status')).toHaveTextContent('Wird geladen …');
    expect(screen.queryByRole('button', { name: 'Herunterladen' })).not.toBeInTheDocument();
  });

  it('lässt die Zeile mit Angaben weg, wenn es keine gibt', () => {
    const { container } = render(dialog({ status: 'LOADING' }, { ...REQUEST, details: [] }));

    expect(container.querySelector('.preview-details')).toBeNull();
  });

  it('nennt den Grund eines gescheiterten Abrufs und bietet einen neuen Versuch an (FR-031)', async () => {
    const { rerender } = render(
      dialog({
        status: 'FAILED',
        message: 'Dokument beschädigt, bitte Administrator informieren.',
      }),
    );
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Dokument beschädigt, bitte Administrator informieren.',
    );
    expect(screen.queryByRole('button', { name: 'Herunterladen' })).not.toBeInTheDocument();

    await userEvent.click(button('Erneut versuchen'));
    expect(onRetry).toHaveBeenCalledTimes(1);

    // The button disappears; the keyboard must not start again behind the dialog.
    rerender(dialog({ status: 'LOADING' }));
    expect(button('Schließen')).toHaveFocus();
  });

  it.each([
    ['LIBRARY', 'Die Vorschau ist in diesem Browser nicht möglich. Bitte die Datei herunterladen.'],
    ['FILE', 'Die Datei lässt sich nicht anzeigen. Bitte herunterladen.'],
  ] as const)('verweist bei %s auf das Herunterladen (FR-030, FR-034)', async (problem, text) => {
    render(dialog({ status: 'UNSUPPORTED', file: FILE, problem }));

    expect(screen.getByRole('alert')).toHaveTextContent(text);
    await userEvent.click(button('Herunterladen'));
    expect(saveFile).toHaveBeenCalledExactlyOnceWith(FILE.blob, FILE.fileName);
  });

  it.each<[string, PreviewState]>([
    ['beim Laden', { status: 'LOADING' }],
    ['nach einem Fehler', { status: 'FAILED', message: 'Störung' }],
    ['ohne Darstellung', { status: 'UNSUPPORTED', file: FILE, problem: 'FILE' }],
    ['mit Dokument', { status: 'READY', file: FILE, document: testDocument(2) }],
  ])('schließt %s mit Escape und „Schließen“ (FR-023)', async (_when, state) => {
    render(dialog(state));

    await userEvent.keyboard('{Escape}');
    expect(onClose).toHaveBeenCalledTimes(1);
    await userEvent.click(button('Schließen'));
    expect(onClose).toHaveBeenCalledTimes(2);
  });

  it('meldet, wenn sich eine Seite nicht zeichnen lässt', async () => {
    const file = testDocument(1);
    file.draw.mockRejectedValue(new Error('Zeit überschritten'));

    await showReady(file);

    await waitFor(() => {
      expect(onProblem).toHaveBeenCalled();
    });
  });
});

describe('Blättern', () => {
  it('blättert und sperrt an den Enden, ohne den Fokus zu verlieren (FR-006)', async () => {
    await showReady(testDocument(2));
    expect(button('Vorherige Seite')).toHaveAttribute('aria-disabled', 'true');
    expect(screen.getByText('von 2')).toBeVisible();

    await userEvent.click(button('Nächste Seite'));

    expect(pageField()).toHaveValue('2');
    expect(screen.getByRole('status')).toHaveTextContent('Seite 2 von 2');
    expect(button('Nächste Seite')).toHaveAttribute('aria-disabled', 'true');
    expect(button('Nächste Seite')).toHaveFocus();
    await userEvent.click(button('Nächste Seite'));
    expect(pageField()).toHaveValue('2');

    await userEvent.click(button('Vorherige Seite'));
    expect(pageField()).toHaveValue('1');
  });

  it('springt mit der Eingabetaste zur Seite', async () => {
    await showReady(testDocument(12));

    await userEvent.clear(pageField());
    await userEvent.type(pageField(), '7{Enter}');

    expect(pageField()).toHaveValue('7');
    expect(screen.getByRole('region', { name: 'Seiten' }).scrollTop).toBe(3000);
    expect(screen.getByRole('status')).toHaveTextContent('Seite 7 von 12');
  });

  it('bleibt bei einer ungültigen Zahl auf der Seite und nennt den Bereich (FR-006)', async () => {
    await showReady(testDocument(12));

    await userEvent.clear(pageField());
    await userEvent.type(pageField(), '13{Enter}');

    expect(pageField()).toHaveAccessibleDescription('Bitte eine Zahl von 1 bis 12 eingeben.');
    expect(pageField()).toHaveAttribute('aria-invalid', 'true');
    expect(pageField()).toHaveValue('13');
    expect(screen.getByRole('region', { name: 'Seiten' }).scrollTop).toBe(0);

    await userEvent.click(button('Nächste Seite'));
    expect(pageField()).toHaveValue('2');
    expect(pageField()).toHaveAttribute('aria-invalid', 'false');
  });

  it('sendet mit der Eingabetaste kein Formular ab, in dem die Vorschau steht', async () => {
    const onSubmit = vi.fn((event: React.SyntheticEvent) => {
      event.preventDefault();
    });
    render(
      <form onSubmit={onSubmit}>
        {dialog({ status: 'READY', file: FILE, document: testDocument(3) })}
      </form>,
    );

    await userEvent.type(pageField(), '{Backspace}2{Enter}');

    expect(pageField()).toHaveValue('2');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('folgt dem Scrollen', async () => {
    await showReady(testDocument(5));
    const area = screen.getByRole('region', { name: 'Seiten' });

    area.scrollTop = 1000;
    fireEvent.scroll(area);

    expect(pageField()).toHaveValue('3');
    expect(screen.getByRole('status')).toHaveTextContent('Seite 3 von 5');
  });

  it('zeigt bei einer einzigen Seite kein Blättern', async () => {
    await showReady(testDocument(1));

    expect(screen.queryByRole('button', { name: 'Nächste Seite' })).not.toBeInTheDocument();
    expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
  });

  it('wechselt zwischen allen Seiten und einer, ohne die Seite zu verlieren (FR-009)', async () => {
    layout.setWide(false);
    await showReady(testDocument(5));
    expect(screen.getAllByRole('group', { name: /^Seite/ })).toHaveLength(1);
    await userEvent.click(button('Nächste Seite'));

    layout.setWide(true);

    expect(screen.getAllByRole('group', { name: /^Seite/ })).toHaveLength(5);
    expect(pageField()).toHaveValue('2');
  });
});

describe('Ansicht', () => {
  it('vergrößert, verkleinert und kehrt zur Seitenbreite zurück (FR-007)', async () => {
    await showReady(testDocument(1));
    expect(button('Verkleinern')).toHaveAttribute('aria-disabled', 'true');

    await userEvent.click(button('Vergrößern'));
    await userEvent.click(button('Vergrößern'));
    expect(screen.getByRole('status')).toHaveTextContent('150 %');
    await userEvent.click(button('Verkleinern'));
    expect(screen.getByRole('status')).toHaveTextContent('125 %');
    await userEvent.click(button('Seitenbreite'));
    expect(screen.getByRole('status')).toHaveTextContent('100 %');

    for (let step = 0; step < 6; step += 1) {
      await userEvent.click(button('Vergrößern'));
    }
    expect(screen.getByRole('status')).toHaveTextContent('400 %');
    expect(button('Vergrößern')).toHaveAttribute('aria-disabled', 'true');
  });

  it('dreht und passt die Seite wieder in die Breite ein (FR-014)', async () => {
    const file = testDocument(1, { sizes: [[100, 200]] });
    await showReady(file);
    await userEvent.click(button('Vergrößern'));

    await userEvent.click(button('Drehen'));

    const place = screen.getByRole('group', { name: 'Seite 1 von 1' }).querySelector('svg');
    expect(place).toHaveAttribute('width', '500');
    expect(place).toHaveAttribute('height', '250');
  });

  it('lädt die geladene Datei unverändert herunter, auch von einer Seite aus (FR-010, FR-013)', async () => {
    await showReady(testDocument(1, { incomplete: [1] }));

    await userEvent.click(within(await screen.findByRole('alert')).getByRole('button'));

    expect(saveFile).toHaveBeenCalledExactlyOnceWith(FILE.blob, FILE.fileName);
  });
});

describe('Drucken', () => {
  const COMPLAINT =
    'Mindestens eine Seite lässt sich nicht vollständig darstellen. ' +
    'Bitte die Datei herunterladen und dort drucken.';

  /** Ends the replaced printing. */
  let end: { done: () => void; fail: (error: unknown) => void };

  beforeEach(() => {
    vi.mocked(printDocument)
      .mockReset()
      .mockImplementation(
        () =>
          new Promise((resolve, reject) => {
            end = { done: resolve, fail: reject };
          }),
      );
  });

  /**
   * The options of a call.
   *
   * @param call number of the call, from 0
   * @returns the options
   */
  function options(call = 0): PrintOptions {
    const given = vi.mocked(printDocument).mock.calls[call]?.[1];
    if (given === undefined) {
      throw new Error('not printed');
    }
    return given;
  }

  it('druckt das Dokument einmal, auch bei doppeltem Antippen, und nennt den Fortschritt', async () => {
    const file = testDocument(12);
    await showReady(file);

    await userEvent.dblClick(button('Drucken'));
    expect(printDocument).toHaveBeenCalledExactlyOnceWith(
      file,
      expect.objectContaining({ origin: 'VERA' }),
    );
    act(() => {
      options().onProgress(3);
    });
    expect(screen.getByText('Seite 3 von 12 wird für den Druck vorbereitet …')).toHaveAttribute(
      'aria-live',
      'polite',
    );
    expect(button('Drucken')).toHaveAttribute('aria-disabled', 'true');

    await act(async () => {
      end.done();
      await Promise.resolve();
    });
    expect(screen.queryByText(/wird für den Druck vorbereitet/)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Abbrechen' })).not.toBeInTheDocument();
    expect(button('Drucken')).toHaveAttribute('aria-disabled', 'false');
  });

  it('bricht ab und gibt den Fokus an „Drucken“ zurück', async () => {
    await showReady(testDocument(2));
    await userEvent.click(button('Drucken'));

    await userEvent.click(button('Abbrechen'));

    expect(options().signal.aborted).toBe(true);
    expect(screen.queryByRole('button', { name: 'Abbrechen' })).not.toBeInTheDocument();
    expect(button('Drucken')).toHaveFocus();
    await userEvent.click(button('Drucken'));
    expect(options(1).signal.aborted).toBe(false);
  });

  it('beendet das Drucken mit dem Schließen (FR-026)', async () => {
    const { unmount } = render(dialog({ status: 'READY', file: FILE, document: testDocument(1) }));
    await userEvent.click(button('Drucken'));
    await act(async () => {
      end.done();
      await Promise.resolve();
    });
    // The print area may still be there, if the browser does not tell the end.
    expect(options().signal.aborted).toBe(false);

    unmount();

    expect(options().signal.aborted).toBe(true);
  });

  it.each([
    ['INCOMPLETE', COMPLAINT],
    [
      'NO_PRINTING',
      'Dieser Browser kann hier nicht drucken. Bitte die Datei herunterladen und dort drucken.',
    ],
  ] as const)(
    'nennt den Grund %s und lässt die Vorschau offen (FR-012, FR-030)',
    async (problem, text) => {
      await showReady(testDocument(2));
      await userEvent.click(button('Drucken'));

      await act(async () => {
        end.fail(new PrintError(problem));
        await Promise.resolve();
      });

      expect(screen.getByRole('alert')).toHaveTextContent(text);
      expect(onProblem).not.toHaveBeenCalled();
      await userEvent.click(button('Drucken'));
      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    },
  );

  it('meldet eine Datei, die sich beim Drucken nicht zeichnen lässt', async () => {
    await showReady(testDocument(2));
    await userEvent.click(button('Drucken'));

    await act(async () => {
      end.fail(new PreviewError('FILE'));
      await Promise.resolve();
    });

    expect(onProblem).toHaveBeenCalledOnce();
  });

  it('überlässt Drucken und Herunterladen der Stelle, die eigene Wege nennt (036 FR-020)', async () => {
    const own = { onPrint: vi.fn(), onDownload: vi.fn() };
    await showReady(testDocument(2, { incomplete: [1] }), { ...REQUEST, own });

    await userEvent.click(button('Drucken …'));
    await userEvent.click(button('Herunterladen …'));

    expect(own.onPrint).toHaveBeenCalledTimes(1);
    expect(own.onDownload).toHaveBeenCalledTimes(1);
    expect(printDocument).not.toHaveBeenCalled();
    expect(saveFile).not.toHaveBeenCalled();
    expect(screen.queryByRole('button', { name: 'Drucken' })).toBeNull();
  });

  it('bietet das Drucken erst an, wenn das Dokument offen ist', () => {
    render(dialog({ status: 'LOADING' }));

    expect(screen.queryByRole('button', { name: 'Drucken' })).not.toBeInTheDocument();
  });
});

describe('Beschreibung für Screenreader (FR-033)', () => {
  it('beschreibt Schreiben aus den Angaben in VERA', async () => {
    await showReady(testDocument(2), LETTER);

    expect(
      within(screen.getByRole('group', { name: 'Seite 1 von 2' })).getByText(
        'Kündigungsschreiben, Mandat 12345, eingegangen am 10.03.2026, Seite 1 von 2. ' +
          'Der Text eingescannter Schreiben kann nicht vorgelesen werden.',
      ),
    ).toHaveClass('visually-hidden');
  });

  it('beschreibt ein Foto mit dem Text der Stelle, die es zeigt', async () => {
    await showReady(testDocument(1), { ...REQUEST, description: 'Foto: Schlepper' });

    expect(screen.getByText('Foto: Schlepper')).toHaveClass('visually-hidden');
    expect(screen.queryByText(/kann nicht vorgelesen werden/)).not.toBeInTheDocument();
  });

  it('liest bei Dokumenten von VERA den Text der Seite', async () => {
    await showReady(testDocument(1, { withText: true }));

    expect(await screen.findByText('Text der Seite 1')).toHaveClass('visually-hidden');
    expect(screen.queryByText(/kann nicht vorgelesen werden/)).not.toBeInTheDocument();
  });
});
