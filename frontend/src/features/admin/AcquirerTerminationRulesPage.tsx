/**
 * Page "Sonderkündigung" of the administration (042 US5, FR-018; contracts/ui.md).
 *
 * Administrators keep how many months the acquirer of a farm has for an extraordinary termination.
 * The day on which the period of the acquirer begins decides which entry applies.
 */
import { NumberPeriodsPage, type NumberPeriod, type NumberPeriods } from './NumberPeriodsPage';
import {
  changeAcquirerTerminationRules,
  getAdminAcquirerTerminationRules,
  type AdminAcquirerTerminationRules,
} from './organisationApi';

/**
 * The entries of the page.
 *
 * @param rules the rules of the server
 * @returns the entries
 */
function toPeriods(rules: AdminAcquirerTerminationRules): NumberPeriods {
  return {
    ...rules,
    periods: rules.periods.map(({ validFrom, months }) => ({ validFrom, value: months })),
  };
}

/**
 * Loads the entries.
 *
 * @returns the entries
 */
async function load(): Promise<NumberPeriods> {
  return toPeriods(await getAdminAcquirerTerminationRules());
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
    await changeAcquirerTerminationRules({
      version,
      periods: periods.map(({ validFrom, value }) => ({ validFrom, months: value })),
    }),
  );
}

/**
 * The page.
 *
 * @returns the page
 */
export function AcquirerTerminationRulesPage(): React.JSX.Element {
  return (
    <NumberPeriodsPage
      title="Sonderkündigung"
      defaultHint="Es gilt die Voreinstellung: 1 Monat. Sie wurde noch nicht geändert."
      valueField="months"
      valueLabel="Frist in Monaten"
      valueHint="1 bis 12"
      outOfRange="Erlaubt sind 1 bis 12 Monate."
      savedMessage="Die Regeln wurden gespeichert. Sie gelten für Fristen, die ab dem jeweiligen Tag beginnen."
      load={load}
      save={save}
    >
      <p>
        Nach einer Hofübergabe kann der Erwerber den Vertrag innerhalb dieser Frist außerordentlich
        kündigen, mit sofortiger Wirkung oder zum Ende des Jahres. Die Frist beginnt mit dem
        Übergang, bei späterer Kenntnis des Erwerbers mit dem Tag der Kenntnis.
      </p>
      <p>
        Es zählt der Eintrag, der am ersten Tag der Frist gilt. Ein Eintrag gilt, bis der nächste
        beginnt.
      </p>
    </NumberPeriodsPage>
  );
}
