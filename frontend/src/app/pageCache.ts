/**
 * Protection against pages restored from the browser's back-forward cache (FR-032,
 * contracts/ui.md): such a page could show mandate data after logout, so it is reloaded and the
 * server decides again.
 */

/**
 * Reloads the page whenever it is shown from the back-forward cache.
 *
 * @returns a function that removes the listener
 */
export function reloadWhenRestoredFromCache(): () => void {
  /**
   * Reloads restored pages.
   *
   * @param event the page show event
   */
  function onPageShow(event: PageTransitionEvent): void {
    if (event.persisted) {
      window.location.reload();
    }
  }
  window.addEventListener('pageshow', onPageShow);
  return () => {
    window.removeEventListener('pageshow', onPageShow);
  };
}
