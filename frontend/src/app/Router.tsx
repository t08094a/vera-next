/**
 * Routes of contracts/ui.md (001, 002 and 003) and the redirect to the page of the current login step.
 *
 * Every route belongs to one or more login steps and, after a complete login, may need a role. If
 * the session does not fit, the browser is sent to the home page of its step and roles; the
 * server enforces the same rules (contracts/modules.md, 002 research R7). Pages that follow with
 * later user stories show their title until then.
 */
import { Navigate, type RouteObject } from 'react-router';
import { UnsavedChanges } from '../shared/UnsavedChanges';
import type { ReactNode } from 'react';
import { AccountsPage } from '../features/admin/AccountsPage';
import { OrganisationPage } from '../features/admin/OrganisationPage';
import { RetentionPage } from '../features/admin/RetentionPage';
import { VatRatesPage } from '../features/admin/VatRatesPage';
import { PositionTemplatesPage } from '../features/admin/PositionTemplatesPage';
import { AnnexesPage } from '../features/admin/AnnexesPage';
import { FaqAdminPage } from '../features/admin/FaqAdminPage';
import { HandoverRulesPage } from '../features/admin/HandoverRulesPage';
import { SumReviewRulesPage } from '../features/admin/SumReviewRulesPage';
import { AcquirerTerminationRulesPage } from '../features/admin/AcquirerTerminationRulesPage';
import { SingleItemRulesPage } from '../features/admin/SingleItemRulesPage';
import { SumLimitsPage } from '../features/admin/SumLimitsPage';
import { ExportPage } from '../features/export/ExportPage';
import { CHECK_PAGE, hasPendingCheck } from '../features/check/checkLink';
import { CheckPage } from '../features/check/CheckPage';
import { ContributionPage } from '../features/contribution/ContributionPage';
import { ContributionSettingsPage } from '../features/admin/ContributionSettingsPage';
import { ApprovalsPage } from '../features/admin/ApprovalsPage';
import { InvitationsPage } from '../features/admin/InvitationsPage';
import { AccountPage } from '../features/auth/AccountPage';
import { InitialPasswordPage } from '../features/auth/InitialPasswordPage';
import { LoginPage } from '../features/auth/LoginPage';
import { DraftsPage } from '../features/drafts/DraftsPage';
import { FaqPage } from '../features/faq/FaqPage';
import { PasskeyEnrollmentPage } from '../features/auth/PasskeyEnrollmentPage';
import { SecondFactorPage } from '../features/auth/SecondFactorPage';
import { AwaitingApprovalPage } from '../features/registration/AwaitingApprovalPage';
import { RegistrationCodePage } from '../features/registration/RegistrationCodePage';
import { RegistrationPasswordPage } from '../features/registration/RegistrationPasswordPage';
import { ResetCodePage } from '../features/reset/ResetCodePage';
import { ResetPasswordPage } from '../features/reset/ResetPasswordPage';
import { LegacyImportPage } from '../features/mandates/LegacyImportPage';
import { MandateCreatePage } from '../features/mandates/MandateCreatePage';
import { MandateDetailPage } from '../features/mandates/MandateDetailPage';
import { MandateEditPage } from '../features/mandates/MandateEditPage';
import { PolicyholderChangePage } from '../features/mandates/PolicyholderChangePage';
import { MandateVersionPage } from '../features/mandates/MandateVersionPage';
import { MandateListPage } from '../features/mandates/MandateListPage';
import { OwnProposalsPage } from '../features/mandates/OwnProposalsPage';
import { SumReviewListPage } from '../features/mandates/SumReviewListPage';
import { NoticeListPage } from '../features/office/NoticeListPage';
import { NoticePage } from '../features/office/NoticePage';
import { OtherPositionsPage } from '../features/office/OtherPositionsPage';
import { ProposalListPage } from '../features/office/ProposalListPage';
import { OfficeQuestionListPage } from '../features/questions/OfficeQuestionListPage';
import { OfficeQuestionPage } from '../features/questions/OfficeQuestionPage';
import { QuestionFormPage } from '../features/questions/QuestionFormPage';
import { QuestionListPage } from '../features/questions/QuestionListPage';
import { QuestionPage } from '../features/questions/QuestionPage';
import { AdminAbsencePage, OfficeAbsencePage } from '../features/transfers/AbsenceTransfersPage';
import { TransferFormPage } from '../features/transfers/TransferFormPage';
import { TransfersPage } from '../features/transfers/TransfersPage';
import { SettingsPage } from '../features/settings/SettingsPage';
import { Layout } from './Layout';
import { useSession, type AuthState } from './SessionContext';

/** Login step of the session. */
type Step = AuthState['step'];

/** Role of an account. */
type Role = NonNullable<AuthState['roles']>[number];

/** Start page of each login step; a complete login without role of a trusted person differs. */
export const HOME_BY_STEP: Readonly<Record<Step, string>> = {
  ANONYMOUS: '/anmelden',
  PASSWORD_CHANGE: '/erstanmeldung/passwort',
  PASSKEY_ENROLLMENT: '/erstanmeldung/passkey',
  SECOND_FACTOR: '/anmelden/zweiter-faktor',
  REGISTRATION_PASSWORD: '/konto-anlegen/passwort',
  REGISTRATION_PASSKEY: '/konto-anlegen/passkey',
  RESET_PASSWORD: '/zugang-zuruecksetzen/passwort',
  RESET_PASSKEY: '/zugang-zuruecksetzen/passkey',
  AWAITING_APPROVAL: '/freigabe-ausstehend',
  AUTHENTICATED: '/mandate',
};

/** Start page of administrators without the role of a trusted person (002 contracts/ui.md). */
const ADMINISTRATION_HOME = '/verwaltung/freigaben';

/** Start page of an account with the role „Export“ only (005 contracts/ui.md). */
const EXPORT_HOME = '/export';

/** Start page of an account with the role „Lastschrift“ only (009 contracts/ui.md). */
const CONTRIBUTION_HOME = '/beitragseinzug';

/** Start page of an account of the office (046 contracts/ui.md). */
const OFFICE_HOME = '/geschaeftsstelle';

/** The roles of the office, „Geschäftsführer“ and „Schreibkraft“ (046 FR-001). */
const OFFICE_ROLES: readonly Role[] = ['OFFICE_MANAGER', 'OFFICE_CLERK'];

/**
 * Tells whether the session has a role.
 *
 * @param state the session state
 * @param role the role
 * @returns true if the account has the role
 */
export function hasRole(state: AuthState, role: Role): boolean {
  return state.roles?.includes(role) ?? false;
}

/**
 * Tells whether the session belongs to the office.
 *
 * @param state the session state
 * @returns true if the account has one of the roles of the office
 */
export function isOffice(state: AuthState): boolean {
  return OFFICE_ROLES.some((role) => hasRole(state, role));
}

/** The roles that decide on proposals and evaluate free positions (048 FR-005). */
const DECIDING_ROLES: readonly Role[] = ['OFFICE_MANAGER', 'ADMINISTRATOR'];

/**
 * Tells whether the session may decide on proposals.
 *
 * @param state the session state
 * @returns true if the account has one of the deciding roles
 */
export function decidesOnProposals(state: AuthState): boolean {
  return DECIDING_ROLES.some((role) => hasRole(state, role));
}

/**
 * Returns the start page of a session; after a complete login a scanned certificate comes first
 * (047 FR-007).
 *
 * @param state the session state
 * @returns the path of its start page
 */
export function homeOf(state: AuthState): string {
  if (state.step === 'AUTHENTICATED' && hasPendingCheck()) {
    return CHECK_PAGE;
  }
  if (state.step === 'AUTHENTICATED' && !hasRole(state, 'TRUSTED_PERSON')) {
    if (hasRole(state, 'ADMINISTRATOR')) {
      return ADMINISTRATION_HOME;
    }
    if (isOffice(state)) {
      return OFFICE_HOME;
    }
    if (hasRole(state, 'EXPORT')) {
      return EXPORT_HOME;
    }
    return hasRole(state, 'DIRECT_DEBIT') ? CONTRIBUTION_HOME : ADMINISTRATION_HOME;
  }
  return HOME_BY_STEP[state.step];
}

/** A page of the route table. */
interface PageRoute {
  /** Path pattern of React Router. */
  readonly path: string;
  /** Login steps in which the page may be shown. */
  readonly steps: readonly Step[];
  /** Roles of which the account needs one after a complete login; none for every account. */
  readonly roles?: readonly Role[];
  /** Title shown until the page of the user story exists. */
  readonly title: string;
  /** The page, once its user story is implemented. */
  readonly page?: () => React.JSX.Element;
  /** Settings form without drafts: asks before unsaved inputs are left (025 FR-014). */
  readonly guarded?: boolean;
}

/** Pages of a trusted person after a complete login. */
const TRUSTED = { steps: ['AUTHENTICATED'], roles: ['TRUSTED_PERSON'] } as const;

/** Pages of an administrator after a complete login. */
const ADMIN = { steps: ['AUTHENTICATED'], roles: ['ADMINISTRATOR'] } as const;

/** Pages of an account with the role „Export“ after a complete login (005). */
const EXPORTER = { steps: ['AUTHENTICATED'], roles: ['EXPORT'] } as const;

/** Pages of an account with the role „Lastschrift“ after a complete login (009). */
const DIRECT_DEBITOR = { steps: ['AUTHENTICATED'], roles: ['DIRECT_DEBIT'] } as const;

/** Pages of an account of the office after a complete login (046). */
const OFFICE = { steps: ['AUTHENTICATED'], roles: OFFICE_ROLES } as const;

/** Pages of those who decide on proposals after a complete login (048). */
const DECIDER = { steps: ['AUTHENTICATED'], roles: DECIDING_ROLES } as const;

/** Pages of a „Geschäftsführer“ after a complete login (049). */
const OFFICE_MANAGER = { steps: ['AUTHENTICATED'], roles: ['OFFICE_MANAGER'] } as const;

/** All pages of contracts/ui.md. */
const PAGES: readonly PageRoute[] = [
  { path: '/anmelden', steps: ['ANONYMOUS'], title: 'Anmelden', page: LoginPage },
  {
    path: '/erstanmeldung/passwort',
    steps: ['PASSWORD_CHANGE'],
    title: 'Eigenes Passwort festlegen',
    page: InitialPasswordPage,
  },
  {
    path: '/erstanmeldung/passkey',
    steps: ['PASSKEY_ENROLLMENT'],
    title: 'Passkey registrieren',
    page: PasskeyEnrollmentPage,
  },
  {
    path: '/anmelden/zweiter-faktor',
    steps: ['SECOND_FACTOR'],
    title: 'Zweiter Faktor',
    page: SecondFactorPage,
  },
  {
    path: '/konto-anlegen',
    steps: ['ANONYMOUS'],
    title: 'Konto mit Einladungscode anlegen',
    page: RegistrationCodePage,
  },
  {
    path: '/konto-anlegen/passwort',
    steps: ['REGISTRATION_PASSWORD'],
    title: 'Eigenes Passwort festlegen',
    page: RegistrationPasswordPage,
  },
  {
    path: '/konto-anlegen/passkey',
    steps: ['REGISTRATION_PASSKEY'],
    title: 'Passkey registrieren',
    page: PasskeyEnrollmentPage,
  },
  {
    path: '/zugang-zuruecksetzen',
    steps: ['ANONYMOUS'],
    title: 'Zugang zurücksetzen',
    page: ResetCodePage,
  },
  {
    path: '/zugang-zuruecksetzen/passwort',
    steps: ['RESET_PASSWORD'],
    title: 'Neues Passwort festlegen',
    page: ResetPasswordPage,
  },
  {
    path: '/zugang-zuruecksetzen/passkey',
    steps: ['RESET_PASSKEY'],
    title: 'Passkey registrieren',
    page: PasskeyEnrollmentPage,
  },
  {
    path: '/freigabe-ausstehend',
    steps: ['AWAITING_APPROVAL'],
    title: 'Freigabe ausstehend',
    page: AwaitingApprovalPage,
  },
  { path: '/mandate', ...TRUSTED, title: 'Meine Mandate', page: MandateListPage },
  { path: '/mandate/neu', ...TRUSTED, title: 'Neues Mandat', page: MandateCreatePage },
  {
    path: '/mandate/uebernahme',
    ...TRUSTED,
    title: 'Übernahme aus dem Altsystem',
    page: LegacyImportPage,
  },
  {
    path: '/mandate/ueberpruefung',
    ...TRUSTED,
    title: 'Zur Überprüfung fällig',
    page: SumReviewListPage,
  },
  { path: '/mandate/uebergaben', ...TRUSTED, title: 'Übergaben', page: TransfersPage },
  {
    path: '/mandate/uebergaben/neu',
    ...TRUSTED,
    title: 'Mandate übergeben',
    page: TransferFormPage,
  },
  { path: '/mandate/:id', ...TRUSTED, title: 'Mandat', page: MandateDetailPage },
  {
    path: '/mandate/:id/bearbeiten',
    ...TRUSTED,
    title: 'Mandat bearbeiten',
    page: MandateEditPage,
  },
  {
    path: '/mandate/:id/wechsel',
    ...TRUSTED,
    title: 'Versicherungsnehmer wechseln',
    page: PolicyholderChangePage,
    guarded: true,
  },
  {
    path: '/mandate/:id/version/:number',
    ...TRUSTED,
    title: 'Version des Versicherungsscheins',
    page: MandateVersionPage,
  },
  { path: '/einstellungen', ...TRUSTED, title: 'Einstellungen', page: SettingsPage, guarded: true },
  { path: '/entwuerfe', ...TRUSTED, title: 'Meine Entwürfe', page: DraftsPage },
  { path: '/vorschlaege', ...TRUSTED, title: 'Meine Vorschläge', page: OwnProposalsPage },
  { path: '/haeufige-fragen', ...TRUSTED, title: 'Häufige Fragen', page: FaqPage },
  { path: '/fragen', ...TRUSTED, title: 'Meine Fragen', page: QuestionListPage },
  {
    path: '/fragen/neu',
    ...TRUSTED,
    title: 'Frage an die Geschäftsstelle',
    page: QuestionFormPage,
  },
  { path: '/fragen/:id', ...TRUSTED, title: 'Frage', page: QuestionPage },
  {
    path: '/konto',
    steps: ['AUTHENTICATED', 'AWAITING_APPROVAL'],
    title: 'Zugang verwalten',
    page: AccountPage,
  },
  {
    path: '/verwaltung/organisation',
    ...ADMIN,
    title: 'Organisation',
    page: OrganisationPage,
    guarded: true,
  },
  {
    path: '/verwaltung/einladungen',
    ...ADMIN,
    title: 'Einladungscodes',
    page: InvitationsPage,
  },
  { path: '/verwaltung/freigaben', ...ADMIN, title: 'Freigaben', page: ApprovalsPage },
  { path: '/verwaltung/konten', ...ADMIN, title: 'Konten und Rollen', page: AccountsPage },
  {
    path: '/verwaltung/uebergaben',
    ...ADMIN,
    title: 'Mandate bei Ausfall übergeben',
    page: AdminAbsencePage,
  },
  { path: '/verwaltung/aufbewahrung', ...ADMIN, title: 'Aufbewahrung', page: RetentionPage },
  {
    path: '/verwaltung/steuersaetze',
    ...ADMIN,
    title: 'Umsatzsteuersätze',
    page: VatRatesPage,
    guarded: true,
  },
  {
    path: '/verwaltung/pruefgrenzen',
    ...ADMIN,
    title: 'Prüfgrenzen',
    page: SumLimitsPage,
    guarded: true,
  },
  {
    path: '/verwaltung/einzelstuecke',
    ...ADMIN,
    title: 'Einzelstücke',
    page: SingleItemRulesPage,
    guarded: true,
  },
  {
    path: '/verwaltung/positionsvorlagen',
    ...ADMIN,
    title: 'Positionsvorlagen',
    page: PositionTemplatesPage,
  },
  {
    path: '/verwaltung/aushaendigung',
    ...ADMIN,
    title: 'Aushändigung der Unterlagen',
    page: HandoverRulesPage,
    guarded: true,
  },
  {
    path: '/verwaltung/ueberpruefung',
    ...ADMIN,
    title: 'Überprüfung der Summen',
    page: SumReviewRulesPage,
    guarded: true,
  },
  {
    path: '/verwaltung/anlagen',
    ...ADMIN,
    title: 'Anlagen zum Antrag',
    page: AnnexesPage,
    guarded: true,
  },
  {
    path: '/verwaltung/sonderkuendigung',
    ...ADMIN,
    title: 'Sonderkündigung',
    page: AcquirerTerminationRulesPage,
    guarded: true,
  },
  {
    path: '/verwaltung/haeufige-fragen',
    ...ADMIN,
    title: 'Häufige Fragen',
    page: FaqAdminPage,
    guarded: true,
  },
  {
    path: '/verwaltung/beitragseinzug',
    ...ADMIN,
    title: 'Beitragseinzug',
    page: ContributionSettingsPage,
    guarded: true,
  },
  { path: OFFICE_HOME, ...OFFICE, title: 'Meldungen', page: NoticeListPage },
  {
    path: '/geschaeftsstelle/meldungen/:id',
    ...OFFICE,
    title: 'Meldung',
    page: NoticePage,
  },
  {
    path: '/geschaeftsstelle/fragen',
    ...OFFICE,
    title: 'Fragen',
    page: OfficeQuestionListPage,
  },
  {
    path: '/geschaeftsstelle/fragen/:id',
    ...OFFICE,
    title: 'Frage',
    page: OfficeQuestionPage,
  },
  {
    path: '/geschaeftsstelle/vorschlaege',
    ...DECIDER,
    title: 'Vorschläge',
    page: ProposalListPage,
  },
  {
    path: '/geschaeftsstelle/sonstige-positionen',
    ...DECIDER,
    title: 'Sonstige Positionen',
    page: OtherPositionsPage,
  },
  {
    // For every account: the page itself says that only the office checks (047 FR-007).
    path: CHECK_PAGE,
    steps: ['AUTHENTICATED'],
    title: 'Versicherungsschein prüfen',
    page: CheckPage,
  },
  {
    path: '/geschaeftsstelle/uebergaben',
    ...OFFICE_MANAGER,
    title: 'Mandate bei Ausfall übergeben',
    page: OfficeAbsencePage,
  },
  { path: EXPORT_HOME, ...EXPORTER, title: 'Export', page: ExportPage },
  {
    path: CONTRIBUTION_HOME,
    ...DIRECT_DEBITOR,
    title: 'Beitragseinzug',
    page: ContributionPage,
  },
];

/**
 * Shows the page if the session is in one of its steps and has one of its roles, otherwise redirects.
 *
 * @param props the properties
 * @param props.steps login steps of the page
 * @param props.roles roles of which the page needs one, if any
 * @param props.children the page
 * @returns the page, a redirect or nothing while the state is loading
 */
function StepGuard({
  steps,
  roles,
  children,
}: {
  readonly steps: readonly Step[];
  readonly roles: readonly Role[] | undefined;
  readonly children: ReactNode;
}): React.JSX.Element | null {
  const { state } = useSession();
  if (state === undefined) {
    return null;
  }
  if (
    !steps.includes(state.step) ||
    (roles !== undefined && !roles.some((role) => hasRole(state, role)))
  ) {
    return <Navigate to={homeOf(state)} replace />;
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
  return state === undefined ? null : <Navigate to={homeOf(state)} replace />;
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
          <StepGuard steps={page.steps} roles={page.roles}>
            {page.page === undefined ? (
              <PageTitle title={page.title} />
            ) : page.guarded === true ? (
              <UnsavedChanges>
                <page.page />
              </UnsavedChanges>
            ) : (
              <page.page />
            )}
          </StepGuard>
        ),
      })),
      { path: '*', element: <ToHome /> },
    ],
  },
];
