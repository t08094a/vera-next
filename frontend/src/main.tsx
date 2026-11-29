/**
 * Entry point of the browser application. Routing and session state follow in
 * `src/app/` (tasks.md, Phase 2).
 */
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

const container = document.getElementById('root');
if (container === null) {
  throw new Error('Element #root is missing in index.html');
}

createRoot(container).render(
  <StrictMode>
    <main>
      <h1>VERA next</h1>
    </main>
  </StrictMode>,
);
