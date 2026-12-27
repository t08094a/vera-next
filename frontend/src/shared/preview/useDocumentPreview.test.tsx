/**
 * Tests of opening and closing the preview (032 FR-005, FR-013, FR-025, FR-026, FR-027, FR-031; research
 * R11, plan T-V6): every fetch stands in the log as a reading access, so there is exactly one per
 * opening.
 */
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { StrictMode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { stubLayout, testDocument, type TestDocument } from '../../test/preview';
import { PreviewError, openPreviewDocument } from './previewDocument';
import type { PreviewFile, PreviewRequest } from './previewRequest';
import { useDocumentPreview } from './useDocumentPreview';

vi.mock('./previewDocument', async (original) => ({
  ...(await original<typeof import('./previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));

/** The loaded file, invented. */
const FILE: PreviewFile = { blob: new Blob(['%PDF']), fileName: 'Schreiben-12345.pdf' };

/** Fetches the file. */
const load = vi.fn<PreviewRequest['load']>();

/** Describes a failed fetch. */
const describeProblem = vi.fn<PreviewRequest['describeProblem']>();

/** The opened document. */
let file: TestDocument;

/** What the button opens. */
const REQUEST: PreviewRequest = {
  title: 'Kündigungsschreiben',
  details: ['Mandat 12345'],
  origin: 'FOREIGN',
  load,
  describeProblem,
};

/**
 * A page with a button for the preview.
 *
 * @returns the page
 */
function Page(): React.JSX.Element {
  const preview = useDocumentPreview();
  return (
    <main>
      <h1>Mandat</h1>
      <button
        type="button"
        onClick={() => {
          preview.open(REQUEST);
        }}
      >
        Ansehen
      </button>
      {preview.dialog}
    </main>
  );
}

/**
 * The button that opens the preview.
 *
 * @returns the button
 */
function trigger(): HTMLElement {
  return screen.getByText('Ansehen');
}

/** Opens the preview and waits for the document. */
async function open(): Promise<void> {
  await userEvent.click(trigger());
  await screen.findByRole('region', { name: 'Seiten' });
}

beforeEach(() => {
  stubLayout({ width: 500, wide: true });
  file = testDocument(2);
  load.mockReset().mockResolvedValue(FILE);
  describeProblem.mockReset().mockReturnValue('Zu dieser Version ist kein Dokument vorhanden.');
  vi.mocked(openPreviewDocument).mockReset().mockResolvedValue(file);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

it('ruft die Datei erst im Klick ab, nicht beim Darüberfahren und beim Fokus (FR-005)', async () => {
  render(<Page />);
  await userEvent.hover(trigger());
  await userEvent.tab();
  expect(trigger()).toHaveFocus();
  expect(load).not.toHaveBeenCalled();

  await open();

  expect(load).toHaveBeenCalledTimes(1);
});

it('ruft auch im StrictMode und bei einem Doppelklick nur einmal ab (FR-025)', async () => {
  render(
    <StrictMode>
      <Page />
    </StrictMode>,
  );

  fireEvent.click(trigger());
  fireEvent.click(trigger());
  await screen.findByRole('region', { name: 'Seiten' });

  expect(load).toHaveBeenCalledTimes(1);
  expect(openPreviewDocument).toHaveBeenCalledTimes(1);
});

it('gibt die Herkunft weiter, damit aus Schreiben kein Text gelesen wird (FR-021)', async () => {
  render(<Page />);

  await open();

  expect(openPreviewDocument).toHaveBeenCalledWith(FILE.blob, 'FOREIGN', expect.any(AbortSignal));
});

it('blättert und zoomt ohne neuen Abruf (FR-013)', async () => {
  render(<Page />);
  await open();

  await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));
  await userEvent.click(screen.getByRole('button', { name: 'Vergrößern' }));
  await userEvent.click(screen.getByRole('button', { name: 'Drehen' }));

  expect(load).toHaveBeenCalledTimes(1);
});

it('nennt den Grund wie beim Download und versucht es auf Wunsch einmal neu (FR-031)', async () => {
  const problem = new Error('404');
  load.mockRejectedValueOnce(problem);
  render(<Page />);
  await userEvent.click(trigger());

  expect(await screen.findByRole('alert')).toHaveTextContent(
    'Zu dieser Version ist kein Dokument vorhanden.',
  );
  expect(describeProblem).toHaveBeenCalledWith(problem);

  await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));
  await screen.findByRole('region', { name: 'Seiten' });
  expect(load).toHaveBeenCalledTimes(2);
});

it.each([
  [new PreviewError('LIBRARY'), 'Die Vorschau ist in diesem Browser nicht möglich.'],
  [new PreviewError('FILE'), 'Die Datei lässt sich nicht anzeigen.'],
  [new Error('Erika Mustermann'), 'Die Datei lässt sich nicht anzeigen.'],
])('bietet bei „%s“ das Herunterladen an', async (error, text) => {
  vi.mocked(openPreviewDocument).mockRejectedValue(error);
  render(<Page />);

  await userEvent.click(trigger());

  const notice = await screen.findByRole('alert');
  expect(notice).toHaveTextContent(text);
  expect(notice).not.toHaveTextContent('Erika');
  expect(screen.getByRole('button', { name: 'Herunterladen' })).toBeVisible();
});

it('schließt das Dokument, wenn sich eine Seite nicht zeichnen lässt (FR-023)', async () => {
  file.draw.mockRejectedValue(new PreviewError('FILE'));
  render(<Page />);

  await userEvent.click(trigger());

  expect(await screen.findByRole('alert')).toHaveTextContent(
    'Die Datei lässt sich nicht anzeigen.',
  );
  expect(file.close).toHaveBeenCalled();
});

it('verwirft mit dem Schließen alles und gibt den Fokus zurück (FR-026)', async () => {
  render(<Page />);
  await open();

  await userEvent.click(screen.getByRole('button', { name: 'Schließen' }));

  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  expect(file.close).toHaveBeenCalled();
  expect(trigger()).toHaveFocus();
});

it('ruft nach dem Schließen beim nächsten Öffnen neu ab (FR-025)', async () => {
  render(<Page />);
  await open();
  await userEvent.click(screen.getByRole('button', { name: 'Schließen' }));

  await open();

  expect(load).toHaveBeenCalledTimes(2);
});

it('verwirft eine Datei, die erst nach dem Schließen kommt (FR-026)', async () => {
  let deliver: ((loaded: PreviewFile) => void) | undefined;
  load.mockReturnValue(
    new Promise((resolve) => {
      deliver = resolve;
    }),
  );
  render(<Page />);
  await userEvent.click(trigger());
  await userEvent.keyboard('{Escape}');

  await act(async () => {
    deliver?.(FILE);
    await Promise.resolve();
  });

  expect(openPreviewDocument).not.toHaveBeenCalled();
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
});

it('verwirft ein Dokument, das erst nach dem Schließen offen ist (FR-026)', async () => {
  let finish: ((opened: TestDocument) => void) | undefined;
  vi.mocked(openPreviewDocument).mockReturnValue(
    new Promise((resolve) => {
      finish = resolve;
    }),
  );
  render(<Page />);
  await userEvent.click(trigger());
  await waitFor(() => {
    expect(openPreviewDocument).toHaveBeenCalled();
  });
  await userEvent.keyboard('{Escape}');
  expect(vi.mocked(openPreviewDocument).mock.calls[0]?.[2].aborted).toBe(true);

  finish?.(file);

  await waitFor(() => {
    expect(file.close).toHaveBeenCalled();
  });
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
});

it('ist beim Verlassen der Seite schon weg, damit „Zurück“ nichts zeigt (FR-026)', async () => {
  render(<Page />);
  await open();

  // Without act: the browser keeps the page as it is right after the event.
  window.dispatchEvent(new Event('pagehide'));

  expect(document.querySelector('[role=dialog]')).toBeNull();
  expect(file.close).toHaveBeenCalled();
});

it('verwirft alles, wenn die Seite in VERA wechselt', async () => {
  const { unmount } = render(<Page />);
  await open();

  unmount();

  expect(file.close).toHaveBeenCalled();
});

it('legt nichts in Adresse, Verlauf oder Speicher des Browsers ab (FR-026, FR-027)', async () => {
  const [address, entries] = [window.location.href, window.history.length];
  render(<Page />);

  await open();
  await userEvent.click(screen.getByRole('button', { name: 'Nächste Seite' }));

  expect(window.location.href).toBe(address);
  expect(window.history.length).toBe(entries);
  expect(localStorage).toHaveLength(0);
  expect(sessionStorage).toHaveLength(0);
});

describe('erst abrufen, dann öffnen (032 US5)', () => {
  /** Receives a failed fetch. */
  const onFailure = vi.fn<(error: unknown) => void>();

  /**
   * A page whose preview opens only with a loaded file.
   *
   * @returns the page
   */
  function LoadedPage(): React.JSX.Element {
    const preview = useDocumentPreview();
    return (
      <main>
        <button
          type="button"
          onClick={() => {
            preview.openLoaded(REQUEST).catch(onFailure);
          }}
        >
          Ansehen
        </button>
        {preview.dialog}
      </main>
    );
  }

  /**
   * A fetch that ends when the test wants it.
   *
   * @returns the fetch and the functions that end it
   */
  function pendingFile(): {
    promise: Promise<PreviewFile>;
    resolve: (file: PreviewFile) => void;
    reject: (reason: Error) => void;
  } {
    let resolve!: (file: PreviewFile) => void;
    let reject!: (reason: Error) => void;
    const promise = new Promise<PreviewFile>((onResolve, onReject) => {
      resolve = onResolve;
      reject = onReject;
    });
    return { promise, resolve, reject };
  }

  beforeEach(() => {
    onFailure.mockReset();
  });

  it('zeigt den Dialog erst mit der Datei und ruft sie nur einmal ab', async () => {
    const answer = pendingFile();
    load.mockReturnValue(answer.promise);
    render(<LoadedPage />);

    fireEvent.click(trigger());
    fireEvent.click(trigger());
    expect(screen.queryByRole('dialog')).toBeNull();
    await act(async () => {
      answer.resolve(FILE);
      await answer.promise;
    });

    expect(await screen.findByRole('region', { name: 'Seiten' })).toBeVisible();
    expect(load).toHaveBeenCalledTimes(1);
    expect(openPreviewDocument).toHaveBeenCalledWith(FILE.blob, 'FOREIGN', expect.any(AbortSignal));
  });

  it('gibt einen Fehler weiter, ohne Dialog, und lässt einen neuen Versuch zu', async () => {
    const problem = new Error('422');
    load.mockRejectedValueOnce(problem);
    render(<LoadedPage />);

    await userEvent.click(trigger());
    await waitFor(() => {
      expect(onFailure).toHaveBeenCalledExactlyOnceWith(problem);
    });
    expect(screen.queryByRole('dialog')).toBeNull();

    await open();
    expect(load).toHaveBeenCalledTimes(2);
  });

  it('öffnet nichts mehr, wenn die Seite vorher wechselt (FR-026)', async () => {
    const answer = pendingFile();
    load.mockReturnValue(answer.promise);
    const { unmount } = render(<LoadedPage />);
    fireEvent.click(trigger());

    unmount();
    await act(async () => {
      answer.resolve(FILE);
      await answer.promise;
    });

    expect(openPreviewDocument).not.toHaveBeenCalled();
  });

  it('meldet keinen Fehler mehr, wenn die Seite vorher wechselt (FR-026)', async () => {
    const answer = pendingFile();
    load.mockReturnValue(answer.promise);
    const { unmount } = render(<LoadedPage />);
    fireEvent.click(trigger());

    unmount();
    await act(async () => {
      answer.reject(new Error('Abbruch'));
      await answer.promise.catch(() => undefined);
    });

    expect(onFailure).not.toHaveBeenCalled();
  });
});
