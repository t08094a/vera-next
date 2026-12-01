/**
 * Routes of contracts/ui.md and the redirect to the page of the current login step.
 *
 * Every route belongs to exactly one login step. If the session is in another step, the browser
 * is sent to the page of that step; the server enforces the same rules (contracts/modules.md).
 * The pages themselves follow with the user stories; until then each route shows its title.
 */
import { Navigate, type RouteObject } from 'react-router';
import type { ReactNode } from 'react';
import { AccountPage } from '../features/auth/AccountPage';
import { InitialPasswordPage } from '../features/auth/InitialPasswordPage';
import { LoginPage } from '../features/auth/LoginPage';
import { PasskeyEnrollmentPage } from '../features/auth/PasskeyEnrollmentPage';
import { SecondFactorPage } from '../features/auth/SecondFactorPage';
import { MandateCreatePage } from '../features/mandates/MandateCreatePage';
import { MandateDetailPage } from '../features/mandates/MandateDetailPage';
import { MandateEditPage } from '../features/mandates/MandateEditPage';
import { MandateListPage } from '../features/mandates/MandateListPage';
import { Layout } from './Layout';
import { useSession, type AuthState } from './SessionContext';

/** Login step of the session. */
type Step = AuthState['step'];

/** Start page of each login step. */
export const HOME_BY_STEP: Readonly<Record<Step, string>> = {
  ANONYMOUS: '/anmelden',
  PASSWORD_CHANGE: '/erstanmeldung/passwort',
  PASSKEY_ENROLLMENT: '/erstanmeldung/passkey',
  SECOND_FACTOR: '/anmelden/zweiter-faktor',
  AUTHENTICATED: '/mandate',
};

/** A page of the route table. */
interface PageRoute {
  /** Path pattern of React Router. */
  readonly path: string;
  /** Login step in which the page may be shown. */
  readonly step: Step;
  /** Title shown until the page of the user story exists. */
  readonly title: string;
  /** The page, once its user story is implemented. */
  readonly page?: () => React.JSX.Element;
}

/** All pages of contracts/ui.md. */
const PAGES: readonly PageRoute[] = [
  { path: '/anmelden', step: 'ANONYMOUS', title: 'Anmelden', page: LoginPage },
  {
    path: '/erstanmeldung/passwort',
    step: 'PASSWORD_CHANGE',
    title: 'Eigenes Passwort festlegen',
    page: InitialPasswordPage,
  },
  {
    path: '/erstanmeldung/passkey',
    step: 'PASSKEY_ENROLLMENT',
    title: 'Passkey registrieren',
    page: PasskeyEnrollmentPage,
  },
  {
    path: '/anmelden/zweiter-faktor',
    step: 'SECOND_FACTOR',
    title: 'Zweiter Faktor',
    page: SecondFactorPage,
  },
  { path: '/mandate', step: 'AUTHENTICATED', title: 'Meine Mandate', page: MandateListPage },
  { path: '/mandate/neu', step: 'AUTHENTICATED', title: 'Neues Mandat', page: MandateCreatePage },
  { path: '/mandate/:id', step: 'AUTHENTICATED', title: 'Mandat', page: MandateDetailPage },
  {
    path: '/mandate/:id/bearbeiten',
    step: 'AUTHENTICATED',
    title: 'Mandat bearbeiten',
    page: MandateEditPage,
  },
  { path: '/konto', step: 'AUTHENTICATED', title: 'Zugang verwalten', page: AccountPage },
];

/**
 * Shows the page if the session is in its step, otherwise redirects.
 *
 * @param props the properties
 * @param props.step login step of the page
 * @param props.children the page
 * @returns the page, a redirect or nothing while the state is loading
 */
function StepGuard({
  step,
  children,
}: {
  readonly step: Step;
  readonly children: ReactNode;
}): React.JSX.Element | null {
  const { state } = useSession();
  if (state === undefined) {
    return null;
  }
  if (state.step !== step) {
    return <Navigate to={HOME_BY_STEP[state.step]} replace />;
  }
  return <>{children}</>;
}

/**
 * Sends unknown paths to the page of the current step.
 *
 * @returns a redirect, or nothing while the state is loading
 */
function ToHome(): React.JSX.Element | null {
  const { state } = useSession();
  return state === undefined ? null : <Navigate to={HOME_BY_STEP[state.step]} replace />;
}

/**
 * Placeholder of a page that follows with its user story.
 *
 * @param props the properties
 * @param props.title the page title
 * @returns the heading
 */
function PageTitle({ title }: { readonly title: string }): React.JSX.Element {
  return <h1>{title}</h1>;
}

/** Route table for {@link createBrowserRouter} and tests. */
export const routes: RouteObject[] = [
  {
    element: <Layout />,
    children: [
      ...PAGES.map((page) => ({
        path: page.path,
        element: (
          <StepGuard step={page.step}>
            {page.page === undefined ? <PageTitle title={page.title} /> : <page.page />}
          </StepGuard>
        ),
      })),
      { path: '*', element: <ToHome /> },
    ],
  },
];
