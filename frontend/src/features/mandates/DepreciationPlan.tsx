/**
 * The depreciation plans of the single items above the value limit on the mandate page (spec 019
 * US2, FR-010, FR-013; contracts/ui.md: Mandatsseite). The server computes the plans; the page only
 * shows them, also in print.
 */
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import type { Mandate } from './mandateFormValues';
import { germanPercent } from './singleItem';
import { valueBasis } from './sumGroups';
import { TableScroll } from '../../shared/ui/TableScroll';
import './mandatePages.css';

/** The plans of a mandate as the API carries them. */
type Depreciation = NonNullable<Mandate['depreciation']>;

/** One plan. */
type Plan = Depreciation['plans'][number];

/** Properties of the section. */
export interface DepreciationPlansProps {
  /** The mandate with its plans; without plans nothing is shown. */
  readonly mandate: Mandate;
}

/**
 * The index of the row valid on a day: the last row from on or before it.
 *
 * @param plan the plan
 * @param day the day, ISO date
 * @returns the index, or -1 before the first depreciation
 */
function currentRow(plan: Plan, day: string): number {
  let index = -1;
  plan.rows.forEach((row, at) => {
    if (row.from <= day) {
      index = at;
    }
  });
  return index;
}

/**
 * The section „Abschreibung der Einzelstücke“.
 *
 * @param props the mandate
 * @returns the section, or nothing without plans
 */
export function DepreciationPlans(props: DepreciationPlansProps): React.JSX.Element | null {
  const { mandate } = props;
  const depreciation = mandate.depreciation;
  if (depreciation === undefined || depreciation.plans.length === 0) {
    return null;
  }
  const basis = valueBasis(mandate.content.vatDeductible, 'deadStockSingleItems');
  const positions = mandate.positions ?? [];
  return (
    <section aria-label="Abschreibung der Einzelstücke" className="depreciation box">
      <h2>Abschreibung der Einzelstücke</h2>
      <p className="hint">
        Die Abschreibung ändert den Versicherungsschein nicht; die frei werdenden Beträge gehen in
        die Vorsorgeversicherung, die Gesamtsumme bleibt gleich.
        {basis !== undefined && ` Beträge ${basis}.`}
      </p>
      {depreciation.plans.map((plan) => {
        const title =
          positions.find((position) => position.id === plan.positionId)?.title ?? 'Einzelstück';
        const current = currentRow(plan, depreciation.today.date);
        return (
          <section key={plan.positionId} aria-label={title} className="depreciation-plan">
            <h3>{title}</h3>
            <p>
              Erste Abschreibung zum {formatDate(plan.firstDepreciationOn)};{' '}
              {germanPercent(plan.rules.depreciationPercent)} % je Kalenderjahr, Untergrenze{' '}
              {formatAmount(plan.rules.floor).replace(/,00$/, '')} €
            </p>
            <TableScroll label={`Abschreibung ${title}`}>
              <table>
                <thead>
                  <tr>
                    <th scope="col">ab</th>
                    <th scope="col" className="amount">
                      Abschreibung
                    </th>
                    <th scope="col" className="amount">
                      Versicherungssumme
                    </th>
                    <th scope="col" className="amount">
                      in die Vorsorge (kumuliert)
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {plan.rows.map((row, index) => (
                    <tr key={row.from} aria-current={index === current ? 'date' : undefined}>
                      <td>{formatDate(row.from)}</td>
                      <td className="amount">
                        {formatAmount(row.amount)} €{row.capped && ' (gekappt)'}
                      </td>
                      <td className="amount">{formatAmount(row.insuredSum)} €</td>
                      <td className="amount">{formatAmount(row.precautionaryTotal)} €</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </TableScroll>
          </section>
        );
      })}
    </section>
  );
}
