/**
 * Page "Überprüfung der Summen" of the administration (040 US4, FR-010; contracts/ui.md).
 *
 * Administrators keep after how many years, how long after a review without a change and from which deviation of the harvest value VERA
 * reminds of a review of the insured sums. An entry applies from its first day until the next one
 * starts; the current day decides. Saving needs a renewed login; the server keeps a version and the
 * history on the page "Organisation".
 */
import { useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { formatDateTime } from '../../shared/format/date';
import { ResultMessage } from '../../shared/ui/ResultMessage';
import { Renewal } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import {
  changeSumReviewRules,
  getAdminSumReviewRules,
  type AdminSumReviewRules,
} from './organisationApi';
import { RuleField } from './RuleField';
import { useRuleSetting } from './useRuleSetting';

/** An entry as typed. */
interface PeriodValues {
  readonly validFrom: string;
  readonly years: string;
  readonly yearsAfterReview: string;
  readonly harvestDeviationPercent: string;
}

/** Message for a value that is no whole number. */
const NO_NUMBER = 'Bitte eine ganze Zahl eintragen.';

/** The fields with whole numbers. */
const NUMBERS = ['years', 'yearsAfterReview', 'harvestDeviationPercent'] as const;

/** Messages of the field errors by code. */
const CODE_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  INVALID_FORMAT: 'Bitte das Format prüfen.',
  INVALID_DATE: 'Das Datum liegt außerhalb des erlaubten Bereichs.',
  OUT_OF_RANGE: 'Der Wert liegt außerhalb des erlaubten Bereichs.',
  FIRST_FROM: 'Der erste Eintrag gilt ab 01.01.1900.',
  OVERLAP: 'Ab diesem Tag gilt bereits ein anderer Eintrag.',
  TOO_MANY: 'Es sind höchstens 50 Einträge möglich.',
};

/**
 * The page.
 *
 * @returns the page
 */
export function SumReviewRulesPage(): React.JSX.Element {
  const [periods, setPeriods] = useState<readonly PeriodValues[]>([]);
  const setting = useRuleSetting<AdminSumReviewRules>({
    load: getAdminSumReviewRules,
    /**
     * Puts the entries into the form.
     *
     * @param rules the rules
     */
    onRules: (rules) => {
      setPeriods(
        rules.periods.map(({ validFrom, years, yearsAfterReview, harvestDeviationPercent }) => ({
          validFrom,
          years: String(years),
          yearsAfterReview: String(yearsAfterReview),
          harvestDeviationPercent: String(harvestDeviationPercent),
        })),
      );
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
    const errors = periods.flatMap((period, index) =>
      NUMBERS.filter((field) => !/^\d{1,4}$/.test(period[field].trim())).map((field) => [
        `periods[${String(index)}].${field}`,
        NO_NUMBER,
      ]),
    );
    if (errors.length > 0) {
      setting.reject(Object.fromEntries(errors) as Record<string, string>);
      return;
    }
    await setting.save(
      () =>
        changeSumReviewRules({
          version: loaded.version,
          periods: periods.map(
            ({ validFrom, years, yearsAfterReview, harvestDeviationPercent }) => ({
              validFrom,
              years: Number(years),
              yearsAfterReview: Number(yearsAfterReview),
              harvestDeviationPercent: Number(harvestDeviationPercent),
            }),
          ),
        }),
      'Die Regeln wurden gespeichert. Sie gelten ab dem jeweiligen Tag für alle Mandate.',
    );
  }

  return (
    <AdminPage>
      <h1>Überprüfung der Summen</h1>
      <p>
        VERA erinnert die Vertrauensperson, die Versicherungssummen eines Mandats mit dem Mitglied
        zu überprüfen: nach der hier festgelegten Zahl von Jahren seit der letzten Version, nach
        „Überprüft, keine Änderung“ nach einer eigenen Zahl von Jahren und wenn der Erntewert wegen
        veränderter Getreidepreise deutlich abweicht.
      </p>
      <p>
        Es zählt der Eintrag, der heute gilt, auch für ältere Versionen. Ein Eintrag gilt, bis der
        nächste beginnt. Der Erntewert wird nur verglichen, wenn der Abruf der Preise eingeschaltet
        ist.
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
          Es gilt die Voreinstellung: 5 Jahre, nach „Überprüft, keine Änderung“ 1 Jahr, und 20 %.
          Sie wurde noch nicht geändert.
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
                label="Erinnern nach Jahren"
                hint="1 bis 10"
                type="numeric"
                error={fieldErrors[`periods[${String(index)}].years`]}
                value={period.years}
                onChange={(years) => {
                  change(index, { years });
                }}
              />
              <RuleField
                label="Nach „Überprüft, keine Änderung“ wieder erinnern nach Jahren"
                hint="1 bis 10"
                type="numeric"
                error={fieldErrors[`periods[${String(index)}].yearsAfterReview`]}
                value={period.yearsAfterReview}
                onChange={(yearsAfterReview) => {
                  change(index, { yearsAfterReview });
                }}
              />
              <RuleField
                label="Abweichung des Erntewerts in Prozent"
                hint="5 bis 100"
                type="numeric"
                error={fieldErrors[`periods[${String(index)}].harvestDeviationPercent`]}
                value={period.harvestDeviationPercent}
                onChange={(harvestDeviationPercent) => {
                  change(index, { harvestDeviationPercent });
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
                setPeriods((current) => [
                  ...current,
                  { validFrom: '', years: '', yearsAfterReview: '', harvestDeviationPercent: '' },
                ]);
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
