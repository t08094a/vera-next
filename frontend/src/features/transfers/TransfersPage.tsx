/**
 * Page `/mandate/uebergaben`: offers to and from the logged in trusted person and what became of
 * them (049 US1 to US3, FR-006 to FR-011; contracts/ui.md: „Übergaben“).
 */
import { useId, useState } from 'react';
import { Link, useLocation } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Entry } from '../mandates/DetailEntry';
import { LoadState } from './LoadState';
import { MandateNumbers } from './MandateNumbers';
import { TransferTable } from './TransferTable';
import { decideTransfer, listTransfers, type Decision, type MandateTransfer } from './transferApi';
import { acceptedText, decisionProblem, mandateCount, TRANSFER_REASONS } from './transferTexts';
import { useLoaded } from './useLoaded';

/** A decision that waits for the confirmation. */
interface Question {
  readonly transfer: MandateTransfer;
  readonly decision: Decision;
}

/** Texts of a decision. */
interface DecisionTexts {
  /** Title of the question. */
  readonly title: string;
  /** What the decision leads to. */
  readonly consequence: string;
  /** Label of the button. */
  readonly label: string;
  /** Message afterwards. */
  readonly done: (transfer: MandateTransfer) => string;
}

/**
 * A message that is the same for every transfer.
 *
 * @param text the message
 * @returns the text whatever the transfer is
 */
function always(text: string): () => string {
  return () => text;
}

/** The decisions. */
const DECISIONS: Readonly<Record<Decision, DecisionTexts>> = {
  acceptance: {
    title: 'Übergabe annehmen',
    consequence: 'Sie sind danach für diese Mandate zuständig und sehen alle Angaben.',
    label: 'Annehmen',
    done: acceptedText,
  },
  refusal: {
    title: 'Übergabe ablehnen',
    consequence: 'Die Mandate bleiben bei der bisherigen Vertrauensperson.',
    label: 'Ablehnen',
    done: always('Die Übergabe ist abgelehnt.'),
  },
  withdrawal: {
    title: 'Übergabe zurückziehen',
    consequence: 'Die Mandate bleiben bei Ihnen. Sie können sie danach neu anbieten.',
    label: 'Zurückziehen',
    done: always('Die Übergabe ist zurückgezogen.'),
  },
};

/**
 * The page.
 *
 * @returns the page
 */
export function TransfersPage(): React.JSX.Element {
  const location = useLocation();
  const notice = (location.state as { notice?: string } | null)?.notice;
  const loaded = useLoaded(
    listTransfers,
    'Die Übergaben konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
  );
  const [result, setResult] = useState<Result | undefined>(
    notice === undefined ? undefined : succeeded(notice),
  );
  const [question, setQuestion] = useState<Question | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /**
   * Carries out a decision and loads the transfers again, also after a refusal.
   *
   * @param confirmed the decision
   */
  async function decide(confirmed: Question): Promise<void> {
    setSending(true);
    setResult(undefined);
    try {
      const closed = await decideTransfer(confirmed.transfer.id, confirmed.decision);
      setResult(succeeded(DECISIONS[confirmed.decision].done(closed)));
      loaded.reload();
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        setResult(refused(decisionProblem(error)));
        loaded.reload();
      }
    } finally {
      setSending(false);
      setQuestion(undefined);
    }
  }

  return (
    <section aria-busy={loaded.busy}>
      <h1>Übergaben</h1>
      <ResultMessage result={result} />
      <p>
        <Link to="/mandate/uebergaben/neu" className="primary">
          Mandate übergeben
        </Link>
      </p>
      <LoadState loaded={loaded} progress="Übergaben werden geladen …" />
      {loaded.value !== undefined && <Transfers transfers={loaded.value} onDecide={setQuestion} />}
      {question !== undefined && (
        <DecisionDialog
          question={question}
          sending={sending}
          onConfirm={() => void decide(question)}
          onCancel={() => {
            setQuestion(undefined);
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
 * The question before a decision.
 *
 * @param props the properties
 * @param props.question transfer and decision
 * @param props.sending whether the decision is on its way
 * @param props.onConfirm carries it out
 * @param props.onCancel changes nothing
 * @returns the dialog
 */
function DecisionDialog(props: {
  readonly question: Question;
  readonly sending: boolean;
  readonly onConfirm: () => void;
  readonly onCancel: () => void;
}): React.JSX.Element {
  const { transfer, decision } = props.question;
  const { title, consequence, label } = DECISIONS[decision];
  const count = mandateCount(transfer.mandateNumbers.length);
  return (
    <ConfirmDialog
      title={title}
      subject={
        transfer.direction === 'INCOMING'
          ? `${count} von ${transfer.from}`
          : `${count} an ${transfer.to}`
      }
      consequences={[consequence]}
      confirmLabel={label}
      reversible
      sending={props.sending}
      onConfirm={props.onConfirm}
      onCancel={props.onCancel}
    />
  );
}

/**
 * All transfers: what waits first, then what is closed.
 *
 * @param props the properties
 * @param props.transfers the transfers
 * @param props.onDecide asks before a decision
 * @returns the sections
 */
function Transfers(props: {
  readonly transfers: readonly MandateTransfer[];
  readonly onDecide: (question: Question) => void;
}): React.JSX.Element {
  const { transfers, onDecide } = props;
  const open = transfers.filter(({ status }) => status === 'OPEN');
  const closed = transfers.filter(({ status }) => status !== 'OPEN');
  if (transfers.length === 0) {
    return <p>Es gibt keine Übergaben.</p>;
  }
  return (
    <>
      <Offers
        title="An mich"
        transfers={open.filter(({ direction }) => direction === 'INCOMING')}
        onDecide={onDecide}
      />
      <Offers
        title="Von mir"
        transfers={open.filter(({ direction }) => direction === 'OUTGOING')}
        onDecide={onDecide}
      />
      {closed.length > 0 && (
        <>
          <h2>Abgeschlossen</h2>
          <TransferTable transfers={closed} />
        </>
      )}
    </>
  );
}

/**
 * Open offers in one direction.
 *
 * @param props the properties
 * @param props.title heading of the section
 * @param props.transfers the open offers
 * @param props.onDecide asks before a decision
 * @returns the section, or nothing without an offer
 */
function Offers(props: {
  readonly title: string;
  readonly transfers: readonly MandateTransfer[];
  readonly onDecide: (question: Question) => void;
}): React.JSX.Element | null {
  const titleId = useId();
  if (props.transfers.length === 0) {
    return null;
  }
  return (
    <section aria-labelledby={titleId}>
      <h2 id={titleId}>{props.title}</h2>
      {props.transfers.map((transfer) => (
        <Offer key={transfer.id} transfer={transfer} onDecide={props.onDecide} />
      ))}
    </section>
  );
}

/**
 * One open offer with its actions.
 *
 * @param props the properties
 * @param props.transfer the offer
 * @param props.onDecide asks before a decision
 * @returns the box
 */
function Offer(props: {
  readonly transfer: MandateTransfer;
  readonly onDecide: (question: Question) => void;
}): React.JSX.Element {
  const { transfer, onDecide } = props;
  const incoming = transfer.direction === 'INCOMING';
  const decisions: readonly Decision[] = incoming ? ['acceptance', 'refusal'] : ['withdrawal'];
  return (
    <div className="box">
      <dl className="entries">
        <Entry label={incoming ? 'Bisherige Vertrauensperson' : 'Neue Vertrauensperson'}>
          {incoming ? transfer.from : transfer.to}
        </Entry>
        <Entry label="Grund">{TRANSFER_REASONS[transfer.reason]}</Entry>
        <Entry label="Angeboten">{formatDateTime(transfer.offeredAt)}</Entry>
      </dl>
      {transfer.byStaff && (
        <p>angeboten durch die Geschäftsstelle oder Verwaltung, weil das Konto gesperrt ist</p>
      )}
      <MandateNumbers numbers={transfer.mandateNumbers} />
      <div className="actions">
        {decisions.map((decision) => (
          <button
            key={decision}
            type="button"
            onClick={() => {
              onDecide({ transfer, decision });
            }}
          >
            {DECISIONS[decision].label}
          </button>
        ))}
      </div>
    </div>
  );
}
