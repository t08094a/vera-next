/**
 * Page `/mandate/uebergaben/neu`: offers own mandates to another trusted person (049 US1, US2;
 * contracts/ui.md: „Formular“). The mandate the page was opened from comes with the state of the
 * navigation, never with the address (FR-022).
 */
import { Link, useLocation, useNavigate } from 'react-router';
import { LoadState } from '../../shared/ui/LoadState';
import { useLoaded } from '../../shared/ui/useLoaded';
import { TransferForm } from './TransferForm';
import { listCandidates, offerTransfer, type TransferCandidates } from './transferApi';
import { candidatesProblem } from './transferTexts';

/**
 * Says why there is nothing to hand over.
 *
 * @param candidates mandates and people
 * @returns the text, or undefined if the form can be shown
 */
function nothingToOffer(candidates: TransferCandidates): string | undefined {
  if (candidates.mandates.length === 0) {
    return 'Sie haben keine Mandate.';
  }
  return candidates.recipients.length === 0
    ? 'Es gibt keine andere Vertrauensperson, die Mandate übernehmen kann.'
    : undefined;
}

/**
 * The page.
 *
 * @returns the page
 */
export function TransferFormPage(): React.JSX.Element {
  const navigate = useNavigate();
  const location = useLocation();
  const preselected = (location.state as { mandateId?: string } | null)?.mandateId;
  const loaded = useLoaded(listCandidates, candidatesProblem);
  const { value } = loaded;
  const nothing = value === undefined ? undefined : nothingToOffer(value);
  return (
    <section aria-busy={loaded.busy}>
      <h1>Mandate übergeben</h1>
      <LoadState loaded={loaded} progress="Mandate werden geladen …" />
      {nothing !== undefined && <p>{nothing}</p>}
      {value !== undefined && nothing === undefined && (
        <TransferForm
          candidates={value}
          preselected={preselected}
          onOffer={async (offer) => {
            await offerTransfer(offer);
            await navigate('/mandate/uebergaben', {
              state: {
                notice: 'Die Übergabe ist angeboten. Bis zur Annahme bleiben Sie zuständig.',
              },
            });
          }}
          onOutdated={loaded.reload}
        />
      )}
      <p>
        <Link to="/mandate/uebergaben">Zurück zu den Übergaben</Link>
      </p>
    </section>
  );
}
