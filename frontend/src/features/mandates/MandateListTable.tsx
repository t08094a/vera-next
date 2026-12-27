/**
 * Table of the mandate list (028 contracts/ui.md: Tabelle; FR-009 to FR-011). Every heading sorts;
 * on narrow screens the table scrolls in its own area, not the page. Name and number open the mandate,
 * the rest of the row does nothing, and nothing loads a mandate in advance: each opening is logged
 * as an access (031 FR-022).
 */
import { Link } from 'react-router';
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDay } from '../../shared/format/date';
import { StatusBadge } from '../../shared/ui/StatusBadge';
import type { ListDirection, MandateListSort, MandateSummary } from './mandateListApi';
import './mandateList.css';
import { badgeState, statusText } from './mandateStatus';
import { TableScroll } from '../../shared/ui/TableScroll';

/** The columns in their order. */
const COLUMNS: readonly {
  readonly sort: MandateListSort;
  readonly label: React.ReactNode;
  readonly className?: string;
}[] = [
  { sort: 'MANDATE_NUMBER', label: 'Mandatsnummer' },
  {
    sort: 'POLICYHOLDER',
    // May break here, because the column is at most half as wide as the screen (031 FR-021).
    label: (
      <>
        Versicherungs
        <wbr />
        nehmer
      </>
    ),
    className: 'policyholder',
  },
  { sort: 'CITY', label: 'PLZ und Ort', className: 'place' },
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
  const path = `/mandate/${item.id}`;
  return (
    <tr>
      <td>
        <Link to={path}>{item.mandateNumber}</Link>
      </td>
      <td className="policyholder">
        <Link to={path}>{item.policyholderName}</Link>
      </td>
      <td className="place">
        {item.postalCode} {item.city}
      </td>
      <td>{formatDate(item.validFrom)}</td>
      <td className="amount">
        {formatAmount(item.totalSum)} €
        {item.draft && <span className="draft-mark"> (Entwurf)</span>}
      </td>
      <td>{formatDay(item.updatedAt)}</td>
      <td>
        <StatusBadge state={badgeState(item.status, item.terminationEndsOn)}>
          {statusText(item.status, item.terminationKind, item.terminationEndsOn)}
        </StatusBadge>
      </td>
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
    <TableScroll label="Tabelle der Mandate" className="mandate-table">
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
    </TableScroll>
  );
}
