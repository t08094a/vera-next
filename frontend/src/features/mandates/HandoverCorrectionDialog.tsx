/**
 * Dialog „Aushändigung berichtigen“ (039 FR-001 to FR-005; contracts/ui.md).
 *
 * First the correct date and the reason are entered, then the confirmation names both dates and
 * what they mean for an objection. Since 042 the same dialog corrects the handover to a new
 * policyholder (042 FR-010, 039 FR-014), which starts no objection period. Only the explicitly labelled button stores the correction. The
 * entries stay in this dialog and never get into the storage of the browser (FR-007).
 */
import { useEffect, useId, useRef, useState } from 'react';
import { formatDate } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Modal } from '../../shared/ui/Modal';
import {
  checkHandoverCorrection,
  correctHandover,
  getHandoverCorrection,
  handoverCorrectionProblem,
  objectionConsequence,
  refusedHandoverCorrection,
  type HandoverCorrectionErrors,
  type HandoverCorrectionRange,
  type HandoverTarget,
} from './handoverApi';
import { HandoverField } from './HandoverField';
import type { Mandate } from './mandateFormValues';
import type { PolicyholderChange } from './policyholderChangeApi';
import { policyholderName } from './policyholderName';

/** Title of both steps. */
const TITLE = 'Aushändigung berichtigen';

/** Properties of the dialog. */
export interface HandoverCorrectionDialogProps {
  /** The mandate with a stored handover. */
  readonly mandate: Mandate;
  /** The change whose handover is corrected; the handover of version 1 if missing. */
  readonly change?: PolicyholderChange;
  /**
   * Called with the mandate after the correction.
   *
   * @param mandate the mandate with the correct date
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
export function HandoverCorrectionDialog(props: HandoverCorrectionDialogProps): React.JSX.Element {
  const { mandate, change, onDone, onCancel } = props;
  const reasonId = useId();
  const dateField = useRef<HTMLInputElement>(null);
  const reasonField = useRef<HTMLTextAreaElement>(null);
  const [range, setRange] = useState<HandoverCorrectionRange | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [date, setDate] = useState('');
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState<HandoverCorrectionErrors>({});
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);
  const { versionNumber, storedOn }: HandoverTarget = {
    versionNumber: change?.versionNumber ?? 1,
    storedOn: (change ?? mandate).documentsHandedOverOn ?? '',
  };

  useEffect(() => {
    let current = true;
    getHandoverCorrection(mandate, versionNumber).then(
      (loaded) => {
        if (current) {
          setRange(loaded);
        }
      },
      (error: unknown) => {
        if (current) {
          setFailure(handoverCorrectionProblem(error));
        }
      },
    );
    return () => {
      current = false;
    };
  }, [mandate, versionNumber]);

  /**
   * Goes on to the confirmation, or to the first field with a mistake.
   *
   * @param allowed the allowed days
   */
  function goOn(allowed: HandoverCorrectionRange): void {
    const found = checkHandoverCorrection(storedOn, { date, reason }, allowed);
    setErrors(found);
    setProblem(undefined);
    if (found.date !== undefined) {
      dateField.current?.focus();
    } else if (found.reason !== undefined) {
      reasonField.current?.focus();
    } else {
      setAsking(true);
    }
  }

  /**
   * Stores the correction after the deliberate confirmation. A refusal leads back to the fields
   * with all entries.
   *
   * @param allowed the allowed days
   */
  async function confirm(allowed: HandoverCorrectionRange): Promise<void> {
    if (sending) {
      return;
    }
    setSending(true);
    try {
      onDone(await correctHandover(mandate, versionNumber, { date, reason }));
    } catch (error: unknown) {
      const refused = refusedHandoverCorrection(error, allowed);
      setErrors(refused);
      setProblem(
        refused.date === undefined && refused.reason === undefined
          ? handoverCorrectionProblem(error)
          : undefined,
      );
      setAsking(false);
      setSending(false);
    }
  }

  const subject = (
    <p>
      Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
      <strong>{policyholderName(mandate.content.policyholder)}</strong>
    </p>
  );
  if (range === undefined) {
    return (
      <Modal title={TITLE}>
        {subject}
        {failure === undefined ? (
          <p role="status">Wird geladen …</p>
        ) : (
          <p role="alert">{failure}</p>
        )}
        <div className="dialog-actions">
          <button type="button" onClick={onCancel}>
            {failure === undefined ? 'Abbrechen' : 'Schließen'}
          </button>
        </div>
      </Modal>
    );
  }
  if (asking) {
    return (
      <ConfirmDialog
        title={TITLE}
        mandateNumber={String(mandate.mandateNumber)}
        policyholder={policyholderName(mandate.content.policyholder)}
        consequences={[
          `Das Datum der Aushändigung ändert sich von ${formatDate(storedOn)} auf ${formatDate(date)}.`,
          ...(change === undefined ? [objectionConsequence(mandate, date, range)] : []),
          'Altes und neues Datum und die Begründung stehen danach im Änderungsprotokoll.',
        ]}
        confirmLabel="Datum berichtigen"
        reversible
        sending={sending}
        onConfirm={() => void confirm(range)}
        onCancel={onCancel}
      />
    );
  }
  const focused =
    errors.date === undefined && errors.reason !== undefined ? reasonField : dateField;
  return (
    <Modal title={TITLE} {...(Object.keys(errors).length === 0 ? {} : { initialFocus: focused })}>
      {subject}
      <p>
        Bisher: <strong>{formatDate(storedOn)}</strong>
      </p>
      <HandoverField
        value={date}
        hint={`Erlaubt sind ${formatDate(range.earliest)} bis ${formatDate(range.latest)}, der Tag, an dem Version ${String(versionNumber)} abgeschlossen wurde.`}
        error={errors.date}
        inputRef={dateField}
        onChange={setDate}
      />
      <label htmlFor={reasonId}>Begründung</label>
      <textarea
        ref={reasonField}
        id={reasonId}
        autoComplete="off"
        required
        rows={3}
        aria-invalid={errors.reason === undefined ? undefined : true}
        aria-describedby={
          errors.reason === undefined ? `${reasonId}-hint` : `${reasonId}-hint ${reasonId}-error`
        }
        value={reason}
        onChange={(event) => {
          setReason(event.target.value);
        }}
      />
      <p id={`${reasonId}-hint`} className="hint">
        Steht mit altem und neuem Datum im Änderungsprotokoll. Bitte nur angeben, was für die
        Berichtigung nötig ist.
      </p>
      {errors.reason !== undefined && (
        <p id={`${reasonId}-error`} className="field-error" role="alert">
          {errors.reason}
        </p>
      )}
      {problem !== undefined && <p role="alert">{problem}</p>}
      <div className="dialog-actions">
        <button type="button" onClick={onCancel}>
          Abbrechen
        </button>
        <button
          type="button"
          className="primary"
          onClick={() => {
            goOn(range);
          }}
        >
          Weiter
        </button>
      </div>
    </Modal>
  );
}
