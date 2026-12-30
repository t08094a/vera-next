/**
 * Notice above the mandate list that offers wait for a decision (049 FR-006; contracts/ui.md:
 * „Mandatsliste“).
 */
import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { SessionEndedError } from '../../shared/api/client';
import { countIncoming } from './transferApi';

/**
 * The notice.
 *
 * @returns the notice with the way to the offers, or nothing without one
 */
export function TransferNotice(): React.JSX.Element | null {
  const [incoming, setIncoming] = useState<number | 'failed'>(0);

  useEffect(() => {
    let current = true;
    countIncoming().then(
      (count) => {
        if (current) {
          setIncoming(count);
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setIncoming('failed');
        }
      },
    );
    return () => {
      current = false;
    };
  }, []);

  if (incoming === 'failed') {
    return <p role="alert">Ob Ihnen Mandate angeboten werden, konnte nicht geladen werden.</p>;
  }
  if (incoming === 0) {
    return null;
  }
  return (
    <div className="notice">
      <p>
        {incoming === 1
          ? 'Ihnen wird die Übergabe von Mandaten angeboten.'
          : `Es warten ${incoming.toLocaleString('de-DE')} Übergaben auf Ihre Entscheidung.`}
      </p>
      <p>
        <Link to="/mandate/uebergaben">Übergaben ansehen</Link>
      </p>
    </div>
  );
}
