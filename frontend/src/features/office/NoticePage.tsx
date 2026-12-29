/**
 * Page `/geschaeftsstelle/meldungen/:id`: a notice with its changes, certificate, termination and
 * queries (046 US1 to US3, FR-010 to FR-012, FR-020; contracts/ui.md: „Meldung“).
 *
 * Only a „Geschäftsführer“ has actions; the server enforces the same. Mandate data lives only in the
 * state of this page.
 */
import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Entry } from '../mandates/DetailEntry';
import { MandateNumbers } from '../transfers/MandateNumbers';
import { mandateCount, TRANSFER_REASONS } from '../transfers/transferTexts';
import { Certificates, TerminationState, VersionChanges } from './NoticeChanges';
import { NoticeQueries } from './NoticeQueries';
import {
  isUnread,
  loadProblem,
  missingMandate,
  NOTICE_KINDS,
  noticeProblem,
  UNREAD_ANSWER,
} from './noticeTexts';
import {
  askQuery,
  completeNotice,
  getNotice,
  reopenNotice,
  type OfficeNoticeDetails,
  type OfficeNoticeProgress,
} from './officeApi';

/** One attempt to load a notice; a new object for each. */
interface Request {
  readonly id: string;
}

/** The notice as last read. */
interface Loaded {
  readonly details: OfficeNoticeDetails | undefined;
  readonly failure: string | undefined;
  readonly busy: boolean;
  /** Reads the notice again and keeps the shown one until then. */
  readonly reload: () => void;
}

/**
 * Loads a notice.
 *
 * @param id the notice
 * @returns the notice and the way to read it again
 */
function useNotice(id: string): Loaded {
  const [request, setRequest] = useState<Request>({ id });
  const [details, setDetails] = useState<OfficeNoticeDetails | undefined>(undefined);
  const [answered, setAnswered] = useState<{ request: Request; failure?: string } | undefined>();

  useEffect(() => {
    let current = true;
    getNotice(request.id).then(
      (loaded) => {
        if (current) {
          setDetails(loaded);
          setAnswered({ request });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          const failure = loadProblem(
            error,
            'Die Meldung konnte nicht geladen werden. Bitte versuchen Sie es erneut.',
          );
          setAnswered({ request, failure });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [request]);

  const reload = useCallback(() => {
    setRequest({ id });
  }, [id]);
  const busy = answered?.request !== request;
  return { details, failure: busy ? undefined : answered.failure, busy, reload };
}

/**
 * The page; another notice starts anew, without the texts of the one before.
 *
 * @returns the page
 */
export function NoticePage(): React.JSX.Element {
  const { id = '' } = useParams();
  return <Notice key={id} id={id} />;
}

/**
 * One notice.
 *
 * @param props the properties
 * @param props.id the notice
 * @returns the page
 */
function Notice({ id }: { readonly id: string }): React.JSX.Element {
  const { state } = useSession();
  const { details, failure, busy, reload } = useNotice(id);
  const [result, setResult] = useState<Result | undefined>(undefined);
  const [acting, setActing] = useState(false);
  const manager = state?.roles?.includes('OFFICE_MANAGER') === true;

  /**
   * Carries out a step and reads the notice again.
   *
   * @param step the request
   * @param message describes the result
   */
  async function act(
    step: (noticeId: string) => Promise<OfficeNoticeProgress>,
    message: (progress: OfficeNoticeProgress) => string,
  ): Promise<void> {
    setActing(true);
    setResult(undefined);
    try {
      setResult(succeeded(message(await step(id))));
      reload();
    } catch (error: unknown) {
      if (isUnread(error)) {
        setResult(refused(UNREAD_ANSWER));
        reload();
      } else if (!(error instanceof SessionEndedError)) {
        setResult(refused(noticeProblem(error)));
      }
    } finally {
      setActing(false);
    }
  }

  /**
   * Sends a query; if an answer waits to be read, the notice is read again and the text stays.
   *
   * @param text the question
   */
  async function ask(text: string): Promise<void> {
    setResult(undefined);
    try {
      await askQuery(id, text);
    } catch (error: unknown) {
      if (isUnread(error)) {
        reload();
      }
      throw error;
    }
    setResult(succeeded('Die Rückfrage ist gesendet.'));
    reload();
  }

  return (
    <section aria-busy={busy || acting}>
      <h1>{details === undefined ? 'Meldung' : heading(details)}</h1>
      <ResultMessage result={result} />
      {busy && details === undefined && <p role="status">Meldung wird geladen …</p>}
      {failure !== undefined && (
        <>
          <p role="alert">{failure}</p>
          <button type="button" onClick={reload}>
            Erneut versuchen
          </button>
        </>
      )}
      {details !== undefined && (
        <>
          {details.notice.transfer === null ? (
            <>
              <NoticeContent details={details} />
              <NoticeQueries
                queries={details.queries}
                onAsk={manager && mayAsk(details) ? ask : undefined}
              />
            </>
          ) : (
            <TransferContent
              occurredAt={details.notice.occurredAt}
              transfer={details.notice.transfer}
            />
          )}
          <Handling progress={details.notice.progress} />
          {manager && (
            <NoticeAction
              progress={details.notice.progress}
              disabled={busy || acting}
              onComplete={() =>
                void act(completeNotice, ({ done }) =>
                  done !== null && done.by !== state.username
                    ? 'Die Meldung war schon erledigt.'
                    : 'Die Meldung ist erledigt.',
                )
              }
              onReopen={() => void act(reopenNotice, () => 'Die Meldung ist wieder offen.')}
            />
          )}
        </>
      )}
      <p>
        <Link to="/geschaeftsstelle">Zurück zu den Meldungen</Link>
      </p>
    </section>
  );
}

/**
 * Heading of a notice.
 *
 * @param details the notice
 * @returns the kind and, if known, the mandate number or how many mandates changed hands
 */
function heading(details: OfficeNoticeDetails): string {
  const { notice } = details;
  const kind = NOTICE_KINDS[notice.kind];
  if (notice.transfer !== null) {
    return `${kind}, ${mandateCount(notice.transfer.mandateNumbers.length)}`;
  }
  return notice.mandateNumber === null ? kind : `${kind}, Mandat ${String(notice.mandateNumber)}`;
}

/**
 * Tells whether a query is possible now.
 *
 * @param details the notice
 * @returns true if the mandate is available, the notice not done and no query open
 */
function mayAsk(details: OfficeNoticeDetails): boolean {
  const { notice } = details;
  const { status, query } = notice.progress;
  return notice.mandateState === 'AVAILABLE' && status !== 'DONE' && query !== 'OPEN';
}

/**
 * Who handed which mandates over to whom (049 FR-019).
 *
 * @param props the properties
 * @param props.occurredAt when the new trusted person accepted
 * @param props.transfer people, reason and mandates
 * @returns the entries and the mandate numbers
 */
function TransferContent(props: {
  readonly occurredAt: string;
  readonly transfer: NonNullable<OfficeNoticeDetails['notice']['transfer']>;
}): React.JSX.Element {
  const { from, to, reason, mandateNumbers } = props.transfer;
  return (
    <>
      <dl className="entries">
        <Entry label="Eingang">{formatDateTime(props.occurredAt)}</Entry>
        <Entry label="Bisherige Vertrauensperson">{from}</Entry>
        <Entry label="Neue Vertrauensperson">{to}</Entry>
        <Entry label="Grund">{TRANSFER_REASONS[reason]}</Entry>
      </dl>
      <MandateNumbers numbers={mandateNumbers} />
    </>
  );
}

/**
 * Whom the notice concerns and what it reports.
 *
 * @param props the properties
 * @param props.details the notice
 * @returns the entries and sections
 */
function NoticeContent(props: { readonly details: OfficeNoticeDetails }): React.JSX.Element {
  const { notice, version, certificate, signedCertificates, termination } = props.details;
  const aboutTermination = notice.kind === 'TERMINATED' || notice.kind === 'TERMINATION_LIFTED';
  return (
    <>
      <dl className="entries">
        <Entry label="Eingang">{formatDateTime(notice.occurredAt)}</Entry>
        {notice.policyholderName !== null && (
          <Entry label="Versicherungsnehmer">{notice.policyholderName}</Entry>
        )}
        {notice.trustedPerson !== null && (
          <Entry label="Vertrauensperson">{notice.trustedPerson}</Entry>
        )}
      </dl>
      {notice.mandateState !== 'AVAILABLE' && <p className="notice">{missingText(notice)}</p>}
      {version !== null && <VersionChanges version={version} />}
      {notice.mandateState === 'AVAILABLE' && (aboutTermination || termination !== null) && (
        <TerminationState termination={termination} />
      )}
      {version !== null && notice.mandateNumber !== null && (
        <Certificates
          noticeId={notice.id}
          mandateNumber={notice.mandateNumber}
          version={version.number}
          certificate={certificate}
          signed={signedCertificates}
        />
      )}
    </>
  );
}

/**
 * Why a notice shows no mandate data.
 *
 * @param notice the notice
 * @returns the German text
 */
function missingText(notice: OfficeNoticeDetails['notice']): string {
  return notice.kind === 'MANDATE_REMOVED'
    ? 'Das Mandat wurde nach einem Widerspruch oder als Fehlanlage gelöscht. Der Versicherungsschein ist nicht mehr gültig.'
    : `${missingMandate(notice.mandateState) ?? ''}.`;
}

/**
 * Who has seen and done the notice.
 *
 * @param props the properties
 * @param props.progress the state
 * @returns the section
 */
function Handling(props: { readonly progress: OfficeNoticeProgress }): React.JSX.Element {
  const { seen, done } = props.progress;
  return (
    <section>
      <h2>Bearbeitung</h2>
      <p>{seen === null ? 'Noch nicht gesehen.' : `Gesehen ${markText(seen)}`}</p>
      {done !== null && <p>Erledigt {markText(done)}</p>}
    </section>
  );
}

/**
 * When and by whom.
 *
 * @param mark the mark
 * @returns for example „am 12.03.2026, 10:15 von geschaeftsfuehrer.a“
 */
function markText(mark: NonNullable<OfficeNoticeProgress['seen']>): string {
  const time = `am ${formatDateTime(mark.at)}`;
  return mark.by === null ? time : `${time} von ${mark.by}`;
}

/**
 * The main action: done or open again.
 *
 * @param props the properties
 * @param props.progress the state
 * @param props.disabled whether a step is running
 * @param props.onComplete marks the notice as done
 * @param props.onReopen opens it again
 * @returns the button, with what it does to an open query
 */
function NoticeAction(props: {
  readonly progress: OfficeNoticeProgress;
  readonly disabled: boolean;
  readonly onComplete: () => void;
  readonly onReopen: () => void;
}): React.JSX.Element {
  const { progress, disabled, onComplete, onReopen } = props;
  if (progress.status === 'DONE') {
    return (
      <button type="button" disabled={disabled} onClick={onReopen}>
        Wieder öffnen
      </button>
    );
  }
  return (
    <>
      {progress.query === 'OPEN' && (
        <p>Die offene Rückfrage wird dabei ohne Antwort geschlossen.</p>
      )}
      <button type="button" className="primary" disabled={disabled} onClick={onComplete}>
        Als erledigt markieren
      </button>
    </>
  );
}
