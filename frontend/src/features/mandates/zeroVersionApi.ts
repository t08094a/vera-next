/**
 * Setting a terminated mandate to 0,00 € before the contract ends (contracts/openapi.yaml:
 * getZeroVersionOptions, setMandateToZero; 045) with its German texts.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { formatDate } from '../../shared/format/date';
import type { Mandate } from './mandateFormValues';
import { versionProblemText, type ContributionFloor } from './versionsApi';

/** The possible days and the totals at the cutoffs for reductions. */
export type ZeroVersionOptions = components['schemas']['ZeroVersionOptions'];

/** Messages of this step; every other one is the same as at closing a version. */
const PROBLEMS: Readonly<Record<string, string>> = {
  'validFrom:REQUIRED': 'Bitte angeben, ab wann kein Versicherungsschutz mehr besteht.',
  'validFrom:DATE_RANGE':
    'Dieser Tag ist nicht möglich. Bitte einen Tag im angegebenen Zeitraum wählen.',
  NOT_TERMINATED: 'Das Mandat ist nicht gekündigt. Bitte die Seite neu laden.',
  ZEROED: 'Das Mandat ist schon auf 0,00 € gesetzt. Bitte die Seite neu laden.',
  CONTRACT_ENDED:
    'Der Vertrag endet, bevor eine neue Version gelten könnte. Es gibt nichts mehr auf 0,00 € zu setzen.',
  VERSION_ALREADY_OPEN:
    'Es ist eine Version in Bearbeitung. Bitte sie zuerst abschließen oder verwerfen.',
  NOTHING_INSURED: 'Die Gesamtsumme des Mandats ist schon 0,00 €.',
};

/**
 * Describes why a request failed.
 *
 * @param error the error
 * @returns the German message
 */
export function zeroVersionProblem(error: unknown): string {
  if (error instanceof ApiProblem) {
    const field = error.fieldErrors[0];
    const message = PROBLEMS[field === undefined ? error.code : `${field.field}:${field.code}`];
    if (message !== undefined) {
      return message;
    }
  }
  return versionProblemText(error);
}

/**
 * Path of the step.
 *
 * @param mandate the mandate
 * @returns the path
 */
function path(mandate: Mandate): string {
  return `/api/mandates/${encodeURIComponent(mandate.id)}/zero-version`;
}

/**
 * Loads the possible days and the totals at the cutoffs (045 FR-002, FR-004).
 *
 * @param mandate the mandate
 * @returns what the dialog needs
 */
export function getZeroVersionOptions(mandate: Mandate): Promise<ZeroVersionOptions> {
  return apiRequest<ZeroVersionOptions>('GET', path(mandate));
}

/**
 * Sets the mandate to 0,00 € after the confirmation (045 FR-001).
 *
 * @param mandate the mandate as read
 * @param validFrom from when there is no insurance cover, as ISO date
 * @returns the mandate after the step
 */
export function setMandateToZero(mandate: Mandate, validFrom: string): Promise<Mandate> {
  return apiRequest<Mandate>('POST', path(mandate), {
    version: mandate.version,
    confirmed: true,
    validFrom: validFrom === '' ? null : validFrom,
  });
}

/**
 * Tells whether setting to 0,00 € is offered (045 FR-001); the server checks it again.
 *
 * @param mandate the mandate
 * @param today the current day as ISO date
 * @returns `possible`, `versionOpen` while a version is in progress, or undefined
 */
export function zeroVersionOffer(
  mandate: Mandate,
  today: string,
): 'possible' | 'versionOpen' | undefined {
  const { termination } = mandate;
  if (
    mandate.status === 'ARCHIVED' ||
    termination === null ||
    termination === undefined ||
    termination.kind === 'ACQUIRER_IMMEDIATE' ||
    termination.endsOn < today ||
    mandate.zeroVersion !== undefined
  ) {
    return undefined;
  }
  if (mandate.openVersion !== undefined) {
    return 'versionOpen';
  }
  return mandate.lastVersion !== undefined && Number(mandate.totalSumNew) > 0
    ? 'possible'
    : undefined;
}

/**
 * Tells what the day means for the contribution of its fiscal year (045 FR-004, FR-005). ISO dates
 * compare as text.
 *
 * @param floors the totals at the cutoffs
 * @param validFrom the entered day
 * @returns the sentence and whether the contribution is due, or undefined without a cutoff
 */
export function contributionConsequence(
  floors: readonly ContributionFloor[],
  validFrom: string,
): { readonly due: boolean; readonly text: string } | undefined {
  const floor = floors.find((year) => year.start <= validFrom && validFrom <= year.end);
  if (floor === undefined) {
    return undefined;
  }
  const cutoff = formatDate(floor.reductionCutoff);
  const due =
    validFrom > floor.reductionCutoff &&
    floor.sumAtCutoff !== null &&
    Number(floor.sumAtCutoff) > 0;
  return {
    due,
    text: due
      ? `Der Beitrag für ${floor.fiscalYear} ist trotzdem fällig: Die Version gilt erst nach dem Stichtag ${cutoff}.`
      : `Für ${floor.fiscalYear} ist kein Beitrag fällig (Stichtag ${cutoff}).`,
  };
}

/**
 * What happens to the version of 0,00 € when the termination no longer counts (045 FR-017).
 *
 * @param mandate the mandate
 * @returns the sentences, empty if the mandate is not set to 0,00 €
 */
export function liftConsequences(mandate: Mandate): readonly string[] {
  const zero = mandate.zeroVersion;
  return zero === undefined
    ? []
    : [
        `Version ${String(zero.number)} (0,00 €) wird aufgehoben. Version ${String(zero.previousNumber)} gilt wieder ab ${formatDate(zero.previousValidFrom)}, mit allen Positionen. Der volle Beitrag ist wieder fällig.`,
      ];
}

/**
 * What happens to the lifted version of 0,00 € when the revocation was recorded by mistake (045
 * FR-017).
 *
 * @param mandate the mandate
 * @returns the sentences, empty if the revocation lifted none
 */
export function reapplyConsequences(mandate: Mandate): readonly string[] {
  const zero = mandate.revocationUndo?.zeroVersion;
  if (zero === undefined) {
    return [];
  }
  const version = `Version ${String(zero.number)}`;
  return [
    zero.appliesAgain
      ? `${version} (0,00 €) gilt wieder ab ${formatDate(zero.validFrom)}. Ab dann besteht kein Versicherungsschutz.`
      : `${version} bleibt aufgehoben, weil es schon eine spätere Version gibt. Das Mandat lässt sich erneut auf 0,00 € setzen.`,
  ];
}
