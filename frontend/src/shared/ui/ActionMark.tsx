/**
 * Mark of an entry in a menu that waits for an action (031 FR-007, FR-014, research R10): „!“, which
 * does not rely on colour. The text appears while the pointer is on the entry or the keyboard focus
 * is in it; screen readers always read it. Its place is reserved, so nothing jumps.
 */

/**
 * The mark; stands inside the link or button of the entry, after its text.
 *
 * @returns the sign and the text
 */
export function ActionMark(): React.JSX.Element {
  return (
    <>
      {' '}
      <span aria-hidden="true" className="action-mark">
        !
      </span>
      <span className="action-text">(Aktion erforderlich)</span>
    </>
  );
}
