/**
 * Requests and messages of the administration of the templates for positions (037 contracts/api.md,
 * tag position-templates).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { adminProblemText } from './problems';

/** A template with version and last change. */
export type AdminPositionTemplate = components['schemas']['AdminPositionTemplate'];

/** The whole catalog, and whether the list of the old system is complete. */
export type AdminPositionTemplates = components['schemas']['AdminPositionTemplates'];

/** The properties of a template as sent. */
export type PositionTemplateInput = components['schemas']['PositionTemplateInput'];

/** An entry of the history. */
export type PositionTemplateHistoryEntry = components['schemas']['PositionTemplateHistoryEntry'];

/** Path of the catalog. */
const BASE = '/api/admin/position-templates';

/**
 * Loads the catalog with the withdrawn templates.
 *
 * @returns the catalog
 */
export function getAdminPositionTemplates(): Promise<AdminPositionTemplates> {
  return apiRequest<AdminPositionTemplates>('GET', BASE);
}

/**
 * Creates a template, or changes one on the version read before.
 *
 * @param stored the template to change; undefined for a new one
 * @param input the properties
 * @returns the stored template
 */
export function savePositionTemplate(
  stored: AdminPositionTemplate | undefined,
  input: PositionTemplateInput,
): Promise<AdminPositionTemplate> {
  return stored === undefined
    ? apiRequest('POST', BASE, input)
    : apiRequest('PUT', `${BASE}/${encodeURIComponent(stored.id)}`, {
        ...input,
        version: stored.version,
      });
}

/**
 * Withdraws a template, or offers a withdrawn one again.
 *
 * @param template the template
 * @returns the template after the change
 */
export function togglePositionTemplate(
  template: AdminPositionTemplate,
): Promise<AdminPositionTemplate> {
  const action = template.active ? 'withdrawal' : 'restoration';
  return apiRequest('POST', `${BASE}/${encodeURIComponent(template.id)}/${action}`, {
    version: template.version,
  });
}

/**
 * Adopts the missing templates of the old system.
 *
 * @returns the number of new templates
 */
export async function adoptLegacyTemplates(): Promise<number> {
  const answer = await apiRequest<{ readonly added: number }>('POST', `${BASE}/legacy-list`);
  return answer.added;
}

/**
 * Loads the newest changes of the catalog.
 *
 * @returns the entries, newest first
 */
export function getPositionTemplateHistory(): Promise<readonly PositionTemplateHistoryEntry[]> {
  return apiRequest('GET', `${BASE}/history`);
}

/** Messages of refused actions by code. */
const PROBLEMS: Readonly<Record<string, string>> = {
  STALE_VERSION: 'Die Vorlage wurde inzwischen geändert. Der aktuelle Stand wurde geladen.',
  NOT_ACTIVE: 'Die Vorlage ist zurückgezogen. Bitte nehmen Sie sie vor dem Ändern wieder auf.',
  NOT_FOUND: 'Diese Vorlage gibt es nicht. Die Liste wurde neu geladen.',
  VALIDATION_FAILED: 'Bitte prüfen Sie die gekennzeichneten Angaben.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits sehr viele Änderungen an den Vorlagen gespeichert. Weitere sind ab morgen möglich.',
};

/** Messages of refused values by field and code, or by code alone. */
const FIELD_PROBLEMS: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  FORMAT: 'Bitte einen Wert aus der Liste wählen.',
  LENGTH: 'Höchstens 200 Zeichen.',
  INVALID_CHARACTERS: 'Der Titel enthält Zeichen, die nicht erlaubt sind.',
  DUPLICATE: 'Diesen Titel gibt es in diesem Bereich schon.',
  SINGLE_VALUE: 'Einzelwerte haben keine Positionen und keine Vorlagen.',
  'group:KIND_NOT_ALLOWED': 'Dieser Raum oder Stall gehört nicht zu dieser Summe.',
  KIND_NOT_ALLOWED: 'Unter „1. Erntewerte“ gibt es nur Erntewerte, in anderen Summen keine.',
  NOT_ALLOWED: 'Diese Angabe gehört nicht zu dieser Art.',
  TOO_MANY: 'Der Katalog fasst höchstens 2.000 Vorlagen.',
};

/**
 * The messages of refused fields.
 *
 * @param error the error
 * @returns the messages by field; empty if the refusal concerns no field
 */
export function templateFieldErrors(error: unknown): Readonly<Record<string, string>> {
  if (!(error instanceof ApiProblem)) {
    return {};
  }
  return Object.fromEntries(
    error.fieldErrors.map(({ field: path, code }) => {
      // A new template inside another request (048) names its fields below `template`.
      const field = path.replace(/^template\./, '');
      return [field, FIELD_PROBLEMS[`${field}:${code}`] ?? FIELD_PROBLEMS[code] ?? 'Bitte prüfen.'];
    }),
  );
}

/**
 * The message of a failed request. Outside the form no field can be marked, so there the refused
 * value itself is named.
 *
 * @param error the error
 * @param inForm whether the form shows the messages of the fields
 * @returns the German message
 */
export function templateProblemText(error: unknown, inForm: boolean): string {
  const [first] = Object.values(templateFieldErrors(error));
  return (inForm ? undefined : first) ?? adminProblemText(error, PROBLEMS);
}
