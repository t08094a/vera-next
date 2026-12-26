/**
 * Term, status, order and page of the mandate list (028 FR-013, research R7; data-model.md:
 * Listenauswahl). They live only in the memory of the page and belong to the logged in account, so
 * they stay while the user opens mandates or other areas, and are gone after a reload, a logout or
 * the end of the session (FR-017). The list itself is never kept here.
 */
import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react';
import type { MandateListRequest } from './mandateListApi';

/** The choice of the user. */
export interface MandateListChoice {
  /** The content of the filter field, also if it cannot filter. */
  readonly text: string;
  /** What is listed. */
  readonly request: MandateListRequest;
}

/** The choice as the page uses it. */
export interface MandateListSelection {
  /** The account it belongs to. */
  readonly account: string | undefined;
  /** The current choice. */
  readonly choice: MandateListChoice;
  /** Changes the content of the filter field; the list follows with {@link select}. */
  readonly setText: (text: string) => void;
  /** Changes what is listed; without page it starts at the first one. */
  readonly select: (change: Partial<MandateListRequest>) => void;
  /** Empties the filter and shows running mandates again; the order stays (FR-007). */
  readonly reset: () => void;
}

/** The choice before the user changes anything. */
const DEFAULT_CHOICE: MandateListChoice = {
  text: '',
  request: { query: '', status: 'RUNNING', sort: 'MANDATE_NUMBER', direction: 'ASC', page: 0 },
};

/** The context; `undefined` outside of the provider. */
const MandateListContext = createContext<MandateListSelection | undefined>(undefined);

/**
 * Keeps the choice for the pages of the application.
 *
 * @param props the properties
 * @param props.account the logged in trusted person; another one or none starts anew
 * @param props.children the pages
 * @returns the provider
 */
export function MandateListProvider({
  account,
  children,
}: {
  readonly account: string | undefined;
  readonly children: ReactNode;
}): React.JSX.Element {
  const [owner, setOwner] = useState(account);
  const [choice, setChoice] = useState(DEFAULT_CHOICE);
  if (owner !== account) {
    // While rendering, so no page ever sees the choice of another account.
    setOwner(account);
    setChoice(DEFAULT_CHOICE);
  }

  const setText = useCallback((text: string): void => {
    setChoice((now) => ({ ...now, text }));
  }, []);

  const select = useCallback((change: Partial<MandateListRequest>): void => {
    setChoice((now) => ({ ...now, request: { ...now.request, page: 0, ...change } }));
  }, []);

  const reset = useCallback((): void => {
    setChoice((now) => ({
      text: '',
      request: { ...now.request, query: '', status: 'RUNNING', page: 0 },
    }));
  }, []);

  const value = useMemo(
    () => ({ account, choice, setText, select, reset }),
    [account, choice, setText, select, reset],
  );
  return <MandateListContext.Provider value={value}>{children}</MandateListContext.Provider>;
}

/**
 * The choice of the surrounding provider.
 *
 * @returns the choice
 * @throws {Error} outside of the application frame
 */
export function useMandateListSelection(): MandateListSelection {
  const selection = useContext(MandateListContext);
  if (selection === undefined) {
    throw new Error('MandateListProvider is missing');
  }
  return selection;
}
