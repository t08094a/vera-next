/**
 * Mandates whose contribution follows from the higher sum at the cutoff, on the page and as a sheet
 * for printing (027 US3; FR-009; contracts/ui.md).
 */
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import type { ContributionPreview, ContributionRaisedEntry } from './contributionApi';
import { PrintMark } from './PrintMark';
import { TableScroll } from '../../shared/ui/TableScroll';

/** The parts of a preview the list needs. */
type RaisedPreview = Pick<
  ContributionPreview,
  'fiscalYear' | 'referenceDate' | 'reductionCutoff' | 'raised'
>;

/** Properties of the list and the sheet. */
interface RaisedProps {
  /** The preview. */
  readonly preview: RaisedPreview;
}

/** Texts per kind of payment. */
const PAYMENTS: Readonly<Record<ContributionRaisedEntry['payment'], string>> = {
  DIRECT_DEBIT: 'Lastschrift',
  CASH: 'Barzahler',
  INVALID_BANK_ACCOUNT: 'Bankverbindung unvollständig',
};

/**
 * The list on the page, or a sentence if there is none.
 *
 * @param props the properties
 * @param props.preview the preview
 * @returns explanation and table
 */
export function RaisedList({ preview }: RaisedProps): React.JSX.Element {
  if (preview.raised.length === 0) {
    return <p>Keine. Bei allen Mandaten zählt die Gesamtsumme am gewählten Tag.</p>;
  }
  return (
    <>
      <Explanation preview={preview} />
      <TableScroll label="Tabelle der Mandate mit höherer Summe">
        <RaisedTable preview={preview} />
      </TableScroll>
    </>
  );
}

/**
 * The list for printing; hidden on screen by print.css.
 *
 * @param props the properties
 * @param props.preview the preview
 * @returns the sheet
 */
export function RaisedSheet({ preview }: RaisedProps): React.JSX.Element {
  return (
    <article className="print-sheet" aria-hidden="true">
      <h1>Beitrag {preview.fiscalYear.label}: Mandate mit höherer beitragsrelevanter Summe</h1>
      <PrintMark />
      <Explanation preview={preview} />
      <RaisedTable preview={preview} />
    </article>
  );
}

/**
 * Why these mandates are listed.
 *
 * @param props the properties
 * @param props.preview the preview
 * @returns the sentence
 */
function Explanation({ preview }: RaisedProps): React.JSX.Element {
  return (
    <p>
      Diese Mandate wurden nach dem {formatDate(preview.reductionCutoff)} reduziert. Für den Beitrag
      zählt noch die Summe vom Stichtag.
    </p>
  );
}

/**
 * The table with both sums.
 *
 * @param props the properties
 * @param props.preview the preview
 * @returns the table
 */
function RaisedTable({ preview }: RaisedProps): React.JSX.Element {
  return (
    <table>
      <thead>
        <tr>
          <th scope="col">Mandat</th>
          <th scope="col">Versicherungsnehmer</th>
          <th scope="col" className="amount">
            Gesamtsumme am {formatDate(preview.referenceDate)}
          </th>
          <th scope="col" className="amount">
            Beitragsrelevante Summe
          </th>
          <th scope="col" className="amount">
            Beitrag
          </th>
          <th scope="col">Zahlung</th>
        </tr>
      </thead>
      <tbody>
        {preview.raised.map((entry) => (
          <tr key={entry.mandateNumber}>
            <td>{entry.mandateNumber}</td>
            <td>{entry.policyholder}</td>
            <td className="amount">{formatAmount(entry.totalInsuredSum)} €</td>
            <td className="amount">{formatAmount(entry.contributionBasis)} €</td>
            <td className="amount">{formatAmount(entry.contribution)} €</td>
            <td>{PAYMENTS[entry.payment]}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
