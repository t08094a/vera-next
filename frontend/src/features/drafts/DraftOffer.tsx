/**
 * Offer to continue or discard a draft when a form is opened (025 FR-004, FR-008,
 * contracts/ui.md).
 */
import { useEffect, useId, useRef, useState } from 'react';
import { formatDateTime } from '../../shared/format/date';

/** Properties of {@link DraftOffer}. */
export interface DraftOfferProps {
  /** Time of the last save of the draft. */
  readonly savedAt: string;
  /** Whether the mandate was saved after the draft. */
  readonly mandateChanged: boolean;
  /** Fills the form with the values of the draft. */
  readonly onContinue: () => void;
  /** Removes the draft; the form shows the saved state. */
  readonly onDiscard: () => Promise<void>;
}

/**
 * Asks whether to continue the draft; takes the focus.
 *
 * @param props the properties
 * @returns the offer
 */
export function DraftOffer(props: DraftOfferProps): React.JSX.Element {
  const headingId = useId();
  const first = useRef<HTMLButtonElement>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    first.current?.focus();
  }, []);

  return (
    <section role="region" aria-labelledby={headingId} className="draft-offer">
      <p id={headingId}>
        <strong>Es gibt einen Entwurf vom {formatDateTime(props.savedAt)} Uhr.</strong>
      </p>
      <p>Die Eingaben des Entwurfs sind noch nicht gespeichert.</p>
      {props.mandateChanged && (
        <p>Das Mandat wurde nach diesem Entwurf gespeichert. Abweichende Felder sind markiert.</p>
      )}
      <button ref={first} type="button" disabled={busy} onClick={props.onContinue}>
        Entwurf fortsetzen
      </button>{' '}
      <button
        type="button"
        disabled={busy}
        onClick={() => {
          setBusy(true);
          void props.onDiscard().finally(() => {
            setBusy(false);
          });
        }}
      >
        Entwurf verwerfen
      </button>
    </section>
  );
}
