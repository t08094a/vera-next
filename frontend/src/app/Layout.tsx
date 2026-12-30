/**
 * Frame of every page: title with the short name of the organisation (006 US2), navigation by roles, after login "Abmelden" and the one-time notice
 * after an unlock (contracts/ui.md: Routen; 002 contracts/ui.md: Routen; 003 FR-009). For a trusted person without name or phone a notice with a link
 * to her settings (023 FR-012).
 */
import { useEffect, useState } from 'react';
import { Outlet } from 'react-router';
import { acknowledgeNotice } from '../features/auth/accountApi';
import { DraftKeptNotice } from '../features/drafts/DraftKeptNotice';
import { DraftsMenuLink } from '../features/drafts/DraftsMenuLink';
import { countDrafts } from '../features/drafts/draftsApi';
import { requestDraftFlush } from '../features/drafts/useDraft';
import { MandateListProvider } from '../features/mandates/MandateListContext';
import { OfficeMenuLink } from '../features/office/OfficeMenuLink';
import { ProposalsMenuLink } from '../features/office/ProposalsMenuLink';
import { QuestionsMenuLink } from '../features/questions/QuestionsMenuLink';
import { hasUnsavedChanges } from '../shared/UnsavedChanges';
import { LogoutConfirmation } from './LogoutConfirmation';
import { MenuLink } from './MenuLink';
import {
  PositionSearchProvider,
  usePositionSearch,
} from '../features/search/PositionSearchContext';
import { PositionSearchResults } from '../features/search/PositionSearchResults';
import { DETAILS_UNREADABLE, useTrustedPerson } from '../features/settings/TrustedPersonContext';
import { formatDateTime } from '../shared/format/date';
import { LockableLink, LockedArea, PageLockProvider, usePageLock } from '../shared/ui/PageLock';
import { applicationTitle, programLogoUrl, useOrganisation } from './OrganisationContext';
import { decidesOnProposals, hasRole, isOffice } from './Router';
import { useSession } from './SessionContext';

/**
 * Page frame with the current page inside.
 *
 * @returns the layout
 */
export function Layout(): React.JSX.Element {
  const { state, logout, refresh } = useSession();
  const [acknowledging, setAcknowledging] = useState(false);
  const [leaving, setLeaving] = useState<
    { drafts: number; unsaved: boolean; draftsSaved: boolean; countUnknown: boolean } | undefined
  >();
  const notice = state?.step === 'AUTHENTICATED' ? state.notice : undefined;
  const loggedIn = state !== undefined && state.step !== 'ANONYMOUS';
  const { organisation } = useOrganisation();
  const { complete, unreadable } = useTrustedPerson();
  const trustedPerson = state?.step === 'AUTHENTICATED' && hasRole(state, 'TRUSTED_PERSON');
  const title = applicationTitle(organisation);
  const logo = programLogoUrl(organisation);

  useEffect(() => {
    document.title = title;
  }, [title]);

  /** Acknowledges the notice of an unlock; it is not shown again (003 FR-009). */
  async function acknowledge(): Promise<void> {
    setAcknowledging(true);
    try {
      await acknowledgeNotice();
      await refresh();
    } catch {
      // The notice stays and can be acknowledged again.
    } finally {
      setAcknowledging(false);
    }
  }

  /**
   * Saves open drafts, then asks if drafts stay or settings are unsaved; else ends the session at
   * once. Errors are handled inside {@link logout} (025 FR-014).
   */
  async function handleLogout(): Promise<void> {
    const draftsSaved = await requestDraftFlush();
    const drafts = trustedPerson ? await countDrafts().catch(() => undefined) : undefined;
    const count = drafts?.open ?? 0;
    const countUnknown = trustedPerson && drafts === undefined;
    const unsaved = hasUnsavedChanges();
    if (count === 0 && !unsaved && draftsSaved && !countUnknown) {
      void logout();
      return;
    }
    setLeaving({ drafts: count, unsaved, draftsSaved, countUnknown });
  }

  return (
    <PageLockProvider>
      <header className="app-header">
        <LockedArea>
          {logo !== undefined && organisation !== null && organisation !== undefined && (
            <img className="app-logo" src={logo} alt={organisation.name} height={32} />
          )}{' '}
          <span className="app-title">{title}</span>
          {state !== undefined &&
            (state.step === 'AUTHENTICATED' || state.step === 'AWAITING_APPROVAL') && (
              <nav aria-label="Hauptmenü">
                {state.step === 'AUTHENTICATED' && hasRole(state, 'TRUSTED_PERSON') && (
                  <>
                    <MenuLink to="/mandate">Meine Mandate</MenuLink> <DraftsMenuLink />{' '}
                    <MenuLink to="/einstellungen">Einstellungen</MenuLink>{' '}
                    <MenuLink to="/haeufige-fragen">Häufige Fragen</MenuLink>{' '}
                  </>
                )}
                {state.step === 'AUTHENTICATED' && hasRole(state, 'ADMINISTRATOR') && (
                  <>
                    <MenuLink to="/verwaltung/freigaben" area="/verwaltung">
                      Verwaltung
                    </MenuLink>{' '}
                  </>
                )}
                {state.step === 'AUTHENTICATED' && isOffice(state) && (
                  <>
                    <OfficeMenuLink /> <QuestionsMenuLink />{' '}
                    <MenuLink to="/pruefung">Prüfen</MenuLink>{' '}
                  </>
                )}
                {state.step === 'AUTHENTICATED' && decidesOnProposals(state) && (
                  <>
                    <ProposalsMenuLink />{' '}
                  </>
                )}
                {state.step === 'AUTHENTICATED' && hasRole(state, 'OFFICE_MANAGER') && (
                  <>
                    <MenuLink to="/geschaeftsstelle/uebergaben">
                      Übergaben bei Ausfall
                    </MenuLink>{' '}
                  </>
                )}
                {state.step === 'AUTHENTICATED' && hasRole(state, 'EXPORT') && (
                  <>
                    <MenuLink to="/export">Export</MenuLink>{' '}
                  </>
                )}
                {state.step === 'AUTHENTICATED' && hasRole(state, 'DIRECT_DEBIT') && (
                  <>
                    <MenuLink to="/beitragseinzug">Beitragseinzug</MenuLink>{' '}
                  </>
                )}
                <MenuLink to="/konto">Zugang verwalten</MenuLink>
              </nav>
            )}
        </LockedArea>
        {loggedIn && <LogoutButton onLogout={() => void handleLogout()} />}
      </header>
      {leaving !== undefined && (
        <LogoutConfirmation
          drafts={leaving.drafts}
          unsaved={leaving.unsaved}
          draftsSaved={leaving.draftsSaved}
          countUnknown={leaving.countUnknown}
          onLogout={() => {
            setLeaving(undefined);
            void logout();
          }}
          onCancel={() => {
            setLeaving(undefined);
          }}
        />
      )}
      <main>
        <LockedArea>
          <DraftKeptNotice />
          {trustedPerson && unreadable && (
            <p role="status" className="notice">
              {DETAILS_UNREADABLE}
            </p>
          )}
          {trustedPerson && complete === false && !unreadable && (
            <p role="status" className="notice">
              Bitte tragen Sie Ihren Namen und Ihre Telefonnummer in den{' '}
              <LockableLink to="/einstellungen">Einstellungen</LockableLink> ein. Bis dahin können
              Sie keine Mandate anlegen und keine Versionen abschließen.
            </p>
          )}
          {notice !== undefined && notice !== null && (
            <section aria-label="Hinweis zu Ihrem Konto" className="notice">
              <p>
                Ihr Konto war vom {formatDateTime(notice.lockedAt)} bis{' '}
                {formatDateTime(notice.unlockedAt)} gesperrt.
              </p>
              <button type="button" disabled={acknowledging} onClick={() => void acknowledge()}>
                Verstanden
              </button>
            </section>
          )}
        </LockedArea>
        <MandateListProvider account={trustedPerson ? state.username : undefined}>
          <PositionSearchProvider enabled={trustedPerson}>
            <SearchFrame />
          </PositionSearchProvider>
        </MandateListProvider>
      </main>
    </PageLockProvider>
  );
}

/**
 * „Abmelden“. It stays usable beside an open form, except where the form hides it (031 FR-020).
 *
 * @param props the properties
 * @param props.onLogout called on a click
 * @returns the button
 */
function LogoutButton({ onLogout }: { readonly onLogout: () => void }): React.JSX.Element {
  const { covered } = usePageLock();
  return (
    <button type="button" disabled={covered} onClick={onLogout}>
      Abmelden
    </button>
  );
}

/**
 * The page, with the hits of a search beside it (026 FR-012). The page keeps its place in the tree,
 * so opening or closing the list never reloads it.
 *
 * @returns the page and, during a search, the hits
 */
function SearchFrame(): React.JSX.Element {
  const searching = usePositionSearch()?.current !== undefined;
  return (
    <div {...(searching ? { className: 'search-layout' } : {})}>
      <PositionSearchResults />
      <div>
        <Outlet />
      </div>
    </div>
  );
}
