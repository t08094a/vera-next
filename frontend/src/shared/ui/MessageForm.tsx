/**
 * Form for a text to another person with counter and button (046 contracts/ui.md: „Rückfragen“ and
 * „Mandat der Vertrauensperson“). The text stays in this form and never gets into the storage of the
 * browser; a refusal keeps it.
 */
import { useRef, useState, type SyntheticEvent } from 'react';
import { SessionEndedError } from '../api/client';
import { MessageField } from './MessageField';
import { checkMessage, refusedMessage } from './messageText';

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
      <MessageField
        ref={field}
        label={label}
        hint={hint}
        value={text}
        error={error}
        onChange={setText}
      />
      {problem !== undefined && <p role="alert">{problem}</p>}
      <button type="submit" disabled={sending}>
        {submitLabel}
      </button>
    </form>
  );
}
