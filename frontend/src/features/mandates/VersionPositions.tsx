/**
 * The positions of a closed version, narrowed by a filter (029 FR-001, FR-008). The table shows few
 * fields, so a matching row names where the term was found.
 */
import { matchText } from '../search/hitState';
import { TargetMark } from '../search/MissingPosition';
import { PositionFilterField } from '../search/PositionFilterField';
import type { Match } from '../search/positionMatch';
import { usePositionFilter } from '../search/usePositionFilter';
import { positionElementId, type TargetPosition } from '../search/useTargetPosition';
import { formatAmount } from '../../shared/format/amount';
import { SUM_FIELDS, type SumField } from './mandateFormValues';
import { sumLabel } from './sumGroups';
import type { VersionState } from './versionsApi';
import { TableScroll } from '../../shared/ui/TableScroll';
import './mandatePages.css';

/** Properties of {@link VersionPositions}. */
export interface VersionPositionsProps {
  /** The state of the version. */
  readonly state: VersionState;
  /** The position that a hit of the search opened. */
  readonly target: TargetPosition;
}

/**
 * The label of a sum named by a position.
 *
 * @param field the field name of the sum
 * @returns the label, or the name if unknown
 */
function sumName(field: string): string {
  return (SUM_FIELDS as readonly string[]).includes(field) ? sumLabel(field as SumField) : field;
}

/**
 * Where the term was found.
 *
 * @param props the properties
 * @param props.match why the position matches
 * @returns the places, or null if the title has all words
 */
function Places({ match }: { readonly match: Match }): React.JSX.Element | null {
  const lines = [
    ...match.places.map(matchText),
    ...match.surroundings.map((entry) => `${entry.label}: ${entry.name}`),
  ];
  return lines.length === 0 ? null : (
    <ul className="filter-places filter-only">
      {lines.map((line, index) => (
        <li key={index}>{line}</li>
      ))}
    </ul>
  );
}

/**
 * The positions with the filter.
 *
 * @param props the properties
 * @returns the field and the table
 */
export function VersionPositions(props: VersionPositionsProps): React.JSX.Element {
  const { state, target } = props;
  const filter = usePositionFilter(state, target);
  if (state.positions.length === 0) {
    return <p>Keine Positionen.</p>;
  }
  return (
    <>
      <PositionFilterField filter={filter} />
      <TableScroll label="Tabelle der Positionen">
        <table
          className={
            filter.active && filter.count === 0
              ? 'version-positions filtered-out'
              : 'version-positions'
          }
        >
          <thead>
            <tr>
              <th scope="col">Summe</th>
              <th scope="col">Titel</th>
              <th scope="col" className="amount">
                Anzahl
              </th>
              <th scope="col" className="amount">
                Betrag in €
              </th>
            </tr>
          </thead>
          <tbody>
            {state.positions.map((position) => {
              const match = filter.matchOf(position.id);
              const classes = [
                position.id === target.id ? 'target-position' : '',
                filter.shows(position.id) ? '' : 'filtered-out',
              ].filter((name) => name !== '');
              return (
                <tr
                  key={position.id}
                  id={positionElementId(position.id)}
                  tabIndex={-1}
                  className={classes.length === 0 ? undefined : classes.join(' ')}
                >
                  <td>{sumName(position.insuredSum)}</td>
                  <td>
                    {position.title}
                    {position.id === target.id && <TargetMark />}
                    {match !== undefined && <Places match={match} />}
                  </td>
                  <td className="amount">{position.quantity}</td>
                  <td className="amount">{formatAmount(position.amount)}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </TableScroll>
    </>
  );
}
