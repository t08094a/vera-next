/** Loads what a page shows, and loads it again on request (049, 050 contracts/ui.md). */
import { useCallback, useEffect, useState } from 'react';
import { SessionEndedError } from '../api/client';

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
  /** Shows a newer value that another request returned. */
  readonly replace: (value: T) => void;
}

/** One attempt; another request or another try is a new attempt. */
interface Attempt<T> {
  readonly load: () => Promise<T>;
  readonly tries: number;
}

/**
 * Loads a value and drops answers to earlier attempts.
 *
 * @param load the request; a new function loads anew, so it has to stay the same between renders
 * @param describeProblem says in German why loading failed; the same function on every render
 * @returns the value and the way to load it again
 */
export function useLoaded<T>(
  load: () => Promise<T>,
  describeProblem: (error: unknown) => string,
): Loaded<T> {
  const [tries, setTries] = useState(0);
  const [value, setValue] = useState<{ readonly loaded: T } | undefined>(undefined);
  const [answered, setAnswered] = useState<(Attempt<T> & { failure?: string }) | undefined>();

  useEffect(() => {
    let current = true;
    load().then(
      (loaded) => {
        if (current) {
          setValue({ loaded });
          setAnswered({ load, tries });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setAnswered({ load, tries, failure: describeProblem(error) });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [tries, load, describeProblem]);

  const reload = useCallback(() => {
    setTries((before) => before + 1);
  }, []);
  const replace = useCallback((loaded: T) => {
    setValue({ loaded });
  }, []);
  const busy = answered?.load !== load || answered.tries !== tries;
  const failure = busy ? undefined : answered.failure;
  return { value: value?.loaded, failure, busy, reload, replace };
}
