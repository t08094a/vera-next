/**
 * Area around a table that can be wider or longer than the screen (031 FR-010, FR-015): only the area
 * scrolls, not the page, and its headings stay visible. In print it is an ordinary block.
 */

import { usePageLock } from './PageLock';

/** Properties of {@link TableScroll}. */
export interface TableScrollProps {
  /** Name of the area for screen readers. */
  readonly label: string;
  /** Class for what only one table needs. */
  readonly className?: string;
  /** The table. */
  readonly children: React.ReactNode;
}

/**
 * The area. The keyboard can only scroll what takes the focus, except below a form that hides it.
 *
 * @param props the properties
 * @returns the area with the table
 */
export function TableScroll(props: TableScrollProps): React.JSX.Element {
  const { label, className, children } = props;
  const { covered } = usePageLock();
  return (
    <div
      className={className === undefined ? 'table-scroll' : `table-scroll ${className}`}
      role="region"
      aria-label={label}
      tabIndex={covered ? -1 : 0}
    >
      {children}
    </div>
  );
}
