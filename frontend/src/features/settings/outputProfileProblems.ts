/** Why profiles were not stored, for the section and the form (036 contracts/ui.md „Meldungen“). */
import { ApiProblem } from '../../shared/api/client';

/** Messages of problems that concern no field. */
const PROBLEMS: Readonly<Record<string, string>> = {
  STALE_VERSION: 'Die Profile wurden inzwischen geändert. Bitte laden Sie die Seite neu.',
  USAGE_LIMIT_EXCEEDED:
    'Sie haben in dieser Stunde bereits 60-mal gespeichert. Bitte versuchen Sie es später erneut.',
};

/** Messages of field errors by code (036 data-model.md „Prüfregeln“). */
const CODES: Readonly<Record<string, string>> = {
  LENGTH: 'Höchstens 60 Zeichen.',
  INVALID_CHARACTERS: 'Bitte nur erlaubte Zeichen verwenden.',
  DUPLICATE: 'Diesen Namen hat schon ein anderes Profil.',
  TOO_MANY: 'Höchstens 10 Einträge mit zusammen 20 Exemplaren.',
  RANGE: 'Bitte eine Anzahl von 1 bis 9 wählen.',
};

/** Errors of a profile by field, for example `name`, `parts` or `parts[1].copies`. */
export type ProfileErrors = Readonly<Record<string, string>>;

/**
 * Describes why nothing was stored.
 *
 * @param error the reason
 * @returns the German message
 */
export function profilesProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const problem = PROBLEMS[error.code];
    if (problem !== undefined) {
      return problem;
    }
    if (
      error.fieldErrors.some(({ field, code }) => field.endsWith('.own') && code === 'TOO_MANY')
    ) {
      return 'Höchstens 20 eigene Profile je Liste.';
    }
    if (error.fieldErrors.length > 0) {
      return 'Bitte die markierten Angaben prüfen.';
    }
  }
  return 'Das Profil konnte nicht gespeichert werden. Bitte erneut versuchen.';
}

/**
 * The errors of one profile.
 *
 * @param error the reason
 * @param path the beginning of its fields, for example `print.own[2].`
 * @returns the messages by the rest of the field
 */
export function profileErrors(error: unknown, path: string): ProfileErrors {
  if (!(error instanceof ApiProblem)) {
    return {};
  }
  const own = error.fieldErrors.filter(({ field }) => field.startsWith(path));
  return Object.fromEntries(
    own.map(({ field, code }) => {
      const name = field.slice(path.length);
      return [name, codeText(name, code)];
    }),
  );
}

/**
 * Describes a rejected field.
 *
 * @param field the field
 * @param code the code of the server
 * @returns the German message
 */
function codeText(field: string, code: string): string {
  if (code === 'REQUIRED') {
    return field === 'parts' ? 'Bitte mindestens ein Dokument hinzufügen.' : 'Bitte ausfüllen.';
  }
  return CODES[code] ?? 'Bitte die Angabe prüfen.';
}
