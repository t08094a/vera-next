/**
 * Entries of a question, the form for the next one and the way to close it, for both sides (050 US1,
 * US2, FR-011 to FR-016; contracts/ui.md). The text stays in the form and never gets into the storage
 * of the browser; a refusal keeps it.
 */
import { useState } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { MessageForm } from '../../shared/ui/MessageForm';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import type { Loaded } from '../../shared/ui/useLoaded';
import { Entry } from '../mandates/DetailEntry';
import type { QuestionEntry, QuestionStatus } from './questionApi';

/** What both views of a question have in common. */
interface Thread {
  readonly question: { readonly id: string; readonly status: QuestionStatus };
  readonly entries: readonly QuestionEntry[];
}

/** What a person may do with a question. */
export interface ThreadActions<T> {
  /** Label of the field. */
  readonly label: string;
  /** Who reads the text. */
  readonly hint: string;
  /** Text of the button. */
  readonly submitLabel: string;
  /** Message after sending. */
  readonly sent: string;
  /** Whether the question may be closed now. */
  readonly closable: boolean;
  /** Sends an entry; `seen` is the number of entries on the page. */
  readonly send: (id: string, text: string, seen: number) => Promise<T>;
  /** Closes the question. */
  readonly close: (id: string, seen: number) => Promise<T>;
  /** Describes why one of them failed. */
  readonly describeProblem: (error: unknown) => string;
}

/** Properties of {@link QuestionThread}. */
export interface QuestionThreadProps<T extends Thread> {
  /** The question. */
  readonly details: T;
  /** Shows the changed question or loads it again. */
  readonly loaded: Pick<Loaded<T>, 'reload' | 'replace'>;
  /** Names who wrote an entry. */
  readonly writer: (entry: QuestionEntry) => string;
  /** What the person may do. */
  readonly actions: ThreadActions<T>;
  /** Message to begin with. */
  readonly notice?: string | undefined;
}

/**
 * Tells whether the question changed since it was loaded.
 *
 * @param error the error of a change
 * @returns true if the page is outdated
 */
function outdated(error: unknown): boolean {
  return (
    error instanceof ApiProblem &&
    (error.code === 'QUESTION_CHANGED' || error.code === 'QUESTION_CLOSED')
  );
}

/**
 * The entries with form and button.
 *
 * @param props the properties
 * @returns the sections
 */
export function QuestionThread<T extends Thread>(props: QuestionThreadProps<T>): React.JSX.Element {
  const { details, loaded, writer, actions, notice } = props;
  const [result, setResult] = useState<Result | undefined>(
    notice === undefined ? undefined : succeeded(notice),
  );
  // Somebody closed the question while this person wrote: the text stays to be copied.
  const [closedMeanwhile, setClosedMeanwhile] = useState(false);
  const { id, status } = details.question;
  const open = status !== 'CLOSED';
  const seen = details.entries.length;

  /**
   * Carries out a change and shows the changed question; an outdated page is loaded again.
   *
   * @param change the change
   * @param done the message afterwards
   */
  async function carryOut(change: () => Promise<T>, done: string): Promise<void> {
    setResult(undefined);
    try {
      loaded.replace(await change());
      setResult(succeeded(done));
    } catch (error: unknown) {
      if (outdated(error)) {
        loaded.reload();
      }
      throw error;
    }
  }

  return (
    <>
      <Entries entries={details.entries} writer={writer} />
      <ResultMessage result={result} />
      {(open || closedMeanwhile) && (
        <MessageForm
          label={actions.label}
          hint={actions.hint}
          submitLabel={actions.submitLabel}
          onSend={async (text) => {
            try {
              await carryOut(() => actions.send(id, text, seen), actions.sent);
            } catch (error: unknown) {
              setClosedMeanwhile(error instanceof ApiProblem && error.code === 'QUESTION_CLOSED');
              throw error;
            }
          }}
          describeProblem={actions.describeProblem}
        />
      )}
      {actions.closable && open && (
        <CloseButton
          onClose={() => carryOut(() => actions.close(id, seen), 'Die Frage ist abgeschlossen.')}
          onFailure={(error) => {
            setResult(refused(actions.describeProblem(error)));
          }}
        />
      )}
    </>
  );
}

/**
 * All entries in the order they were written.
 *
 * @param props the properties
 * @param props.entries the entries
 * @param props.writer names who wrote an entry
 * @returns the section
 */
function Entries(props: {
  readonly entries: readonly QuestionEntry[];
  readonly writer: (entry: QuestionEntry) => string;
}): React.JSX.Element {
  return (
    <section>
      <h2>Verlauf</h2>
      {props.entries.map((entry) => (
        <dl key={entry.writtenAt} className="entries box">
          <Entry label={`${props.writer(entry)}, am ${formatDateTime(entry.writtenAt)}`}>
            {entry.text ?? 'Text derzeit nicht lesbar'}
          </Entry>
        </dl>
      ))}
    </section>
  );
}

/**
 * The button that closes the question after a confirmation.
 *
 * @param props the properties
 * @param props.onClose closes the question
 * @param props.onFailure shows why that failed
 * @returns the button and, once pressed, the dialog
 */
function CloseButton(props: {
  readonly onClose: () => Promise<void>;
  readonly onFailure: (error: unknown) => void;
}): React.JSX.Element {
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);

  /** Closes the question. */
  async function close(): Promise<void> {
    setSending(true);
    try {
      await props.onClose();
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        props.onFailure(error);
      }
    } finally {
      setSending(false);
      setAsking(false);
    }
  }

  return (
    <>
      <p>
        <button
          type="button"
          onClick={() => {
            setAsking(true);
          }}
        >
          Frage abschließen
        </button>
      </p>
      {asking && (
        <ConfirmDialog
          title="Frage abschließen"
          consequences={[
            'Danach kann niemand mehr etwas dazu schreiben. Für Weiteres stellen Sie eine neue Frage.',
          ]}
          confirmLabel="Frage abschließen"
          reversible
          sending={sending}
          onConfirm={() => void close()}
          onCancel={() => {
            setAsking(false);
          }}
        />
      )}
    </>
  );
}
