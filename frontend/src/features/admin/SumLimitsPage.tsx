/**
 * Page "Prüfgrenzen" of the administration (013 US3, FR-010, FR-011; contracts/ui.md).
 *
 * Shows the fixed limits of the single values and lets administrators change the highest share
 * of the clearance and salvage costs and the usual range of the clearance work in sum 1 (014
 * FR-012). Saving needs a renewed login; the server keeps a version and
 * the history on the page "Organisation".
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import { changeSumLimits, getAdminSumLimits, type AdminSumLimits } from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';
import { ReferenceValuesSection } from './ReferenceValuesSection';

/** Messages of this page that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die Prüfgrenzen prüfen.',
  STALE_VERSION:
    'Die Prüfgrenzen wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** The three values of the page. */
type LimitField =
  | 'clearanceMaxPercent'
  | 'harvestClearanceMinPercent'
  | 'harvestClearanceMaxPercent'
  | 'versionValidFromMonths'
  | 'tractorValueLimit'
  | 'maxPositions'
  | 'firstMandateNumber';

/** Values as typed, in German format. */
type LimitValues = Readonly<Record<LimitField, string>>;

/** Messages of the field errors, by field and code. */
const FIELD_MESSAGES: Readonly<Record<LimitField, Readonly<Record<string, string>>>> = {
  clearanceMaxPercent: {
    REQUIRED: 'Bitte einen Prozentwert eingeben.',
    INVALID_FORMAT:
      'Bitte eine Zahl mit höchstens einer Nachkommastelle eingeben, zum Beispiel 15 oder 12,5.',
    OUT_OF_RANGE: 'Der Höchstanteil muss zwischen 1 und 50 % liegen.',
  },
  harvestClearanceMinPercent: {
    REQUIRED: 'Bitte einen Prozentwert eingeben.',
    INVALID_FORMAT:
      'Bitte eine Zahl mit höchstens einer Nachkommastelle eingeben, zum Beispiel 7,5.',
    OUT_OF_RANGE: 'Die Untergrenze muss zwischen 0 und 100 % und unter der Obergrenze liegen.',
  },
  harvestClearanceMaxPercent: {
    REQUIRED: 'Bitte einen Prozentwert eingeben.',
    INVALID_FORMAT:
      'Bitte eine Zahl mit höchstens einer Nachkommastelle eingeben, zum Beispiel 30.',
    OUT_OF_RANGE: 'Die Obergrenze muss zwischen 0 und 100 % liegen.',
  },
  versionValidFromMonths: {
    REQUIRED: 'Bitte eine Anzahl Monate eingeben.',
    INVALID_FORMAT: 'Bitte eine ganze Zahl eingeben, zum Beispiel 12.',
    OUT_OF_RANGE: 'Die Anzahl muss zwischen 1 und 36 Monaten liegen.',
  },
  tractorValueLimit: {
    REQUIRED: 'Bitte einen Betrag eingeben.',
    INVALID_FORMAT:
      'Bitte einen Betrag ohne Tausenderpunkt mit höchstens zwei Nachkommastellen eingeben, zum Beispiel 50000.',
    OUT_OF_RANGE: 'Der Betrag muss zwischen 0,01 € und 10.000.000 € liegen.',
  },
  maxPositions: {
    REQUIRED: 'Bitte eine Anzahl eingeben.',
    INVALID_FORMAT: 'Bitte eine ganze Zahl eingeben, zum Beispiel 5000.',
    OUT_OF_RANGE: 'Die Anzahl muss zwischen 100 und 10.000 liegen.',
  },
  firstMandateNumber: {
    REQUIRED: 'Bitte eine Mandatsnummer eingeben.',
    INVALID_FORMAT: 'Bitte eine fünfstellige Zahl eingeben, zum Beispiel 30000.',
    OUT_OF_RANGE: 'Die Nummer muss zwischen 10000 und 99999 liegen.',
  },
};

/** Labels and hints of the fields. */
const FIELDS: readonly {
  readonly field: LimitField;
  readonly label: string;
  readonly hint: string;
}[] = [
  {
    field: 'clearanceMaxPercent',
    label: 'Höchstanteil Aufräumungs- und Rettungskosten (%)',
    hint: '1 bis 50, eine Nachkommastelle',
  },
  {
    field: 'harvestClearanceMinPercent',
    label: 'Aufräumarbeiten im Erntewert: Untergrenze (%)',
    hint: '0 bis 100, eine Nachkommastelle; Vorgabe 7,5',
  },
  {
    field: 'harvestClearanceMaxPercent',
    label: 'Aufräumarbeiten im Erntewert: Obergrenze (%)',
    hint: '0 bis 100, eine Nachkommastelle; Vorgabe 30',
  },
  {
    field: 'versionValidFromMonths',
    label: '„Gültig ab“ einer Version höchstens … Monate in der Zukunft',
    hint: '1 bis 36 ganze Monate; Vorgabe 12 (Versionierung des Versicherungsscheins)',
  },
  {
    field: 'tractorValueLimit',
    label: 'Schlepper über … € (Zeile auf dem Versicherungsschein)',
    hint: 'Betrag in Euro ohne Tausenderpunkt; Vorgabe 50000',
  },
  {
    field: 'maxPositions',
    label: 'Höchstzahl der Positionen je Mandat',
    hint: '100 bis 10000; Vorgabe 5000',
  },
  {
    field: 'firstMandateNumber',
    label: 'Erste Nummer neuer Mandate',
    hint: '10000 bis 99999; Vorgabe 30000. Übernommene Mandate aus dem Altsystem behalten ihre Nummer, vergebene Nummern werden nie erneut vergeben.',
  },
];

/**
 * The values of the server in German format.
 *
 * @param limits the stored limits
 * @returns the values
 */
function typed(limits: AdminSumLimits): LimitValues {
  return {
    clearanceMaxPercent: limits.clearanceMaxPercent.replace('.', ','),
    harvestClearanceMinPercent: limits.harvestClearanceMinPercent.replace('.', ','),
    harvestClearanceMaxPercent: limits.harvestClearanceMaxPercent.replace('.', ','),
    versionValidFromMonths: String(limits.versionValidFromMonths),
    tractorValueLimit: limits.tractorValueLimit.replace('.', ','),
    maxPositions: String(limits.maxPositions),
    firstMandateNumber: String(limits.firstMandateNumber),
  };
}

/**
 * A typed value in API format.
 *
 * @param value the typed value
 * @returns the value with a dot
 */
function apiPercent(value: string): string {
  return value.trim().replace(',', '.');
}

/**
 * The page of the check limits.
 *
 * @returns the page
 */
export function SumLimitsPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const id = useId();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [loaded, setLoaded] = useState<AdminSumLimits | undefined>(undefined);
  const [values, setValues] = useState<LimitValues | undefined>(undefined);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<LimitField, string>>>({});
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    getAdminSumLimits().then(
      (limits) => {
        if (active) {
          setLoaded(limits);
          setValues(typed(limits));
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
      const found: Partial<Record<LimitField, string>> = {};
      for (const { field } of FIELDS) {
        const problem = error.fieldErrors.find((e) => e.field === field);
        const text = problem === undefined ? undefined : FIELD_MESSAGES[field][problem.code];
        if (text !== undefined) {
          found[field] = text;
        }
      }
      setFieldErrors(found);
      if (error.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
    setMessage(refused(adminProblemText(error, OVERRIDES)));
  }

  /**
   * Saves the share.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined || values === undefined) {
      return;
    }
    setMessage(undefined);
    setFieldErrors({});
    const months = values.versionValidFromMonths.trim();
    if (!/^[0-9]{1,2}$/.test(months)) {
      setFieldErrors({
        versionValidFromMonths:
          months === ''
            ? 'Bitte eine Anzahl Monate eingeben.'
            : 'Bitte eine ganze Zahl eingeben, zum Beispiel 12.',
      });
      return;
    }
    const positions = values.maxPositions.trim();
    const first = values.firstMandateNumber.trim();
    const wholeErrors: Partial<Record<LimitField, string>> = {};
    if (!/^[0-9]{1,5}$/.test(positions)) {
      wholeErrors.maxPositions =
        positions === ''
          ? 'Bitte eine Anzahl eingeben.'
          : 'Bitte eine ganze Zahl eingeben, zum Beispiel 5000.';
    }
    if (!/^[0-9]{5}$/.test(first)) {
      wholeErrors.firstMandateNumber =
        first === ''
          ? 'Bitte eine Mandatsnummer eingeben.'
          : 'Bitte eine fünfstellige Zahl eingeben, zum Beispiel 30000.';
    }
    if (Object.keys(wholeErrors).length > 0) {
      setFieldErrors(wholeErrors);
      return;
    }
    setSaving(true);
    try {
      const saved = await changeSumLimits({
        version: loaded.version,
        clearanceMaxPercent: apiPercent(values.clearanceMaxPercent),
        harvestClearanceMinPercent: apiPercent(values.harvestClearanceMinPercent),
        harvestClearanceMaxPercent: apiPercent(values.harvestClearanceMaxPercent),
        versionValidFromMonths: Number(months),
        tractorValueLimit: apiPercent(values.tractorValueLimit),
        maxPositions: Number(positions),
        firstMandateNumber: Number(first),
      });
      setLoaded(saved);
      setValues(typed(saved));
      setMessage(
        succeeded(
          'Die Prüfgrenzen wurden gespeichert. Sie gelten ab sofort für alle Mandate beim Anlegen und Bearbeiten.',
        ),
      );
    } catch (error: unknown) {
      failed(error);
    } finally {
      setSaving(false);
    }
  }

  return (
    <AdminPage>
      <h1>Prüfgrenzen</h1>
      <p>
        VERA weist bei den Einzelwerten auf ungewöhnliche Beträge hin. Diese Grenzen sind fest: Die
        Vorsorgeversicherung beträgt in der Regel höchstens 20 % der Gesamtsumme, die
        Feuerwehrkosten mindestens 5.000 € und die Aufräumungs- und Rettungskosten mindestens 7,5 %.
      </p>
      <p>
        Die Aufräumungs- und Rettungskosten sind gedeckelt: Liegt eine Eingabe über dem Höchstanteil
        der Gesamtsumme, setzt VERA den Höchstbetrag ein. Den Höchstanteil legen Sie hier fest.
      </p>
      <p>
        Bei den Erntewerten weist VERA darauf hin, wenn die Aufräumarbeiten außerhalb der üblichen
        Spanne der Summe 1 liegen. Die Spanne legen Sie hier fest.
      </p>
      {loaded?.lastChangedAt !== undefined && (
        <p>
          Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von {loaded.lastChangedBy}.
          Frühere Stände stehen im Änderungsverlauf der Seite{' '}
          <Link to="/verwaltung/organisation">Organisation</Link>.
        </p>
      )}
      {loaded !== undefined && loaded.lastChangedAt === undefined && (
        <p className="hint">
          Es gelten die Vorgaben von 15 % und 7,5 bis 30 %. Sie wurden noch nicht geändert.
        </p>
      )}
      <ResultMessage result={message} />
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Speichern der Prüfgrenzen bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {loaded !== undefined && values !== undefined && (
        <form
          method="post"
          autoComplete="off"
          className="box"
          onSubmit={(event) => void save(event)}
        >
          {FIELDS.map(({ field, label, hint }) => {
            const fieldId = `${id}-${field}`;
            const error = fieldErrors[field];
            const described = [
              `${fieldId}-hint`,
              error === undefined ? undefined : `${fieldId}-error`,
            ]
              .filter((part) => part !== undefined)
              .join(' ');
            return (
              <div className="field" key={field}>
                <label htmlFor={fieldId}>{label} *</label>
                <input
                  id={fieldId}
                  name={field}
                  inputMode="decimal"
                  autoComplete="off"
                  aria-required
                  aria-invalid={error !== undefined}
                  aria-describedby={described}
                  value={values[field]}
                  onChange={(event) => {
                    setValues({ ...values, [field]: event.target.value });
                  }}
                />
                <p id={`${fieldId}-hint`} className="hint">
                  {hint}
                </p>
                {error !== undefined && (
                  <p id={`${fieldId}-error`} className="field-error">
                    {error}
                  </p>
                )}
              </div>
            );
          })}
          <button type="submit" className="primary" disabled={!renewed || saving}>
            Prüfgrenzen speichern
          </button>
        </form>
      )}
      <ReferenceValuesSection />
    </AdminPage>
  );
}
