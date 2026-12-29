/**
 * Requests and messages of the letters of terminations and revocations (030 FR-010 to FR-015,
 * contracts/api.md, contracts/ui.md). The original file name never leaves the browser.
 */
import {
  ApiProblem,
  apiDownload,
  apiRequest,
  apiUpload,
  type DownloadedFile,
} from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { LETTER_EDGE, shrinkPhoto } from './photoResize';
import type { Mandate } from './mandateFormValues';
import { problemText } from './terminationApi';

/** Details of a stored letter. */
export type Letter = components['schemas']['Letter'];

/** Which letter of a termination is meant. */
export type LetterKind = 'termination' | 'revocation';

/** Where a letter belongs. */
export interface LetterPlace {
  /** Number of the termination in the mandate. */
  readonly number: number;
  /** Letter of the termination or of its revocation. */
  readonly kind: LetterKind;
}

/** Names of the letters. */
export const LETTER_NAMES: Readonly<Record<LetterKind, string>> = {
  termination: 'Kündigungsschreiben',
  revocation: 'Rücknahmeschreiben',
};

/** Formats the server accepts. */
export const LETTER_TYPES = ['application/pdf', 'image/jpeg', 'image/png'] as const;

/** Largest file the server accepts. */
const MAX_LETTER_BYTES = 10 * 1024 * 1024;

/** Bytes of a megabyte in the display. */
const MEGABYTE = 1024 * 1024;

/** Message of a file that is too large. */
const TOO_LARGE = 'Die Datei ist größer als 10 MB.';

/** Message of a file in another format. */
const WRONG_FORMAT = 'Bitte ein PDF, JPEG oder PNG wählen.';

/**
 * Messages of a refused scan, for letters and signed documents (044 contracts/ui.md: Meldungen).
 *
 * @param field the field the server names
 * @param thing what is scanned, for example „das Schreiben“
 * @returns the German messages by field and code
 */
export function scanMessages(field: string, thing: string): Readonly<Record<string, string>> {
  return {
    [`${field}:SIZE`]: TOO_LARGE,
    [`${field}:FORMAT`]: WRONG_FORMAT,
    [`${field}:UNREADABLE`]: 'Die Datei ist beschädigt oder lässt sich nicht lesen.',
    [`${field}:DIMENSIONS`]: 'Das Bild hat mehr als 40 Megapixel.',
    [`${field}:PAGES`]: 'Das PDF hat mehr als 20 Seiten.',
    [`${field}:PASSWORD`]:
      'Das PDF ist mit einem Passwort geschützt. Bitte ohne Schutz speichern oder neu scannen.',
    [`${field}:ACTIVE_CONTENT`]: `Das PDF enthält Skripte, Anhänge oder automatische Aktionen. Bitte ${thing} neu scannen.`,
    PAYLOAD_TOO_LARGE: TOO_LARGE,
    UNSUPPORTED_MEDIA_TYPE: WRONG_FORMAT,
  };
}

/** Messages of refused letters. */
const MESSAGES: Readonly<Record<string, string>> = {
  ...scanMessages('letter', 'das Schreiben'),
  LETTER_NOT_POSSIBLE: 'Zu diesem Vorgang lässt sich kein Schreiben ablegen.',
  NOT_FOUND: 'Dieses Schreiben ist nicht mehr hinterlegt. Bitte die Seite neu laden.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits 100 Schreiben abgelegt oder entfernt. Weitere sind ab morgen möglich.',
};

/**
 * Describes why a request for a letter failed.
 *
 * @param error the error
 * @returns the German message
 */
export function letterProblemText(error: unknown): string {
  return problemText(error, MESSAGES);
}

/** Message if the server gives no reason, for example because it could not log the access. */
const NOT_LOADED = 'Das Schreiben konnte nicht geladen werden. Bitte später erneut versuchen.';

/** Downloading counts against the reads of ten minutes, not against the stored letters of a day. */
const DOWNLOAD_MESSAGES: Readonly<Record<string, string>> = {
  ...MESSAGES,
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
};

/**
 * Describes why a letter could not be fetched, for the preview and the download (032 FR-031).
 *
 * @param error the error
 * @returns the German message
 */
export function downloadProblemText(error: unknown): string {
  const message = error instanceof ApiProblem ? DOWNLOAD_MESSAGES[error.code] : undefined;
  return message ?? NOT_LOADED;
}

/** A chosen file, ready to send or refused. */
export type PreparedLetter = { readonly content: Blob } | { readonly problem: string };

/**
 * Checks format and size of a chosen file and shrinks an image before it is sent.
 *
 * @param file the chosen file
 * @returns the content to send, or why the file cannot be taken
 */
export async function prepareLetter(file: File): Promise<PreparedLetter> {
  if (!(LETTER_TYPES as readonly string[]).includes(file.type)) {
    return { problem: WRONG_FORMAT };
  }
  const content = file.type === 'application/pdf' ? file : await shrinkPhoto(file, LETTER_EDGE);
  return content.size > MAX_LETTER_BYTES ? { problem: TOO_LARGE } : { content };
}

/**
 * Address of a letter.
 *
 * @param mandateId the mandate
 * @param place where the letter belongs
 * @returns the path on the own origin
 */
function letterPath(mandateId: string, place: LetterPlace): string {
  return `/api/mandates/${encodeURIComponent(mandateId)}/terminations/${String(place.number)}/letters/${place.kind}`;
}

/**
 * Stores or replaces a letter. For an archived mandate the caller has asked before (FR-014).
 *
 * @param mandate the mandate
 * @param place where the letter belongs
 * @param content the checked file
 * @returns the mandate with the letter
 */
export function storeLetter(mandate: Mandate, place: LetterPlace, content: Blob): Promise<Mandate> {
  const confirmed = mandate.status === 'ARCHIVED' ? '&confirmed=true' : '';
  return apiUpload<Mandate>(
    `${letterPath(mandate.id, place)}?version=${String(mandate.version)}${confirmed}`,
    content,
  );
}

/**
 * Removes a letter.
 *
 * @param mandate the mandate
 * @param place where the letter belongs
 * @returns the mandate without the letter
 */
export function removeLetter(mandate: Mandate, place: LetterPlace): Promise<Mandate> {
  return apiRequest<Mandate>(
    'DELETE',
    `${letterPath(mandate.id, place)}?version=${String(mandate.version)}`,
  );
}

/**
 * Downloads a letter.
 *
 * @param mandate the mandate
 * @param place where the letter belongs
 * @returns the file
 */
export function downloadLetter(mandate: Mandate, place: LetterPlace): Promise<DownloadedFile> {
  return apiDownload(letterPath(mandate.id, place));
}

/** Result of recording a termination or revocation together with its letter. */
export interface Recorded {
  /** The mandate as stored now. */
  readonly mandate: Mandate;
  /** Set if only the letter failed. */
  readonly problem?: string;
}

/**
 * Stores the letter of a step that has just been recorded. The step stays recorded if the letter
 * fails (FR-012).
 *
 * @param mandate the mandate after the step
 * @param place where the letter belongs
 * @param content the file, if one was chosen
 * @returns the mandate and what went wrong with the letter
 */
export async function withLetter(
  mandate: Mandate,
  place: LetterPlace,
  content: Blob | undefined,
): Promise<Recorded> {
  if (content === undefined) {
    return { mandate };
  }
  try {
    return { mandate: await storeLetter(mandate, place, content) };
  } catch (error: unknown) {
    const step = place.kind === 'termination' ? 'Die Kündigung' : 'Die Rücknahme';
    return {
      mandate,
      problem: `${step} ist erfasst. Nur das Schreiben fehlt noch: ${letterProblemText(error)} Es lässt sich nachreichen.`,
    };
  }
}

/**
 * Describes format and size of a stored letter.
 *
 * @param letter the letter
 * @returns for example „PDF, 0,4 MB“
 */
export function letterDetails(letter: Pick<Letter, 'mediaType' | 'bytes'>): string {
  const format = letter.mediaType === 'application/pdf' ? 'PDF' : 'Bild';
  const megabytes = Math.max(0.1, letter.bytes / MEGABYTE);
  const size = new Intl.NumberFormat('de-DE', {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
  }).format(megabytes);
  return `${format}, ${size} MB`;
}
