/**
 * Page `/vorschlaege` „Meine Vorschläge“: own proposals for templates with their state (048 US1,
 * FR-004, FR-011; contracts/ui.md). Titles live only in the state of this page.
 */
import { useEffect, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';
import { areaLabel } from './positionTemplates';
import {
  listOwnProposals,
  markProposalsSeen,
  withdrawalProblemText,
  withdrawProposal,
  type OwnProposal,
} from './proposalsApi';
import { PROPOSAL_STATES, proposalResult } from './proposalTexts';

/**
 * Marks the decisions as seen, then loads the list. In this order a decision made in between stays
 * unseen and is announced again.
 *
 * @returns the proposals
 */
async function openProposals(): Promise<readonly OwnProposal[]> {
  try {
    await markProposalsSeen();
  } catch (error: unknown) {
    if (error instanceof SessionEndedError) {
      throw error;
    }
    // The notice stays; the list does not depend on it.
  }
  return listOwnProposals();
}

/**
 * The page.
 *
 * @returns the page
 */
export function OwnProposalsPage(): React.JSX.Element {
  const [proposals, setProposals] = useState<readonly OwnProposal[] | 'failed' | undefined>();
  const [reloads, setReloads] = useState(0);
  const [asked, setAsked] = useState<OwnProposal | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const heading = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    let current = true;
    openProposals().then(
      (loaded) => {
        if (current) {
          setProposals(loaded);
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setProposals('failed');
        }
      },
    );
    return () => {
      current = false;
    };
  }, [reloads]);

  /**
   * Withdraws a proposal and loads the list again. Its row disappears, so the focus goes to the
   * heading.
   *
   * @param proposal the proposal
   */
  async function withdraw(proposal: OwnProposal): Promise<void> {
    setSending(true);
    let result: Result;
    try {
      await withdrawProposal(proposal.id);
      result = succeeded(`Der Vorschlag „${proposal.title}“ wurde zurückgezogen.`);
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      result = refused(withdrawalProblemText(error));
    }
    // The dialog must be gone first, because it keeps the focus.
    flushSync(() => {
      setSending(false);
      setAsked(undefined);
      setMessage(result);
      setReloads((count) => count + 1);
    });
    heading.current?.focus();
  }

  return (
    <section aria-busy={proposals === undefined}>
      <h1 ref={heading} tabIndex={-1}>
        Meine Vorschläge
      </h1>
      <ResultMessage result={message} />
      {proposals === undefined && <p role="status">Vorschläge werden geladen …</p>}
      {proposals === 'failed' && (
        <>
          <p role="alert">
            Die Vorschläge konnten nicht geladen werden. Bitte versuchen Sie es erneut.
          </p>
          <button
            type="button"
            onClick={() => {
              setProposals(undefined);
              setReloads((count) => count + 1);
            }}
          >
            Erneut versuchen
          </button>
        </>
      )}
      {proposals !== undefined && proposals !== 'failed' && proposals.length === 0 && (
        <p>
          Sie haben noch nichts vorgeschlagen. Setzen Sie dazu im Formular einer Position ohne
          Vorlage den Haken „Für alle Vertrauenspersonen vorschlagen“.
        </p>
      )}
      {proposals !== undefined && proposals !== 'failed' && proposals.length > 0 && (
        <ProposalTable
          proposals={proposals}
          onWithdraw={(proposal) => {
            setMessage(undefined);
            setAsked(proposal);
          }}
        />
      )}
      {asked !== undefined && (
        <ConfirmDialog
          title="Vorschlag zurückziehen"
          subject={`„${asked.title}“, ${areaLabel(asked)}`}
          consequences={[
            'Der Vorschlag wird gelöscht; niemand entscheidet mehr darüber.',
            'Ihre Position bleibt unverändert.',
          ]}
          confirmLabel="Vorschlag zurückziehen"
          sending={sending}
          onConfirm={() => void withdraw(asked)}
          onCancel={() => {
            setAsked(undefined);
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
 * @param props.proposals the proposals, newest first
 * @param props.onWithdraw called to withdraw an open one
 * @returns the table in its scroll area
 */
function ProposalTable(props: {
  readonly proposals: readonly OwnProposal[];
  readonly onWithdraw: (proposal: OwnProposal) => void;
}): React.JSX.Element {
  return (
    <TableScroll label="Tabelle der Vorschläge">
      <table>
        <thead>
          <tr>
            <th scope="col">Titel</th>
            <th scope="col">Bereich</th>
            <th scope="col">Vorgeschlagen am</th>
            <th scope="col">Stand</th>
            <th scope="col">Ergebnis</th>
            <th scope="col">
              <span className="visually-hidden">Aktionen</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {props.proposals.map((proposal) => (
            <tr key={proposal.id}>
              <th scope="row">{proposal.title}</th>
              <td>{areaLabel(proposal)}</td>
              <td>{formatDateTime(proposal.proposedAt)}</td>
              <td>{PROPOSAL_STATES[proposal.status]}</td>
              <td className="preserve-lines">{proposalResult(proposal)}</td>
              <td>
                {proposal.status === 'OPEN' && (
                  <button
                    type="button"
                    aria-label={`Vorschlag „${proposal.title}“ zurückziehen`}
                    onClick={() => {
                      props.onWithdraw(proposal);
                    }}
                  >
                    Zurückziehen
                  </button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}
