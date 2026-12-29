/**
 * Correction of the day the documents were handed over (contracts/openapi.yaml:
 * getHandoverCorrection, correctHandover; 039) with its German texts.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { formatDate } from '../../shared/format/date';
import type { Mandate } from './mandateFormValues';
import { problemText } from './terminationApi';

/** Allowed days, today and the length of the objection period, as the server sees them. */
export type HandoverCorrectionRange = components['schemas']['HandoverCorrectionRange'];

/** Most characters of the reason; the server checks it again (039 FR-003). */
const MAX_REASON = 500;

/** A date and its reason as entered. */
export interface HandoverCorrection {
  readonly date: string;
  readonly reason: string;
}

/** What is wrong with the entries, by field. */
export interface HandoverCorrectionErrors {
  readonly date?: string;
  readonly reason?: string;
}

/** Conflicts of the correction. */
const PROBLEMS: Readonly<Record<string, string>> = {
  HANDOVER_NOT_CORRECTABLE:
    'Für dieses Mandat ist kein Datum der Aushändigung gespeichert, das sich berichtigen lässt.',
  NOT_FOUND: 'Dieses Mandat gibt es nicht oder es gehört nicht zu Ihren Mandaten.',
};

/** The handover to correct: of version 1 or of a version that changed the policyholder (042 FR-010). */
export interface HandoverTarget {
  readonly versionNumber: number;
  /** The day stored so far as ISO date. */
  readonly storedOn: string;
}

/**
 * Path of both requests.
 *
 * @param mandate the mandate
 * @returns the path
 */
function path(mandate: Mandate): string {
  return `/api/mandates/${encodeURIComponent(mandate.id)}/handover/correction`;
}

/**
 * Asks the server for the allowed days; changes nothing.
 *
 * @param mandate the mandate
 * @param versionNumber the version of the handover
 * @returns the days
 */
export function getHandoverCorrection(
  mandate: Mandate,
  versionNumber: number,
): Promise<HandoverCorrectionRange> {
  return apiRequest<HandoverCorrectionRange>(
    'GET',
    `${path(mandate)}?versionNumber=${String(versionNumber)}`,
  );
}

/**
 * Corrects the date with the explicit confirmation (039 FR-004).
 *
 * @param mandate the mandate
 * @param versionNumber the version of the handover
 * @param correction the correct date and the reason
 * @returns the mandate with the correct date
 */
export function correctHandover(
  mandate: Mandate,
  versionNumber: number,
  correction: HandoverCorrection,
): Promise<Mandate> {
  return apiRequest<Mandate>('POST', path(mandate), {
    version: mandate.version,
    confirmed: true,
    versionNumber,
    documentsHandedOverOn: correction.date,
    reason: correction.reason,
  });
}

/**
 * Describes a failure that belongs to no field.
 *
 * @param error the error
 * @returns the German message
 */
export function handoverCorrectionProblem(error: unknown): string {
  return problemText(error, PROBLEMS);
}

/**
 * The message of a refused date.
 *
 * @param code the code of the server
 * @param range the allowed days
 * @returns the German message
 */
function dateMessage(code: string, range: HandoverCorrectionRange): string {
  switch (code) {
    case 'REQUIRED':
      return 'Bitte das Datum der Aushändigung eintragen.';
    case 'DATE_RANGE':
      return `Das Datum muss zwischen ${formatDate(range.earliest)} und ${formatDate(range.latest)} liegen.`;
    case 'NOT_CHANGED':
      return 'Dieses Datum ist schon gespeichert.';
    default:
      return 'Bitte ein gültiges Datum eintragen.';
  }
}

/**
 * The message of a refused reason.
 *
 * @param code the code of the server
 * @returns the German message
 */
function reasonMessage(code: string): string {
  switch (code) {
    case 'REQUIRED':
      return 'Bitte eine Begründung eintragen.';
    case 'LENGTH':
      return `Die Begründung darf höchstens ${String(MAX_REASON)} Zeichen lang sein.`;
    default:
      return 'Die Begründung enthält unzulässige Zeichen.';
  }
}

/**
 * Checks the entries before the confirmation, only as a help; the server decides.
 *
 * @param storedOn the day stored so far
 * @param correction the entries
 * @param range the allowed days
 * @returns the messages, empty if nothing is wrong
 */
export function checkHandoverCorrection(
  storedOn: string,
  correction: HandoverCorrection,
  range: HandoverCorrectionRange,
): HandoverCorrectionErrors {
  const { date } = correction;
  const reason = correction.reason.trim();
  let dateCode: string | undefined;
  if (date === '') {
    dateCode = 'REQUIRED';
  } else if (date < range.earliest || date > range.latest) {
    dateCode = 'DATE_RANGE';
  } else if (date === storedOn) {
    dateCode = 'NOT_CHANGED';
  }
  let reasonCode: string | undefined;
  if (reason === '') {
    reasonCode = 'REQUIRED';
  } else if (Array.from(reason).length > MAX_REASON) {
    reasonCode = 'LENGTH';
  }
  return messages(dateCode, reasonCode, range);
}

/**
 * The messages of both fields.
 *
 * @param dateCode the code of the date, if refused
 * @param reasonCode the code of the reason, if refused
 * @param range the allowed days
 * @returns the messages by field
 */
function messages(
  dateCode: string | undefined,
  reasonCode: string | undefined,
  range: HandoverCorrectionRange,
): HandoverCorrectionErrors {
  return {
    ...(dateCode === undefined ? {} : { date: dateMessage(dateCode, range) }),
    ...(reasonCode === undefined ? {} : { reason: reasonMessage(reasonCode) }),
  };
}

/**
 * The messages of the fields the server refused.
 *
 * @param error the error
 * @param range the allowed days
 * @returns the messages, empty if the error belongs to no field
 */
export function refusedHandoverCorrection(
  error: unknown,
  range: HandoverCorrectionRange,
): HandoverCorrectionErrors {
  const refused = error instanceof ApiProblem ? error.fieldErrors : [];
  return messages(
    refused.find(({ field }) => field === 'documentsHandedOverOn')?.code,
    refused.find(({ field }) => field === 'reason')?.code,
    range,
  );
}

/**
 * The last day of an objection.
 *
 * @param handedOver the handover as ISO date
 * @param days the length of the period
 * @returns the ISO date
 */
function lastObjectionDay(handedOver: string, days: number): string {
  const day = new Date(`${handedOver}T00:00:00Z`);
  day.setUTCDate(day.getUTCDate() + days);
  return day.toISOString().slice(0, 10);
}

/**
 * What the correction of the handover of version 1 means for an objection (039 FR-004). After a
 * change of the policyholder there is none any more (042 FR-009).
 *
 * @param mandate the mandate with the date stored so far
 * @param date the new date as ISO date
 * @param range the answer of the server with today and the length of the period
 * @returns one or two sentences
 */
export function objectionConsequence(
  mandate: Mandate,
  date: string,
  range: HandoverCorrectionRange,
): string {
  const never = 'Ein Widerspruch lässt sich weiterhin nicht erfassen,';
  if (mandate.status === 'ARCHIVED') {
    return `${never} weil das Mandat archiviert ist.`;
  }
  if (mandate.termination !== null && mandate.termination !== undefined) {
    return `${never} weil das Mandat gekündigt ist.`;
  }
  if (mandate.policyholderChanges.some((change) => change.closed)) {
    return `${never} weil der Versicherungsnehmer gewechselt hat.`;
  }
  const { today, objectionPeriodDays: days } = range;
  const before = lastObjectionDay(mandate.documentsHandedOverOn ?? date, days);
  const after = lastObjectionDay(date, days);
  if (today > before && today > after) {
    return `${never} die Frist ist auch mit dem neuen Datum abgelaufen.`;
  }
  if (today > after) {
    return `Ein Widerspruch lässt sich danach nicht mehr erfassen. Die Frist endet dann am ${formatDate(after)}, bisher am ${formatDate(before)}.`;
  }
  if (today > before) {
    return `Ein Widerspruch lässt sich wieder erfassen, und zwar bis ${formatDate(after)}. Bisher war das seit Ablauf des ${formatDate(before)} nicht mehr möglich.`;
  }
  return `Ein Widerspruch lässt sich bis ${formatDate(after)} erfassen, bisher bis ${formatDate(before)}.`;
}
