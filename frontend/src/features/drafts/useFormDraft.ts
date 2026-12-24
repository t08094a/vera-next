/**
 * The draft of one mandate form on its page (025 FR-003, FR-004, FR-008, research R8): finds an
 * existing draft of the target, also from `?entwurf=<id>`, offers to continue or discard it before
 * the form is shown, saves while the user types and names fields that differ from the saved state.
 */
import { useCallback, useEffect, useMemo, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { draftDifferences, savedText } from './draftFields';
import {
  deleteDraft,
  getDraft,
  isContinuable,
  isDraftOf,
  listDrafts,
  type Draft,
  type DraftTarget,
  type DraftValues,
} from './draftsApi';
import { useDraft, type DraftControl } from './useDraft';

/** Name of the query parameter that names a draft to continue. */
export const DRAFT_PARAMETER = 'entwurf';

/**
 * Phase of the page. While loading, the form is shown but nothing is saved, so an existing draft
 * cannot be overwritten before the user decides; an offered draft replaces the form.
 */
export type FormDraftPhase = 'loading' | 'failed' | 'offer' | 'editing';

/** What a page with a mandate form uses. */
export interface FormDraft {
  /** Loading the draft, offering it, or editing the form. */
  readonly phase: FormDraftPhase;
  /** The draft offered for continuation. */
  readonly offer: Draft | undefined;
  /** Values of the continued draft, to start the form with; undefined without one. */
  readonly startValues: DraftValues | undefined;
  /** Changes when a draft is continued, so the form starts again with its values. */
  readonly formKey: number;
  /** Saved value per field that differs from the continued draft (FR-008). */
  readonly hints: Readonly<Record<string, string>>;
  /** The saving of the draft. */
  readonly control: DraftControl;
  /** Fills the form with the offered draft. */
  readonly continueDraft: () => void;
  /** Removes the offered draft; the form shows the saved state. */
  readonly discardOffer: () => Promise<void>;
  /** Looks again for a draft after the lookup failed. */
  readonly retry: () => void;
  /**
   * Reports the current values of the form.
   *
   * @param values the raw values as draft values
   */
  readonly report: (values: DraftValues) => void;
}

/**
 * A stable key of a target.
 *
 * @param target the target
 * @returns form, mandate and object
 */
function keyOf(target: DraftTarget): string {
  return `${target.form}/${target.mandateId ?? 'new'}/${target.objectId ?? '-'}`;
}

/**
 * Finds the draft of a target: the named one if it fits, else the one in the list.
 *
 * @param target the target
 * @param requested the draft named in the address, if any
 * @returns the continuable draft, or undefined
 */
async function findDraft(
  target: DraftTarget,
  requested: string | null,
): Promise<Draft | undefined> {
  if (requested !== null) {
    const draft = await getDraft(requested).catch((error: unknown) => {
      if (error instanceof SessionEndedError) {
        throw error;
      }
      return undefined;
    });
    if (draft !== undefined && isDraftOf(draft, target) && isContinuable(draft.state)) {
      return draft;
    }
    // A stale or foreign address must not hide the draft of this form (code review 025).
  }
  const summary = (await listDrafts()).find((d) => isDraftOf(d, target));
  if (summary === undefined || !isContinuable(summary.state)) {
    return undefined;
  }
  return getDraft(summary.id);
}

/** A draft named in the address of the page (`?entwurf=<id>`, research R8). */
export interface RequestedDraft {
  /** The ID of the draft. */
  readonly id: string;
  /** Called once the draft was read, so the page removes the parameter. */
  readonly handled: () => void;
}

/**
 * The draft of a mandate form.
 *
 * @param target form, mandate and object; undefined while the page is not ready
 * @param saved the raw values of the saved state as draft values
 * @param baseVersion version of the mandate the form is based on
 * @param requested a draft named in the address, if any
 * @returns phase, offer and control
 */
export function useFormDraft(
  target: DraftTarget | undefined,
  saved: DraftValues,
  baseVersion?: number,
  requested?: RequestedDraft,
): FormDraft {
  const targetKey = target === undefined ? undefined : keyOf(target);
  const [loaded, setLoaded] = useState<
    { key: string; offer: Draft | undefined; failed: boolean } | undefined
  >();
  const [attempt, setAttempt] = useState(0);
  const [decided, setDecided] = useState<string | undefined>(undefined);
  const [continued, setContinued] = useState<Draft | undefined>(undefined);
  const [formKey, setFormKey] = useState(0);
  const [current, setCurrent] = useState<DraftValues>(saved);

  useEffect(() => {
    if (target === undefined || targetKey === undefined) {
      return undefined;
    }
    let active = true;
    findDraft(target, requested?.id ?? null).then(
      (offer) => {
        if (active) {
          setLoaded({ key: targetKey, offer, failed: false });
        }
      },
      (error: unknown) => {
        // Unknown whether a draft exists: nothing is saved, so it cannot be overwritten.
        if (active && !(error instanceof SessionEndedError)) {
          setLoaded({ key: targetKey, offer: undefined, failed: true });
        }
      },
    );
    requested?.handled();
    return () => {
      active = false;
    };
    // The request runs once per target; the parameter is removed right away.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [targetKey, attempt]);

  const shown = loaded?.key === targetKey ? loaded : undefined;
  const phase: FormDraftPhase =
    shown === undefined
      ? 'loading'
      : shown.failed
        ? 'failed'
        : shown.offer !== undefined && decided !== targetKey
          ? 'offer'
          : 'editing';
  const control = useDraft({
    target: phase === 'editing' ? target : undefined,
    values: current,
    initial: saved,
    baseVersion,
  });

  const continueDraft = useCallback(() => {
    const offer = shown?.offer;
    if (offer === undefined) {
      return;
    }
    control.adopt(offer.id, offer.values);
    setContinued(offer);
    setCurrent(offer.values);
    setFormKey((key) => key + 1);
    setDecided(targetKey);
  }, [shown, control, targetKey]);

  const discardOffer = useCallback(async () => {
    const offer = shown?.offer;
    setDecided(targetKey);
    if (offer !== undefined) {
      await deleteDraft(offer.id).catch(() => undefined);
    }
  }, [shown, targetKey]);

  /** Looks again for a draft after the lookup failed. */
  const retry = useCallback(() => {
    setLoaded(undefined);
    setAttempt((count) => count + 1);
  }, []);

  const hints = useMemo(() => {
    const result: Record<string, string> = {};
    if (continued?.mandateChanged !== true) {
      return result;
    }
    for (const key of draftDifferences(saved, continued.values)) {
      if (current[key] === continued.values[key]) {
        result[key] = savedText(saved, key);
      }
    }
    return result;
  }, [continued, saved, current]);

  return {
    phase,
    offer: phase === 'offer' ? shown?.offer : undefined,
    startValues: continued?.values,
    formKey,
    hints,
    control,
    continueDraft,
    discardOffer,
    retry,
    report: setCurrent,
  };
}
