/**
 * The way between the pages of a long list (028 contracts/ui.md, 040 contracts/ui.md).
 */
import './mandateList.css';

/** Properties of {@link ListPages}. */
export interface ListPagesProps {
  /** Number of the shown page, from 0. */
  readonly page: number;
  /** Entries per page. */
  readonly size: number;
  /** Entries on all pages. */
  readonly totalItems: number;
  /**
   * Opens a page.
   *
   * @param page its number
   */
  readonly onPage: (page: number) => void;
}

/**
 * The way to the other pages.
 *
 * @param props the properties
 * @returns the buttons, or nothing with a single page
 */
export function ListPages(props: ListPagesProps): React.JSX.Element | null {
  const { page: current, size, totalItems, onPage } = props;
  const last = Math.max(0, Math.ceil(totalItems / size) - 1);
  if (last === 0) {
    return null;
  }
  return (
    <nav aria-label="Seiten" className="list-pages">
      <button
        type="button"
        disabled={current === 0}
        onClick={() => {
          onPage(current - 1);
        }}
      >
        Vorherige Seite
      </button>
      <span>
        Seite {current + 1} von {last + 1}
      </span>
      <button
        type="button"
        disabled={current >= last}
        onClick={() => {
          onPage(current + 1);
        }}
      >
        Nächste Seite
      </button>
    </nav>
  );
}
