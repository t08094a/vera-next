/**
 * Field to search positions (026 FR-001, contracts/ui.md: Suchfeld): on the list in all own
 * mandates, on a mandate or version only there. The search starts with the button or Enter, never
 * while typing.
 */
import { useId, useState } from 'react';
import { usePositionSearch } from './PositionSearchContext';
import { queryProblem, type SearchArea } from './searchApi';
import './search.css';

/** Properties of {@link PositionSearchForm}. */
export interface PositionSearchFormProps {
  /** Where the field searches. */
  readonly area: SearchArea;
}

/**
 * The label of the field; it names the searched area.
 *
 * @param area the area
 * @returns the label
 */
function labelOf(area: SearchArea): string {
  if (area.kind === 'all') {
    return 'Positionen in allen Ihren Mandaten suchen';
  }
  if (area.versionNumber !== undefined) {
    return `Positionen in Version ${String(area.versionNumber)} suchen`;
  }
  return area.draft
    ? 'Positionen im Entwurf dieses Mandats suchen'
    : 'Positionen in diesem Mandat suchen';
}

/**
 * Tells whether two areas are the same field, so the term is still shown after going back.
 *
 * @param one an area
 * @param other another area
 * @returns true if they are
 */
function sameField(one: SearchArea, other: SearchArea): boolean {
  if (one.kind === 'all' || other.kind === 'all') {
    return one.kind === other.kind;
  }
  return one.mandateId === other.mandateId && one.versionNumber === other.versionNumber;
}

/**
 * The search form.
 *
 * @param props the area
 * @returns the form, or nothing outside of the application frame
 */
export function PositionSearchForm(props: PositionSearchFormProps): React.JSX.Element | null {
  const { area } = props;
  const search = usePositionSearch();
  const id = useId();
  const shown =
    search?.current !== undefined && sameField(search.current.input.area, area)
      ? search.current.input
      : undefined;
  const [query, setQuery] = useState(shown?.query ?? '');
  const [includeArchived, setIncludeArchived] = useState(shown?.includeArchived ?? false);
  const [includeEarlierVersions, setIncludeEarlierVersions] = useState(
    shown?.includeEarlierVersions ?? false,
  );
  const [problem, setProblem] = useState<string | undefined>(undefined);
  if (search === undefined) {
    return null;
  }
  const { start } = search;
  const earlierOffered = area.kind === 'all' || area.hasEarlierVersions;

  /** Checks the term and starts the search. */
  function submit(): void {
    const term = query.trim();
    const refused = queryProblem(term);
    setProblem(refused);
    if (refused === undefined) {
      start({
        query: term,
        area,
        includeArchived: area.kind === 'all' && includeArchived,
        includeEarlierVersions: earlierOffered && includeEarlierVersions,
      });
    }
  }

  return (
    <form
      role="search"
      className="position-search"
      noValidate
      onSubmit={(event) => {
        event.preventDefault();
        submit();
      }}
    >
      <label htmlFor={`${id}-query`}>{labelOf(area)}</label>{' '}
      <input
        id={`${id}-query`}
        type="text"
        value={query}
        autoComplete="off"
        spellCheck={false}
        aria-invalid={problem !== undefined}
        aria-describedby={problem === undefined ? `${id}-hint` : `${id}-problem ${id}-hint`}
        onChange={(event) => {
          setQuery(event.target.value);
        }}
      />{' '}
      <button type="submit">Suchen</button>
      {problem !== undefined && (
        <p id={`${id}-problem`} role="alert">
          {problem}
        </p>
      )}
      <p id={`${id}-hint`} className="hint">
        Zum Beispiel Kennzeichen, Hersteller oder Bezeichnung
        {area.kind === 'all' && ', auch zusammen mit Name, Raum oder Gebäude: „huber traktor“'}
      </p>
      {area.kind === 'all' && (
        <label>
          <input
            type="checkbox"
            checked={includeArchived}
            onChange={(event) => {
              setIncludeArchived(event.target.checked);
            }}
          />{' '}
          auch archivierte Mandate
        </label>
      )}{' '}
      {earlierOffered && (
        <label>
          <input
            type="checkbox"
            checked={includeEarlierVersions}
            onChange={(event) => {
              setIncludeEarlierVersions(event.target.checked);
            }}
          />{' '}
          auch frühere Versionen
        </label>
      )}
    </form>
  );
}
