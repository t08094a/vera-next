/**
 * Requests and messages of the signed documents of a mandate (044 FR-001 to FR-021,
 * contracts/api.md, contracts/ui.md). The original file name never leaves the browser.
 */
import {
  ApiProblem,
  apiDownload,
  apiMultipart,
  apiRequest,
  type DownloadedFile,
} from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { formatDate } from '../../shared/format/date';
import { scanMessages } from './lettersApi';
import { problemText } from './terminationApi';

/** A stored document without its content. */
export type SignedDocument = components['schemas']['SignedDocument'];

/** The documents of a mandate with what is possible. */
export type SignedDocumentList = components['schemas']['SignedDocumentList'];

/** Kind of a document. */
export type SignedDocumentKind = components['schemas']['SignedDocumentKind'];

/** A closed version a document can belong to. */
export type ClosedVersion = SignedDocumentList['versions'][number];

/** Names of the kinds, in the order of the choice. */
export const DOCUMENT_KINDS: Readonly<Record<SignedDocumentKind, string>> = {
  CERTIFICATE: 'Versicherungsschein',
  SEPA_MANDATE: 'SEPA-Lastschriftmandat',
  RECEIPT: 'Empfangsbestätigung',
  CONSULTATION_RECORD: 'Beratungsprotokoll',
  OTHER: 'Sonstiges',
};

/** Longest label in characters. */
export const MAX_LABEL = 100;

/** Message without a closed version. */
const NO_VERSION = 'Bitte eine abgeschlossene Version wählen.';

/** Messages of refused changes. */
const MESSAGES: Readonly<Record<string, string>> = {
  ...scanMessages('file', 'das Dokument'),
  'label:REQUIRED': 'Bitte eine Bezeichnung angeben.',
  'label:LENGTH': 'Die Bezeichnung darf höchstens 100 Zeichen haben.',
  'label:INVALID_CHARACTERS': 'Die Bezeichnung enthält unzulässige Zeichen.',
  'versionNumber:REQUIRED': NO_VERSION,
  'versionNumber:UNKNOWN': NO_VERSION,
  'confirmed:REQUIRED':
    'Das Mandat wurde inzwischen archiviert. Bitte den Hinweis zum Entfernen lesen und erneut speichern.',
  ARCHIVED: 'An diesem archivierten Mandat ist das nicht mehr möglich.',
  DOCUMENT_LIMIT: 'An diesem Mandat sind bereits 200 Dokumente oder zusammen 200 MB abgelegt.',
  NOT_FOUND: 'Dieses Dokument ist nicht mehr vorhanden.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits 100 Dokumente abgelegt oder entfernt. Weitere sind ab morgen möglich.',
};

/** Reading counts against the reads of ten minutes, not against the changes of a day. */
const READ_MESSAGES: Readonly<Record<string, string>> = {
  NOT_FOUND: 'Dieses Dokument ist nicht mehr vorhanden.',
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
};

/**
 * Describes why storing or removing failed.
 *
 * @param error the error
 * @returns the German message
 */
export function documentProblemText(error: unknown): string {
  return problemText(error, MESSAGES);
}

/**
 * Describes why a document could not be fetched, for the preview and the download.
 *
 * @param error the error
 * @returns the German message
 */
export function documentReadProblemText(error: unknown): string {
  const message = error instanceof ApiProblem ? READ_MESSAGES[error.code] : undefined;
  return message ?? 'Das Dokument konnte nicht geladen werden. Bitte später erneut versuchen.';
}

/**
 * Names a document: the label of another document, otherwise its kind, with the version.
 *
 * @param document the document
 * @returns for example „Versicherungsschein, Version 2“
 */
export function documentName(document: SignedDocument): string {
  const { versionNumber } = document;
  const name = documentTitle(document);
  return versionNumber === null || versionNumber === undefined
    ? name
    : `${name}, Version ${String(versionNumber)}`;
}

/**
 * Names a document without its version.
 *
 * @param document the document
 * @returns the label of another document, otherwise the kind
 */
export function documentTitle(document: SignedDocument): string {
  return document.label ?? DOCUMENT_KINDS[document.kind];
}

/**
 * Names a closed version in the choice.
 *
 * @param version the version
 * @returns for example „Version 2, gültig ab 01.01.2027“, a lifted one with „(aufgehoben)“
 */
export function versionName(version: ClosedVersion): string {
  return `Version ${String(version.number)}, gültig ab ${formatDate(version.validFrom)}${version.lifted ? ' (aufgehoben)' : ''}`;
}

/**
 * Address of the documents of a mandate.
 *
 * @param mandateId the mandate
 * @returns the path on the own origin
 */
function documentsPath(mandateId: string): string {
  return `/api/mandates/${encodeURIComponent(mandateId)}/documents`;
}

/**
 * Lists the documents of a mandate; every call stands in the log as a reading access.
 *
 * @param mandateId the mandate
 * @returns the documents
 */
export function listDocuments(mandateId: string): Promise<SignedDocumentList> {
  return apiRequest<SignedDocumentList>('GET', documentsPath(mandateId));
}

/** What is entered for a document. */
export interface DocumentDetails {
  /** The kind. */
  readonly kind: SignedDocumentKind;
  /** The closed version it belongs to, or null. */
  readonly versionNumber: number | null;
  /** The label, only for another document. */
  readonly label: string | null;
  /** Whether the consequences at an archived mandate were named (FR-021). */
  readonly confirmed: boolean;
}

/**
 * Stores a document.
 *
 * @param mandateId the mandate
 * @param details what belongs to the document
 * @param content the checked file
 * @returns the stored document
 */
export function storeDocument(
  mandateId: string,
  details: DocumentDetails,
  content: Blob,
): Promise<SignedDocument> {
  const form = new FormData();
  // A neutral name: the original one can name a person (FR-008).
  form.append('file', content, 'dokument');
  const input: components['schemas']['SignedDocumentInput'] = details;
  form.append('details', new Blob([JSON.stringify(input)], { type: 'application/json' }));
  return apiMultipart<SignedDocument>(documentsPath(mandateId), form);
}

/**
 * Removes a document.
 *
 * @param mandateId the mandate
 * @param documentId the document
 */
export async function removeDocument(mandateId: string, documentId: string): Promise<void> {
  await apiRequest('DELETE', `${documentsPath(mandateId)}/${encodeURIComponent(documentId)}`);
}

/**
 * Downloads a document.
 *
 * @param mandateId the mandate
 * @param documentId the document
 * @returns the file
 */
export function downloadDocument(mandateId: string, documentId: string): Promise<DownloadedFile> {
  return apiDownload(`${documentsPath(mandateId)}/${encodeURIComponent(documentId)}`);
}
