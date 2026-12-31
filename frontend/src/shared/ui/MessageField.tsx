/**
 * Field for a longer text to another person with hint, counter and message of a refusal (046, 050
 * contracts/ui.md).
 */
import { useId, type Ref } from 'react';
import { MAX_MESSAGE_LENGTH, messageLength } from './messageText';

/** Properties of {@link MessageField}. */
export interface MessageFieldProps {
  /** The field, to lead back to it. */
  readonly ref?: Ref<HTMLTextAreaElement>;
  /** Label of the field. */
  readonly label: string;
  /** Who reads the text and what follows from sending. */
  readonly hint: string;
  /** The text. */
  readonly value: string;
  /** Why the text was refused. */
  readonly error: string | undefined;
  /** Takes over what was typed. */
  readonly onChange: (text: string) => void;
}

/**
 * The field.
 *
 * @param props the properties
 * @returns label, field, message, hint and counter
 */
export function MessageField(props: MessageFieldProps): React.JSX.Element {
  const { ref, label, hint, value, error, onChange } = props;
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <textarea
        ref={ref}
        id={id}
        autoComplete="off"
        required
        rows={4}
        aria-invalid={error === undefined ? undefined : true}
        aria-describedby={`${error === undefined ? '' : `${id}-error `}${id}-hint ${id}-count`}
        value={value}
        onChange={(event) => {
          onChange(event.target.value);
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
        {messageLength(value).toLocaleString('de-DE')} von{' '}
        {MAX_MESSAGE_LENGTH.toLocaleString('de-DE')} Zeichen
      </p>
    </div>
  );
}
