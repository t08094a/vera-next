/**
 * Page `/mandate`: hint on the previous login (FR-053), the way to a new mandate, the notice of
 * due reviews (040), offered transfers (049), answers of the office (050), the search for positions and the list of the own mandates (US3, FR-023,
 * contracts/ui.md; 028 contracts/ui.md).
 *
 * Mandate data lives only in the state of this page, never in browser storage (FR-032).
 */
import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { formatDateTime } from '../../shared/format/date';
import { TransferNotice } from '../transfers/TransferNotice';
import { QuestionNotice } from '../questions/QuestionNotice';
import { PositionSearchForm } from '../search/PositionSearchForm';
import { DraftNotice } from '../drafts/DraftNotice';
import { getLegacyImportStatus } from './legacyImportApi';
import { MandateListSection } from './MandateListSection';
import { OfficeQueryNotice } from './OfficeQueryNotice';
import { ProposalNotice } from './ProposalNotice';
import { SumReviewNotice } from './SumReviewNotice';

/** The search of this page covers all own mandates (026 FR-001). */
const ALL_MANDATES = { kind: 'all' } as const;

/**
 * The mandate list page.
 *
 * @returns the page
 */
export function MandateListPage(): React.JSX.Element {
  const { state } = useSession();
  const location = useLocation();
  const notice = (location.state as { notice?: string } | null)?.notice;
  const previous = state?.previousLogin;
  const [importEnabled, setImportEnabled] = useState(false);

  useEffect(() => {
    let current = true;
    // The link to the import only while an administrator has switched it on (024 contracts/ui.md).
    getLegacyImportStatus().then(
      (status) => {
        if (current) {
          setImportEnabled(status.enabled);
        }
      },
      () => {
        // Without answer the link stays hidden; the list itself does not depend on it.
      },
    );
    return () => {
      current = false;
    };
  }, []);

  return (
    <section>
      <h1>Meine Mandate</h1>
      <DraftNotice />
      {notice !== undefined && (
        <p role="status" className="success">
          {notice}
        </p>
      )}
      {previous?.failedAttemptsSince !== undefined && (
        <p className="previous-login">
          {previous.at === undefined || previous.at === null
            ? 'Dies ist Ihre erste Anmeldung.'
            : `Letzte Anmeldung: ${formatDateTime(previous.at)}.`}{' '}
          Fehlgeschlagene Anmeldeversuche seitdem: {previous.failedAttemptsSince}.
        </p>
      )}
      <p>
        <Link to="/mandate/neu" className="primary">
          Neues Mandat
        </Link>
        {' · '}
        <Link to="/mandate/uebergaben">Übergaben</Link>
        {' · '}
        <Link to="/fragen">Fragen an die Geschäftsstelle</Link>
        {importEnabled && (
          <>
            {' · '}
            <Link to="/mandate/uebernahme">Aus dem Altsystem übernehmen</Link>
          </>
        )}
      </p>
      <TransferNotice />
      <OfficeQueryNotice />
      <QuestionNotice />
      <ProposalNotice />
      <SumReviewNotice />
      <PositionSearchForm area={ALL_MANDATES} />
      <MandateListSection />
    </section>
  );
}
