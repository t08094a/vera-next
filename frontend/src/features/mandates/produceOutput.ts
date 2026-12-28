/** Fetches the document of a version by profile and prints or saves it (036 FR-010, FR-021). */
import { ApiProblem, apiDownload } from '../../shared/api/client';
import { openPreviewDocument, PreviewError } from '../../shared/preview/previewDocument';
import { PrintError, printDocument } from '../../shared/preview/printDocument';
import { PREVIEW_PROBLEMS, PRINT_PROBLEMS } from '../../shared/preview/problemTexts';
import { saveFile } from '../../shared/ui/saveFile';
import type { OutputKind } from '../settings/outputProfilesApi';
import { documentFileName, documentProblemText } from './documentFile';
import { outputPath } from './versionsApi';

/** The version whose document is printed or saved. */
export interface OutputTarget {
  /** The mandate. */
  readonly mandateId: string;
  /** The mandate number, for the dialog and the file name. */
  readonly mandateNumber: number;
  /** The version. */
  readonly number: number;
}

/** What is to be produced. */
export interface OutputJob {
  /** For printing or as PDF. */
  readonly kind: OutputKind;
  /** The chosen profile. */
  readonly profileId: string;
  /** Ends the work. */
  readonly signal: AbortSignal;
  /** Receives which page is prepared for printing. */
  readonly onProgress: (page: number, pageCount: number) => void;
}

/**
 * Prints or saves the document; does nothing more once it is cancelled.
 *
 * @param target the version
 * @param job what is to be produced
 * @throws {unknown} the reason, for {@link outputProblemText}
 */
export async function produceOutput(target: OutputTarget, job: OutputJob): Promise<void> {
  const { mandateId, mandateNumber, number } = target;
  const { kind, profileId, signal } = job;
  const file = await apiDownload(outputPath(mandateId, number, kind, profileId));
  if (signal.aborted) {
    return;
  }
  if (kind === 'PDF') {
    saveFile(file.blob, file.fileName ?? documentFileName(mandateNumber, number));
  } else {
    await print(file.blob, job);
  }
}

/**
 * Prints a fetched document.
 *
 * @param blob the document
 * @param job how it is printed
 */
async function print(blob: Blob, job: OutputJob): Promise<void> {
  const { signal, onProgress } = job;
  const document = await openPreviewDocument(blob, 'VERA', signal);
  try {
    if (!signal.aborted) {
      await printDocument(document, {
        origin: 'VERA',
        signal,
        /** @inheritdoc */
        onProgress: (page) => {
          onProgress(page, document.pageCount);
        },
      });
    }
  } finally {
    document.close();
  }
}

/**
 * Tells whether the chosen profile was deleted meanwhile.
 *
 * @param error the reason
 * @returns whether the choice must be loaded again
 */
export function isProfileGone(error: unknown): boolean {
  return error instanceof ApiProblem && error.code === 'PROFILE_NOT_AVAILABLE';
}

/**
 * Describes why nothing was printed or saved (036 contracts/ui.md „Meldungen im Dialog“).
 *
 * @param error the reason
 * @returns the German message
 */
export function outputProblemText(error: unknown): string {
  if (isProfileGone(error)) {
    return 'Dieses Profil gibt es nicht mehr. Bitte ein anderes wählen.';
  }
  if (error instanceof PrintError) {
    return PRINT_PROBLEMS[error.problem];
  }
  if (error instanceof PreviewError) {
    return PREVIEW_PROBLEMS[error.problem];
  }
  return documentProblemText(error);
}
