/**
 * The found positions beside the page (026 FR-008 to FR-013, contracts/ui.md: Trefferliste). The
 * list stays while the user opens one hit after the other.
 */
import { useLocation } from 'react-router';
import { formatAmount } from '../../shared/format/amount';
import { LockableLink, LockedArea, usePageLock } from '../../shared/ui/PageLock';
import { SUM_FIELDS, type SumField } from '../mandates/mandateFormValues';
import { sumLabel } from '../mandates/sumGroups';
import { hitPath, mandateText, matchText, stateText } from './hitState';
import { usePositionSearch, type CurrentSearch } from './PositionSearchContext';
import type { PositionHit, SearchInput } from './searchApi';
import './search.css';

/**
 * Where was searched, for the heading.
 *
 * @param input the search
 * @returns for example „in allen Ihren Mandaten“
 */
function areaText(input: SearchInput): string {
  const { area } = input;
  if (area.kind === 'all') {
    return 'in allen Ihren Mandaten';
  }
  if (area.versionNumber !== undefined) {
    return `in Version ${String(area.versionNumber)}`;
  }
  return area.draft ? 'im Entwurf dieses Mandats' : 'in diesem Mandat';
}

/**
 * What was searched, after a complete search without hit (FR-013).
 *
 * @param input the search
 * @returns the sentences
 */
function searchedText(input: SearchInput): string {
  const { area, includeArchived, includeEarlierVersions } = input;
  if (area.kind === 'all') {
    const mandates = includeArchived ? 'aktiven und archivierten' : 'aktiven';
    const states = includeEarlierVersions
      ? 'im aktuellen Stand und in früheren Versionen'
      : 'im aktuellen Stand';
    return `Durchsucht wurden alle Ihre ${mandates} Mandate ${states}.`;
  }
  let state = area.draft ? 'der Entwurf dieses Mandats' : 'der aktuelle Stand dieses Mandats';
  if (area.versionNumber !== undefined) {
    state = `Version ${String(area.versionNumber)}`;
  }
  if (includeEarlierVersions) {
    return `Durchsucht wurden ${state} und die früheren Versionen.`;
  }
  const hint = area.hasEarlierVersions
    ? ' Mit „auch frühere Versionen“ suchen Sie auch in älteren Versionen.'
    : '';
  return `Durchsucht wurde ${state}.${hint}`;
}

/**
 * The announced outcome of a search.
 *
 * @param search the search
 * @returns the text; empty for an incomplete search without hit, which has its own message
 */
function outcomeText(search: CurrentSearch): string {
  const { result, input } = search;
  if (result === undefined) {
    return 'Suche läuft …';
  }
  if (result.total === 0) {
    // An incomplete search is never presented as „nothing there“ (FR-013).
    return result.complete ? `Keine Position gefunden. ${searchedText(input)}` : '';
  }
  if (result.total > result.hits.length) {
    const count = String(result.hits.length);
    return `Mehr als ${count} Treffer; gezeigt werden die ersten ${count}. Bitte genauer suchen.`;
  }
  return result.total === 1 ? '1 Treffer' : `${String(result.total)} Treffer`;
}

/**
 * The label of a sum named by a hit.
 *
 * @param field the field name of the sum
 * @returns the label, or the name if unknown
 */
function sumName(field: string): string {
  return (SUM_FIELDS as readonly string[]).includes(field) ? sumLabel(field as SumField) : field;
}

/**
 * One hit.
 *
 * @param props the properties
 * @param props.hit the hit
 * @param props.withMandate whether to name the mandate, in a search over all of them
 * @returns the entry
 */
function Hit({
  hit,
  withMandate,
}: {
  readonly hit: PositionHit;
  readonly withMandate: boolean;
}): React.JSX.Element {
  const { pathname, hash } = useLocation();
  const path = hitPath(hit);
  const open = `${pathname}${hash}` === path;
  const marks = [stateText(hit), mandateText(hit)].filter((text) => text !== undefined);
  const place = [sumName(hit.insuredSum), hit.buildingName, hit.groupName].filter(
    (text) => text !== null && text !== undefined,
  );
  return (
    <li>
      <LockableLink to={path} {...(open ? { 'aria-current': true } : {})}>
        {hit.title}
      </LockableLink>
      {open && <span className="badge"> geöffnet</span>}
      {marks.length > 0 && (
        <div>
          <strong>{marks.join(' · ')}</strong>
        </div>
      )}
      {withMandate && (
        <div>
          Mandat {hit.mandateNumber}, {hit.policyholderName}
        </div>
      )}
      <div>{place.join(' › ')}</div>
      <div>
        {hit.quantity === '1' ? '' : `${hit.quantity} × `}
        {formatAmount(hit.amount)} €
      </div>
      {hit.matches.map((match) => (
        <div key={match.field} className="preserve-lines">
          {matchText(match)}
        </div>
      ))}
    </li>
  );
}

/**
 * Moves the focus on before the list disappears with its button, so keyboard and screen reader do
 * not start again at the top (FR-019): to the search field, or to the page if it has none.
 */
function focusPage(): void {
  const field = document.querySelector<HTMLElement>('.position-search input[type="text"]');
  const main = document.querySelector<HTMLElement>('main');
  if (field !== null) {
    field.focus();
  } else if (main !== null) {
    main.tabIndex = -1;
    main.focus();
  }
}

/**
 * The list of hits.
 *
 * @returns the section, or nothing without a search
 */
export function PositionSearchResults(): React.JSX.Element | null {
  const search = usePositionSearch();
  const lock = usePageLock();
  const current = search?.current;
  if (search === undefined || current === undefined) {
    return null;
  }
  const { input, result, failure } = current;
  const options = [
    input.includeArchived ? 'auch archivierte Mandate' : undefined,
    input.includeEarlierVersions ? 'auch frühere Versionen' : undefined,
  ].filter((text) => text !== undefined);
  return (
    <section
      aria-label="Gefundene Positionen"
      aria-busy={result === undefined && failure === undefined}
      className="search-results"
      // Without a usable link only the list itself can take the focus, to scroll with the arrow keys.
      {...(lock.open ? { tabIndex: lock.covered ? -1 : 0 } : {})}
    >
      <LockedArea>
        <h2>
          Suche nach „{input.query}“ {areaText(input)}
        </h2>
        {options.length > 0 && <p className="hint">{options.join(', ')}</p>}
        <button
          type="button"
          onClick={() => {
            focusPage();
            search.close();
          }}
        >
          Trefferliste schließen
        </button>
        <p role="status">{failure === undefined ? outcomeText(current) : ''}</p>
        {failure !== undefined && <p role="alert">{failure}</p>}
        {result?.complete === false && (
          <p role="alert">
            Nicht alle Mandate konnten durchsucht werden. Das Ergebnis ist unvollständig.
          </p>
        )}
        {result !== undefined && result.hits.length > 0 && (
          <ul>
            {result.hits.map((hit) => (
              <Hit
                key={`${hit.mandateId}:${hit.positionId}`}
                hit={hit}
                withMandate={input.area.kind === 'all'}
              />
            ))}
          </ul>
        )}
      </LockedArea>
    </section>
  );
}
