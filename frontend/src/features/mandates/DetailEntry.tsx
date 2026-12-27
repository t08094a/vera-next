/** One labelled value of the mandate page (US3, contracts/ui.md). */
import type { ReactNode } from 'react';

/**
 * One entry of a group.
 *
 * @param props label and value
 * @param props.label the label
 * @param props.total whether the value sums up those above it
 * @param props.children the value
 * @returns the entry
 */
export function Entry(props: {
  readonly label: string;
  readonly total?: boolean;
  readonly children: ReactNode;
}): React.JSX.Element {
  return (
    <div className={props.total === true ? 'entry total' : 'entry'}>
      <dt>{props.label}</dt>
      <dd className="preserve-lines">{props.children}</dd>
    </div>
  );
}
