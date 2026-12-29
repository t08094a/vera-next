/**
 * Section „Kündigung“ of the mandate page (030 FR-004 to FR-008, contracts/ui.md): the termination
 * that counts and all earlier ones, newest first, with their letters, and the corrections of a
 * termination or revocation recorded by mistake; at a terminated mandate also setting it to 0,00 €
 * before the contract ends (045 FR-001).
 */
import { useState } from 'react';
import type { components } from '../../shared/api/schema';
import { formatDate } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { Entry } from './DetailEntry';
import { LetterActions } from './LetterActions';
import type { Mandate } from './mandateFormValues';
import { policyholderName } from './policyholderName';
import type { TerminationKind } from './mandateStatus';
import { problemText, removeErroneousTermination, undoErroneousRevocation } from './terminationApi';
import { isoDay } from './CloseVersionDialog';
import { ZeroVersionDialog } from './ZeroVersionDialog';
import { liftConsequences, reapplyConsequences, zeroVersionOffer } from './zeroVersionApi';

/** An earlier termination. */
type PastTermination = components['schemas']['PastTermination'];

/** Names of the kinds. */
const KIND_NAMES: Readonly<Record<TerminationKind, string>> = {
  ORDINARY: 'Kündigung',
  ACQUIRER_IMMEDIATE: 'Kündigung durch den Erwerber mit sofortiger Wirkung',
  ACQUIRER_YEAR_END: 'Kündigung durch den Erwerber zum Jahresende',
  NON_PAYMENT: 'Ausschluss wegen Nichtzahlung',
};

/** Properties of {@link TerminationSection}. */
export interface TerminationSectionProps {
  /** The mandate. */
  readonly mandate: Mandate;
  /** Today; the current day if missing. */
  readonly today?: Date;
  /**
   * Called with the mandate after a change.
   *
   * @param mandate the changed mandate
   */
  readonly onChanged: (mandate: Mandate) => void;
}

/**
 * The section; nothing without any termination.
 *
 * @param props the properties
 * @returns the section
 */
export function TerminationSection(props: TerminationSectionProps): React.JSX.Element | null {
  const { mandate, onChanged } = props;
  const [dialog, setDialog] = useState<Correction | undefined>(undefined);
  const [zeroing, setZeroing] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const { termination } = mandate;
  const past = [...mandate.pastTerminations].reverse();
  if ((termination === null || termination === undefined) && past.length === 0) {
    return null;
  }

  /**
   * Corrects an entry after the confirmation.
   *
   * @param correction the correction
   */
  async function correct(correction: Correction): Promise<void> {
    setDialog(undefined);
    setProblem(undefined);
    try {
      onChanged(await CORRECTIONS[correction].send(mandate));
    } catch (error: unknown) {
      setProblem(problemText(error));
    }
  }

  const offer = zeroVersionOffer(mandate, isoDay(props.today ?? new Date()));
  const undoable = mandate.revocationUndo !== null && mandate.revocationUndo !== undefined;
  return (
    <section aria-label="Kündigung" className="termination-section box">
      <h2>Kündigung</h2>
      {problem !== undefined && <p role="alert">{problem}</p>}
      {termination !== null && termination !== undefined && (
        <CurrentTermination mandate={mandate} termination={termination} onChanged={onChanged}>
          {offer === 'possible' && (
            <button
              type="button"
              onClick={() => {
                setZeroing(true);
              }}
            >
              Auf 0,00 € setzen …
            </button>
          )}
          {offer === 'versionOpen' && (
            <p className="hint">
              Zum Setzen auf 0,00 € zuerst die offene Version abschließen oder verwerfen.
            </p>
          )}
          {mandate.status !== 'ARCHIVED' && (
            <button
              type="button"
              onClick={() => {
                setDialog('termination');
              }}
            >
              Kündigung irrtümlich erfasst
            </button>
          )}
        </CurrentTermination>
      )}
      {past.map((earlier, index) => (
        <EarlierTermination
          key={earlier.number}
          mandate={mandate}
          termination={earlier}
          onChanged={onChanged}
        >
          {undoable && index === 0 && (
            <button
              type="button"
              onClick={() => {
                setDialog('revocation');
              }}
            >
              Rücknahme irrtümlich erfasst
            </button>
          )}
        </EarlierTermination>
      ))}
      {zeroing && (
        <ZeroVersionDialog
          mandate={mandate}
          onDone={(zeroed) => {
            setZeroing(false);
            setProblem(undefined);
            onChanged(zeroed);
          }}
          onCancel={() => {
            setZeroing(false);
          }}
        />
      )}
      {dialog !== undefined && (
        <ConfirmDialog
          title={CORRECTIONS[dialog].title}
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          consequences={CORRECTIONS[dialog].consequences(mandate)}
          confirmLabel={CORRECTIONS[dialog].label}
          onConfirm={() => void correct(dialog)}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
    </section>
  );
}

/** What was recorded by mistake. */
type Correction = 'termination' | 'revocation';

/** Texts and request of a correction. */
interface CorrectionTexts {
  readonly title: string;
  readonly label: string;
  readonly consequences: (mandate: Mandate) => readonly string[];
  readonly send: (mandate: Mandate) => Promise<Mandate>;
}

/** The corrections (FR-006, FR-008). */
const CORRECTIONS: Readonly<Record<Correction, CorrectionTexts>> = {
  termination: {
    title: 'Kündigung irrtümlich erfasst',
    label: 'Kündigung entfernen',
    consequences: removalConsequences,
    send: removeErroneousTermination,
  },
  revocation: {
    title: 'Rücknahme irrtümlich erfasst',
    label: 'Rücknahme aufheben',
    consequences: undoConsequences,
    send: undoErroneousRevocation,
  },
};

/**
 * Consequences of removing a termination.
 *
 * @param mandate the mandate
 * @returns the sentences
 */
function removalConsequences(mandate: Mandate): readonly string[] {
  return [
    'Die Kündigung und ihr Schreiben werden aus dem Mandat entfernt.',
    ...liftConsequences(mandate),
    'Hat das Mitglied die Kündigung schriftlich zurückgenommen, bitte „Kündigung zurücknehmen“ verwenden.',
  ];
}

/**
 * Consequences of undoing the last revocation.
 *
 * @param mandate the mandate
 * @returns the sentences
 */
function undoConsequences(mandate: Mandate): readonly string[] {
  const undone = mandate.pastTerminations.at(-1);
  if (undone === undefined) {
    return [];
  }
  return [
    `Die Kündigung gilt wieder, mit Vertragsende ${formatDate(undone.endsOn)}.`,
    ...reapplyConsequences(mandate),
    ...(undone.revocationLetter === null || undone.revocationLetter === undefined
      ? []
      : ['Das Rücknahmeschreiben wird gelöscht.']),
    ...(mandate.revocationUndo?.archivesImmediately === true
      ? [
          'Das Vertragsende liegt in einem früheren Jahr. Das Mandat wird sofort und endgültig archiviert.',
        ]
      : []),
  ];
}

/** Common properties of a shown termination. */
interface ShownProps<T> extends TerminationSectionProps {
  /** The termination. */
  readonly termination: T;
  /** The correction, if possible. */
  readonly children: React.ReactNode;
}

/**
 * The termination that counts, or the exclusion.
 *
 * @param props the properties
 * @returns the entries
 */
function CurrentTermination(
  props: ShownProps<NonNullable<Mandate['termination']>>,
): React.JSX.Element {
  const { mandate, termination, onChanged, children } = props;
  return (
    <>
      <h3>{KIND_NAMES[termination.kind]}</h3>
      <dl className="entries">
        {termination.receivedOn !== null && termination.receivedOn !== undefined && (
          <Entry label="Eingegangen am">{formatDate(termination.receivedOn)}</Entry>
        )}
        <Entry label="Vertragsende">{formatDate(termination.endsOn)}</Entry>
        {mandate.zeroVersion !== undefined && (
          <Entry label="Auf 0,00 € gesetzt">
            ab {formatDate(mandate.zeroVersion.validFrom)} (Version {mandate.zeroVersion.number})
          </Entry>
        )}
        {termination.kind !== 'NON_PAYMENT' && (
          <Entry label="Schreiben">
            <LetterActions
              mandate={mandate}
              place={{ number: termination.number, kind: 'termination' }}
              letter={termination.letter}
              receivedOn={termination.receivedOn}
              onChanged={onChanged}
            />
          </Entry>
        )}
      </dl>
      {termination.kind !== 'NON_PAYMENT' && <div className="actions print-hidden">{children}</div>}
    </>
  );
}

/**
 * An earlier termination, revoked or replaced by an exclusion.
 *
 * @param props the properties
 * @returns the entries
 */
function EarlierTermination(props: ShownProps<PastTermination>): React.JSX.Element {
  const { mandate, termination, onChanged, children } = props;
  const revokedOn = termination.revokedOn ?? undefined;
  return (
    <>
      <h3>
        {KIND_NAMES[termination.kind]},{' '}
        {termination.end === 'REVOKED' ? 'zurückgenommen' : 'durch Ausschluss ersetzt'}
      </h3>
      <dl className="entries">
        <Entry label="Eingegangen am">{formatDate(termination.receivedOn)}</Entry>
        <Entry label="Damaliges Vertragsende">{formatDate(termination.endsOn)}</Entry>
        <Entry label="Schreiben">
          <LetterActions
            mandate={mandate}
            place={{ number: termination.number, kind: 'termination' }}
            letter={termination.letter}
            receivedOn={termination.receivedOn}
            onChanged={onChanged}
          />
        </Entry>
        {revokedOn !== undefined && (
          <>
            <Entry label="Rücknahme eingegangen am">{formatDate(revokedOn)}</Entry>
            <Entry label="Schreiben zur Rücknahme">
              <LetterActions
                mandate={mandate}
                place={{ number: termination.number, kind: 'revocation' }}
                letter={termination.revocationLetter}
                receivedOn={revokedOn}
                onChanged={onChanged}
              />
            </Entry>
          </>
        )}
      </dl>
      <div className="actions print-hidden">{children}</div>
    </>
  );
}
