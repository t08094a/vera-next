/**
 * Page "Aushändigung der Unterlagen" of the administration (033 US4, FR-010; contracts/ui.md).
 *
 * Administrators keep how many days before the closing of version 1, or of a version with a change
 * of the policyholder (042 FR-008), the documents may have been handed over; the day of the closing
 * decides.
 */
import { NumberPeriodsPage, type NumberPeriod, type NumberPeriods } from './NumberPeriodsPage';
import {
  changeHandoverRules,
  getAdminHandoverRules,
  type AdminHandoverRules,
} from './organisationApi';

/**
 * The entries of the page.
 *
 * @param rules the rules of the server
 * @returns the entries
 */
function toPeriods(rules: AdminHandoverRules): NumberPeriods {
  return {
    ...rules,
    periods: rules.periods.map(({ validFrom, days }) => ({ validFrom, value: days })),
  };
}

/**
 * Loads the entries.
 *
 * @returns the entries
 */
async function load(): Promise<NumberPeriods> {
  return toPeriods(await getAdminHandoverRules());
}

/**
 * Saves the entries.
 *
 * @param periods the entries
 * @param version the version read before
 * @returns the stored entries
 */
async function save(periods: readonly NumberPeriod[], version: number): Promise<NumberPeriods> {
  return toPeriods(
    await changeHandoverRules({
      version,
      periods: periods.map(({ validFrom, value }) => ({ validFrom, days: value })),
    }),
  );
}

/**
 * The page.
 *
 * @returns the page
 */
export function HandoverRulesPage(): React.JSX.Element {
  return (
    <NumberPeriodsPage
      title="Aushändigung der Unterlagen"
      defaultHint="Es gilt die Voreinstellung: höchstens 20 Tage. Sie wurde noch nicht geändert."
      valueField="days"
      valueLabel="Höchstens Tage vor dem Abschluss"
      valueHint="1 bis 365"
      outOfRange="Erlaubt sind 1 bis 365 Tage."
      savedMessage="Die Regeln wurden gespeichert. Sie gelten für Abschlüsse ab dem jeweiligen Tag."
      load={load}
      save={save}
    >
      <p>
        Beim Abschließen von Version 1 und von jeder Version mit einem Wechsel des
        Versicherungsnehmers gibt die Vertrauensperson an, wann sie Versicherungsschein und Satzung
        ausgehändigt hat. Der Tag darf nicht in der Zukunft liegen und höchstens die hier
        festgelegte Zahl von Tagen zurück.
      </p>
      <p>
        Es zählt der Eintrag, der am Tag des Abschlusses gilt. Ein Eintrag gilt, bis der nächste
        beginnt.
      </p>
    </NumberPeriodsPage>
  );
}
