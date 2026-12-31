/**
 * Page `/fragen/neu`: form for a question to the office (050 US1, US3, FR-001 to FR-005, FR-016;
 * contracts/ui.md). The inputs live only in the state of this page; the server checks them again.
 */
import { useId, useRef, useState, type Ref } from 'react';
import { Link, useNavigate } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { MessageField } from '../../shared/ui/MessageField';
import { checkMessage, refusedMessage } from '../../shared/ui/messageText';
import { MandatePicker } from './MandatePicker';
import { askQuestion } from './questionApi';
import {
  checkSubject,
  OFFICE_READS,
  ownChangeProblem,
  refusedMandate,
  refusedSubject,
} from './questionTexts';

/** What was entered. */
interface Inputs {
  readonly subject: string;
  readonly text: string;
  /** Whether the question concerns a mandate. */
  readonly concerns: boolean;
  /** The chosen mandate, or empty. */
  readonly mandateId: string;
}

/** Why fields were refused. */
interface Problems {
  readonly subject?: string | undefined;
  readonly mandate?: string | undefined;
  readonly text?: string | undefined;
}

/**
 * Checks the inputs before they are sent.
 *
 * @param inputs the inputs
 * @returns the messages per field
 */
function check(inputs: Inputs): Problems {
  return {
    subject: checkSubject(inputs.subject),
    mandate: inputs.concerns && inputs.mandateId === '' ? 'Bitte ein Mandat wählen.' : undefined,
    text: checkMessage(inputs.text),
  };
}

/**
 * The fields the server refused.
 *
 * @param error the error
 * @returns the messages per field
 */
function refusals(error: unknown): Problems {
  return {
    subject: refusedSubject(error),
    mandate: refusedMandate(error),
    text: refusedMessage(error),
  };
}

/**
 * The page.
 *
 * @returns the page
 */
export function QuestionFormPage(): React.JSX.Element {
  const navigate = useNavigate();
  return (
    <section>
      <h1>Frage an die Geschäftsstelle</h1>
      <QuestionForm
        onAsk={async ({ subject, text, concerns, mandateId }) => {
          const { question } = await askQuestion({
            subject: subject.trim(),
            text: text.trim(),
            mandateId: concerns ? mandateId : null,
          });
          await navigate(`/fragen/${question.id}`, {
            replace: true,
            state: { notice: 'Ihre Frage ist bei der Geschäftsstelle eingegangen.' },
          });
        }}
      />
      <p>
        <Link to="/fragen">Zu meinen Fragen</Link>
      </p>
    </section>
  );
}

/**
 * The form.
 *
 * @param props the properties
 * @param props.onAsk sends the checked inputs and leaves the page
 * @returns the form
 */
function QuestionForm(props: {
  readonly onAsk: (inputs: Inputs) => Promise<void>;
}): React.JSX.Element {
  const subject = useRef<HTMLInputElement>(null);
  const mandate = useRef<HTMLSelectElement>(null);
  const text = useRef<HTMLTextAreaElement>(null);
  const [inputs, setInputs] = useState<Inputs>({
    subject: '',
    text: '',
    concerns: false,
    mandateId: '',
  });
  const [problems, setProblems] = useState<Problems>({});
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /**
   * Takes over changed inputs.
   *
   * @param changed the changed inputs
   */
  function change(changed: Partial<Inputs>): void {
    setInputs((before) => ({ ...before, ...changed }));
  }

  /**
   * Shows why fields were refused and leads to the first of them.
   *
   * @param found the messages
   * @returns whether a field was refused
   */
  function refuse(found: Problems): boolean {
    setProblems(found);
    const first = [
      { message: found.subject, field: subject },
      { message: found.mandate, field: mandate },
      { message: found.text, field: text },
    ].find(({ message }) => message !== undefined);
    first?.field.current?.focus();
    return first !== undefined;
  }

  /** Checks and sends the question. */
  async function send(): Promise<void> {
    setFailure(undefined);
    if (refuse(check(inputs))) {
      return;
    }
    setSending(true);
    try {
      await props.onAsk(inputs);
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError) && !refuse(refusals(error))) {
        setFailure(ownChangeProblem(error));
      }
    } finally {
      setSending(false);
    }
  }

  return (
    <form
      method="post"
      autoComplete="off"
      noValidate
      onSubmit={(event) => {
        event.preventDefault();
        void send();
      }}
    >
      <SubjectField
        ref={subject}
        value={inputs.subject}
        error={problems.subject}
        onChange={(value) => {
          change({ subject: value });
        }}
      />
      <div className="field">
        <label>
          <input
            type="checkbox"
            checked={inputs.concerns}
            onChange={(event) => {
              change({ concerns: event.target.checked, mandateId: '' });
            }}
          />{' '}
          Die Frage betrifft ein Mandat
        </label>
      </div>
      {inputs.concerns && (
        <MandatePicker
          ref={mandate}
          value={inputs.mandateId}
          error={problems.mandate}
          onChoose={(mandateId) => {
            change({ mandateId });
          }}
        />
      )}
      <MessageField
        ref={text}
        label="Frage"
        hint={OFFICE_READS}
        value={inputs.text}
        error={problems.text}
        onChange={(value) => {
          change({ text: value });
        }}
      />
      {failure !== undefined && <p role="alert">{failure}</p>}
      <button type="submit" className="primary" disabled={sending}>
        Frage senden
      </button>
    </form>
  );
}

/**
 * The field for the subject.
 *
 * @param props the properties
 * @param props.ref the field, to lead back to it
 * @param props.value the subject
 * @param props.error why it was refused
 * @param props.onChange takes over what was typed
 * @returns label, field and message
 */
function SubjectField(props: {
  readonly ref: Ref<HTMLInputElement>;
  readonly value: string;
  readonly error: string | undefined;
  readonly onChange: (subject: string) => void;
}): React.JSX.Element {
  const { ref, value, error, onChange } = props;
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>Betreff</label>
      <input
        ref={ref}
        id={id}
        type="text"
        autoComplete="off"
        required
        value={value}
        aria-invalid={error === undefined ? undefined : true}
        aria-describedby={error === undefined ? undefined : `${id}-error`}
        onChange={(event) => {
          onChange(event.target.value);
        }}
      />
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}
