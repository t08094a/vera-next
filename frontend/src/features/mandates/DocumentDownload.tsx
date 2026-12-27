/**
 * Preview and download of the PDF stored at closing a version (021 FR-013, FR-015; 032 FR-002). For the
 * download the file is fetched first, so that a damaged or missing document is reported instead of a
 * broken download.
 */
import { useState } from 'react';
import { ApiProblem, apiDownload } from '../../shared/api/client';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { saveFile } from '../../shared/ui/saveFile';
import { documentPath } from './versionsApi';

/** Status code of a missing document. */
const NOT_FOUND = 404;

/** Text of the button that opens the preview. */
const VIEW = 'Versicherungsschein ansehen';

/**
 * Describes why the document could not be fetched, for the preview and the download (032 FR-031).
 *
 * @param error the error
 * @returns the German message
 */
function documentProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    if (error.code === 'DOCUMENT_DAMAGED') {
      return 'Dokument beschädigt, bitte Administrator informieren.';
    }
    if (error.code === 'USAGE_LIMIT_EXCEEDED') {
      return 'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.';
    }
    if (error.status === NOT_FOUND) {
      return 'Zu dieser Version ist kein Dokument vorhanden.';
    }
  }
  return 'Das Dokument konnte nicht geladen werden. Bitte später erneut versuchen.';
}

/** Properties of {@link DocumentDownload}. */
interface DocumentDownloadProps {
  /** The mandate. */
  readonly mandateId: string;
  /** The mandate number, for the heading of the preview and the file name. */
  readonly mandateNumber: number;
  /** The version. */
  readonly number: number;
  /** Text of the button for the download. */
  readonly label: string;
  /** Whether the buttons name the version for screen readers, where several versions are listed. */
  readonly nameVersion?: boolean;
}

/**
 * Buttons that show and download the document of a closed version.
 *
 * @param props the properties
 * @returns the buttons with the preview and a possible error of the download
 */
export function DocumentDownload(props: DocumentDownloadProps): React.JSX.Element {
  const { mandateId, mandateNumber, number, label, nameVersion = false } = props;
  const preview = useDocumentPreview();
  const [problem, setProblem] = useState<string>();
  const [busy, setBusy] = useState(false);

  /**
   * Fetches the document; every call stands in the log as a reading access (032 FR-025).
   *
   * @returns the document with the name for saving
   */
  async function load(): Promise<PreviewFile> {
    const file = await apiDownload(documentPath(mandateId, number));
    const fallback = `Versicherungsschein-${String(mandateNumber)}-V${String(number)}.pdf`;
    return { blob: file.blob, fileName: file.fileName ?? fallback };
  }

  /** Shows the document above the page. */
  function view(): void {
    preview.open({
      title: 'Versicherungsschein',
      details: [`Mandat ${String(mandateNumber)}`, `Version ${String(number)}`],
      origin: 'VERA',
      load,
      describeProblem: documentProblemText,
    });
  }

  /** Downloads the document and saves it, or shows why not. */
  async function download(): Promise<void> {
    setProblem(undefined);
    setBusy(true);
    try {
      const file = await load();
      saveFile(file.blob, file.fileName);
    } catch (error: unknown) {
      setProblem(documentProblemText(error));
    } finally {
      setBusy(false);
    }
  }

  /**
   * Names a button for screen readers; its visible text is the beginning.
   *
   * @param text the visible text
   * @returns the name, or nothing if the text is enough
   */
  function nameOf(text: string): string | undefined {
    return nameVersion ? `${text}, Version ${String(number)}` : undefined;
  }

  return (
    <>
      <button type="button" className="print-hidden" onClick={view} aria-label={nameOf(VIEW)}>
        {VIEW}
      </button>{' '}
      <button
        type="button"
        onClick={() => void download()}
        disabled={busy}
        aria-label={nameOf(label)}
      >
        {label}
      </button>
      {problem !== undefined && <span role="alert"> {problem}</span>}
      {preview.dialog}
    </>
  );
}
