/**
 * Page "Aushändigung der Unterlagen" of the administration (033 US4, FR-010; contracts/ui.md).
 *
 * Administrators keep how many days before the closing of version 1 the documents may have been
 * handed over. An entry applies from its first day until the next one starts; the day of the
 * closing decides. Saving needs a renewed login; the server keeps a version and the history on the
 * page "Organisation".
 */
import { useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { formatDateTime } from '../../shared/format/date';
import { ResultMessage } from '../../shared/ui/ResultMessage';
import { Renewal } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import {
  changeHandoverRules,
  getAdminHandoverRules,
  type AdminHandoverRules,
} from './organisationApi';
import { RuleField } from './RuleField';
import { useRuleSetting } from './useRuleSetting';

/** An entry as typed. */
interface PeriodValues {
  readonly validFrom: string;
  readonly days: string;
}

/** Message for a number of days that is no whole number. */
const NO_NUMBER = 'Bitte eine ganze Zahl eintragen.';

/** Messages of the field errors by code. */
const CODE_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  INVALID_FORMAT: 'Bitte das Format prüfen.',
  INVALID_DATE: 'Das Datum liegt außerhalb des erlaubten Bereichs.',
  OUT_OF_RANGE: 'Erlaubt sind 1 bis 365 Tage.',
  FIRST_FROM: 'Der erste Eintrag gilt ab 01.01.1900.',
  OVERLAP: 'Ab diesem Tag gilt bereits ein anderer Eintrag.',
  TOO_MANY: 'Es sind höchstens 50 Einträge möglich.',
};

/**
 * The page.
 *
 * @returns the page
 */
export function HandoverRulesPage(): React.JSX.Element {
  const [periods, setPeriods] = useState<readonly PeriodValues[]>([]);
  const setting = useRuleSetting<AdminHandoverRules>({
    load: getAdminHandoverRules,
    /**
     * Puts the entries into the form.
     *
     * @param rules the rules
     */
    onRules: (rules) => {
      setPeriods(rules.periods.map(({ validFrom, days }) => ({ validFrom, days: String(days) })));
    },
    codeMessages: CODE_MESSAGES,
  });
  const { loaded, fieldErrors } = setting;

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
    const errors = periods.flatMap(({ days }, index) =>
      /^\d{1,4}$/.test(days.trim()) ? [] : [[`periods[${String(index)}].days`, NO_NUMBER]],
    );
    if (errors.length > 0) {
      setting.reject(Object.fromEntries(errors) as Record<string, string>);
      return;
    }
    await setting.save(
      () =>
        changeHandoverRules({
          version: loaded.version,
          periods: periods.map(({ validFrom, days }) => ({ validFrom, days: Number(days) })),
        }),
      'Die Regeln wurden gespeichert. Sie gelten für Abschlüsse ab dem jeweiligen Tag.',
    );
  }

  return (
    <AdminPage>
      <h1>Aushändigung der Unterlagen</h1>
      <p>
        Beim Abschließen von Version 1 gibt die Vertrauensperson an, wann sie Versicherungsschein
        und Satzung ausgehändigt hat. Der Tag darf nicht in der Zukunft liegen und höchstens die
        hier festgelegte Zahl von Tagen zurück.
      </p>
      <p>
        Es zählt der Eintrag, der am Tag des Abschlusses gilt. Ein Eintrag gilt, bis der nächste
        beginnt.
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
          Es gilt die Voreinstellung: höchstens 20 Tage. Sie wurde noch nicht geändert.
        </p>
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
                label="Höchstens Tage vor dem Abschluss"
                hint="1 bis 365"
                type="numeric"
                error={fieldErrors[`periods[${String(index)}].days`]}
                value={period.days}
                onChange={(days) => {
                  change(index, { days });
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
                setPeriods((current) => [...current, { validFrom: '', days: '' }]);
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
