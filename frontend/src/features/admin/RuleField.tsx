/**
 * One value of a period on the administration pages for rules (019, 033): label, input, hint and
 * the error of the server.
 */
import { useId } from 'react';

/** Properties of the field. */
export interface RuleFieldProps {
  readonly label: string;
  readonly hint: string;
  readonly type: 'date' | 'decimal' | 'numeric';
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
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <input
        id={id}
        type={type === 'date' ? 'date' : 'text'}
        inputMode={type === 'date' ? undefined : type}
        autoComplete="off"
        aria-invalid={error === undefined ? undefined : true}
        aria-describedby={error === undefined ? `${id}-hint` : `${id}-hint ${id}-error`}
        readOnly={readOnly}
        value={value}
        onChange={(event) => {
          onChange(event.target.value);
        }}
      />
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
