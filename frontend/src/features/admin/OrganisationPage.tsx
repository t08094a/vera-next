/**
 * Page `/verwaltung/organisation`: name, short name and contact for access questions of the
 * organisation (006 US1, US3; FR-001 to FR-014; contracts/ui.md).
 *
 * Creating and changing need a renewed login. A change sends the version read before; if someone
 * changed the organisation in the meantime, the page says so and loads the current state. The
 * browser checks the inputs only to help; the server decides.
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { useOrganisation } from '../../app/OrganisationContext';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import {
  changeOrganisation,
  confirmOrganisationReview,
  createOrganisation,
  getAdminOrganisation,
  getOrganisationHistory,
  type AdminOrganisation,
  type OrganisationHistoryEntry,
  type OrganisationInput,
} from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { LetterheadSection } from './LetterheadSection';
import { LegacyImportSection } from './LegacyImportSection';
import { LicenceSection } from './LicenceSection';
import { LogoSection } from './LogoSection';
import { TableScroll } from '../../shared/ui/TableScroll';

/** The inputs of the form. */
interface Draft {
  readonly name: string;
  readonly shortName: string;
  readonly label: string;
  readonly email: string;
  readonly phone: string;
}

/** Names of the inputs. */
type DraftField = keyof Draft;

/** An empty form. */
const EMPTY: Draft = { name: '', shortName: '', label: '', email: '', phone: '' };

/** Fields of the problem answer per input. */
const FIELDS: Readonly<Record<string, DraftField>> = {
  name: 'name',
  shortName: 'shortName',
  'accessContact.label': 'label',
  'accessContact.email': 'email',
  'accessContact.phone': 'phone',
  accessContact: 'email',
};

/** Shortest and longest text per input (data-model.md). */
const LIMITS: Readonly<Partial<Record<DraftField, readonly [number, number]>>> = {
  name: [3, 150],
  shortName: [2, 30],
  label: [2, 80],
};

/** Names of the fields of the change history. */
const HISTORY_FIELDS: Readonly<
  Record<OrganisationHistoryEntry['changes'][number]['field'], string>
> = {
  NAME: 'Name',
  SHORT_NAME: 'Kurzname',
  ACCESS_CONTACT_LABEL: 'Kontakt: Bezeichnung',
  ACCESS_CONTACT_EMAIL: 'Kontakt: E-Mail',
  ACCESS_CONTACT_PHONE: 'Kontakt: Telefon',
  VAT_RATES: 'Umsatzsteuersätze',
  CLEARANCE_LIMIT: 'Höchstanteil Aufräumungskosten (%)',
  HARVEST_CLEARANCE_RANGE: 'Spanne Aufräumarbeiten im Erntewert (%)',
  VERSION_VALID_FROM_MONTHS: '„Gültig ab“ einer Version höchstens (Monate)',
  TRACTOR_VALUE_LIMIT: 'Grenze „Schlepper über …“ (€)',
  LETTERHEAD: 'Briefkopf des Versicherungsscheins',
  DOCUMENT_TEXTS: 'Feste Texte des Versicherungsscheins',
  SINGLE_ITEM_RULES: 'Regeln für Einzelstücke',
  HANDOVER_RULES: 'Aushändigung der Unterlagen',
  REVIEW_RULES: 'Überprüfung der Summen',
  ACQUIRER_TERMINATION_RULES: 'Sonderkündigung',
  FAQ: 'Häufige Fragen',
  PROGRAM_LOGO: 'Logo für die Programmoberfläche',
  CERTIFICATE_LOGO: 'Logo für den Versicherungsschein',
  LOGO_MAX_BYTES: 'Höchstgröße für Logos (Byte)',
  LEGACY_IMPORT: 'Import aus dem Altsystem',
  LICENCE_NUMBER: 'Zulassungsnummer',
  MAX_POSITIONS: 'Höchstzahl der Positionen je Mandat',
  FIRST_MANDATE_NUMBER: 'Erste Nummer neuer Mandate',
};

/** Messages of this page that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die markierten Angaben prüfen.',
  STALE_VERSION:
    'Die Organisation wurde inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
  ORGANISATION_EXISTS:
    'Die Organisation wurde inzwischen angelegt. Der aktuelle Stand wurde geladen.',
  NOT_FOUND: 'Es ist noch keine Organisation angelegt. Die Seite wurde neu geladen.',
};

/**
 * Describes a rejected input.
 *
 * @param field the input
 * @param code the error code of the server
 * @returns the German message
 */
export function fieldErrorText(field: DraftField, code: string): string {
  const limits = LIMITS[field];
  switch (code) {
    case 'REQUIRED':
      return 'Bitte ausfüllen.';
    case 'TOO_SHORT':
      return `Mindestens ${String(limits?.[0] ?? 1)} Zeichen.`;
    case 'TOO_LONG':
      return `Höchstens ${String(limits?.[1] ?? 1)} Zeichen.`;
    case 'INVALID_CHARACTERS':
      return 'Erlaubt sind Buchstaben, Ziffern, Leerzeichen und . , - & ( ) / \' " „ “.';
    case 'INVALID_SPACES':
      return 'Bitte ohne Leerzeichen am Anfang oder Ende und ohne doppelte Leerzeichen.';
    case 'EMAIL_OR_PHONE_REQUIRED':
      return 'Bitte E-Mail-Adresse oder Telefonnummer angeben.';
    case 'INVALID_FORMAT':
      return field === 'phone'
        ? 'Bitte eine Telefonnummer aus Ziffern angeben, zum Beispiel +49 911 123456.'
        : 'Bitte eine E-Mail-Adresse wie name@example.org angeben.';
    default:
      return 'Bitte die Angabe prüfen.';
  }
}

/**
 * The form state of a loaded organisation.
 *
 * @param organisation the organisation, or `null`
 * @returns the inputs
 */
function draftOf(organisation: AdminOrganisation | null): Draft {
  if (organisation === null) {
    return EMPTY;
  }
  return {
    name: organisation.name,
    shortName: organisation.shortName,
    label: organisation.accessContact.label,
    email: organisation.accessContact.email ?? '',
    phone: organisation.accessContact.phone ?? '',
  };
}

/**
 * The body of a request; empty e-mail and telephone are left out.
 *
 * @param draft the inputs
 * @returns the body
 */
function inputOf(draft: Draft): OrganisationInput {
  const email = draft.email.trim();
  const phone = draft.phone.trim();
  return {
    name: draft.name.trim(),
    shortName: draft.shortName.trim(),
    accessContact: {
      label: draft.label.trim(),
      ...(email === '' ? {} : { email }),
      ...(phone === '' ? {} : { phone }),
    },
  };
}

/**
 * A value of the change history.
 *
 * @param value the value, or nothing
 * @returns the text
 */
function historyValue(value: string | null | undefined): string {
  return value === null || value === undefined ? '(leer)' : `„${value}“`;
}

/**
 * The page of the organisation.
 *
 * @returns the page
 */
export function OrganisationPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const { reload: reloadPublic } = useOrganisation();
  const ids = {
    name: useId(),
    shortName: useId(),
    label: useId(),
    email: useId(),
    phone: useId(),
  };
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [loaded, setLoaded] = useState<AdminOrganisation | null | undefined>(undefined);
  const [history, setHistory] = useState<readonly OrganisationHistoryEntry[]>([]);
  const [draft, setDraft] = useState<Draft>(EMPTY);
  const [errors, setErrors] = useState<Partial<Record<DraftField, string>>>({});
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    getAdminOrganisation().then(
      async (organisation) => {
        const entries = organisation === null ? [] : await getOrganisationHistory();
        if (active) {
          setLoaded(organisation);
          setDraft(draftOf(organisation));
          setHistory(entries);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused(adminProblemText(error)));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Changes one input.
   *
   * @param field the input
   * @param value the new value
   */
  function edit(field: DraftField, value: string): void {
    setDraft((current) => ({ ...current, [field]: value }));
  }

  /**
   * Shows the failure of a request; conflicts load the current state.
   *
   * @param error the error
   */
  function failed(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (needsRenewal(error)) {
      setRenewal('none');
      void refresh();
    }
    if (error instanceof ApiProblem) {
      const found: Partial<Record<DraftField, string>> = {};
      for (const fieldError of error.fieldErrors) {
        const field = FIELDS[fieldError.field];
        if (field !== undefined && found[field] === undefined) {
          found[field] = fieldErrorText(field, fieldError.code);
        }
      }
      setErrors(found);
      if (['STALE_VERSION', 'ORGANISATION_EXISTS', 'NOT_FOUND'].includes(error.code)) {
        setReloads((count) => count + 1);
      }
    }
    setMessage(refused(adminProblemText(error, OVERRIDES)));
  }

  /**
   * Creates or changes the organisation.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined) {
      return;
    }
    setMessage(undefined);
    setErrors({});
    setSaving(true);
    try {
      const input = inputOf(draft);
      if (loaded === null) {
        await createOrganisation(input);
        setMessage(
          succeeded(
            'Die Organisation wurde angelegt. Einladungscodes können jetzt erzeugt werden.',
          ),
        );
      } else {
        await changeOrganisation({ ...input, version: loaded.version });
        setMessage(succeeded('Die Angaben wurden gespeichert.'));
      }
      setReloads((count) => count + 1);
      await reloadPublic();
    } catch (error: unknown) {
      failed(error);
    } finally {
      setSaving(false);
    }
  }

  /**
   * Confirms the check after a change by another administrator (R-19).
   *
   * @param version the version shown
   */
  async function review(version: number): Promise<void> {
    setMessage(undefined);
    try {
      await confirmOrganisationReview(version);
      setMessage(
        succeeded('Danke. Der Hinweis wird bis zur nächsten Änderung nicht mehr angezeigt.'),
      );
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error);
    }
  }

  /**
   * An input with label and error.
   *
   * @param field the input
   * @param label the label
   * @param options type, autocomplete and whether it is required
   * @param options.type the input type
   * @param options.autoComplete the autocomplete hint
   * @param options.required whether the input is required
   * @returns the input
   */
  function input(
    field: DraftField,
    label: string,
    options: { type?: string; autoComplete?: string; required?: boolean } = {},
  ): React.JSX.Element {
    const error = errors[field];
    const errorId = `${ids[field]}-error`;
    return (
      <p className="field">
        <label htmlFor={ids[field]}>{label}</label>
        <input
          id={ids[field]}
          name={field}
          type={options.type ?? 'text'}
          autoComplete={options.autoComplete ?? 'off'}
          required={options.required ?? true}
          maxLength={LIMITS[field]?.[1] ?? 254}
          aria-invalid={error !== undefined}
          aria-describedby={error === undefined ? undefined : errorId}
          value={draft[field]}
          onChange={(event) => {
            edit(field, event.target.value);
          }}
        />
        {error !== undefined && (
          <span id={errorId} className="field-error">
            {error}
          </span>
        )}
      </p>
    );
  }

  return (
    <AdminPage reviewed>
      <h1>Organisation</h1>
      {loaded === null && (
        <p className="notice">
          Es ist noch keine Organisation angelegt. Einladungscodes können erst erzeugt werden, wenn
          Name, Kurzname und ein Kontakt für Fragen zum Zugang angegeben sind.
        </p>
      )}
      {loaded !== null && loaded !== undefined && (
        <p>
          Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von {loaded.lastChangedBy}.
        </p>
      )}
      <ResultMessage result={message} />
      {loaded?.reviewPending === true && (
        <section aria-label="Änderung prüfen" className="notice">
          <p>
            {loaded.lastChangedBy} hat die Angaben am {formatDateTime(loaded.lastChangedAt)}{' '}
            geändert. Bitte prüfen Sie sie anhand des Änderungsverlaufs, vor allem den Kontakt für
            Fragen zum Zugang. Ist eine Änderung nicht abgesprochen, könnte das Konto übernommen
            worden sein: Angaben korrigieren und das Konto sperren.
          </p>
          <button type="button" onClick={() => void review(loaded.version)}>
            Angaben geprüft
          </button>
        </section>
      )}
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Speichern der Organisation bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {loaded !== undefined && (
        <form
          method="post"
          autoComplete="off"
          className="box"
          onSubmit={(event) => void save(event)}
        >
          {input('name', 'Name der Organisation')}
          {input('shortName', 'Kurzname')}
          <fieldset>
            <legend>Kontakt für Fragen zum Zugang (öffentlich sichtbar)</legend>
            {input('label', 'Bezeichnung, zum Beispiel „Geschäftsstelle“')}
            {input('email', 'E-Mail-Adresse', { type: 'email', required: false })}
            {input('phone', 'Telefonnummer', { type: 'tel', required: false })}
            <p className="hint">Mindestens E-Mail-Adresse oder Telefonnummer angeben.</p>
          </fieldset>
          <button type="submit" className="primary" disabled={!renewed || saving}>
            {loaded === null ? 'Organisation anlegen' : 'Änderungen speichern'}
          </button>
        </form>
      )}
      {loaded !== null && loaded !== undefined && (
        <LetterheadSection
          renewed={renewed}
          onRenewalNeeded={() => {
            setRenewal('none');
            void refresh();
          }}
        />
      )}
      {loaded !== null && loaded !== undefined && (
        <LogoSection
          renewed={renewed}
          onRenewalNeeded={() => {
            setRenewal('none');
            void refresh();
          }}
        />
      )}
      {loaded !== null && loaded !== undefined && (
        <LicenceSection
          renewed={renewed}
          onRenewalNeeded={() => {
            setRenewal('none');
            void refresh();
          }}
        />
      )}
      {loaded !== null && loaded !== undefined && (
        <LegacyImportSection
          renewed={renewed}
          onRenewalNeeded={() => {
            setRenewal('none');
            void refresh();
          }}
        />
      )}
      {loaded !== null && loaded !== undefined && (
        <>
          <h2>Änderungsverlauf</h2>
          {history.length === 0 && <p>Keine Einträge.</p>}
          {history.length > 0 && (
            <TableScroll label="Tabelle der Änderungen">
              <table>
                <thead>
                  <tr>
                    <th scope="col">Zeitpunkt</th>
                    <th scope="col">Von</th>
                    <th scope="col">Aktion</th>
                    <th scope="col">Änderungen</th>
                  </tr>
                </thead>
                <tbody>
                  {history.map((entry) => (
                    <tr key={`${entry.occurredAt}-${entry.userName}-${entry.action}`}>
                      <td>{formatDateTime(entry.occurredAt)}</td>
                      <td>{entry.userName}</td>
                      <td>{entry.action === 'CREATED' ? 'Angelegt' : 'Geändert'}</td>
                      <td>
                        <ul>
                          {entry.changes.map((change) => (
                            <li key={change.field}>
                              {HISTORY_FIELDS[change.field]}
                              {change.field === 'LETTERHEAD' || change.field === 'DOCUMENT_TEXTS'
                                ? ' geändert'
                                : `: vorher ${historyValue(change.before)}, jetzt ${historyValue(change.after)}`}
                            </li>
                          ))}
                        </ul>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </TableScroll>
          )}
        </>
      )}
    </AdminPage>
  );
}
