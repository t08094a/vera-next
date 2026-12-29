/**
 * Fetches the documents of a version, by profile or one alone, and prints or saves them (036 FR-010,
 * FR-021; 041 FR-023).
 */
import { ApiProblem, apiDownload } from '../../shared/api/client';
import { openPreviewDocument, PreviewError } from '../../shared/preview/previewDocument';
import { PrintError, printDocument } from '../../shared/preview/printDocument';
import { PREVIEW_PROBLEMS, PRINT_PROBLEMS } from '../../shared/preview/problemTexts';
import { saveFile } from '../../shared/ui/saveFile';
import {
  DOCUMENT_NAMES,
  type OutputDocument,
  type OutputKind,
} from '../settings/outputProfilesApi';
import { documentFileName, documentProblemText } from './documentFile';
import { outputPath, singleOutputPath } from './versionsApi';

/** The version whose document is printed or saved. */
export interface OutputTarget {
  /** The mandate. */
  readonly mandateId: string;
  /** The mandate number, for the dialog and the file name. */
  readonly mandateNumber: number;
  /** The version. */
  readonly number: number;
}

/** What is put together: a profile or one document alone (041 FR-023). */
export type OutputChoice = { readonly profileId: string } | { readonly document: OutputDocument };

/** What is to be produced. */
export interface OutputJob {
  /** For printing or as PDF. */
  readonly kind: OutputKind;
  /** The chosen profile or document. */
  readonly choice: OutputChoice;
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
  const { kind, choice, signal } = job;
  const file = await apiDownload(
    'document' in choice
      ? singleOutputPath(mandateId, number, choice.document)
      : outputPath(mandateId, number, kind, choice.profileId),
  );
  if (signal.aborted) {
    return;
  }
  if (kind === 'PDF') {
    const name = 'document' in choice ? DOCUMENT_NAMES[choice.document] : undefined;
    saveFile(file.blob, file.fileName ?? documentFileName(mandateNumber, number, name));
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

/** Why an annex is missing (041 contracts/ui.md). */
const ANNEX_PROBLEMS: Readonly<Record<string, string>> = {
  ANNEX_TEXT_MISSING:
    'Für eine gewählte Anlage ist noch kein Text hinterlegt. Bitte wenden Sie sich an die Administration.',
  CREDITOR_MISSING:
    'Für das SEPA-Lastschriftmandat fehlen die Angaben zum Zahlungsempfänger. Bitte wenden Sie sich an die Administration.',
  NO_DIRECT_DEBIT: 'Für dieses Mandat liegt keine Einzugsermächtigung vor.',
};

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
  const annexProblem = error instanceof ApiProblem ? ANNEX_PROBLEMS[error.code] : undefined;
  if (annexProblem !== undefined) {
    return annexProblem;
  }
  if (error instanceof PrintError) {
    return PRINT_PROBLEMS[error.problem];
  }
  if (error instanceof PreviewError) {
    return PREVIEW_PROBLEMS[error.problem];
  }
  return documentProblemText(error);
}
