/**
 * Preview, print and download of the PDF stored at closing a version (021 FR-013, FR-015; 032 FR-002).
 * Print and download ask for a profile first (036 FR-020).
 */
import { apiDownload } from '../../shared/api/client';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { documentFileName, documentProblemText } from './documentFile';
import { useOutput } from './useOutput';
import { documentPath } from './versionsApi';

/** Text of the button that opens the preview. */
const VIEW = 'Versicherungsschein ansehen';

/** Text of the button that asks how to print. */
const PRINT = 'Drucken …';

/** Properties of {@link DocumentDownload}. */
interface DocumentDownloadProps {
  /** The mandate. */
  readonly mandateId: string;
  /** The mandate number, for the headings of the dialogs and the file name. */
  readonly mandateNumber: number;
  /** The version. */
  readonly number: number;
  /** Text of the button for the download. */
  readonly label: string;
  /** Whether the buttons name the version for screen readers, where several versions are listed. */
  readonly nameVersion?: boolean;
}

/**
 * Buttons that show, print and download the document of a closed version.
 *
 * @param props the properties
 * @returns the buttons with their dialogs
 */
export function DocumentDownload(props: DocumentDownloadProps): React.JSX.Element {
  const { mandateId, mandateNumber, number, label, nameVersion = false } = props;
  const preview = useDocumentPreview();
  const output = useOutput({ mandateId, mandateNumber, number });

  /**
   * Fetches the document; every call stands in the log as a reading access (032 FR-025).
   *
   * @returns the document with the name for saving
   */
  async function load(): Promise<PreviewFile> {
    const file = await apiDownload(documentPath(mandateId, number));
    return { blob: file.blob, fileName: file.fileName ?? documentFileName(mandateNumber, number) };
  }

  /** Asks for the profile and prints. */
  function print(): void {
    output.open('PRINT');
  }

  /** Asks for the profile and downloads. */
  function download(): void {
    output.open('PDF');
  }

  /** Shows the document above the page. */
  function view(): void {
    preview.open({
      title: 'Versicherungsschein',
      details: [`Mandat ${String(mandateNumber)}`, `Version ${String(number)}`],
      origin: 'VERA',
      load,
      own: { onPrint: print, onDownload: download },
      describeProblem: documentProblemText,
    });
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
      <button type="button" className="print-hidden" onClick={print} aria-label={nameOf(PRINT)}>
        {PRINT}
      </button>{' '}
      <button type="button" onClick={download} aria-label={nameOf(label)}>
        {label}
      </button>
      {preview.dialog}
      {output.dialog}
    </>
  );
}
