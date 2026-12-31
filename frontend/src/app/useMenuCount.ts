/** Number of what waits, for an item of the main menu (046 FR-015, 048 FR-012, 050 FR-009). */
import { useEffect, useState } from 'react';
import { useLocation } from 'react-router';

/**
 * Reads a number on every change of the page and after a window event; a failure keeps the last one.
 *
 * @param count the request; the same function on every render
 * @param changedEvent name of the window event after which the number may have changed
 * @returns the number as appendix of the label, for example „ (3)“, or nothing for 0
 */
export function useMenuCount(count: () => Promise<number>, changedEvent: string): string {
  const { pathname } = useLocation();
  const [value, setValue] = useState(0);

  useEffect(() => {
    let latest = 0;

    /** Reads the number; only the newest request counts. */
    function read(): void {
      latest += 1;
      const own = latest;
      count().then(
        (newest) => {
          if (own === latest) {
            setValue(newest);
          }
        },
        () => undefined,
      );
    }
    read();
    window.addEventListener(changedEvent, read);
    return () => {
      latest = -1;
      window.removeEventListener(changedEvent, read);
    };
  }, [pathname, count, changedEvent]);

  return value > 0 ? ` (${value.toLocaleString('de-DE')})` : '';
}
