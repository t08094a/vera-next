/**
 * Saves the inputs of a mandate form as draft on the server while the user types (025 FR-002,
 * research R7): about two seconds after the last change, at most one request at a time, again
 * after a failure with the next change and at the latest after 30 seconds. Nothing is kept in the
 * browser.
 */
import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiProblem, isLeavingApp, SessionEndedError } from '../../shared/api/client';
import {
  deleteDraft,
  markDraftSaved,
  saveDraft,
  type DraftTarget,
  type DraftValues,
} from './draftsApi';

/** Pause after the last change before the draft is saved. */
export const SAVE_DELAY_MS = 2000;

/** Latest repetition after a failed save. */
export const RETRY_DELAY_MS = 30_000;

/** Name of the window event that asks all open forms to save at once (hard end, FR-013). */
export const FLUSH_EVENT = 'vera:flush-drafts';

/** Name of the window event when a form was left and its inputs stay as draft (FR-014). */
export const KEPT_EVENT = 'vera:draft-kept';

/** Detail of {@link FLUSH_EVENT}: every open form adds the promise of its save. */
interface FlushDetail {
  readonly pending: Promise<boolean>[];
}

/**
 * Values as JSON with sorted keys, so the same values compare equal whatever the order of their
 * keys (the server may return them in another order; code review 025).
 *
 * @param values the values
 * @returns the canonical JSON
 */
export function canonical(values: DraftValues): string {
  return JSON.stringify(
    Object.keys(values)
      .sort((a, b) => a.localeCompare(b))
      .map((key) => [key, values[key]]),
  );
}

/** State of the saving, shown under the form heading (contracts/ui.md). */
export type DraftSaveState =
  'idle' | 'pending' | 'saving' | 'saved' | 'failed' | 'limited' | 'tooLarge';

/** Status of the draft of a form. */
export interface DraftStatus {
  /** What happens with the draft. */
  readonly state: DraftSaveState;
  /** Time of the last successful save. */
  readonly savedAt?: Date;
}

/** Options of {@link useDraft}. */
export interface UseDraftOptions {
  /** Form, mandate and object; no drafts while missing. */
  readonly target: DraftTarget | undefined;
  /** The current raw values of the form. */
  readonly values: DraftValues;
  /** The values the form started with; equal values create no draft. */
  readonly initial: DraftValues;
  /** Version of the mandate the input is based on. */
  readonly baseVersion?: number | undefined;
}

/** What a form can do with its draft. */
export interface DraftControl {
  /** Status for the status line. */
  readonly status: DraftStatus;
  /** Saves pending changes at once, for example when leaving the form. */
  readonly flush: () => Promise<void>;
  /**
   * Notes that the form was saved; binds the draft of a new mandate or object.
   *
   * @param created the created mandate and object, for a new target
   * @param created.mandateId the created mandate or the mandate of the created object
   * @param created.objectId the created object
   */
  readonly markSaved: (created?: { mandateId: string; objectId?: string }) => Promise<void>;
  /** Removes the draft of this form. */
  readonly discard: () => Promise<void>;
  /**
   * Takes over a draft that is continued, so its values are not sent again unchanged.
   *
   * @param id the draft
   * @param values its values
   */
  readonly adopt: (id: string, values: DraftValues) => void;
  /** Whether a save is still outstanding. */
  readonly outstanding: boolean;
}

/**
 * Asks all open mandate forms to save their drafts at once (FR-013, FR-014).
 *
 * @returns whether every open form holds no unsaved inputs afterwards
 */
export async function requestDraftFlush(): Promise<boolean> {
  const detail: FlushDetail = { pending: [] };
  window.dispatchEvent(new CustomEvent<FlushDetail>(FLUSH_EVENT, { detail }));
  const saved = await Promise.all(detail.pending);
  return saved.every(Boolean);
}

/**
 * The state of a failed save.
 *
 * @param error the failure
 * @returns the state to show
 */
function failureState(error: unknown): DraftSaveState {
  if (error instanceof ApiProblem) {
    if (error.status === 429) {
      return 'limited';
    }
    if (
      error.fieldErrors.some((e) => e.code === 'DRAFT_TOO_LARGE' || e.code === 'TOO_MANY_DRAFTS')
    ) {
      return 'tooLarge';
    }
  }
  return 'failed';
}

/**
 * Saves the draft of a form while the user types.
 *
 * @param options target, values and version
 * @returns status and control of the draft
 */
export function useDraft(options: UseDraftOptions): DraftControl {
  const { target, values, initial, baseVersion } = options;
  const [status, setStatus] = useState<DraftStatus>({ state: 'idle' });
  const current = useRef({ target, values, baseVersion });
  current.current = { target, values, baseVersion };
  const lastSent = useRef<string | undefined>(undefined);
  const initialJson = useRef(canonical(initial));
  initialJson.current = canonical(initial);
  const draftId = useRef<string | undefined>(undefined);
  const inFlight = useRef<Promise<void> | undefined>(undefined);
  const again = useRef(false);
  const timer = useRef<number | undefined>(undefined);
  const stopped = useRef(false);
  const finishing = useRef(false);
  const kept = useRef(false);
  const outstanding = status.state === 'pending' || status.state === 'saving';

  /**
   * Tells whether values need no save: already sent, or equal to the start without a draft.
   *
   * @param json the values as JSON
   * @returns true if nothing is to be saved
   */
  function unchanged(json: string): boolean {
    return (
      json === lastSent.current || (draftId.current === undefined && json === initialJson.current)
    );
  }

  /**
   * Tells whether the form holds inputs that are not on the server.
   *
   * @returns true if the current values were not saved as draft
   */
  function hasUnsent(): boolean {
    const { target: to, values: latest } = current.current;
    return to !== undefined && !stopped.current && !unchanged(canonical(latest));
  }
  const unsentCheck = useRef(hasUnsent);
  unsentCheck.current = hasUnsent;

  const clearTimer = useCallback(() => {
    if (timer.current !== undefined) {
      window.clearTimeout(timer.current);
      timer.current = undefined;
    }
  }, []);

  const send = useCallback(async (): Promise<void> => {
    const { target: to, values: latest, baseVersion: base } = current.current;
    const json = canonical(latest);
    if (to === undefined || stopped.current || finishing.current || unchanged(json)) {
      setStatus((s) => (s.state === 'pending' ? { ...s, state: s.savedAt ? 'saved' : 'idle' } : s));
      return;
    }
    if (inFlight.current !== undefined) {
      again.current = true;
      return inFlight.current;
    }
    setStatus((s) => ({ ...s, state: 'saving' }));
    const request = (async () => {
      try {
        const saved = await saveDraft(to, latest, base);
        draftId.current = saved.id;
        lastSent.current = json;
        kept.current = true;
        setStatus({ state: 'saved', savedAt: new Date(saved.savedAt) });
      } catch (error) {
        if (error instanceof SessionEndedError) {
          // The login page opens; nothing is outstanding any more, so the browser does not ask.
          stopped.current = true;
          setStatus((s) => ({ ...s, state: 'failed' }));
          return;
        }
        setStatus((s) => ({ ...s, state: failureState(error) }));
        clearTimer();
        timer.current = window.setTimeout(() => {
          void send();
        }, RETRY_DELAY_MS);
      } finally {
        inFlight.current = undefined;
      }
    })();
    inFlight.current = request;
    await request;
    if (again.current) {
      again.current = false;
      await send();
    }
  }, [clearTimer]);

  const flush = useCallback(async (): Promise<void> => {
    clearTimer();
    if (inFlight.current !== undefined) {
      await inFlight.current;
    }
    await send();
  }, [clearTimer, send]);

  useEffect(() => {
    if (target === undefined || unchanged(canonical(values))) {
      return;
    }
    setStatus((s) => ({ ...s, state: 'pending' }));
    clearTimer();
    timer.current = window.setTimeout(() => {
      void send();
    }, SAVE_DELAY_MS);
  }, [values, target, clearTimer, send]);

  useEffect(() => {
    /**
     * Saves at once when asked to.
     *
     * @param event the event, with the list of pending saves
     */
    const onFlush = (event: Event): void => {
      const saving = flush().then(() => !unsentCheck.current());
      if (event instanceof CustomEvent) {
        (event.detail as FlushDetail | null)?.pending.push(saving);
      }
    };
    window.addEventListener(FLUSH_EVENT, onFlush);
    return () => {
      window.removeEventListener(FLUSH_EVENT, onFlush);
    };
  }, [flush]);

  useEffect(() => {
    if (!outstanding) {
      return undefined;
    }
    /**
     * Lets the browser ask before leaving while a save is outstanding.
     *
     * @param event the event
     */
    const onBeforeUnload = (event: BeforeUnloadEvent): void => {
      if (!isLeavingApp() && !stopped.current) {
        event.preventDefault();
      }
    };
    window.addEventListener('beforeunload', onBeforeUnload);
    return () => {
      window.removeEventListener('beforeunload', onBeforeUnload);
    };
  }, [outstanding]);

  useEffect(
    () => () => {
      // Leaving the form: save what is pending at once and say that the inputs stay (FR-014).
      const pending = timer.current !== undefined && !stopped.current;
      clearTimer();
      if (pending) {
        void send();
      }
      if (pending || (draftId.current !== undefined && kept.current)) {
        window.dispatchEvent(new Event(KEPT_EVENT));
      }
    },
    [clearTimer, send],
  );

  const markSaved = useCallback(
    async (created?: { mandateId: string; objectId?: string }): Promise<void> => {
      // No further save may start and reach the server after „saved“ (code review 025).
      finishing.current = true;
      again.current = false;
      clearTimer();
      try {
        while (inFlight.current !== undefined) {
          await inFlight.current;
        }
        const { target: to, values: latest, baseVersion: base } = current.current;
        const json = canonical(latest);
        if (to !== undefined && draftId.current !== undefined && json !== lastSent.current) {
          const saved = await saveDraft(to, latest, base).catch(() => undefined);
          if (saved !== undefined) {
            draftId.current = saved.id;
          }
        }
        const id = draftId.current;
        lastSent.current = json;
        kept.current = false;
        setStatus({ state: 'idle' });
        if (id !== undefined) {
          await markDraftSaved(id, created).catch(() => undefined);
        }
      } finally {
        finishing.current = false;
      }
    },
    [clearTimer],
  );

  const discard = useCallback(async (): Promise<void> => {
    clearTimer();
    if (inFlight.current !== undefined) {
      await inFlight.current;
    }
    const id = draftId.current;
    draftId.current = undefined;
    kept.current = false;
    lastSent.current = canonical(current.current.values);
    setStatus({ state: 'idle' });
    if (id !== undefined) {
      await deleteDraft(id).catch(() => undefined);
    }
  }, [clearTimer]);

  const adopt = useCallback((id: string, adopted: DraftValues): void => {
    draftId.current = id;
    lastSent.current = canonical(adopted);
  }, []);

  return { status, flush, markSaved, discard, adopt, outstanding };
}
