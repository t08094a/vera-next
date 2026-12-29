/**
 * Section „Mandatsliste“ of the page `/mandate` (028 contracts/ui.md): filter, number of mandates,
 * messages, table and pages.
 */
import { useId } from 'react';
import { ListPages } from './ListPages';
import type { ListedStatus } from './mandateListApi';
import { useMandateListSelection } from './MandateListContext';
import { MandateListFilter } from './MandateListFilter';
import { MandateListTable } from './MandateListTable';
import { useMandateList, type MandateList } from './useMandateList';

/** Messages of an empty list without term by status (028 FR-007). */
const EMPTY: Readonly<Record<ListedStatus, string>> = {
  RUNNING: 'Sie haben keine laufenden Mandate.',
  TERMINATED: 'Sie haben keine gekündigten Mandate.',
  ARCHIVED: 'Sie haben keine archivierten Mandate.',
  ALL: 'Sie haben noch keine Mandate.',
};

/**
 * The number of listed mandates (FR-006). Without term it counts all of the status, also those that
 * cannot be read.
 *
 * @param list the list
 * @returns the text; empty before the first answer
 */
function countText(list: MandateList): string {
  const { page, request } = list;
  if (page === undefined) {
    return '';
  }
  if (request !== undefined && request.query !== '') {
    return `${String(page.totalItems)} von ${String(page.totalInStatus)} Mandaten`;
  }
  return page.totalInStatus === 1 ? '1 Mandat' : `${String(page.totalInStatus)} Mandate`;
}

/**
 * Why the list is empty (FR-007). With unreadable mandates it says nothing, because one of them
 * could match (FR-014).
 *
 * @param list the list
 * @returns the text, or undefined
 */
function emptyText(list: MandateList): string | undefined {
  const { page, request } = list;
  if (page === undefined || request === undefined) {
    return undefined;
  }
  if (page.items.length > 0 || page.unreadableItems > 0) {
    return undefined;
  }
  return request.query === '' ? EMPTY[request.status] : 'Kein Mandat passt zum Filter.';
}

/**
 * Number, progress and messages.
 *
 * @param props the properties
 * @param props.list the list
 * @returns the messages
 */
function Messages({ list }: { readonly list: MandateList }): React.JSX.Element {
  const { page, failure, busy, slow } = list;
  const unreadable = page?.unreadableItems ?? 0;
  const empty = emptyText(list);
  return (
    <>
      <div className="list-state">
        <p role="status">{countText(list)}</p>
        {/* Two live regions, so a slow request is announced without repeating the number. */}
        <p role="status">{slow && 'Liste wird geladen'}</p>
        {busy && !slow && (
          <p>{page === undefined ? 'Mandate werden geladen …' : 'wird aktualisiert …'}</p>
        )}
      </div>
      {failure !== undefined && (
        <p role="alert">
          {failure}
          {page !== undefined && ' Die Liste zeigt noch den vorigen Stand.'}
        </p>
      )}
      {unreadable > 0 && (
        <p role="alert">
          {unreadable === 1
            ? '1 Mandat konnte nicht gelesen werden und fehlt in dieser Liste.'
            : `${String(unreadable)} Mandate konnten nicht gelesen werden und fehlen in dieser Liste.`}
        </p>
      )}
      {empty !== undefined && <p className="empty">{empty}</p>}
    </>
  );
}

/**
 * The section. Another account never sees the list of the previous one (028 FR-017).
 *
 * @returns the section
 */
export function MandateListSection(): React.JSX.Element {
  return <AccountList key={useMandateListSelection().account} />;
}

/**
 * The section of one account.
 *
 * @returns the section
 */
function AccountList(): React.JSX.Element {
  const id = useId();
  const { choice, select } = useMandateListSelection();
  const { sort, direction } = choice.request;
  /**
   * Opens a page.
   *
   * @param page its number
   */
  const openPage = (page: number): void => {
    select({ page });
  };
  const list = useMandateList(choice.request, openPage);
  const { page, busy } = list;
  return (
    <section aria-labelledby={id} aria-busy={busy} className="mandate-section">
      <h2 id={id}>Mandatsliste</h2>
      <MandateListFilter />
      <Messages list={list} />
      {page !== undefined && page.items.length > 0 && (
        <MandateListTable
          items={page.items}
          sort={sort}
          direction={direction}
          onSort={(column, next) => {
            select({ sort: column, direction: next });
          }}
        />
      )}
      {page !== undefined && (
        <ListPages
          page={page.page}
          size={page.size}
          totalItems={page.totalItems}
          onPage={openPage}
        />
      )}
    </section>
  );
}
