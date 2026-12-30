/**
 * Page `/geschaeftsstelle/vorschlaege`: proposals of all trusted persons for new templates (048 US2,
 * FR-005 to FR-012; contracts/ui.md: „Vorschläge“). Titles live only in the state of this page.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { Link } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ResultMessage, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';
import { ListPages } from '../mandates/ListPages';
import { KIND_LABELS } from '../mandates/positionsApi';
import { areaLabel, propertiesText } from '../mandates/positionTemplates';
import { PROPOSAL_STATES, proposalResult } from '../mandates/proposalTexts';
import { ProposalDecision, type Decision } from './ProposalDecision';
import {
  listProposals,
  type OfficeProposal,
  type ProposalPage,
  type ProposalSelection,
} from './proposalsApi';

/** One request for a page; a new object for each attempt. */
interface PageRequest {
  readonly selection: ProposalSelection;
  readonly page: number;
}

/** The answer to a request; without a page it failed. */
interface Answer {
  readonly request: PageRequest;
  readonly page?: ProposalPage;
}

/** The open dialog. */
interface Asked {
  readonly proposal: OfficeProposal;
  readonly decision: Decision;
}

/**
 * Loads the page of a request and drops answers to earlier ones.
 *
 * @param request the request
 * @returns the newest answer, possibly to an earlier request
 */
function useProposals(request: PageRequest): Answer | undefined {
  const [answer, setAnswer] = useState<Answer | undefined>(undefined);
  useEffect(() => {
    let current = true;
    listProposals(request.selection, request.page).then(
      (page) => {
        if (current) {
          setAnswer({ request, page });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setAnswer({ request });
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
export function ProposalListPage(): React.JSX.Element {
  const id = useId();
  const heading = useRef<HTMLHeadingElement>(null);
  const [request, setRequest] = useState<PageRequest>({ selection: 'OPEN', page: 0 });
  const [asked, setAsked] = useState<Asked | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const answer = useProposals(request);
  const busy = answer?.request !== request;
  // Rows of the other choice never stand below the new one.
  const shown = answer?.request.selection === request.selection ? answer.page : undefined;
  return (
    <section aria-busy={busy}>
      <h1 ref={heading} tabIndex={-1}>
        Vorschläge
      </h1>
      <p>
        Vertrauenspersonen schlagen freie Positionen als Vorlage für alle vor. Wer zuerst
        entscheidet, entscheidet endgültig.{' '}
        <Link to="/geschaeftsstelle/sonstige-positionen">Sonstige Positionen auswerten</Link>
      </p>
      <ResultMessage result={message} />
      <div className="field">
        <label htmlFor={id}>Stand</label>
        <select
          id={id}
          value={request.selection}
          onChange={(event) => {
            setMessage(undefined);
            setRequest({ selection: event.target.value as ProposalSelection, page: 0 });
          }}
        >
          <option value="OPEN">Offen</option>
          <option value="DECIDED">Entschieden</option>
        </select>
      </div>
      {busy && <p role="status">Vorschläge werden geladen …</p>}
      {!busy && answer.page === undefined && (
        <>
          <p role="alert">
            Die Vorschläge konnten nicht geladen werden. Bitte versuchen Sie es erneut.
          </p>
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
            ? 'Es gibt keine offenen Vorschläge.'
            : 'Es gibt noch keine entschiedenen Vorschläge.'}
        </p>
      )}
      {shown !== undefined && shown.items.length > 0 && (
        <ProposalTable
          items={shown.items}
          decided={request.selection === 'DECIDED'}
          onDecide={(proposal, decision) => {
            setMessage(undefined);
            setAsked({ proposal, decision });
          }}
        />
      )}
      {shown !== undefined && (
        <ListPages
          page={shown.page}
          size={shown.pageSize}
          totalItems={shown.totalItems}
          onPage={(page) => {
            setRequest({ ...request, page });
          }}
        />
      )}
      {asked !== undefined && (
        <ProposalDecision
          proposal={asked.proposal}
          decision={asked.decision}
          onDone={(result) => {
            // The dialog must be gone first, because it keeps the focus; the pressed button
            // disappears with its row.
            flushSync(() => {
              setAsked(undefined);
              setMessage(result);
              setRequest({ ...request });
            });
            heading.current?.focus();
          }}
          onCancel={() => {
            setAsked(undefined);
          }}
        />
      )}
    </section>
  );
}

/** The decisions with the texts of their buttons. */
const DECISIONS: readonly (readonly [Decision, string])[] = [
  ['accept', 'Annehmen'],
  ['merge', 'Zusammenführen'],
  ['reject', 'Ablehnen'],
];

/**
 * The table.
 *
 * @param props the properties
 * @param props.items the proposals
 * @param props.decided whether they are decided, so the table shows results instead of buttons
 * @param props.onDecide called with a proposal and the chosen decision
 * @returns the table in its scroll area
 */
function ProposalTable(props: {
  readonly items: readonly OfficeProposal[];
  readonly decided: boolean;
  readonly onDecide: (proposal: OfficeProposal, decision: Decision) => void;
}): React.JSX.Element {
  const { items, decided, onDecide } = props;
  return (
    <TableScroll label="Tabelle der Vorschläge">
      <table>
        <thead>
          <tr>
            <th scope="col">Titel</th>
            <th scope="col">Bereich</th>
            <th scope="col">Art</th>
            <th scope="col">Vertrauensperson</th>
            <th scope="col">Vorgeschlagen am</th>
            {decided ? (
              <>
                <th scope="col">Stand</th>
                <th scope="col">Ergebnis</th>
                <th scope="col">Entschieden von</th>
              </>
            ) : (
              <th scope="col">
                <span className="visually-hidden">Aktionen</span>
              </th>
            )}
          </tr>
        </thead>
        <tbody>
          {items.map((proposal) => (
            <tr key={proposal.id}>
              <th scope="row">{proposal.title}</th>
              <td>{areaLabel(proposal)}</td>
              <td>
                {[KIND_LABELS[proposal.kind], propertiesText(proposal)]
                  .filter((part) => part !== '')
                  .join(', ')}
              </td>
              <td>{proposal.proposedBy}</td>
              <td>{formatDateTime(proposal.proposedAt)}</td>
              {decided ? (
                <>
                  <td>{PROPOSAL_STATES[proposal.status]}</td>
                  <td className="preserve-lines">{proposalResult(proposal)}</td>
                  <td>
                    {proposal.decidedBy ?? '–'}
                    {proposal.decidedAt !== undefined && `, ${formatDateTime(proposal.decidedAt)}`}
                  </td>
                </>
              ) : (
                <td>
                  <div className="actions">
                    {DECISIONS.map(([decision, label]) => (
                      <button
                        key={decision}
                        type="button"
                        aria-label={`Vorschlag „${proposal.title}“ ${label.toLowerCase()}`}
                        onClick={() => {
                          onDecide(proposal, decision);
                        }}
                      >
                        {label}
                      </button>
                    ))}
                  </div>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}
