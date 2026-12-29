/** Loads what a page of the transfers shows, and loads it again on request (049 contracts/ui.md). */
import { useCallback, useEffect, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { loadProblem } from './transferTexts';

/** What was loaded. */
export interface Loaded<T> {
  /** The newest value; it stays while the next one loads. */
  readonly value: T | undefined;
  /** Why the last attempt failed. */
  readonly failure: string | undefined;
  /** Whether an attempt is running. */
  readonly busy: boolean;
  /** Loads again. */
  readonly reload: () => void;
}

/**
 * Loads a value and drops answers to earlier attempts.
 *
 * @param load the request; the same function on every render
 * @param fallback the message of a failure without a known reason
 * @returns the value and the way to load it again
 */
export function useLoaded<T>(load: () => Promise<T>, fallback: string): Loaded<T> {
  const [attempt, setAttempt] = useState<object>({});
  const [value, setValue] = useState<T | undefined>(undefined);
  const [answered, setAnswered] = useState<{ attempt: object; failure?: string } | undefined>();

  useEffect(() => {
    let current = true;
    load().then(
      (loaded) => {
        if (current) {
          setValue(loaded);
          setAnswered({ attempt });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setAnswered({ attempt, failure: loadProblem(error, fallback) });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [attempt, load, fallback]);

  const reload = useCallback(() => {
    setAttempt({});
  }, []);
  const busy = answered?.attempt !== attempt;
  return { value, failure: busy ? undefined : answered.failure, busy, reload };
}
