/**
 * Page of the administration for a rule that is one whole number per period (033 FR-010, 042
 * FR-018). An entry applies from its first day until the next one starts. Saving needs a renewed
 * login; the server keeps a version and the history on the page "Organisation".
 */
import { useState, type ReactNode, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { formatDateTime } from '../../shared/format/date';
import { ResultMessage } from '../../shared/ui/ResultMessage';
import { Renewal } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import { RuleField } from './RuleField';
import { useRuleSetting } from './useRuleSetting';

/** One entry: its first day and its number. */
export interface NumberPeriod {
  readonly validFrom: string;
  readonly value: number;
}

/** The entries as stored. */
export interface NumberPeriods {
  readonly periods: readonly NumberPeriod[];
  /** 0 as long as the default was never changed. */
  readonly version: number;
  readonly lastChangedAt?: string | undefined;
  readonly lastChangedBy?: string | undefined;
}

/** Requests and texts of a rule. */
export interface NumberPeriodsPageProps {
  /** Title of the page. */
  readonly title: string;
  /** What the rule means. */
  readonly children: ReactNode;
  /** The default, shown until the first change. */
  readonly defaultHint: string;
  /** Name of the number in the answers of the server. */
  readonly valueField: string;
  /** Label of the number. */
  readonly valueLabel: string;
  /** Allowed range of the number. */
  readonly valueHint: string;
  /** Message for a number outside of the range. */
  readonly outOfRange: string;
  /** Message after saving. */
  readonly savedMessage: string;
  /**
   * Loads the entries.
   *
   * @returns the entries
   */
  readonly load: () => Promise<NumberPeriods>;
  /**
   * Replaces the entries.
   *
   * @param periods the entries
   * @param version the version read before
   * @returns the stored entries
   */
  readonly save: (periods: readonly NumberPeriod[], version: number) => Promise<NumberPeriods>;
}

/** An entry as typed. */
interface PeriodValues {
  readonly validFrom: string;
  readonly value: string;
}

/** Message for an input that is no whole number. */
const NO_NUMBER = 'Bitte eine ganze Zahl eintragen.';

/** Messages of the field errors by code, the same for every rule. */
const CODE_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  INVALID_FORMAT: 'Bitte das Format prüfen.',
  INVALID_DATE: 'Das Datum liegt außerhalb des erlaubten Bereichs.',
  FIRST_FROM: 'Der erste Eintrag gilt ab 01.01.1900.',
  OVERLAP: 'Ab diesem Tag gilt bereits ein anderer Eintrag.',
  TOO_MANY: 'Es sind höchstens 50 Einträge möglich.',
};

/**
 * The page.
 *
 * @param props the properties
 * @returns the page
 */
export function NumberPeriodsPage(props: NumberPeriodsPageProps): React.JSX.Element {
  const [periods, setPeriods] = useState<readonly PeriodValues[]>([]);
  const setting = useRuleSetting<NumberPeriods>({
    load: props.load,
    /**
     * Puts the entries into the form.
     *
     * @param rules the entries
     */
    onRules: (rules) => {
      setPeriods(
        rules.periods.map(({ validFrom, value }) => ({ validFrom, value: String(value) })),
      );
    },
    codeMessages: { ...CODE_MESSAGES, OUT_OF_RANGE: props.outOfRange },
  });
  const { loaded, fieldErrors } = setting;

  /**
   * The name of the number of an entry in the errors.
   *
   * @param index the entry
   * @returns the field path
   */
  const valuePath = (index: number): string => `periods[${String(index)}].${props.valueField}`;

  /**
   * Changes an entry.
   *
   * @param index the entry
   * @param values the changed values
   */
  function change(index: number, values: Partial<PeriodValues>): void {
    setPeriods((current) =>
      current.map((period, at) => (at === index ? { ...period, ...values } : period)),
    );
  }

  /**
   * Saves the entries.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined) {
      return;
    }
    const errors = periods.flatMap(({ value }, index) =>
      /^\d{1,4}$/.test(value.trim()) ? [] : [[valuePath(index), NO_NUMBER]],
    );
    if (errors.length > 0) {
      setting.reject(Object.fromEntries(errors) as Record<string, string>);
      return;
    }
    await setting.save(
      () =>
        props.save(
          periods.map(({ validFrom, value }) => ({ validFrom, value: Number(value) })),
          loaded.version,
        ),
      props.savedMessage,
    );
  }

  return (
    <AdminPage>
      <h1>{props.title}</h1>
      {props.children}
      {loaded?.lastChangedAt !== undefined && (
        <p>
          Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von {loaded.lastChangedBy}.
          Frühere Stände stehen im Änderungsverlauf der Seite{' '}
          <Link to="/verwaltung/organisation">Organisation</Link>.
        </p>
      )}
      {loaded !== undefined && loaded.lastChangedAt === undefined && (
        <p className="hint">{props.defaultHint}</p>
      )}
      <ResultMessage result={setting.message} />
      <Renewal
        {...setting.renewal}
        purpose="Vor dem Speichern der Regeln bitte erneut mit Passwort und Passkey anmelden."
      />
      {loaded !== undefined && (
        <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
          {periods.map((period, index) => (
            <fieldset key={index}>
              <legend>Eintrag {index + 1}</legend>
              <RuleField
                label="Gültig ab"
                hint={index === 0 ? 'der erste Eintrag immer ab 01.01.1900' : 'erster Tag'}
                type="date"
                readOnly={index === 0}
                error={fieldErrors[`periods[${String(index)}].validFrom`]}
                value={period.validFrom}
                onChange={(validFrom) => {
                  change(index, { validFrom });
                }}
              />
              <RuleField
                label={props.valueLabel}
                hint={props.valueHint}
                type="numeric"
                error={fieldErrors[valuePath(index)]}
                value={period.value}
                onChange={(value) => {
                  change(index, { value });
                }}
              />
              {index > 0 && (
                <button
                  type="button"
                  onClick={() => {
                    setPeriods((current) => current.filter((_, at) => at !== index));
                  }}
                >
                  Eintrag {index + 1} entfernen
                </button>
              )}
            </fieldset>
          ))}
          {fieldErrors.periods !== undefined && (
            <p className="field-error">{fieldErrors.periods}</p>
          )}
          <div className="actions">
            <button
              type="button"
              onClick={() => {
                setPeriods((current) => [...current, { validFrom: '', value: '' }]);
              }}
            >
              Eintrag hinzufügen
            </button>
          </div>
          <div className="actions">
            <button type="submit" className="primary" disabled={!setting.ready}>
              Regeln speichern
            </button>
          </div>
        </form>
      )}
    </AdminPage>
  );
}
