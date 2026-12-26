/**
 * After the login: back to the form of the last draft if the previous session ended by itself,
 * else a hint at the own drafts (025 FR-005, contracts/ui.md „Nach der Anmeldung“).
 */
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { SessionEndedError } from '../../shared/api/client';
import { draftPath, listDrafts, type DraftSummary } from './draftsApi';

/** Logins (by their end) whose return to a form was already decided in this page. */
const handledLogins = new Set<string>();

/** Logins whose hint was closed. */
const closedHints = new Set<string>();

/** Longest duration of a login (001 FR-004); the start of the login is its end minus this. */
const LOGIN_MS = 8 * 60 * 60 * 1000;

/**
 * The draft to return to: the newest open one saved after the previous login and before the
 * current one, so drafts of the running session never send the user back (code review 025).
 *
 * @param drafts the own drafts, newest first
 * @param previousLoginAt the previous login, if known
 * @param sessionEndsAt the hard end of the current login, if known
 * @returns the draft, or undefined
 */
export function resumeTarget(
  drafts: readonly DraftSummary[],
  previousLoginAt: string | null | undefined,
  sessionEndsAt?: string | null,
): DraftSummary | undefined {
  const until =
    sessionEndsAt === null || sessionEndsAt === undefined
      ? Number.POSITIVE_INFINITY
      : Date.parse(sessionEndsAt) - LOGIN_MS;
  const since =
    previousLoginAt === null || previousLoginAt === undefined ? 0 : Date.parse(previousLoginAt);
  return drafts.find(
    (draft) =>
      draft.state === 'OPEN' &&
      Date.parse(draft.savedAt) > since &&
      Date.parse(draft.savedAt) < until,
  );
}

/**
 * Text of the hint.
 *
 * @param drafts the own drafts
 * @returns the sentence
 */
function hintText(drafts: readonly DraftSummary[]): string {
  const count = drafts.length;
  const newMandates = drafts.filter((draft) => draft.form === 'MANDATE_CREATE').length;
  const all = count === 1 ? 'Sie haben 1 Entwurf' : `Sie haben ${String(count)} Entwürfe`;
  if (newMandates === 0) {
    return `${all}.`;
  }
  return newMandates === 1
    ? `${all}, davon 1 für ein noch nicht angelegtes Mandat.`
    : `${all}, davon ${String(newMandates)} für noch nicht angelegte Mandate.`;
}

/**
 * Returns to the last draft or shows the hint at the own drafts.
 *
 * @returns the hint, or nothing
 */
export function DraftNotice(): React.JSX.Element | null {
  const { state } = useSession();
  const navigate = useNavigate();
  const login = state?.sessionEndsAt ?? undefined;
  const [drafts, setDrafts] = useState<readonly DraftSummary[] | undefined>(undefined);
  const [closed, setClosed] = useState(() => login !== undefined && closedHints.has(login));

  useEffect(() => {
    if (state?.step !== 'AUTHENTICATED' || login === undefined) {
      return undefined;
    }
    let active = true;
    listDrafts().then(
      (loaded) => {
        if (!active) {
          return;
        }
        if (state.previousSessionExpired === true && !handledLogins.has(login)) {
          handledLogins.add(login);
          const target = resumeTarget(loaded, state.previousLogin?.at, state.sessionEndsAt);
          if (target !== undefined) {
            void navigate(draftPath(target));
            return;
          }
        }
        handledLogins.add(login);
        setDrafts(loaded);
      },
      (error: unknown) => {
        if (!(error instanceof SessionEndedError)) {
          setDrafts([]);
        }
      },
    );
    return () => {
      active = false;
    };
  }, [state, login, navigate]);

  if (drafts === undefined || drafts.length === 0 || closed) {
    return null;
  }
  return (
    <aside className="draft-notice notice" aria-label="Entwürfe">
      <p>
        {hintText(drafts)} <Link to="/entwuerfe">Meine Entwürfe</Link>{' '}
        <button
          type="button"
          onClick={() => {
            if (login !== undefined) {
              closedHints.add(login);
            }
            setClosed(true);
          }}
        >
          Hinweis schließen
        </button>
      </p>
    </aside>
  );
}
