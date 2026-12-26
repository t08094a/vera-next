/**
 * Field for an own password with the choice to show it, for the initial setup, the account creation
 * and the reset (001 FR-006, FR-008). The reason of a refusal stands directly at the field (031
 * FR-009). The browser checks the length and the server checks it again; the password is passed on
 * exactly as entered.
 */
import { useId, useState } from 'react';

/** Minimum and maximum length (001 FR-006). */
const MIN_LENGTH = 15;
const MAX_LENGTH = 128;

/** Properties of {@link NewPasswordField}. */
export interface NewPasswordFieldProps {
  /** Account for the password manager, in a hidden field, so both are stored together. */
  readonly username: string;
  /** The entered password. */
  readonly password: string;
  /** Called with every change. */
  readonly onChange: (password: string) => void;
  /** Why the server refused the last password, if it did. */
  readonly rejection: string | undefined;
}

/**
 * The field.
 *
 * @param props the properties
 * @returns the field with its message and the choice to show the password
 */
export function NewPasswordField(props: NewPasswordFieldProps): React.JSX.Element {
  const { username, password, onChange, rejection } = props;
  const [visible, setVisible] = useState(false);
  const id = useId();
  const rejectionId = useId();
  const refused = rejection !== undefined;
  return (
    <>
      <input type="text" name="username" autoComplete="username" value={username} readOnly hidden />
      <div className="field">
        <label htmlFor={id}>Neues Passwort</label>
        <input
          id={id}
          name="new-password"
          type={visible ? 'text' : 'password'}
          autoComplete="new-password"
          required
          minLength={MIN_LENGTH}
          maxLength={MAX_LENGTH}
          aria-invalid={refused ? true : undefined}
          aria-describedby={refused ? rejectionId : undefined}
          value={password}
          onChange={(event) => {
            onChange(event.target.value);
          }}
        />
        {refused && (
          <p id={rejectionId} role="alert">
            {rejection}
          </p>
        )}
      </div>
      <label>
        <input
          type="checkbox"
          checked={visible}
          onChange={(event) => {
            setVisible(event.target.checked);
          }}
        />
        Passwort anzeigen
      </label>
    </>
  );
}
