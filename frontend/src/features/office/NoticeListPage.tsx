/**
 * Page `/geschaeftsstelle`: notices of new and changed mandates for the office (046 US1, FR-009;
 * contracts/ui.md: „Meldungen“). Mandate data lives only in the state of this page.
 */
import { useEffect, useId, useState } from 'react';
import { Link } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDateTime } from '../../shared/format/date';
import { StatusBadge } from '../../shared/ui/StatusBadge';
import { TableScroll } from '../../shared/ui/TableScroll';
import { ListPages } from '../mandates/ListPages';
import { loadProblem, missingMandate, NOTICE_KINDS, NOTICE_STATES, queryMark } from './noticeTexts';
import { mandateCount } from '../transfers/transferTexts';
import {
  listNotices,
  type NoticeSelection,
  type OfficeNotice,
  type OfficeNoticePage,
  type OfficeNoticeProgress,
} from './officeApi';

/** One request for a page; a new object for each attempt. */
interface PageRequest {
  readonly selection: NoticeSelection;
  readonly page: number;
}

/** The answer to a request. */
interface Answer {
  readonly request: PageRequest;
  readonly page?: OfficeNoticePage;
  readonly failure?: string;
}

/**
 * Loads the page of a request and drops answers to earlier ones.
 *
 * @param request the request
 * @returns the newest answer, possibly to an earlier request
 */
function useNotices(request: PageRequest): Answer | undefined {
  const [answer, setAnswer] = useState<Answer | undefined>(undefined);
  useEffect(() => {
    let current = true;
    listNotices(request.selection, request.page).then(
      (page) => {
        if (current) {
          setAnswer({ request, page });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          const failure = loadProblem(
            error,
            'Die Meldungen konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
          );
          setAnswer({ request, failure });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [request]);
  return answer;
}

/**
 * The page.
 *
 * @returns the page
 */
export function NoticeListPage(): React.JSX.Element {
  const id = useId();
  const [request, setRequest] = useState<PageRequest>({ selection: 'OPEN', page: 0 });
  const answer = useNotices(request);
  const busy = answer?.request !== request;
  // Rows of the other choice never stand below the new one.
  const shown = answer?.request.selection === request.selection ? answer.page : undefined;
  return (
    <section aria-busy={busy}>
      <h1>Meldungen</h1>
      <div className="field">
        <label htmlFor={id}>Status</label>
        <select
          id={id}
          value={request.selection}
          onChange={(event) => {
            setRequest({ selection: event.target.value as NoticeSelection, page: 0 });
          }}
        >
          <option value="OPEN">Offen</option>
          <option value="DONE">Erledigt</option>
        </select>
      </div>
      {busy && <p role="status">Meldungen werden geladen …</p>}
      {!busy && answer.failure !== undefined && (
        <>
          <p role="alert">{answer.failure}</p>
          <button
            type="button"
            onClick={() => {
              setRequest({ ...request });
            }}
          >
            Erneut versuchen
          </button>
        </>
      )}
      {shown?.items.length === 0 && (
        <p>
          {request.selection === 'OPEN'
            ? 'Es gibt keine offenen Meldungen.'
            : 'Es gibt noch keine erledigten Meldungen.'}
        </p>
      )}
      {shown !== undefined && shown.items.length > 0 && (
        <NoticeTable items={shown.items} done={request.selection === 'DONE'} />
      )}
      {shown !== undefined && (
        <ListPages
          page={shown.page}
          size={shown.size}
          totalItems={shown.totalItems}
          onPage={(page) => {
            setRequest({ ...request, page });
          }}
        />
      )}
    </section>
  );
}

/**
 * The table.
 *
 * @param props the properties
 * @param props.items the notices
 * @param props.done whether they are done, so the table also says by whom
 * @returns the table in its scroll area
 */
function NoticeTable(props: {
  readonly items: readonly OfficeNotice[];
  readonly done: boolean;
}): React.JSX.Element {
  return (
    <TableScroll label="Tabelle der Meldungen" className="mandate-table">
      <table className="mandate-list">
        <thead>
          <tr>
            <th scope="col">Eingang</th>
            <th scope="col">Art</th>
            <th scope="col">Mandat</th>
            <th scope="col" className="policyholder">
              Versicherungsnehmer
            </th>
            <th scope="col">Vertrauensperson</th>
            <th scope="col" className="amount">
              Gesamtsumme
            </th>
            <th scope="col">Status</th>
            {props.done && <th scope="col">Erledigt von</th>}
          </tr>
        </thead>
        <tbody>
          {props.items.map((notice) => (
            <tr key={notice.id}>
              <td>{formatDateTime(notice.occurredAt)}</td>
              <td className="kind">
                <Link to={`/geschaeftsstelle/meldungen/${notice.id}`}>
                  {NOTICE_KINDS[notice.kind]}
                </Link>
              </td>
              <td>
                {notice.transfer === null
                  ? (notice.mandateNumber ?? '–')
                  : mandateCount(notice.transfer.mandateNumbers.length)}
              </td>
              <td className="policyholder">
                {notice.transfer === null
                  ? (missingMandate(notice.mandateState) ?? notice.policyholderName)
                  : '–'}
              </td>
              <td>{notice.transfer?.to ?? notice.trustedPerson ?? '–'}</td>
              <td className="amount">
                {notice.totalSum === null ? '–' : `${formatAmount(notice.totalSum)} €`}
              </td>
              <td>
                <NoticeState progress={notice.progress} />
              </td>
              {props.done && <td>{notice.progress.done?.by ?? '–'}</td>}
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}

/**
 * State of a notice; what needs attention stands as a mark with text.
 *
 * @param props the properties
 * @param props.progress the state
 * @returns the texts
 */
function NoticeState(props: { readonly progress: OfficeNoticeProgress }): React.JSX.Element {
  const { progress } = props;
  const query = queryMark(progress);
  const state = NOTICE_STATES[progress.status];
  return (
    <>
      {progress.status === 'NEW' ? <StatusBadge state="running">{state}</StatusBadge> : state}
      {query !== undefined && (
        <>
          {' '}
          <StatusBadge state="terminated">{query}</StatusBadge>
        </>
      )}
    </>
  );
}
