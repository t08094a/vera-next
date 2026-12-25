/**
 * Marks of the position that a hit of the search opened (026 FR-011, contracts/ui.md: Sprung).
 */

/**
 * Notice that the opened state no longer has the position.
 *
 * @returns the notice
 */
export function MissingPosition(): React.JSX.Element {
  return <p role="alert">Die gesuchte Position ist in diesem Stand nicht mehr vorhanden.</p>;
}

/**
 * Text beside the opened position, so the mark does not depend on its frame alone (FR-019).
 *
 * @returns the text
 */
export function TargetMark(): React.JSX.Element {
  return <strong className="target-mark"> Gesuchte Position</strong>;
}
