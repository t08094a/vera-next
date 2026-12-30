/**
 * Entry point of the browser application: session state, organisation, routes and the back-forward cache
 * protection. No service worker is registered (contracts/ui.md).
 */
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { createBrowserRouter, RouterProvider } from 'react-router';
import { OrganisationProvider } from './app/OrganisationContext';
import { reloadWhenRestoredFromCache } from './app/pageCache';
import { routes } from './app/Router';
import { SessionProvider } from './app/SessionContext';
import { watchCheckLink } from './features/check/checkLink';
import { TrustedPersonProvider } from './features/settings/TrustedPersonContext';
import './styles/app.css';
import './print.css';

const container = document.getElementById('root');
if (container === null) {
  throw new Error('Element #root is missing in index.html');
}

reloadWhenRestoredFromCache();

// Before the router reads the address: check data never stays there (047 FR-019).
watchCheckLink();

createRoot(container).render(
  <StrictMode>
    <SessionProvider>
      <OrganisationProvider>
        <TrustedPersonProvider>
          <RouterProvider router={createBrowserRouter(routes)} />
        </TrustedPersonProvider>
      </OrganisationProvider>
    </SessionProvider>
  </StrictMode>,
);
