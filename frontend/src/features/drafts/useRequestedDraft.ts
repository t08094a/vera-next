/**
 * Reads a draft named in the address of a page (`?entwurf=<id>`, 025 research R8) and removes the
 * parameter once a form read it. Only pages use it; dialogs get the draft from their page.
 */
import { useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router';
import { DRAFT_PARAMETER, type RequestedDraft } from './useFormDraft';

/**
 * The draft named in the address.
 *
 * @returns the draft, or undefined without one
 */
export function useRequestedDraft(): RequestedDraft | undefined {
  const [params, setParams] = useSearchParams();
  const id = params.get(DRAFT_PARAMETER);
  const handled = useCallback(() => {
    setParams(
      (current) => {
        current.delete(DRAFT_PARAMETER);
        return current;
      },
      { replace: true },
    );
  }, [setParams]);
  return useMemo(() => (id === null ? undefined : { id, handled }), [id, handled]);
}
