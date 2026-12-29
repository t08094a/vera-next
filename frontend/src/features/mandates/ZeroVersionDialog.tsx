/**
 * Dialog „Mandat auf 0,00 € setzen“ (045 US1, FR-002 to FR-006; contracts/ui.md): the day the
 * insurance cover ends within the limits of the server, the consequences for cover, positions and
 * contribution, and the explicit confirmation.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { formatDate } from '../../shared/format/date';
import { Modal } from '../../shared/ui/Modal';
import type { Mandate } from './mandateFormValues';
import { policyholderName } from './policyholderName';
import { isIsoDate } from './terminationApi';
import {
  contributionConsequence,
  getZeroVersionOptions,
  setMandateToZero,
  zeroVersionProblem,
  type ZeroVersionOptions,
} from './zeroVersionApi';

/** Properties of the dialog. */
export interface ZeroVersionDialogProps {
  /** The terminated mandate. */
  readonly mandate: Mandate;
  /**
   * Called with the mandate after the step.
   *
   * @param mandate the mandate
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/**
 * The dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function ZeroVersionDialog(props: ZeroVersionDialogProps): React.JSX.Element {
  const { mandate, onDone, onCancel } = props;
  const dateId = useId();
  const cancelButton = useRef<HTMLButtonElement>(null);
  const [options, setOptions] = useState<ZeroVersionOptions | undefined>(undefined);
  const [validFrom, setValidFrom] = useState('');
  const [sending, setSending] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);

  useEffect(() => {
    let active = true;
    getZeroVersionOptions(mandate).then(
      (loaded) => {
        if (active) {
          setOptions(loaded);
          setValidFrom(loaded.earliest);
        }
      },
      (error: unknown) => {
        if (active) {
          setProblem(zeroVersionProblem(error));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [mandate]);

  /** Sets the mandate to 0,00 € after the confirmation. */
  async function confirm(): Promise<void> {
    setProblem(undefined);
    setSending(true);
    try {
      onDone(await setMandateToZero(mandate, validFrom));
    } catch (error: unknown) {
      setProblem(zeroVersionProblem(error));
      setSending(false);
    }
  }

  return (
    <Modal
      title="Mandat auf 0,00 € setzen"
      initialFocus={cancelButton}
      onKeyDown={(event) => {
        if (event.key === 'Escape') {
          event.stopPropagation();
          // While sending, cancelling would only hide what is stored anyway.
          if (!sending) {
            onCancel();
          }
        }
      }}
    >
      <p>
        Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
        <strong>{policyholderName(mandate.content.policyholder)}</strong>
      </p>
      {options === undefined && problem === undefined && (
        <p aria-busy="true">Mögliche Tage werden geladen …</p>
      )}
      {options !== undefined && (
        <>
          <label htmlFor={dateId}>Gültig ab</label>
          <input
            id={dateId}
            type="date"
            autoComplete="off"
            required
            min={options.earliest}
            max={options.latest}
            aria-describedby={`${dateId}-hint`}
            value={validFrom}
            onChange={(event) => {
              setValidFrom(event.target.value);
            }}
          />
          <p id={`${dateId}-hint`} className="hint">
            von {formatDate(options.earliest)} bis {formatDate(options.latest)}
          </p>
          <Consequences options={options} validFrom={validFrom} />
        </>
      )}
      {problem !== undefined && <p role="alert">{problem}</p>}
      {sending && <p role="status">Wird gespeichert …</p>}
      <div className="dialog-actions">
        <button ref={cancelButton} type="button" disabled={sending} onClick={onCancel}>
          Abbrechen
        </button>
        <button
          type="button"
          className="primary"
          disabled={options === undefined || sending}
          onClick={() => void confirm()}
        >
          Auf 0,00 € setzen
        </button>
      </div>
    </Modal>
  );
}

/** Properties of {@link Consequences}. */
interface ConsequencesProps {
  /** The possible days and the totals at the cutoffs. */
  readonly options: ZeroVersionOptions;
  /** The entered day; empty or incomplete while typing. */
  readonly validFrom: string;
}

/**
 * What setting to 0,00 € means for cover, positions, signature and contribution.
 *
 * @param props the properties
 * @returns the sentences
 */
function Consequences(props: ConsequencesProps): React.JSX.Element {
  const { options, validFrom } = props;
  const contribution = isIsoDate(validFrom)
    ? contributionConsequence(options.floors, validFrom)
    : undefined;
  return (
    <>
      <div aria-live="polite">
        {isIsoDate(validFrom) && (
          <p role="note" className="notice">
            <strong>Ab dem {formatDate(validFrom)} besteht kein Versicherungsschutz mehr.</strong>
          </p>
        )}
        {contribution !== undefined && (
          <p {...(contribution.due ? { role: 'note', className: 'notice' } : {})}>
            {contribution.text}
          </p>
        )}
      </div>
      <ul>
        <li>
          Alle Positionen und Einzelwerte werden aus dem Mandat entfernt. Nimmt das Mitglied die
          Kündigung zurück, sind sie wieder da.
        </li>
        <li>
          Der Versicherungsschein über 0,00 € ist auszudrucken und vom Mitglied zu unterschreiben.
        </li>
      </ul>
    </>
  );
}
