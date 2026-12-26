/** One labelled value of the mandate page (US3, contracts/ui.md). */
import type { ReactNode } from 'react';

/**
 * One entry of a group.
 *
 * @param props label and value
 * @param props.label the label
 * @param props.children the value
 * @returns the entry
 */
export function Entry(props: {
  readonly label: string;
  readonly children: ReactNode;
}): React.JSX.Element {
  return (
    <div className="entry">
      <dt>{props.label}</dt>
      <dd className="preserve-lines">{props.children}</dd>
    </div>
  );
}
