/**
 * Loads the catalog of templates for the position form (037 FR-007, FR-013).
 */
import { useEffect, useState } from 'react';
import { getPositionTemplates, type PositionTemplate } from './positionTemplates';

/** The catalog; `undefined` while it is loading. */
export type Catalog = readonly PositionTemplate[] | 'failed' | undefined;

/**
 * Loads the catalog each time the form opens, so that changes of the administration take effect.
 *
 * @param wanted whether the form needs it; a free position being changed does not
 * @returns the catalog, or whether it could not be loaded
 */
export function usePositionTemplates(wanted: boolean): Catalog {
  const [catalog, setCatalog] = useState<Catalog>(undefined);
  useEffect(() => {
    if (!wanted) {
      return undefined;
    }
    let active = true;
    getPositionTemplates().then(
      (templates) => {
        if (active) {
          setCatalog(templates);
        }
      },
      () => {
        if (active) {
          setCatalog('failed');
        }
      },
    );
    return () => {
      active = false;
    };
  }, [wanted]);
  return catalog;
}
