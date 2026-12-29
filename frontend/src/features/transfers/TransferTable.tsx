/** Table of transfers (049 FR-011, FR-016; contracts/ui.md: „Abgeschlossen“, „Liste der Übergaben“). */
import { formatDateTime } from '../../shared/format/date';
import { TableScroll } from '../../shared/ui/TableScroll';
import { MandateNumbers } from './MandateNumbers';
import type { AbsenceTransfer, MandateTransfer } from './transferApi';
import { keptBackText, TRANSFER_REASONS, TRANSFER_STATES } from './transferTexts';

/** Properties of {@link TransferTable}. */
export interface TransferTableProps {
  /** The transfers in their order. */
  readonly transfers: readonly (MandateTransfer | AbsenceTransfer)[];
  /** Takes an open transfer back; without it the table has no actions. */
  readonly onWithdraw?: (transfer: AbsenceTransfer) => void;
}

/**
 * The table.
 *
 * @param props the properties
 * @returns the table in its scroll area
 */
export function TransferTable(props: TransferTableProps): React.JSX.Element {
  const { transfers, onWithdraw } = props;
  return (
    <TableScroll label="Tabelle der Übergaben">
      <table>
        <thead>
          <tr>
            <th scope="col">Angeboten</th>
            <th scope="col">Von</th>
            <th scope="col">An</th>
            <th scope="col">Grund</th>
            <th scope="col">Stand</th>
            <th scope="col">Mandate</th>
            {onWithdraw !== undefined && <th scope="col">Aktion</th>}
          </tr>
        </thead>
        <tbody>
          {transfers.map((transfer) => (
            <tr key={transfer.id}>
              <td>{formatDateTime(transfer.offeredAt)}</td>
              <td>{transfer.from}</td>
              <td>{transfer.to}</td>
              <td>{TRANSFER_REASONS[transfer.reason]}</td>
              <td>
                <span>{TRANSFER_STATES[transfer.status]}</span>
                {transfer.decidedAt !== null && <p>{formatDateTime(transfer.decidedAt)}</p>}
              </td>
              <td>
                <MandateNumbers numbers={transfer.mandateNumbers} />
                {transfer.keptBack.length > 0 && <p>{keptBackText(transfer.keptBack)}</p>}
              </td>
              {onWithdraw !== undefined && (
                <td>
                  {transfer.status === 'OPEN' && (
                    <button
                      type="button"
                      aria-label={`Zurückziehen, Übergabe an ${transfer.to} vom ${formatDateTime(transfer.offeredAt)}`}
                      onClick={() => {
                        onWithdraw(transfer);
                      }}
                    >
                      Zurückziehen
                    </button>
                  )}
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}
