/**
 * Frame of every page of the administration (031 FR-007): the navigation, its notices and the content.
 * On wide screens the navigation stands beside the rest, otherwise above it.
 */
import type { ReactNode } from 'react';
import { AdminNav, type AdminNavProps } from './AdminNav';

/** Properties of {@link AdminPage}. */
export interface AdminPageProps extends AdminNavProps {
  /** The content, beginning with the heading of the page. */
  readonly children: ReactNode;
}

/**
 * The frame.
 *
 * @param props the properties
 * @param props.children the content
 * @returns the page
 */
export function AdminPage({ children, ...navigation }: AdminPageProps): React.JSX.Element {
  return (
    <section className="admin-page">
      <AdminNav {...navigation} />
      <div className="admin-content">{children}</div>
    </section>
  );
}
