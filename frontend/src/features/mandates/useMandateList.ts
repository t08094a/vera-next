/**
 * Loads the mandate list (028 FR-004, FR-014; research R7). The list lives only in the state of the
 * page and is loaded again on every return.
 */
import { useEffect, useRef, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import {
  listMandates,
  listProblem,
  type MandateListRequest,
  type MandatePage,
} from './mandateListApi';

/** Time until a running request is announced (028 FR-021). */
const ANNOUNCE_AFTER_MS = 1000;

/** The list as the page shows it. */
export interface MandateList {
  /** The last loaded page; it stays while the next one is loading or after a failure. */
  readonly page: MandatePage | undefined;
  /** The request that gave this page. */
  readonly request: MandateListRequest | undefined;
  /** Why the last request failed. */
  readonly failure: string | undefined;
  /** Whether a request is running. */
  readonly busy: boolean;
  /** Whether it has been running for so long that it is announced. */
  readonly slow: boolean;
}

/** The last loaded page with its request. */
interface Loaded {
  /** The page. */
  readonly page: MandatePage;
  /** Its request. */
  readonly request: MandateListRequest;
}

/** Outcome of the last answered request. */
interface Answer {
  /** The request as text. */
  readonly key: string;
  /** Why it failed. */
  readonly failure?: string;
}

/** What happens to a request, unless it is ended before. */
interface Outcome {
  /** Takes the page. */
  readonly loaded: (page: MandatePage) => void;
  /** Takes the message of a failure. */
  readonly failed: (message: string) => void;
  /** Tells that the request has been running for so long that it is announced. */
  readonly slow: () => void;
}

/**
 * Starts a request. Once ended it reports nothing more, not even an answer already on its way. The
 * end of the session is no failure of the list, because the application then leaves the page.
 *
 * @param wanted what is listed
 * @param outcome takes what happens
 * @returns ends the request
 */
function startRequest(wanted: MandateListRequest, outcome: Outcome): () => void {
  const controller = new AbortController();
  const timer = setTimeout(outcome.slow, ANNOUNCE_AFTER_MS);
  listMandates(wanted, controller.signal)
    .then(
      (page) => {
        if (!controller.signal.aborted) {
          outcome.loaded(page);
        }
      },
      (error: unknown) => {
        if (!controller.signal.aborted && !(error instanceof SessionEndedError)) {
          outcome.failed(listProblem(error));
        }
      },
    )
    .finally(() => {
      clearTimeout(timer);
    });
  return () => {
    clearTimeout(timer);
    controller.abort();
  };
}

/**
 * Loads the list whenever the request changes. A new request ends the running one, so a late answer
 * never replaces a newer one, and none arrives after the page is gone.
 *
 * @param request what is listed
 * @param onOtherPage takes the page that the server returned instead of the requested one (FR-013)
 * @returns the list
 */
export function useMandateList(
  request: MandateListRequest,
  onOtherPage: (page: number) => void,
): MandateList {
  const key = JSON.stringify(request);
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);
  const [answer, setAnswer] = useState<Answer | undefined>(undefined);
  const [slowKey, setSlowKey] = useState<string | undefined>(undefined);
  const answered = useRef<string | undefined>(undefined);
  const otherPage = useRef(onOtherPage);
  useEffect(() => {
    otherPage.current = onOtherPage;
  });

  useEffect(() => {
    if (answered.current === key) {
      // Only the number of the page followed the answer; its entries are already here.
      answered.current = undefined;
      return undefined;
    }
    const wanted = JSON.parse(key) as MandateListRequest;
    const end = startRequest(wanted, {
      /**
       * Shows the page; the choice follows if it is another one than requested (FR-013).
       *
       * @param page the page
       */
      loaded: (page) => {
        const shown = { ...wanted, page: page.page };
        setLoaded({ page, request: shown });
        setAnswer({ key: JSON.stringify(shown) });
        if (page.page !== wanted.page) {
          answered.current = JSON.stringify(shown);
          otherPage.current(page.page);
        }
      },
      /**
       * Keeps the shown page and tells why there is no newer one.
       *
       * @param failure the message
       */
      failed: (failure) => {
        setAnswer({ key, failure });
      },
      /** Announces the running request. */
      slow: () => {
        setSlowKey(key);
      },
    });
    return () => {
      end();
      setSlowKey(undefined);
      if (answered.current === undefined) {
        // The same request counts as running again if the user returns to it.
        setAnswer(undefined);
      }
    };
  }, [key]);

  const busy = answer?.key !== key;
  return {
    page: loaded?.page,
    request: loaded?.request,
    failure: busy ? undefined : answer.failure,
    busy,
    slow: busy && slowKey === key,
  };
}
