/** German texts of the transfers of mandates (049 contracts/ui.md). */
import { ApiProblem } from '../../shared/api/client';
import { RESTORE_PROBLEMS } from '../mandates/restoreProblem';
import type {
  MandateTransfer,
  TransferObstacle,
  TransferReason,
  TransferStatus,
} from './transferApi';

/** Names of the reasons (049 data-model.md: „Gründe“). */
export const TRANSFER_REASONS: Readonly<Record<TransferReason, string>> = {
  MEMBER_REQUEST: 'Wunsch des Mitglieds',
  MEMBER_MOVED: 'Umzug des Mitglieds',
  SUCCESSION: 'Nachfolge',
  ABSENCE: 'Ausfall der Vertrauensperson',
  OTHER: 'Anderer Grund',
};

/** Names of the states. */
export const TRANSFER_STATES: Readonly<Record<TransferStatus, string>> = {
  OPEN: 'offen',
  ACCEPTED: 'angenommen',
  REFUSED: 'abgelehnt',
  WITHDRAWN: 'zurückgezogen',
};

/** Why a mandate stays with the former person. */
export const OBSTACLES: Readonly<Record<TransferObstacle, string>> = {
  OPEN_VERSION: 'offene Version',
  DRAFT: 'offener Entwurf',
  OFFERED: 'schon angeboten',
  NOT_AVAILABLE: 'nicht mehr verfügbar',
};

/** What happens to unfinished work after an absence, where only an open offer is an obstacle. */
export const ABSENCE_HINTS: Readonly<Record<TransferObstacle, string>> = {
  ...OBSTACLES,
  OPEN_VERSION: 'offene Version geht mit über',
  DRAFT: 'offener Entwurf wird gelöscht',
};

/** Said after a step without a known reason. */
const UNKNOWN = 'Das hat nicht geklappt. Bitte versuchen Sie es erneut.';

/** The locked account is not locked any more. */
const NOT_LOCKED =
  'Das Konto der bisherigen Vertrauensperson ist nicht mehr gesperrt. Sie muss die Mandate selbst übergeben.';

/** Refusals of a step, per problem code. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  REAUTHENTICATION_REQUIRED:
    'Bitte melden Sie sich zuerst erneut an. Die erneute Anmeldung gilt 5 Minuten.',
  TRANSFER_CLOSED: 'Über diese Übergabe ist inzwischen entschieden.',
  NOTHING_TRANSFERABLE:
    'Keines der Mandate kann zurzeit übergehen. Die bisherige Vertrauensperson muss zuerst offene Versionen und offene Entwürfe klären.',
  PERSON_NOT_LOCKED: NOT_LOCKED,
  MANDATE_UNSETTLED:
    'Zu mindestens einem gewählten Mandat gibt es inzwischen eine offene Version oder einen offenen Entwurf. Die Auswahl wurde neu geladen.',
  ALREADY_OFFERED:
    'Mindestens ein gewähltes Mandat ist inzwischen schon angeboten. Die Auswahl wurde neu geladen.',
  USAGE_LIMIT_EXCEEDED:
    'Für heute sind keine weiteren Änderungen an Übergaben möglich. Bitte morgen erneut versuchen.',
};

/**
 * Number of mandates in words.
 *
 * @param count the number
 * @returns for example „1 Mandat“ or „1.000 Mandate“
 */
export function mandateCount(count: number): string {
  return count === 1 ? '1 Mandat' : `${count.toLocaleString('de-DE')} Mandate`;
}

/**
 * Names the mandates that stayed with the former person.
 *
 * @param keptBack the mandates
 * @returns the sentence, or undefined if all changed hands
 */
export function keptBackText(keptBack: MandateTransfer['keptBack']): string | undefined {
  return keptBack.length === 0
    ? undefined
    : `Nicht übergegangen: ${keptBack
        .map(({ number, obstacle }) => `${String(number)} (${OBSTACLES[obstacle]})`)
        .join(', ')}.`;
}

/**
 * Says what the acceptance led to (049 FR-009).
 *
 * @param transfer the accepted transfer
 * @returns the message for the new trusted person
 */
export function acceptedText(transfer: MandateTransfer): string {
  const moved = transfer.mandateNumbers.length - transfer.keptBack.length;
  const kept = keptBackText(transfer.keptBack);
  const text = `Sie sind jetzt für ${mandateCount(moved)} zuständig.`;
  return kept === undefined ? text : `${text} ${kept}`;
}

/**
 * Describes why a decision on a transfer failed.
 *
 * @param error the error
 * @returns the German message
 */
export function decisionProblem(error: unknown): string {
  if (!(error instanceof ApiProblem)) {
    return UNKNOWN;
  }
  return (
    PROBLEMS[error.code] ?? (error.status === 404 ? 'Diese Übergabe gibt es nicht mehr.' : UNKNOWN)
  );
}

/**
 * Describes why an offer failed.
 *
 * @param error the error
 * @returns the German message
 */
export function offerProblem(error: unknown): string {
  if (!(error instanceof ApiProblem)) {
    return UNKNOWN;
  }
  if (error.status === 404) {
    return 'Mindestens ein gewähltes Mandat ist nicht mehr verfügbar. Die Auswahl wurde neu geladen.';
  }
  if (error.fieldErrors.some(({ field }) => field === 'to')) {
    return 'Diese Vertrauensperson kann keine Mandate übernehmen. Die Auswahl wurde neu geladen.';
  }
  return PROBLEMS[error.code] ?? UNKNOWN;
}

/**
 * Describes why transfers or mandates could not be loaded.
 *
 * @param error the error
 * @param fallback the message without a known reason
 * @returns the German message
 */
function loadProblem(error: unknown, fallback: string): string {
  if (!(error instanceof ApiProblem)) {
    return fallback;
  }
  if (error.code === 'USAGE_LIMIT_EXCEEDED') {
    return 'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.';
  }
  return error.code === 'PERSON_NOT_LOCKED'
    ? NOT_LOCKED
    : (RESTORE_PROBLEMS[error.code] ?? fallback);
}

/**
 * Describes why transfers could not be loaded.
 *
 * @param error the error
 * @returns the German message
 */
export function transfersProblem(error: unknown): string {
  return loadProblem(
    error,
    'Die Übergaben konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
  );
}

/**
 * Describes why the mandates to choose from could not be loaded.
 *
 * @param error the error
 * @returns the German message
 */
export function candidatesProblem(error: unknown): string {
  return loadProblem(
    error,
    'Die Mandate konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
  );
}
