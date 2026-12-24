/**
 * The draft of a form in a dialog of the mandate page (building, position, group; 025 FR-001,
 * research R8): like {@link useFormDraft}, but the dialog keeps its own values, so continuing a
 * draft puts its values into them.
 */
import { useEffect, useMemo, useRef } from 'react';
import { fromDraftValues, toDraftValues } from './draftFields';
import type { DraftTarget } from './draftsApi';
import { useFormDraft, type FormDraft, type RequestedDraft } from './useFormDraft';

/**
 * The draft of a dialog form.
 *
 * @param target form, mandate and object
 * @param saved the values the dialog starts with (saved state or empty)
 * @param baseVersion version of the mandate
 * @param values the current values of the dialog
 * @param setValues sets the values of the dialog
 * @param requested a draft named in the address of the page, if any
 * @returns the draft
 */
export function useDialogDraft<T extends object>(
  target: DraftTarget,
  saved: T,
  baseVersion: number,
  values: T,
  setValues: (values: T) => void,
  requested?: RequestedDraft,
): FormDraft {
  const savedDraft = useMemo(() => toDraftValues(saved), [saved]);
  const stableTarget = useMemo(
    () => target,
    // The target is identified by its parts.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [target.form, target.mandateId, target.objectId],
  );
  const draft = useFormDraft(stableTarget, savedDraft, baseVersion, requested);
  const { report, formKey, startValues } = draft;
  const applied = useRef(0);

  useEffect(() => {
    report(toDraftValues(values));
  }, [values, report]);

  useEffect(() => {
    if (formKey !== applied.current && startValues !== undefined) {
      applied.current = formKey;
      setValues(fromDraftValues(saved, startValues));
    }
  }, [formKey, startValues, saved, setValues]);

  return draft;
}

/**
 * The ID of an object that a save added.
 *
 * @param before the IDs before the save
 * @param after the IDs after the save
 * @returns the new ID, or undefined
 */
export function addedId(
  before: readonly { readonly id: string }[],
  after: readonly { readonly id: string }[],
): string | undefined {
  const known = new Set(before.map((item) => item.id));
  return after.find((item) => !known.has(item.id))?.id;
}
