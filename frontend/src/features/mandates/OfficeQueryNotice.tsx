/**
 * Notice above the mandate list which mandates have an open query of the office (046 FR-021;
 * contracts/ui.md: „Mandatsliste der Vertrauensperson“).
 */
import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { listOpenQueries, type QueriedMandate } from './officeQueryApi';

/**
 * The notice.
 *
 * @returns the notice with a link to each mandate, or nothing without an open query
 */
export function OfficeQueryNotice(): React.JSX.Element | null {
  const [mandates, setMandates] = useState<readonly QueriedMandate[] | 'failed'>([]);

  useEffect(() => {
    let current = true;
    listOpenQueries().then(
      (loaded) => {
        if (current) {
          setMandates(loaded);
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setMandates('failed');
        }
      },
    );
    return () => {
      current = false;
    };
  }, []);

  if (mandates === 'failed') {
    return (
      <p role="alert">Ob es Rückfragen der Geschäftsstelle gibt, konnte nicht geladen werden.</p>
    );
  }
  if (mandates.length === 0) {
    return null;
  }
  return (
    <div className="notice">
      <p>
        {mandates.length === 1
          ? 'Die Geschäftsstelle hat eine Rückfrage zu 1 Mandat.'
          : `Die Geschäftsstelle hat Rückfragen zu ${String(mandates.length)} Mandaten.`}
      </p>
      <ul>
        {mandates.map((mandate) => (
          <li key={mandate.mandateId}>
            <Link to={`/mandate/${mandate.mandateId}`}>
              {mandate.mandateNumber}, {mandate.policyholderName}
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
