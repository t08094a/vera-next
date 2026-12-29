/** Renders the page of a notice at its address (046). */
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { SessionProvider } from '../app/SessionContext';
import { NoticePage } from '../features/office/NoticePage';

/**
 * Renders the page and waits for its heading.
 *
 * @param id the notice
 */
export async function renderNotice(id: string): Promise<void> {
  render(
    <MemoryRouter initialEntries={[`/geschaeftsstelle/meldungen/${id}`]}>
      <SessionProvider>
        <Routes>
          <Route path="/geschaeftsstelle/meldungen/:id" element={<NoticePage />} />
        </Routes>
      </SessionProvider>
    </MemoryRouter>,
  );
  await screen.findByRole('heading', { level: 1 });
}
