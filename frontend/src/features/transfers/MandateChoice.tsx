/**
 * Choice of the mandates to hand over (049 FR-001, FR-004, FR-014; contracts/ui.md: „Formular“).
 * What cannot be handed over stays visible with its reason.
 */
import { Link } from 'react-router';
import { TableScroll } from '../../shared/ui/TableScroll';
import type { TransferCandidate } from './transferApi';
import { ABSENCE_HINTS, mandateCount, OBSTACLES } from './transferTexts';

/** Names of the states of a mandate. */
const STATES: Readonly<Record<TransferCandidate['status'], string>> = {
  RUNNING: 'aktiv',
  TERMINATED: 'gekündigt',
  ARCHIVED: 'archiviert',
};

/** Properties of {@link MandateChoice}. */
export interface MandateChoiceProps {
  /** All mandates of the former trusted person. */
  readonly mandates: readonly TransferCandidate[];
  /** IDs of the chosen mandates. */
  readonly chosen: ReadonlySet<string>;
  /** Whether the person is absent: then unfinished work does not hold a mandate back. */
  readonly absence: boolean;
  /** Whether the reader may see the names of the policyholders. */
  readonly names: boolean;
  /** Replaces the choice. */
  readonly onChoose: (chosen: ReadonlySet<string>) => void;
}

/**
 * Tells whether a mandate can be handed over now.
 *
 * @param mandate the mandate
 * @param absence whether the former trusted person is absent
 * @returns true if it can be chosen
 */
export function selectable(mandate: TransferCandidate, absence: boolean): boolean {
  return absence ? !mandate.obstacles.includes('OFFERED') : mandate.obstacles.length === 0;
}

/**
 * The choice.
 *
 * @param props the properties
 * @returns the group with buttons and table
 */
export function MandateChoice(props: MandateChoiceProps): React.JSX.Element {
  const { mandates, chosen, absence, names, onChoose } = props;
  const possible = mandates.filter((mandate) => selectable(mandate, absence));
  const blocked = mandates.length - possible.length;

  /**
   * Adds or removes a mandate.
   *
   * @param id the mandate
   */
  function toggle(id: string): void {
    const next = new Set(chosen);
    if (!next.delete(id)) {
      next.add(id);
    }
    onChoose(next);
  }

  return (
    <fieldset>
      <legend>Mandate</legend>
      {blocked > 0 && (
        <p className="notice">
          {blocked === 1
            ? '1 Mandat kann noch nicht übergeben werden.'
            : `${mandateCount(blocked)} können noch nicht übergeben werden.`}
        </p>
      )}
      <div className="actions">
        <button
          type="button"
          onClick={() => {
            onChoose(new Set(possible.map(({ id }) => id)));
          }}
        >
          Alle wählen
        </button>
        <button
          type="button"
          onClick={() => {
            onChoose(new Set());
          }}
        >
          Auswahl aufheben
        </button>
        <p role="status">
          {chosen.size.toLocaleString('de-DE')} von {possible.length.toLocaleString('de-DE')}{' '}
          gewählt
        </p>
      </div>
      <TableScroll label="Mandate zur Übergabe" className="mandate-table">
        <table>
          <thead>
            <tr>
              <th scope="col">Auswahl</th>
              <th scope="col">Mandat</th>
              {names && <th scope="col">Versicherungsnehmer</th>}
              <th scope="col">Status</th>
              <th scope="col">Hinweis</th>
            </tr>
          </thead>
          <tbody>
            {mandates.map((mandate) => (
              <ChoiceRow
                key={mandate.id}
                mandate={mandate}
                checked={chosen.has(mandate.id)}
                absence={absence}
                names={names}
                onToggle={toggle}
              />
            ))}
          </tbody>
        </table>
      </TableScroll>
    </fieldset>
  );
}

/**
 * One mandate.
 *
 * @param props the properties
 * @param props.mandate the mandate
 * @param props.checked whether it is chosen
 * @param props.absence whether the former trusted person is absent
 * @param props.names whether the name of the policyholder is shown
 * @param props.onToggle adds or removes it
 * @returns the row
 */
function ChoiceRow(props: {
  readonly mandate: TransferCandidate;
  readonly checked: boolean;
  readonly absence: boolean;
  readonly names: boolean;
  readonly onToggle: (id: string) => void;
}): React.JSX.Element {
  const { mandate, absence } = props;
  const number = String(mandate.number);
  const hints = absence ? ABSENCE_HINTS : OBSTACLES;
  return (
    <tr>
      <td>
        <input
          type="checkbox"
          aria-label={`Mandat ${number} übergeben`}
          checked={props.checked}
          disabled={!selectable(mandate, absence)}
          onChange={() => {
            props.onToggle(mandate.id);
          }}
        />
      </td>
      <td>
        {!absence && mandate.obstacles.length > 0 ? (
          <Link to={`/mandate/${mandate.id}`}>{number}</Link>
        ) : (
          number
        )}
      </td>
      {props.names && <td>{mandate.policyholderName ?? 'nicht lesbar'}</td>}
      <td>{STATES[mandate.status]}</td>
      <td>{mandate.obstacles.map((obstacle) => hints[obstacle]).join(', ')}</td>
    </tr>
  );
}
