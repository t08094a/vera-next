/**
 * Page `/mandate/ueberpruefung`: the own mandates whose insured sums are to be reviewed, the longest
 * waiting first (040 US1, FR-004; contracts/ui.md).
 *
 * Mandate data lives only in the state of this page, never in browser storage (FR-014).
 */
import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDate } from '../../shared/format/date';
import { TableScroll } from '../../shared/ui/TableScroll';
import { ListPages } from './ListPages';
import {
  listDueReviews,
  PRICE_SOURCE,
  reasonTexts,
  type DueReview,
  type DueReviewPage,
} from './sumReviewApi';

/** One request for a page; a new object for each attempt. */
interface PageRequest {
  readonly page: number;
}

/** The answer to a request. */
interface Answer {
  readonly request: PageRequest;
  readonly page?: DueReviewPage;
  readonly failure?: string;
}

/**
 * Describes why the list could not be loaded.
 *
 * @param error the error
 * @returns the German message
 */
function failureText(error: unknown): string {
  return error instanceof ApiProblem && error.code === 'USAGE_LIMIT_EXCEEDED'
    ? 'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.'
    : 'Die fälligen Mandate konnten nicht geladen werden.';
}

/**
 * The page.
 *
 * @returns the page
 */
export function SumReviewListPage(): React.JSX.Element {
  const [request, setRequest] = useState<PageRequest>({ page: 0 });
  const [answer, setAnswer] = useState<Answer | undefined>(undefined);

  useEffect(() => {
    let current = true;
    listDueReviews(request.page).then(
      (page) => {
        if (current) {
          setAnswer({ request, page });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setAnswer({ request, failure: failureText(error) });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [request]);

  const busy = answer?.request !== request;
  return (
    <section aria-busy={busy}>
      <h1>Zur Überprüfung fällig</h1>
      <p>
        Die Summen dieser Mandate sollten mit dem Mitglied überprüft werden, damit im Schadenfall
        keine Unterversicherung besteht.
      </p>
      {busy && <p role="status">Mandate werden geladen …</p>}
      {!busy && answer.failure !== undefined && (
        <>
          <p role="alert">{answer.failure}</p>
          <button
            type="button"
            onClick={() => {
              setRequest({ page: request.page });
            }}
          >
            Erneut versuchen
          </button>
        </>
      )}
      {answer?.page !== undefined && (
        <DueMandates
          page={answer.page}
          onPage={(page) => {
            setRequest({ page });
          }}
        />
      )}
      <p>
        <Link to="/mandate">Zur Mandatsliste</Link>
      </p>
    </section>
  );
}

/**
 * The loaded page of the list.
 *
 * @param props the properties
 * @param props.page the page
 * @param props.onPage opens another page
 * @returns messages, table and the way to the other pages
 */
function DueMandates(props: {
  readonly page: DueReviewPage;
  readonly onPage: (page: number) => void;
}): React.JSX.Element {
  const { items, page, size, totalItems, unreadableItems } = props.page;
  return (
    <>
      {unreadableItems > 0 && (
        <p role="alert">
          {unreadableItems === 1
            ? '1 Mandat konnte nicht gelesen werden und fehlt hier.'
            : `${String(unreadableItems)} Mandate konnten nicht gelesen werden und fehlen hier.`}
        </p>
      )}
      {items.length === 0 && unreadableItems === 0 && (
        <p>Zurzeit ist kein Mandat zur Überprüfung fällig.</p>
      )}
      {items.length > 0 && <DueTable items={items} />}
      {items.some(({ reasons }) => reasons.harvestValue !== null) && (
        <p className="hint">{PRICE_SOURCE}</p>
      )}
      <ListPages page={page} size={size} totalItems={totalItems} onPage={props.onPage} />
    </>
  );
}

/**
 * The table.
 *
 * @param props the properties
 * @param props.items the mandates
 * @returns the table in its scroll area
 */
function DueTable({ items }: { readonly items: readonly DueReview[] }): React.JSX.Element {
  return (
    <TableScroll label="Tabelle der fälligen Mandate" className="mandate-table">
      <table className="mandate-list">
        <thead>
          <tr>
            <th scope="col">Mandat</th>
            <th scope="col" className="policyholder">
              Versicherungsnehmer
            </th>
            <th scope="col">Zuletzt überprüft</th>
            <th scope="col">Grund</th>
            <th scope="col">Version in Bearbeitung</th>
          </tr>
        </thead>
        <tbody>
          {items.map((item) => (
            <tr key={item.mandateId}>
              <td>
                <Link to={`/mandate/${item.mandateId}`}>{item.mandateNumber}</Link>
              </td>
              <td className="policyholder">
                <Link to={`/mandate/${item.mandateId}`}>{item.policyholderName}</Link>
              </td>
              <td>{formatDate(item.lastReviewedOn)}</td>
              <td className="reasons">
                {reasonTexts(item.reasons).map((text) => (
                  <p key={text}>{text}</p>
                ))}
              </td>
              <td>{item.openVersion === null ? '–' : `Version ${String(item.openVersion)}`}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}
