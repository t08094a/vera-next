/**
 * State of an administration page for a setting with a list of entries (019 "Einzelstücke", 033
 * "Aushändigung der Unterlagen", 038 "Häufige Fragen", 041 "Anlagen zum Antrag"): loading, renewed login, saving with the version read before and the messages.
 */
import { useEffect, useRef, useState } from 'react';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { refused, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { validRenewal, type RenewalProgress, type RenewalProps } from '../auth/Renewal';
import { adminProblemText, needsRenewal } from './problems';

/** Messages of the pages for rules that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die Regeln prüfen.',
  STALE_VERSION:
    'Die Regeln wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** What a page tells the hook. */
export interface RuleSettingOptions<T> {
  /** Loads the rules. */
  readonly load: () => Promise<T>;
  /**
   * Puts loaded or saved rules into the form.
   *
   * @param rules the rules
   */
  readonly onRules: (rules: T) => void;
  /** Messages of the field errors by code, or by `field:code` for a field with its own message. */
  readonly codeMessages: Readonly<Record<string, string>>;
  /** Messages per problem code of a page that keeps no rules, instead of those for rules. */
  readonly problemMessages?: Readonly<Record<string, string>>;
}

/** What a page gets from the hook. */
export interface RuleSetting<T> {
  /** The stored rules, once loaded. */
  readonly loaded: T | undefined;
  /** Message per field path. */
  readonly fieldErrors: Readonly<Record<string, string>>;
  /** Result of the last action. */
  readonly message: Result | undefined;
  /** Whether saving is possible: login renewed and nothing being saved. */
  readonly ready: boolean;
  /** Properties of the renewed login, without its purpose. */
  readonly renewal: RenewalProps;
  /**
   * Shows errors found in the browser; nothing is sent.
   *
   * @param errors the messages per field path
   */
  readonly reject: (errors: Readonly<Record<string, string>>) => void;
  /**
   * Saves the rules.
   *
   * @param change sends the change
   * @param success the message after it, also depending on what was stored
   */
  readonly save: (
    change: () => Promise<T>,
    success: string | ((saved: T) => string),
  ) => Promise<void>;
  /**
   * Does something that stores nothing, such as a sample, and shows why it failed like {@link save}.
   *
   * @param action the action
   */
  readonly attempt: (action: () => Promise<void>) => Promise<void>;
  /** Removes the messages of an earlier action. */
  readonly clear: () => void;
}

/**
 * Loads and saves rules with periods.
 *
 * @param options the requests and messages of the page
 * @returns state and actions
 */
export function useRuleSetting<T>(options: RuleSettingOptions<T>): RuleSetting<T> {
  const { state, refresh } = useSession();
  const [progress, setProgress] = useState<RenewalProgress>('none');
  const [loaded, setLoaded] = useState<T | undefined>(undefined);
  const [fieldErrors, setFieldErrors] = useState<Readonly<Record<string, string>>>({});
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const latest = useRef(options);

  useEffect(() => {
    latest.current = options;
  });

  useEffect(() => {
    let active = true;
    latest.current.load().then(
      (rules) => {
        if (active) {
          setLoaded(rules);
          latest.current.onRules(rules);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused(adminProblemText(error)));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Shows the failure of a request; conflicts load the current state.
   *
   * @param error the error
   */
  function failed(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (needsRenewal(error)) {
      setProgress('none');
      void refresh();
    }
    if (error instanceof ApiProblem) {
      const found: Record<string, string> = {};
      for (const problem of error.fieldErrors) {
        const text =
          options.codeMessages[`${problem.field}:${problem.code}`] ??
          options.codeMessages[problem.code];
        if (text !== undefined) {
          found[problem.field] = text;
        }
      }
      setFieldErrors(found);
      if (error.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
    setMessage(refused(adminProblemText(error, options.problemMessages ?? OVERRIDES)));
  }

  /** Keeps that the password was accepted. */
  function passwordAccepted(): void {
    setProgress('password');
  }

  /** Keeps that the login is renewed. */
  async function renewed(): Promise<void> {
    setProgress('complete');
    await refresh();
  }

  /**
   * Shows errors found in the browser.
   *
   * @param errors the messages per field path
   */
  function reject(errors: Readonly<Record<string, string>>): void {
    setFieldErrors(errors);
    setMessage(refused((options.problemMessages ?? OVERRIDES).VALIDATION_FAILED ?? ''));
  }

  /** Removes the messages of an earlier action. */
  function clear(): void {
    setMessage(undefined);
    setFieldErrors({});
  }

  /**
   * Does something that stores nothing and shows why it failed.
   *
   * @param action the action
   */
  async function attempt(action: () => Promise<void>): Promise<void> {
    clear();
    try {
      await action();
    } catch (error: unknown) {
      failed(error);
    }
  }

  /**
   * Saves the rules and shows the result.
   *
   * @param change sends the change
   * @param success the message after it, also depending on what was stored
   */
  async function save(
    change: () => Promise<T>,
    success: string | ((saved: T) => string),
  ): Promise<void> {
    clear();
    setSaving(true);
    try {
      const saved = await change();
      setLoaded(saved);
      options.onRules(saved);
      setMessage(succeeded(typeof success === 'string' ? success : success(saved)));
    } catch (error: unknown) {
      failed(error);
    } finally {
      setSaving(false);
    }
  }

  return {
    loaded,
    fieldErrors,
    message,
    ready: (until !== undefined || progress === 'complete') && !saving,
    renewal: { renewal: progress, until, onPassword: passwordAccepted, onComplete: renewed },
    reject,
    save,
    attempt,
    clear,
  };
}
