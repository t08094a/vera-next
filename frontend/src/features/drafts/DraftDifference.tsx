/**
 * Hint at a field whose draft value differs from the value saved meanwhile (025 FR-008,
 * contracts/ui.md).
 */

/** Properties of {@link DraftDifference}. */
export interface DraftDifferenceProps {
  /** ID the field refers to with `aria-describedby`. */
  readonly id: string;
  /** The value saved meanwhile, as shown in the form. */
  readonly saved: string;
}

/**
 * Shows the value saved meanwhile below a field.
 *
 * @param props the properties
 * @returns the hint
 */
export function DraftDifference(props: DraftDifferenceProps): React.JSX.Element {
  return (
    <p id={props.id} className="draft-difference">
      <mark>Gespeichert: {props.saved === '' ? 'leer' : props.saved}</mark>
    </p>
  );
}
