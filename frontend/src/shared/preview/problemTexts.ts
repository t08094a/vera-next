/**
 * Why a document is neither shown nor printed, in the preview and when printing by profile (032
 * contracts/ui.md „Meldungen“, 036 contracts/ui.md „Meldungen im Dialog“). Nothing from the file
 * stands in them (FR-027).
 */
import type { PreviewProblem } from './previewDocument';
import type { PrintProblem } from './printDocument';

/** Reasons why VERA does not print. */
export const PRINT_PROBLEMS: Readonly<Record<PrintProblem, string>> = {
  INCOMPLETE:
    'Mindestens eine Seite lässt sich nicht vollständig darstellen. Bitte die Datei herunterladen und dort drucken.',
  NO_PRINTING:
    'Dieser Browser kann hier nicht drucken. Bitte die Datei herunterladen und dort drucken.',
};

/** Reasons why there is no preview. */
export const PREVIEW_PROBLEMS: Readonly<Record<PreviewProblem, string>> = {
  LIBRARY: 'Die Vorschau ist in diesem Browser nicht möglich. Bitte die Datei herunterladen.',
  FILE: 'Die Datei lässt sich nicht anzeigen. Bitte herunterladen.',
};
