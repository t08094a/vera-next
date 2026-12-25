/**
 * Page `/mandate`: hint on the previous login (FR-053), list of the own mandates with switch
 * between active and archived ones, and the way to a new mandate (US3, FR-023, contracts/ui.md).
 *
 * The list holds no bank data. Mandate data lives only in the state of this page, never in
 * browser storage (FR-032).
 */
import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, apiRequest, SessionEndedError } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import { formatDate } from '../../shared/format/date';
import { PositionSearchForm } from '../search/PositionSearchForm';
import { DraftNotice } from '../drafts/DraftNotice';
import { getLegacyImportStatus } from './legacyImportApi';
import { statusText, type MandateStatus } from './mandateStatus';
import { RESTORE_PROBLEMS } from './restoreProblem';

/** A page of the list as the API returns it. */
type MandatePage = components['schemas']['MandatePage'];

/** Result of loading one page, remembered with the key of its request. */
interface Loaded {
  readonly key: string;
  readonly result?: MandatePage;
  readonly failure?: string;
}

/** The search of this page covers all own mandates (026 FR-001). */
const ALL_MANDATES = { kind: 'all' } as const;

/** Entries per page. */
const PAGE_SIZE = 50;

/** Messages of failed loads. */
const LOAD_PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
};

/**
 * Formats a time for the hint in German.
 *
 * @param iso the time from the server
 * @returns date and time in Europe/Berlin
 */
function formatTime(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/**
 * The mandate list page.
 *
 * @returns the page
 */
export function MandateListPage(): React.JSX.Element {
  const { state } = useSession();
  const location = useLocation();
  const notice = (location.state as { notice?: string } | null)?.notice;
  const previous = state?.previousLogin;
  const [status, setStatus] = useState<MandateStatus>('ACTIVE');
  const [page, setPage] = useState(0);
  const key = `${status}:${String(page)}`;
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);
  const shown = loaded?.key === key ? loaded : undefined;
  const result = shown?.result;
  const failure = shown?.failure;
  const [importEnabled, setImportEnabled] = useState(false);

  useEffect(() => {
    let current = true;
    // The link to the import only while an administrator has switched it on (024 contracts/ui.md).
    getLegacyImportStatus().then(
      (status) => {
        if (current) {
          setImportEnabled(status.enabled);
        }
      },
      () => {
        // Without answer the link stays hidden; the list itself does not depend on it.
      },
    );
    return () => {
      current = false;
    };
  }, []);

  useEffect(() => {
    let current = true;
    apiRequest<MandatePage>(
      'GET',
      `/api/mandates?status=${status}&page=${String(page)}&size=${String(PAGE_SIZE)}`,
    ).then(
      (page) => {
        if (current) {
          setLoaded({ key, result: page });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setLoaded({
            key,
            failure:
              (error instanceof ApiProblem ? LOAD_PROBLEMS[error.code] : undefined) ??
              'Die Mandate konnten nicht geladen werden. Bitte später erneut versuchen.',
          });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [key, status, page]);

  /**
   * Switches between active and archived mandates.
   *
   * @param next the status to show
   */
  function show(next: MandateStatus): void {
    setStatus(next);
    setPage(0);
  }

  const lastPage =
    result === undefined ? 0 : Math.max(0, Math.ceil(result.totalItems / PAGE_SIZE) - 1);

  return (
    <section>
      <h1>Meine Mandate</h1>
      <DraftNotice />
      {notice !== undefined && <p role="status">{notice}</p>}
      {previous?.failedAttemptsSince !== undefined && (
        <p className="previous-login">
          {previous.at === undefined || previous.at === null
            ? 'Dies ist Ihre erste Anmeldung.'
            : `Letzte Anmeldung: ${formatTime(previous.at)}.`}{' '}
          Fehlgeschlagene Anmeldeversuche seitdem: {previous.failedAttemptsSince}.
        </p>
      )}
      <p>
        <Link to="/mandate/neu">Neues Mandat</Link>
        {importEnabled && (
          <>
            {' · '}
            <Link to="/mandate/uebernahme">Aus dem Altsystem übernehmen</Link>
          </>
        )}
      </p>
      <PositionSearchForm area={ALL_MANDATES} />
      <div role="group" aria-label="Mandate anzeigen">
        <button
          type="button"
          aria-pressed={status === 'ACTIVE'}
          onClick={() => {
            show('ACTIVE');
          }}
        >
          Aktive
        </button>
        <button
          type="button"
          aria-pressed={status === 'ARCHIVED'}
          onClick={() => {
            show('ARCHIVED');
          }}
        >
          Archivierte
        </button>
      </div>
      {failure !== undefined && <p role="alert">{failure}</p>}
      {result === undefined && failure === undefined && (
        <p aria-busy="true">Mandate werden geladen …</p>
      )}
      {result?.items.length === 0 && (
        <p className="empty">
          {status === 'ACTIVE'
            ? 'Sie haben noch keine aktiven Mandate. Legen Sie mit „Neues Mandat“ das erste an.'
            : 'Es gibt keine archivierten Mandate.'}
        </p>
      )}
      {result !== undefined && result.items.length > 0 && (
        <table>
          <caption>{status === 'ACTIVE' ? 'Aktive Mandate' : 'Archivierte Mandate'}</caption>
          <thead>
            <tr>
              <th scope="col">Mandatsnummer</th>
              <th scope="col">Versicherungsnehmer</th>
              <th scope="col">Ort</th>
              <th scope="col">Gültig ab</th>
              <th scope="col">Status</th>
            </tr>
          </thead>
          <tbody>
            {result.items.map((item) => (
              <tr key={item.id}>
                <td>
                  <Link to={`/mandate/${item.id}`}>{item.mandateNumber}</Link>
                </td>
                <td>{item.policyholderName}</td>
                <td>{item.city}</td>
                <td>{formatDate(item.validFrom)}</td>
                <td>{statusText(item.status, item.terminationKind, item.terminationEndsOn)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {result !== undefined && lastPage > 0 && (
        <nav aria-label="Seiten">
          <button
            type="button"
            disabled={page === 0}
            onClick={() => {
              setPage(page - 1);
            }}
          >
            Vorherige Seite
          </button>
          <span>
            Seite {page + 1} von {lastPage + 1}
          </span>
          <button
            type="button"
            disabled={page >= lastPage}
            onClick={() => {
              setPage(page + 1);
            }}
          >
            Nächste Seite
          </button>
        </nav>
      )}
    </section>
  );
}
