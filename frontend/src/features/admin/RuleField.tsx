/**
 * One value on the administration pages for lists of entries (019, 033, 038): label, input, hint
 * and the error of the server.
 */
import { useId, type ChangeEvent } from 'react';

/** Properties of the field. */
export interface RuleFieldProps {
  readonly label: string;
  readonly hint: string;
  /** Kind of the value; „lines“ is a text with line breaks. */
  readonly type: 'date' | 'decimal' | 'numeric' | 'text' | 'lines';
  readonly error?: string | undefined;
  /** Whether the value is only shown. */
  readonly readOnly?: boolean;
  readonly value: string;
  /**
   * Called while typing.
   *
   * @param value the typed text
   */
  readonly onChange: (value: string) => void;
}

/**
 * The field.
 *
 * @param props the properties
 * @returns the field
 */
export function RuleField(props: RuleFieldProps): React.JSX.Element {
  const { label, hint, type, error, readOnly = false, value, onChange } = props;
  const id = useId();
  const common = {
    id,
    autoComplete: 'off',
    'aria-invalid': error === undefined ? undefined : true,
    'aria-describedby': error === undefined ? `${id}-hint` : `${id}-hint ${id}-error`,
    readOnly,
    value,
    /**
     * Passes on the typed text.
     *
     * @param event the change event
     */
    onChange: (event: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
      onChange(event.target.value);
    },
  };
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {type === 'lines' ? (
        <textarea {...common} rows={8} />
      ) : (
        <input
          {...common}
          type={type === 'date' ? 'date' : 'text'}
          inputMode={type === 'date' ? undefined : type}
        />
      )}
      <p id={`${id}-hint`} className="hint">
        {hint}
      </p>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      )}
    </div>
  );
}
