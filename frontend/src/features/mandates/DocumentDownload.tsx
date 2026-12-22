/**
 * Download of the PDF stored at closing a version (021 FR-013, FR-015): the file is fetched first,
 * so that a damaged or missing document is reported instead of a broken download.
 */
import { useState } from 'react';
import { ApiProblem, apiDownload } from '../../shared/api/client';
import { saveFile } from '../../shared/ui/saveFile';
import { documentPath } from './versionsApi';

/** Status code of a missing document. */
const NOT_FOUND = 404;

/**
 * Describes why the download failed.
 *
 * @param error the error
 * @returns the German message
 */
function downloadProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    if (error.code === 'DOCUMENT_DAMAGED') {
      return 'Dokument beschädigt, bitte Administrator informieren.';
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
  /** The mandate number, for the file name. */
  readonly mandateNumber?: number;
  /** The version. */
  readonly number: number;
  /** Text of the button. */
  readonly label: string;
}

/**
 * Button that downloads the document of a closed version.
 *
 * @param props the properties
 * @returns the button with a possible error
 */
export function DocumentDownload(props: DocumentDownloadProps): React.JSX.Element {
  const { mandateId, mandateNumber, number, label } = props;
  const [problem, setProblem] = useState<string>();
  const [busy, setBusy] = useState(false);

  /** Downloads the document and saves it, or shows why not. */
  async function download(): Promise<void> {
    setProblem(undefined);
    setBusy(true);
    try {
      const file = await apiDownload(documentPath(mandateId, number));
      const fallback = `Versicherungsschein-${String(mandateNumber ?? '')}-V${String(number)}.pdf`;
      saveFile(file.blob, file.fileName ?? fallback);
    } catch (error: unknown) {
      setProblem(downloadProblemText(error));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <button type="button" onClick={() => void download()} disabled={busy}>
        {label}
      </button>
      {problem !== undefined && <span role="alert"> {problem}</span>}
    </>
  );
}
