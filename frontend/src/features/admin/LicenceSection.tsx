/**
 * Section „Zulassung als Versicherer“ of the page „Organisation“ (043 US3, FR-020 to FR-022;
 * contracts/ui.md): the optional licence number in the head of the product information sheet.
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { changeLicenceNumber, getLicenceNumber, type LicenceNumber } from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';

/** Messages of this section that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die Zulassungsnummer prüfen.',
  STALE_VERSION:
    'Die Zulassungsnummer wurde inzwischen geändert. Der aktuelle Stand wurde geladen.',
};

/** Messages at the field by code. */
const FIELD_MESSAGES: Readonly<Record<string, string>> = {
  TOO_LONG: 'Höchstens 60 Zeichen.',
  INVALID_CHARACTERS: 'Erlaubt sind Buchstaben, Ziffern, Leerzeichen und . - / ( ).',
};

/** Properties of the section. */
export interface LicenceSectionProps {
  /** Whether the administrator logged in again within the last minutes. */
  readonly renewed: boolean;
  /** Called when the server asks for a renewed login. */
  readonly onRenewalNeeded: () => void;
}

/**
 * The section.
 *
 * @param props the properties
 * @returns the section
 */
export function LicenceSection(props: LicenceSectionProps): React.JSX.Element {
  const { renewed, onRenewalNeeded } = props;
  const id = useId();
  const [loaded, setLoaded] = useState<LicenceNumber | undefined>(undefined);
  const [number, setNumber] = useState('');
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [error, setError] = useState<string | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);

  /**
   * Takes the stored number into the field.
   *
   * @param stored the number of the server
   */
  function show(stored: LicenceNumber): void {
    setLoaded(stored);
    setNumber(stored.number ?? '');
  }

  useEffect(() => {
    let active = true;
    getLicenceNumber().then(
      (stored) => {
        if (active) {
          show(stored);
        }
      },
      (problem: unknown) => {
        if (active && !(problem instanceof SessionEndedError)) {
          setFailure(adminProblemText(problem));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Shows why the number was not saved; a conflict loads the current one.
   *
   * @param problem the error
   */
  function failed(problem: unknown): void {
    if (problem instanceof SessionEndedError) {
      return;
    }
    setFailure(adminProblemText(problem, OVERRIDES));
    if (needsRenewal(problem)) {
      onRenewalNeeded();
    } else if (problem instanceof ApiProblem) {
      const code = problem.fieldErrors.find(({ field }) => field === 'number')?.code;
      setError(code === undefined ? undefined : FIELD_MESSAGES[code]);
      if (problem.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
  }

  /**
   * Saves the number; an empty field removes it.
   *
   * @param event the submit event
   * @param version the version read before
   */
  async function save(event: SyntheticEvent<HTMLFormElement>, version: number): Promise<void> {
    event.preventDefault();
    setSaving(true);
    setMessage(undefined);
    setFailure(undefined);
    setError(undefined);
    try {
      const stored = await changeLicenceNumber(number.trim() === '' ? null : number, version);
      show(stored);
      setMessage(
        stored.number === null
          ? 'Die Zulassungsnummer wurde entfernt.'
          : 'Die Zulassungsnummer wurde gespeichert.',
      );
    } catch (problem: unknown) {
      failed(problem);
    } finally {
      setSaving(false);
    }
  }

  return (
    <section aria-labelledby={`${id}-heading`} className="box">
      <h2 id={`${id}-heading`}>Zulassung als Versicherer</h2>
      <p>
        Die Zulassungsnummer steht im Kopf des Informationsblatts zu Versicherungsprodukten. Ohne
        Nummer entfällt die Zeile.
      </p>
      {loaded === undefined && failure === undefined && <p aria-busy="true">Wird geladen …</p>}
      {loaded !== undefined && (
        <form
          method="post"
          autoComplete="off"
          onSubmit={(event) => void save(event, loaded.version)}
        >
          <div className="field">
            <label htmlFor={id}>Zulassungsnummer (freiwillig)</label>
            <input
              id={id}
              type="text"
              autoComplete="off"
              aria-invalid={error !== undefined}
              aria-describedby={error === undefined ? undefined : `${id}-error`}
              value={number}
              onChange={(event) => {
                setNumber(event.target.value);
              }}
            />
            {error !== undefined && (
              <p id={`${id}-error`} className="field-error">
                {error}
              </p>
            )}
          </div>
          <button type="submit" className="primary" disabled={!renewed || saving}>
            Zulassungsnummer speichern
          </button>
          {!renewed && <p className="hint">Zum Ändern bitte zuerst erneut anmelden.</p>}
          {loaded.lastChangedAt !== undefined && (
            <p>
              Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von{' '}
              {loaded.lastChangedBy ?? 'unbekannt'}.
            </p>
          )}
        </form>
      )}
      {message !== undefined && (
        <p role="status" className="success">
          {message}
        </p>
      )}
      {failure !== undefined && <p role="alert">{failure}</p>}
    </section>
  );
}
