/**
 * Lock of the page while a form stands beside the mandate (031 FR-020, research R6).
 *
 * The mandate stays readable with mouse, keyboard and screen reader, so the page is not `inert` as
 * behind a {@link Modal}. Instead a disabled `<fieldset>` locks the buttons and fields; links and
 * summaries know no `disabled` and have their own components. The lock prevents mistakes only; the
 * server alone checks rights and inputs (FR-024).
 */
import {
  createContext,
  use,
  useCallback,
  useMemo,
  useState,
  type ComponentProps,
  type ReactNode,
} from 'react';
import { Link, type LinkProps } from 'react-router';
import { useWideScreen } from './useWideScreen';

/** State of the lock and how a form sets it. */
export interface PageLock {
  /** Whether a form is open; everything outside it is locked. */
  readonly open: boolean;
  /** Whether the form fills the screen, so nothing outside it may get the focus. */
  readonly covered: boolean;
  /**
   * Locks the page. Call it in a layout effect and its result in the cleanup: then the lock ends
   * whenever the form disappears, also after an error, and before the focus returns to the page.
   *
   * @returns the function that ends the lock
   */
  readonly lock: () => () => void;
}

/** The lock of the page; without a provider nothing is ever locked. */
const PageLockContext = createContext<PageLock>({
  open: false,
  covered: false,
  /**
   * Locks nothing.
   *
   * @returns a function that does nothing
   */
  lock: () => () => undefined,
});

/**
 * Reads the lock of the page.
 *
 * @returns the lock
 */
export function usePageLock(): PageLock {
  return use(PageLockContext);
}

/**
 * Shares the lock between the form and the parts of the page.
 *
 * @param props the properties
 * @param props.children the page with its forms
 * @returns the page
 */
export function PageLockProvider({
  children,
}: {
  readonly children: ReactNode;
}): React.JSX.Element {
  const [forms, setForms] = useState(0);
  const wide = useWideScreen();
  const lock = useCallback(() => {
    setForms((count) => count + 1);
    return () => {
      // The focus returns before React draws the page again, and a disabled button would refuse it.
      for (const area of document.querySelectorAll<HTMLFieldSetElement>('.locked-area')) {
        area.disabled = false;
      }
      setForms((count) => count - 1);
    };
  }, []);
  const open = forms > 0;
  const value = useMemo(() => ({ open, covered: open && !wide, lock }), [open, wide, lock]);
  return <PageLockContext value={value}>{children}</PageLockContext>;
}

/**
 * A part of the page whose buttons and fields are locked while a form is open. It has no box of its
 * own, on the screen and in print.
 *
 * @param props the properties
 * @param props.children the part; never the form itself
 * @returns the part
 */
export function LockedArea({ children }: { readonly children: ReactNode }): React.JSX.Element {
  const { open } = usePageLock();
  return (
    <fieldset role="none" className="locked-area" disabled={open}>
      {children}
    </fieldset>
  );
}

/** Properties of {@link LockableLink}: a page of the application, or a file with its address. */
export type LockableLinkProps = LinkProps | (ComponentProps<'a'> & { readonly href: string });

/**
 * A link inside a {@link LockedArea}. While a form is open it stands there without a target: the text
 * stays readable, and neither mouse nor keyboard triggers it.
 *
 * @param props the properties of the link
 * @returns the link
 */
export function LockableLink(props: LockableLinkProps): React.JSX.Element {
  const { open } = usePageLock();
  if (!open) {
    return 'to' in props ? <Link {...props} /> : <a {...props} />;
  }
  return (
    <a
      role="link"
      aria-disabled="true"
      aria-current={props['aria-current']}
      className={props.className}
    >
      {props.children}
    </a>
  );
}

/**
 * The visible line of a `<details>` inside a {@link LockedArea}; while a form is open, it neither
 * opens nor closes.
 *
 * @param props the properties of the element
 * @returns the line
 */
export function LockableSummary(props: ComponentProps<'summary'>): React.JSX.Element {
  const { open } = usePageLock();
  return (
    <summary
      {...props}
      {...(open
        ? {
            'aria-disabled': true,
            tabIndex: -1,
            /**
             * Keeps the details as they are.
             *
             * @param event the click
             */
            onClick: (event) => {
              event.preventDefault();
            },
          }
        : {})}
    />
  );
}
