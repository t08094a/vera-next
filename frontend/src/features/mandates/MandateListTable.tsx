/**
 * Table of the mandate list (028 contracts/ui.md: Tabelle; FR-009 to FR-011). Every heading sorts;
 * on narrow screens the table scrolls in its own area, not the page.
 */
import { Link } from 'react-router';
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDay } from '../../shared/format/date';
import type { ListDirection, MandateListSort, MandateSummary } from './mandateListApi';
import './mandateList.css';
import { statusText } from './mandateStatus';

/** The columns in their order. */
const COLUMNS: readonly {
  readonly sort: MandateListSort;
  readonly label: string;
  readonly className?: string;
}[] = [
  { sort: 'MANDATE_NUMBER', label: 'Mandatsnummer' },
  { sort: 'POLICYHOLDER', label: 'Versicherungsnehmer' },
  { sort: 'CITY', label: 'PLZ und Ort' },
  { sort: 'VALID_FROM', label: 'Gültig ab' },
  { sort: 'TOTAL_SUM', label: 'Gesamtsumme', className: 'amount' },
  { sort: 'UPDATED_AT', label: 'Letzte Änderung' },
  { sort: 'STATUS', label: 'Status' },
];

/** Properties of {@link MandateListTable}. */
export interface MandateListTableProps {
  /** The entries of the page. */
  readonly items: readonly MandateSummary[];
  /** The column the list is sorted by. */
  readonly sort: MandateListSort;
  /** The direction. */
  readonly direction: ListDirection;
  /** Sorts by a column. */
  readonly onSort: (sort: MandateListSort, direction: ListDirection) => void;
}

/**
 * One heading with its button. The first choice sorts ascending, the next one turns around.
 *
 * @param props the properties of the table and the column
 * @returns the heading
 */
function SortHeading(
  props: Omit<MandateListTableProps, 'items'> & { readonly column: (typeof COLUMNS)[number] },
): React.JSX.Element {
  const { column, sort, direction, onSort } = props;
  const sorted = column.sort === sort;
  const ascending = direction === 'ASC';
  return (
    <th
      scope="col"
      className={column.className}
      aria-sort={sorted ? (ascending ? 'ascending' : 'descending') : undefined}
    >
      <button
        type="button"
        onClick={() => {
          onSort(column.sort, sorted && ascending ? 'DESC' : 'ASC');
        }}
      >
        {column.label}
        {sorted && <span aria-hidden="true"> {ascending ? '▲' : '▼'}</span>}
      </button>
    </th>
  );
}

/**
 * One mandate.
 *
 * @param props the properties
 * @param props.item the entry
 * @returns the row
 */
function Row({ item }: { readonly item: MandateSummary }): React.JSX.Element {
  return (
    <tr>
      <td>
        <Link to={`/mandate/${item.id}`}>{item.mandateNumber}</Link>
      </td>
      <td>{item.policyholderName}</td>
      <td>
        {item.postalCode} {item.city}
      </td>
      <td>{formatDate(item.validFrom)}</td>
      <td className="amount">
        {formatAmount(item.totalSum)} €{item.draft && ' (Entwurf)'}
      </td>
      <td>{formatDay(item.updatedAt)}</td>
      <td>{statusText(item.status, item.terminationKind, item.terminationEndsOn)}</td>
    </tr>
  );
}

/**
 * The table.
 *
 * @param props the properties
 * @returns the table in its scroll area
 */
export function MandateListTable(props: MandateListTableProps): React.JSX.Element {
  const { items, sort, direction, onSort } = props;
  return (
    // The keyboard can only scroll an area that takes the focus.
    <div className="table-scroll" role="region" aria-label="Tabelle der Mandate" tabIndex={0}>
      <table className="mandate-list">
        <thead>
          <tr>
            {COLUMNS.map((column) => (
              <SortHeading
                key={column.sort}
                column={column}
                sort={sort}
                direction={direction}
                onSort={onSort}
              />
            ))}
          </tr>
        </thead>
        <tbody>
          {items.map((item) => (
            <Row key={item.id} item={item} />
          ))}
        </tbody>
      </table>
    </div>
  );
}
