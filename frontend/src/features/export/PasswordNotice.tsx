/**
 * The password of a new export, shown once (005 FR-012; contracts/ui.md, Seite „Export“, 5). It
 * lives only in the state of the page and is gone after „Passwort notiert“ or when leaving.
 */
import { useState } from 'react';

/** Properties of {@link PasswordNotice}. */
export interface PasswordNoticeProps {
  readonly password: string;
  readonly onNoted: () => void;
}

/**
 * Splits the password into groups of four for reading aloud and writing down.
 *
 * @param password the password
 * @returns the groups separated by spaces
 */
export function groupsOfFour(password: string): string {
  return password.replaceAll(/(.{4})(?=.)/g, '$1 ');
}

/**
 * The notice with the password, a copy button and the confirmation.
 *
 * @param props the properties
 * @returns the section
 */
export function PasswordNotice(props: PasswordNoticeProps): React.JSX.Element {
  const [copied, setCopied] = useState(false);

  /** Copies the password without spaces. */
  async function copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(props.password);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  }

  return (
    <section aria-label="Passwort">
      <div role="alert" className="warning">
        <p>
          Passwort für die Exportdatei:{' '}
          <code className="font-semibold">{groupsOfFour(props.password)}</code>. Es wird nur jetzt
          angezeigt. Notieren Sie es und übergeben Sie es getrennt von der Datei.
        </p>
      </div>
      <button type="button" onClick={() => void copy()}>
        Kopieren
      </button>
      {copied && <span role="status"> Kopiert.</span>}{' '}
      <button type="button" onClick={props.onNoted}>
        Passwort notiert
      </button>
    </section>
  );
}
