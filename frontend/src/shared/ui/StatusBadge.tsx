/**
 * Mark of a state with its text (031 FR-010, contracts/ui.md „Mandatsliste“). Each state has its own
 * edge, so they also differ without colour and in the contrast mode of the system.
 */

/** The states: solid, dashed and double edge. */
export type BadgeState = 'running' | 'terminated' | 'archived';

/** The classes of each state; fixed values, so Tailwind finds them. */
const CLASSES: Readonly<Record<BadgeState, string>> = {
  running: 'badge',
  terminated: 'badge terminated',
  archived: 'badge archived',
};

/** Properties of {@link StatusBadge}. */
export interface StatusBadgeProps {
  /** The state; it only chooses the edge. */
  readonly state: BadgeState;
  /** The text; it says everything the edge does. */
  readonly children: React.ReactNode;
}

/**
 * The mark.
 *
 * @param props the properties
 * @returns the text with its edge
 */
export function StatusBadge(props: StatusBadgeProps): React.JSX.Element {
  return <span className={CLASSES[props.state]}>{props.children}</span>;
}
