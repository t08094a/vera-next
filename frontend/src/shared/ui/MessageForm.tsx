/**
 * Field for a text to another person with counter and button (046 contracts/ui.md: „Rückfragen“ and
 * „Mandat der Vertrauensperson“). The text stays in this form and never gets into the storage of the
 * browser; a refusal keeps it.
 */
import { useId, useRef, useState, type SyntheticEvent } from 'react';
import { SessionEndedError } from '../api/client';
import { checkMessage, MAX_MESSAGE_LENGTH, messageLength, refusedMessage } from './messageText';

/** Properties of {@link MessageForm}. */
export interface MessageFormProps {
  /** Label of the field. */
  readonly label: string;
  /** Who reads the text and what follows from sending. */
  readonly hint: string;
  /** Text of the button. */
  readonly submitLabel: string;
  /** Sends the checked text; a rejection keeps it in the field. */
  readonly onSend: (text: string) => Promise<void>;
  /** Describes a failure that does not concern the text. */
  readonly describeProblem: (error: unknown) => string;
}

/**
 * The form.
 *
 * @param props the properties
 * @returns the form
 */
export function MessageForm(props: MessageFormProps): React.JSX.Element {
  const { label, hint, submitLabel, onSend, describeProblem } = props;
  const id = useId();
  const field = useRef<HTMLTextAreaElement>(null);
  const [text, setText] = useState('');
  const [error, setError] = useState<string | undefined>(undefined);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /**
   * Shows why the text was refused and leads back to the field.
   *
   * @param message the message
   */
  function refuse(message: string): void {
    setError(message);
    field.current?.focus();
  }

  /** Checks and sends the text. */
  async function send(): Promise<void> {
    const found = checkMessage(text);
    setError(undefined);
    setProblem(undefined);
    if (found !== undefined) {
      refuse(found);
      return;
    }
    setSending(true);
    try {
      await onSend(text.trim());
      setText('');
    } catch (failure: unknown) {
      const refused = refusedMessage(failure);
      if (refused !== undefined) {
        refuse(refused);
      } else if (!(failure instanceof SessionEndedError)) {
        setProblem(describeProblem(failure));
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
      onSubmit={(event: SyntheticEvent<HTMLFormElement>) => {
        event.preventDefault();
        void send();
      }}
    >
      <div className="field">
        <label htmlFor={id}>{label}</label>
        <textarea
          ref={field}
          id={id}
          autoComplete="off"
          required
          rows={4}
          aria-invalid={error === undefined ? undefined : true}
          aria-describedby={`${error === undefined ? '' : `${id}-error `}${id}-hint ${id}-count`}
          value={text}
          onChange={(event) => {
            setText(event.target.value);
          }}
        />
        {error !== undefined && (
          <p id={`${id}-error`} className="field-error" role="alert">
            {error}
          </p>
        )}
        <p id={`${id}-hint`} className="hint">
          {hint}
        </p>
        <p id={`${id}-count`} className="hint">
          {messageLength(text).toLocaleString('de-DE')} von{' '}
          {MAX_MESSAGE_LENGTH.toLocaleString('de-DE')} Zeichen
        </p>
      </div>
      {problem !== undefined && <p role="alert">{problem}</p>}
      <button type="submit" disabled={sending}>
        {submitLabel}
      </button>
    </form>
  );
}
