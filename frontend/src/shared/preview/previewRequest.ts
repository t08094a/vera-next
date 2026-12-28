/**
 * What the preview shows and in which state it is (032 data-model.md „PreviewRequest“ and
 * „PreviewState“). Everything lives in the memory of the open page only (FR-026).
 */
import type { PreviewDocument, PreviewOrigin, PreviewProblem } from './previewDocument';

/** A loaded file. */
export interface PreviewFile {
  /** The unchanged content. */
  readonly blob: Blob;
  /** Name for saving, set by VERA. */
  readonly fileName: string;
}

/** What „Drucken …“ and „Herunterladen …“ of the preview do. */
export interface PreviewActions {
  /** Asks how to print. */
  readonly onPrint: () => void;
  /** Asks how to save. */
  readonly onDownload: () => void;
}

/** What a person wants to see. */
export interface PreviewRequest {
  /** Kind of the document, from VERA and never from the file; the heading (FR-004). */
  readonly title: string;
  /** Up to three short details, for example mandate number and version. */
  readonly details: readonly string[];
  /**
   * Read out in place of the text of the file, for a picture whose place knows what it shows (FR-033).
   */
  readonly description?: string;
  /** `FOREIGN` for a file from someone else: only its image is shown (FR-021). */
  readonly origin: PreviewOrigin;
  /** Fetches the file; called once for each opening and each new attempt (FR-025). */
  readonly load: () => Promise<PreviewFile>;
  /**
   * Own ways to print and save, for a document that is put together by profile first (036 FR-020).
   * Without them the preview prints and saves the loaded file.
   */
  readonly own?: PreviewActions;
  /** Describes a failed fetch as the download does (FR-031). */
  readonly describeProblem: (error: unknown) => string;
}

/** State of the open preview; the closed one has no dialog. */
export type PreviewState =
  | { readonly status: 'LOADING' }
  | { readonly status: 'FAILED'; readonly message: string }
  | {
      readonly status: 'UNSUPPORTED';
      readonly file: PreviewFile;
      readonly problem: PreviewProblem;
    }
  | {
      readonly status: 'READY';
      readonly file: PreviewFile;
      readonly document: PreviewDocument;
    };
