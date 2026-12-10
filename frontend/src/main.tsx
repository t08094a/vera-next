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
import './print.css';

const container = document.getElementById('root');
if (container === null) {
  throw new Error('Element #root is missing in index.html');
}

reloadWhenRestoredFromCache();

createRoot(container).render(
  <StrictMode>
    <SessionProvider>
      <OrganisationProvider>
        <RouterProvider router={createBrowserRouter(routes)} />
      </OrganisationProvider>
    </SessionProvider>
  </StrictMode>,
);
