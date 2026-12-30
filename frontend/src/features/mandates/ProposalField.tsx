/**
 * „Für alle Vertrauenspersonen vorschlagen“ in the position form (048 FR-001 to FR-003;
 * contracts/ui.md: „Positionsformular“).
 */
import { useId } from 'react';
import { DraftDifference } from '../drafts/DraftDifference';

/** Properties of {@link ProposalField}. */
export interface ProposalFieldProps {
  /** Whether an open proposal of this position waits for a decision. */
  readonly proposed: boolean;
  /** Whether the box is ticked. */
  readonly checked: boolean;
  /** Why the server refused the proposal. */
  readonly error: string | undefined;
  /** The value saved meanwhile, if a continued draft differs. */
  readonly saved: string | undefined;
  /**
   * Called with every change.
   *
   * @param checked whether to propose the position
   */
  readonly onChange: (checked: boolean) => void;
}

/**
 * The box with its explanation, or the state of an open proposal.
 *
 * @param props the properties
 * @returns the field
 */
export function ProposalField(props: ProposalFieldProps): React.JSX.Element {
  const { proposed, checked, error, saved, onChange } = props;
  const id = useId();
  if (proposed) {
    return (
      <p className="notice">
        Diese Position ist für alle vorgeschlagen. Die Entscheidung steht noch aus.
      </p>
    );
  }
  const describedBy = [
    `${id}-hint`,
    ...(error === undefined ? [] : [`${id}-error`]),
    ...(saved === undefined ? [] : [`${id}-saved`]),
  ].join(' ');
  return (
    <div className="field">
      <label>
        <input
          type="checkbox"
          checked={checked}
          aria-describedby={describedBy}
          aria-invalid={error === undefined ? undefined : true}
          onChange={(event) => {
            onChange(event.target.checked);
          }}
        />
        Für alle Vertrauenspersonen vorschlagen
      </label>
      <p id={`${id}-hint`} className="hint">
        Geschäftsführer und Administratoren sehen Titel, Summe, Gruppe, Art und Ihren Namen und
        entscheiden, ob daraus eine Vorlage für alle wird. Betrag und Bemerkungen gehen nicht mit.
        Bitte keine Namen von Mitgliedern in den Titel eintragen.
      </p>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      )}
      {saved !== undefined && <DraftDifference id={`${id}-saved`} saved={saved} />}
    </div>
  );
}
