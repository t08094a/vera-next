/**
 * The own profiles for printing and PDF (036 contracts/api.md) and how VERA describes them. There is
 * no request for the profiles of another account (FR-030).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** Both lists with the version. */
export type OutputProfiles = components['schemas']['OutputProfiles'];

/** Body of a change with the version read before. */
export type OutputProfilesInput = components['schemas']['OutputProfilesInput'];

/** A given or own profile. */
export type OutputProfile = components['schemas']['OutputProfile'];

/** One entry in the sequence of a profile. */
export type OutputPart = components['schemas']['OutputPart'];

/** `PRINT` or `PDF`. */
export type OutputKind = components['schemas']['OutputKind'];

/** An own profile to store. */
export type OwnProfileInput = components['schemas']['OwnOutputProfileInput'];

/** Name of the list of a kind in requests and answers. */
export type ListName = 'print' | 'pdf';

/** Path of the own profiles. */
const PROFILES = '/api/trusted-person/output-profiles';

/** A document a profile can contain: certificate, contents or an annex (041 FR-023). */
export type OutputDocument = components['schemas']['OutputDocument'];

/** Names of the documents. */
export const DOCUMENT_NAMES: Readonly<Record<OutputDocument, string>> = {
  CERTIFICATE: 'Versicherungsschein',
  CONTENTS: 'Inhalt',
  PRODUCT_INFORMATION: 'Produktinformationsblatt',
  CONSULTATION_RECORD: 'Beratungsprotokoll',
  RECEIPT: 'Empfangsbestätigung',
  PRIVACY_NOTICE: 'Datenschutzinformation',
  SEPA_MANDATE: 'SEPA-Lastschriftmandat',
};

/** The documents in the order of the choices. */
export const DOCUMENTS = Object.keys(DOCUMENT_NAMES) as readonly OutputDocument[];

/** Hint beside every choice with the SEPA form (041 FR-022). */
export const SEPA_HINT = 'Das SEPA-Lastschriftmandat erscheint nur bei Einzugsermächtigung.';

/**
 * Tells whether a choice contains the SEPA form, which not every mandate has.
 *
 * @param parts the documents of the choice
 * @returns whether to show {@link SEPA_HINT}
 */
export function hasSepaForm(parts: readonly Pick<OutputPart, 'document'>[]): boolean {
  return parts.some(({ document }) => document === 'SEPA_MANDATE');
}

/** The list of each kind. */
export const LIST_NAMES: Readonly<Record<OutputKind, ListName>> = { PRINT: 'print', PDF: 'pdf' };

/**
 * Loads the own profiles.
 *
 * @returns the given and own profiles
 */
export function getOutputProfiles(): Promise<OutputProfiles> {
  return apiRequest<OutputProfiles>('GET', PROFILES);
}

/**
 * Stores the own profiles; fails with `STALE_VERSION` if they were changed in the meantime.
 *
 * @param input both lists with the version read before
 * @returns the stored profiles
 */
export function saveOutputProfiles(input: OutputProfilesInput): Promise<OutputProfiles> {
  return apiRequest<OutputProfiles>('PUT', PROFILES, input);
}

/**
 * Turns answered profiles into the body of a change that changes nothing yet.
 *
 * @param profiles the profiles
 * @returns the body
 */
export function inputOf(profiles: OutputProfiles): OutputProfilesInput {
  /**
   * Turns one list.
   *
   * @param name the list
   * @returns the list to store
   */
  function list(name: ListName): OutputProfilesInput['print'] {
    const { favouriteId, profiles: all } = profiles[name];
    return {
      favouriteId,
      blankPages: all.filter((one) => one.predefined && one.blankPages).map(({ id }) => id),
      own: all
        .filter((one) => !one.predefined)
        .map(({ id, name: title, blankPages, parts }) => ({ id, name: title, blankPages, parts })),
    };
  }
  return { version: profiles.version, print: list('print'), pdf: list('pdf') };
}

/**
 * Describes what a profile puts together (FR-020).
 *
 * @param profile the profile
 * @returns for example `3× Versicherungsschein, 2× Inhalt`
 */
export function compositionText(profile: Pick<OutputProfile, 'parts' | 'blankPages'>): string {
  const documents = profile.parts.map(
    ({ document, copies }) => `${String(copies)}× ${DOCUMENT_NAMES[document]}`,
  );
  return [
    ...documents,
    ...(profile.blankPages ? ['mit Leerseiten für beidseitigen Druck'] : []),
  ].join(', ');
}
