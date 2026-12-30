/**
 * The three decisions on a proposal: accept, merge and reject (048 US2, FR-006 to FR-008;
 * contracts/ui.md: „Vorschläge“). Each decision is final and belongs to whoever is first.
 */
import { useId, useRef, useState } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { refused, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { Modal } from '../../shared/ui/Modal';
import { TemplateFormDialog } from '../admin/TemplateFormDialog';
import { areaLabel, type PositionTemplate } from '../mandates/positionTemplates';
import {
  acceptProposal,
  DECIDED_CODES,
  mergeProposal,
  proposalProblemText,
  rejectProposal,
  type OfficeProposal,
} from './proposalsApi';
import { TemplateChoice } from './TemplateChoice';

/** Most characters of a reason. */
const MAX_REASON = 500;

/** What to do with a proposal. */
export type Decision = 'accept' | 'merge' | 'reject';

/** Properties of {@link ProposalDecision}. */
export interface ProposalDecisionProps {
  /** The open proposal. */
  readonly proposal: OfficeProposal;
  /** The chosen decision. */
  readonly decision: Decision;
  /**
   * Called when the list has to be loaded again.
   *
   * @param result what happened
   */
  readonly onDone: (result: Result) => void;
  /** Called on cancel; nothing was decided. */
  readonly onCancel: () => void;
}

/**
 * The dialog of a decision.
 *
 * @param props the properties
 * @returns the dialog
 */
export function ProposalDecision(props: ProposalDecisionProps): React.JSX.Element {
  switch (props.decision) {
    case 'accept':
      return <Acceptance {...props} />;
    case 'merge':
      return <Merge {...props} />;
    case 'reject':
      return <Rejection {...props} />;
  }
}

/**
 * Names the proposal at the beginning of a dialog.
 *
 * @param props the properties
 * @param props.proposal the proposal
 * @returns the text
 */
function Subject({ proposal }: { readonly proposal: OfficeProposal }): React.JSX.Element {
  return (
    <p>
      Vorschlag <strong>{proposal.title}</strong>, {areaLabel(proposal)}, von {proposal.proposedBy}
    </p>
  );
}

/**
 * Accepts the proposal with the form of the templates, already filled in.
 *
 * @param props the properties
 * @returns the dialog
 */
function Acceptance(props: ProposalDecisionProps): React.JSX.Element {
  const { proposal, onDone, onCancel } = props;
  return (
    <TemplateFormDialog
      title="Vorschlag annehmen"
      submitLabel="Vorlage anlegen"
      initial={proposal}
      outdated={DECIDED_CODES}
      save={(input) => acceptProposal(proposal.id, input)}
      problemText={proposalProblemText}
      onSaved={(title) => {
        onDone(succeeded(`Der Vorschlag wurde angenommen. Die Vorlage „${title}“ gilt für alle.`));
      }}
      onOutdated={(message) => {
        onDone(refused(message));
      }}
      onCancel={onCancel}
    >
      <Subject proposal={proposal} />
      <p>
        Sie können die Angaben ändern. Mit einer anderen Summe wird die vorgeschlagene Position
        nicht zugeordnet. Die Entscheidung ist endgültig.
      </p>
    </TemplateFormDialog>
  );
}

/**
 * Sends a decision, hands over its result or keeps the dialog open with the message.
 *
 * @param onDone called when the list has to be loaded again
 * @returns the message, whether the request is running, and the function that sends
 */
function useDecision(onDone: (result: Result) => void): {
  readonly problem: string | undefined;
  readonly sending: boolean;
  readonly send: (action: () => Promise<unknown>, success: string) => Promise<void>;
  readonly setProblem: (problem: string | undefined) => void;
} {
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /**
   * Sends the decision.
   *
   * @param action the request
   * @param success the message after it
   */
  async function send(action: () => Promise<unknown>, success: string): Promise<void> {
    setProblem(undefined);
    setSending(true);
    try {
      await action();
      onDone(succeeded(success));
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      if (error instanceof ApiProblem && DECIDED_CODES.includes(error.code)) {
        onDone(refused(proposalProblemText(error)));
        return;
      }
      setProblem(proposalProblemText(error));
      setSending(false);
    }
  }
  return { problem, sending, send, setProblem };
}

/**
 * Merges the proposal with a template of its sum.
 *
 * @param props the properties
 * @returns the dialog
 */
function Merge(props: ProposalDecisionProps): React.JSX.Element {
  const { proposal, onDone, onCancel } = props;
  const [template, setTemplate] = useState<PositionTemplate | undefined>(undefined);
  const { problem, sending, send, setProblem } = useDecision(onDone);
  return (
    <Modal title="Vorschlag zusammenführen">
      <form
        noValidate
        autoComplete="off"
        onSubmit={(event) => {
          event.preventDefault();
          if (template === undefined) {
            setProblem('Bitte wählen Sie eine Vorlage.');
            return;
          }
          void send(
            () => mergeProposal(proposal.id, template.id),
            `Der Vorschlag wurde mit der Vorlage „${template.title}“ zusammengeführt.`,
          );
        }}
      >
        <Subject proposal={proposal} />
        <p>
          Die vorgeschlagene Position wird der gewählten Vorlage zugeordnet, sonst ändert sich
          nichts. Die Entscheidung ist endgültig.
        </p>
        <TemplateChoice
          insuredSum={proposal.insuredSum}
          term={proposal.title}
          chosen={template?.id}
          onChoose={setTemplate}
        />
        {problem !== undefined && <p role="alert">{problem}</p>}
        <div className="dialog-actions">
          <button type="button" disabled={sending} onClick={onCancel}>
            Abbrechen
          </button>
          <button type="submit" className="primary" disabled={sending}>
            Zusammenführen
          </button>
        </div>
      </form>
    </Modal>
  );
}

/**
 * Refuses the proposal with a reason the trusted person reads.
 *
 * @param props the properties
 * @returns the dialog
 */
function Rejection(props: ProposalDecisionProps): React.JSX.Element {
  const { proposal, onDone, onCancel } = props;
  const id = useId();
  const field = useRef<HTMLTextAreaElement>(null);
  const [reason, setReason] = useState('');
  const { problem, sending, send, setProblem } = useDecision(onDone);
  return (
    <Modal title="Vorschlag ablehnen" initialFocus={field}>
      <form
        noValidate
        autoComplete="off"
        onSubmit={(event) => {
          event.preventDefault();
          if (reason.trim() === '') {
            setProblem('Bitte geben Sie eine Begründung an.');
            field.current?.focus();
            return;
          }
          void send(
            () => rejectProposal(proposal.id, reason.trim()),
            'Der Vorschlag wurde abgelehnt.',
          );
        }}
      >
        <Subject proposal={proposal} />
        <div className="field">
          <label htmlFor={id}>Begründung *</label>
          <textarea
            ref={field}
            id={id}
            rows={4}
            autoComplete="off"
            required
            maxLength={MAX_REASON}
            aria-describedby={problem === undefined ? `${id}-hint` : `${id}-error ${id}-hint`}
            aria-invalid={problem === undefined ? undefined : true}
            value={reason}
            onChange={(event) => {
              setReason(event.target.value);
            }}
          />
          <p id={`${id}-hint`} className="hint">
            Die Vertrauensperson liest die Begründung. Höchstens 500 Zeichen.
          </p>
          {problem !== undefined && (
            <p id={`${id}-error`} role="alert" className="field-error">
              {problem}
            </p>
          )}
        </div>
        <div className="dialog-actions">
          <button type="button" disabled={sending} onClick={onCancel}>
            Abbrechen
          </button>
          <button type="submit" className="danger" disabled={sending}>
            Endgültig ablehnen
          </button>
        </div>
      </form>
    </Modal>
  );
}
