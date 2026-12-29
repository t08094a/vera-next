/**
 * Way to „Meine Vorschläge“ above the mandate list, as a notice while own proposals for templates
 * were decided (048 FR-004, FR-011; contracts/ui.md: „Mandatsliste“). The notice becomes a plain link
 * once the page was opened.
 */
import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { countUnseenProposals } from './proposalsApi';

/**
 * The notice.
 *
 * @returns the notice, or the plain link without a new decision
 */
export function ProposalNotice(): React.JSX.Element {
  const [unseen, setUnseen] = useState(0);

  useEffect(() => {
    let current = true;
    countUnseenProposals().then(
      (count) => {
        if (current) {
          setUnseen(count);
        }
      },
      // Without an answer the plain link stays; nothing here is urgent.
      () => undefined,
    );
    return () => {
      current = false;
    };
  }, []);

  if (unseen === 0) {
    return (
      <p>
        <Link to="/vorschlaege">Meine Vorschläge</Link>
      </p>
    );
  }
  return (
    <p className="notice">
      Über {unseen === 1 ? '1 Vorschlag' : `${unseen.toLocaleString('de-DE')} Vorschläge`} von Ihnen
      wurde entschieden. <Link to="/vorschlaege">Meine Vorschläge ansehen</Link>
    </p>
  );
}
