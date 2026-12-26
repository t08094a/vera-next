/**
 * Requests of terminations, exclusions and revocations (contracts/openapi.yaml; FR-027, FR-064,
 * FR-069, FR-072; 027 FR-024) and the German texts of their answers.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { Mandate } from './mandateFormValues';
import type { TerminationKind } from './mandateStatus';
import { RESTORE_PROBLEMS } from './restoreProblem';

/** Answer of the preview. */
export type TerminationPreview = components['schemas']['TerminationPreview'];

/** Dates of a termination: receipt for terminations, day of the notice for exclusions. */
export interface TerminationDates {
  readonly receivedOn?: string;
  readonly endsOn?: string;
}

/** A termination as the person confirmed it. */
export interface ConfirmedTermination extends TerminationDates {
  /** Whether the person was warned that the mandate is archived at once. */
  readonly archivesImmediately: boolean;
}

/** Messages of field errors and conflicts. */
const MESSAGES: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  'receivedOn:DATE_RANGE':
    'Das Eingangsdatum darf nicht in der Zukunft und nicht vor dem 1.1. des Vorjahres liegen.',
  'receivedOn:BEFORE_TERMINATION':
    'Das Eingangsdatum darf nicht vor dem Eingang der Kündigung liegen.',
  'receivedOn:REQUIRED': 'Bitte das Eingangsdatum angeben.',
  'endsOn:DATE_RANGE':
    'Der Tag des Ausschlusses darf nicht in der Zukunft und nicht vor dem 1.1. des Vorjahres liegen.',
  'endsOn:REQUIRED': 'Bitte den Tag angeben, zu dem der Ausschluss laut Bescheid wirksam wird.',
  'kind:DEATH_ONLY_FROM_OCTOBER':
    'Eine außerordentliche Kündigung wegen Todesfalls ist erst bei Eingang ab dem 1.10. möglich. Bitte als reguläre Kündigung erfassen.',
  STALE_VERSION: 'Das Mandat wurde inzwischen geändert. Bitte die Seite neu laden.',
  ARCHIVED: 'Das Mandat ist archiviert und kann nicht mehr geändert werden.',
  ALREADY_TERMINATED: 'Das Mandat ist bereits gekündigt.',
  NOT_TERMINATED: 'Das Mandat ist nicht gekündigt.',
  NOT_REVOKED: 'Es gibt keine Rücknahme, die sich aufheben lässt.',
  WOULD_ARCHIVE:
    'Das Vertragsende liegt inzwischen in einem früheren Jahr. Das Mandat würde sofort und endgültig archiviert. Es wurde nichts geändert. Bitte die Seite neu laden und erneut bestätigen.',
  NO_DIRECT_DEBIT: 'Für dieses Mandat gibt es keine Einzugsermächtigung mehr.',
  TERMINATED: 'Ein gekündigtes Mandat kann nicht gelöscht werden.',
  DELETION_PERIOD_EXPIRED: 'Die Frist für die Löschung als Fehlanlage ist abgelaufen.',
  OBJECTION_NOT_POSSIBLE: 'Ein Widerspruch ist für dieses Mandat nicht mehr möglich.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits 20 Änderungen gespeichert. Weitere Änderungen sind ab morgen möglich.',
};

/**
 * Describes why a request failed.
 *
 * @param error the error
 * @param special messages of the request that go before the common ones
 * @returns the German message
 */
export function problemText(
  error: unknown,
  special: Readonly<Record<string, string>> = {},
): string {
  if (error instanceof ApiProblem) {
    const field = error.fieldErrors[0];
    const key = field === undefined ? error.code : `${field.field}:${field.code}`;
    const message = special[key] ?? MESSAGES[key];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Angabe konnte nicht verarbeitet werden. Bitte die Eingabe prüfen.';
}

/** A revocation may be older than a termination could be, so its date has an own message. */
const REVOCATION_MESSAGES: Readonly<Record<string, string>> = {
  'receivedOn:DATE_RANGE': 'Das Eingangsdatum darf nicht in der Zukunft liegen.',
};

/**
 * Describes why a revocation failed (030 contracts/ui.md: Meldungen).
 *
 * @param error the error
 * @returns the German message
 */
export function revocationProblemText(error: unknown): string {
  return problemText(error, REVOCATION_MESSAGES);
}

/** The termination dialog loads the preview again by itself, so nobody needs to reload the page. */
const TERMINATION_MESSAGES: Readonly<Record<string, string>> = {
  WOULD_ARCHIVE:
    'Das Vertragsende liegt inzwischen in einem früheren Jahr. Es wurde nichts geändert. Bitte die Warnung lesen und erneut bestätigen.',
};

/**
 * Describes why a termination failed.
 *
 * @param error the error
 * @returns the German message
 */
export function terminationProblemText(error: unknown): string {
  return problemText(error, TERMINATION_MESSAGES);
}

/**
 * Tells whether the server refused to archive the mandate, because the person was not warned: the
 * turn of the year lay between the preview and the confirmation.
 *
 * @param error the error
 * @returns true if a new preview with the warning is needed
 */
export function wouldArchive(error: unknown): boolean {
  return error instanceof ApiProblem && error.code === 'WOULD_ARCHIVE';
}

/**
 * Asks the server for end of contract and immediate archiving; changes nothing.
 *
 * @param mandate the mandate
 * @param kind the kind
 * @param dates the dates
 * @returns the preview
 */
export function previewTermination(
  mandate: Mandate,
  kind: TerminationKind,
  dates: TerminationDates,
): Promise<TerminationPreview> {
  return apiRequest<TerminationPreview>(
    'POST',
    `/api/mandates/${encodeURIComponent(mandate.id)}/termination/preview`,
    { kind, ...dates },
  );
}

/**
 * Records a termination or exclusion with the explicit confirmation (FR-072). The server refuses to
 * archive the mandate without the warning.
 *
 * @param mandate the mandate
 * @param kind the kind
 * @param confirmed the dates and whether the person was warned of the immediate archiving
 * @returns the mandate after the termination
 */
export function terminate(
  mandate: Mandate,
  kind: TerminationKind,
  confirmed: ConfirmedTermination,
): Promise<Mandate> {
  return apiRequest<Mandate>(
    'POST',
    `/api/mandates/${encodeURIComponent(mandate.id)}/termination`,
    {
      version: mandate.version,
      confirmed: true,
      kind,
      ...confirmed,
    },
  );
}

/**
 * Revokes a termination (FR-064; 030 FR-001).
 *
 * @param mandate the mandate
 * @param receivedOn the receipt of the revocation as ISO date
 * @returns the mandate without termination
 */
export function revokeTermination(mandate: Mandate, receivedOn: string): Promise<Mandate> {
  return apiRequest<Mandate>(
    'POST',
    `/api/mandates/${encodeURIComponent(mandate.id)}/termination/revocation`,
    { version: mandate.version, receivedOn },
  );
}

/**
 * Removes the termination, because it was recorded by mistake, after the confirmation (030
 * FR-006).
 *
 * @param mandate the mandate
 * @returns the mandate without this termination
 */
export function removeErroneousTermination(mandate: Mandate): Promise<Mandate> {
  return apiRequest<Mandate>(
    'POST',
    `/api/mandates/${encodeURIComponent(mandate.id)}/termination/error`,
    { version: mandate.version, confirmed: true },
  );
}

/**
 * Undoes the last revocation, because it was recorded by mistake, after the confirmation (030
 * FR-008). The request says whether the person was warned of the immediate archiving; the server
 * refuses to archive without that warning.
 *
 * @param mandate the mandate
 * @returns the mandate with the termination
 */
export function undoErroneousRevocation(mandate: Mandate): Promise<Mandate> {
  return apiRequest<Mandate>(
    'POST',
    `/api/mandates/${encodeURIComponent(mandate.id)}/termination/revocation/error`,
    {
      version: mandate.version,
      confirmed: true,
      archivesImmediately: mandate.revocationUndo?.archivesImmediately === true,
    },
  );
}

/**
 * Revokes the direct debit authorisation of an archived mandate with the explicit confirmation
 * (027 FR-024).
 *
 * @param mandate the mandate
 * @returns the mandate without direct debit authorisation
 */
export function revokeDirectDebit(mandate: Mandate): Promise<Mandate> {
  return apiRequest<Mandate>(
    'POST',
    `/api/mandates/${encodeURIComponent(mandate.id)}/direct-debit/revocation`,
    { version: mandate.version, confirmed: true },
  );
}

/** ISO calendar date as the date field delivers it. */
const ISO_DATE = /^\d{4}-(\d{2})-\d{2}$/;

/**
 * Tells whether a receipt lies on or after 1 October, the first day of a termination for death.
 *
 * @param receivedOn the receipt as ISO date
 * @returns true from 1 October
 */
export function fromOctober(receivedOn: string): boolean {
  const month = ISO_DATE.exec(receivedOn)?.[1];
  return month !== undefined && Number(month) >= 10;
}

/**
 * Tells whether a text is a complete ISO date.
 *
 * @param text the text
 * @returns true if complete
 */
export function isIsoDate(text: string): boolean {
  return ISO_DATE.test(text);
}
