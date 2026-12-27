/**
 * Page "Einzelstücke" of the administration (019 US3, FR-014, FR-015; contracts/ui.md).
 *
 * Administrators keep the rules for single items above the value limit in the dead stock: value
 * limit, share of use outside the farm, depreciation per calendar year and floor, each with
 * periods. A depreciation plan keeps the version valid on its first depreciation (FR-011), so a
 * change affects only plans whose first depreciation falls into the changed period. Saving needs
 * a renewed login; the server keeps a version and the history on the page "Organisation".
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatAmount, parseAmount } from '../../shared/format/amount';
import { formatDateTime } from '../../shared/format/date';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import {
  changeSingleItemRules,
  getAdminSingleItemRules,
  type AdminSingleItemRules,
} from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';

/** Messages of this page that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die Regeln prüfen.',
  STALE_VERSION:
    'Die Regeln wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** The values of a period. */
type PeriodField =
  | 'validFrom'
  | 'validUntil'
  | 'valueLimit'
  | 'outsideSharePercent'
  | 'depreciationPercent'
  | 'floor';

/** A period as typed, in German format. */
type PeriodValues = Readonly<Record<PeriodField, string>>;

/** Labels, hints and input kinds of the values. */
const FIELDS: readonly {
  readonly field: PeriodField;
  readonly label: string;
  readonly hint: string;
  readonly type: 'date' | 'amount' | 'percent';
}[] = [
  {
    field: 'validFrom',
    label: 'Gültig ab',
    hint: 'der erste Zeitraum ab 01.01.1900',
    type: 'date',
  },
  { field: 'validUntil', label: 'Gültig bis', hint: 'leer beim letzten Zeitraum', type: 'date' },
  {
    field: 'valueLimit',
    label: 'Wertgrenze (€)',
    hint: 'Regel gilt über diesem Betrag',
    type: 'amount',
  },
  {
    field: 'outsideSharePercent',
    label: 'Anteil außerhalb des Betriebs (%)',
    hint: '1 bis 99, eine Nachkommastelle',
    type: 'percent',
  },
  {
    field: 'depreciationPercent',
    label: 'Abschreibung je Kalenderjahr (%)',
    hint: '0,1 bis 100, eine Nachkommastelle',
    type: 'percent',
  },
  { field: 'floor', label: 'Untergrenze (€)', hint: 'nicht über der Wertgrenze', type: 'amount' },
];

/** Messages of the field errors by code. */
const CODE_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  INVALID_FORMAT: 'Bitte das Format prüfen.',
  INVALID_DATE: 'Das Datum liegt außerhalb des erlaubten Bereichs.',
  OUT_OF_RANGE: 'Der Wert liegt außerhalb des erlaubten Bereichs.',
  FLOOR_ABOVE_LIMIT: 'Die Untergrenze darf nicht über der Wertgrenze liegen.',
  FIRST_FROM: 'Der erste Zeitraum beginnt am 01.01.1900.',
  GAP: 'Zwischen den Zeiträumen darf keine Lücke sein.',
  OVERLAP: 'Die Zeiträume dürfen sich nicht überschneiden.',
  OPEN_END: 'Nur der letzte Zeitraum ist offen; alle anderen brauchen ein Ende.',
};

/**
 * The periods of the server in German format.
 *
 * @param rules the stored rules
 * @returns the values
 */
function typed(rules: AdminSingleItemRules): PeriodValues[] {
  return rules.periods.map((period) => ({
    validFrom: period.validFrom,
    validUntil: period.validUntil ?? '',
    valueLimit: formatAmount(period.valueLimit),
    outsideSharePercent: period.outsideSharePercent.replace('.', ','),
    depreciationPercent: period.depreciationPercent.replace('.', ','),
    floor: formatAmount(period.floor),
  }));
}

/**
 * An amount in API format; an invalid one goes unchanged to the server, which reports it.
 *
 * @param value the typed amount
 * @returns the amount
 */
function apiAmount(value: string): string {
  const parsed = parseAmount(value);
  return parsed.ok ? parsed.value : value.trim();
}

/**
 * The day after an ISO date.
 *
 * @param iso the date
 * @returns the next day, or empty for an invalid date
 */
function nextDay(iso: string): string {
  const day = new Date(`${iso}T00:00:00Z`);
  if (Number.isNaN(day.getTime())) {
    return '';
  }
  day.setUTCDate(day.getUTCDate() + 1);
  return day.toISOString().slice(0, 10);
}

/**
 * The page of the rules for single items.
 *
 * @returns the page
 */
export function SingleItemRulesPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const id = useId();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [loaded, setLoaded] = useState<AdminSingleItemRules | undefined>(undefined);
  const [periods, setPeriods] = useState<PeriodValues[]>([]);
  const [fieldErrors, setFieldErrors] = useState<Readonly<Record<string, string>>>({});
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    getAdminSingleItemRules().then(
      (rules) => {
        if (active) {
          setLoaded(rules);
          setPeriods(typed(rules));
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
      const found: Record<string, string> = {};
      for (const problem of error.fieldErrors) {
        const text = CODE_MESSAGES[problem.code];
        if (text !== undefined) {
          found[problem.field] = text;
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
   * Changes one value of a period.
   *
   * @param index the period
   * @param field the value
   * @param value the typed text
   */
  function change(index: number, field: PeriodField, value: string): void {
    setPeriods((current) =>
      current.map((period, at) => (at === index ? { ...period, [field]: value } : period)),
    );
  }

  /** Adds a period after the last one, from the day after its end, with its values. */
  function add(): void {
    setPeriods((current) => {
      const last = current[current.length - 1];
      if (last === undefined) {
        return current;
      }
      return [
        ...current,
        {
          ...last,
          validFrom: last.validUntil === '' ? '' : nextDay(last.validUntil),
          validUntil: '',
        },
      ];
    });
  }

  /**
   * Removes a period.
   *
   * @param index the period
   */
  function remove(index: number): void {
    setPeriods((current) => current.filter((_, at) => at !== index));
  }

  /**
   * Saves the rules.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined) {
      return;
    }
    setMessage(undefined);
    setFieldErrors({});
    setSaving(true);
    try {
      const saved = await changeSingleItemRules({
        version: loaded.version,
        periods: periods.map((period) => ({
          validFrom: period.validFrom.trim(),
          validUntil: period.validUntil.trim() === '' ? null : period.validUntil.trim(),
          valueLimit: apiAmount(period.valueLimit),
          outsideSharePercent: period.outsideSharePercent.trim().replace(',', '.'),
          depreciationPercent: period.depreciationPercent.trim().replace(',', '.'),
          floor: apiAmount(period.floor),
        })),
      });
      setLoaded(saved);
      if (saved.periods.length > 0) {
        setPeriods(typed(saved));
      }
      setMessage(
        succeeded(
          'Die Regeln wurden gespeichert. Laufende Abschreibungspläne behalten die Fassung zum Datum ihrer ersten Abschreibung.',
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
      <h1>Einzelstücke</h1>
      <p>
        Einzelstücke im Toten Inventar mit einem Betrag über der Wertgrenze werden in 2c jährlich
        abgeschrieben, wenn sie überwiegend außerhalb des Betriebs eingesetzt werden, zu einer
        fremdarbeitenden Bruchteilsgemeinschaft gehören oder der Betrieb gewerblich ist. Die frei
        werdenden Beträge gehen in die Vorsorgeversicherung.
      </p>
      <p>
        Ein Abschreibungsplan nutzt die Fassung, die zum Datum seiner ersten Abschreibung gilt. Eine
        Änderung wirkt deshalb nur auf Pläne, deren erste Abschreibung in den geänderten Zeitraum
        fällt.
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
          Es gilt die Voreinstellung: Wertgrenze 50.000 €, mehr als 50 % außerhalb, 10 % je
          Kalenderjahr, Untergrenze 50.000 €. Sie wurde noch nicht geändert.
        </p>
      )}
      <ResultMessage result={message} />
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Speichern der Regeln bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {loaded !== undefined && (
        <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
          {periods.map((period, index) => (
            <fieldset key={index}>
              <legend>Zeitraum {index + 1}</legend>
              {FIELDS.map(({ field, label, hint, type }) => {
                const path = `periods[${String(index)}].${field}`;
                const fieldId = `${id}-${String(index)}-${field}`;
                const error = fieldErrors[path];
                const described = [
                  `${fieldId}-hint`,
                  error === undefined ? undefined : `${fieldId}-error`,
                ]
                  .filter((part) => part !== undefined)
                  .join(' ');
                return (
                  <div className="field" key={field}>
                    <label htmlFor={fieldId}>{label}</label>
                    <input
                      id={fieldId}
                      type={type === 'date' ? 'date' : 'text'}
                      inputMode={type === 'date' ? undefined : 'decimal'}
                      autoComplete="off"
                      aria-invalid={error === undefined ? undefined : true}
                      aria-describedby={described}
                      value={period[field]}
                      onChange={(event) => {
                        change(index, field, event.target.value);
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
              {periods.length > 1 && (
                <button
                  type="button"
                  onClick={() => {
                    remove(index);
                  }}
                >
                  Zeitraum {index + 1} entfernen
                </button>
              )}
            </fieldset>
          ))}
          {fieldErrors.periods !== undefined && (
            <p className="field-error">{fieldErrors.periods}</p>
          )}
          <div className="actions">
            <button type="button" onClick={add}>
              Zeitraum hinzufügen
            </button>
          </div>
          <div className="actions">
            <button type="submit" className="primary" disabled={!renewed || saving}>
              Regeln speichern
            </button>
          </div>
        </form>
      )}
    </AdminPage>
  );
}
