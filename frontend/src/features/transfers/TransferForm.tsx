/**
 * Form for an offer: mandates, new trusted person, reason and renewed login (049 FR-001 to FR-005,
 * FR-014, FR-015; contracts/ui.md: „Formular“). Shared by the own mandates and those of a locked
 * account. The server checks everything again.
 */
import { useId, useState } from 'react';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { refused, ResultMessage, type Result } from '../../shared/ui/ResultMessage';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { MandateChoice, selectable } from './MandateChoice';
import type { TransferCandidates, TransferOffer, TransferReason } from './transferApi';
import { offerProblem, TRANSFER_REASONS } from './transferTexts';

/** So many mandates fit into one offer; the server enforces the same. */
const MAX_MANDATES = 1000;

/** Properties of {@link TransferForm}. */
export interface TransferFormProps {
  /** Mandates and people to choose from; a newer selection keeps the inputs that still fit. */
  readonly candidates: TransferCandidates;
  /** Whether the mandates belong to a locked account. */
  readonly absence?: boolean;
  /** Whether the reader may see the names of the policyholders. */
  readonly names?: boolean;
  /** Mandate that is chosen at first. */
  readonly preselected?: string | undefined;
  /** Sends the offer and leaves the form. */
  readonly onOffer: (offer: TransferOffer) => Promise<void>;
  /** Loads the selection again after it turned out to be outdated. */
  readonly onOutdated: () => void;
}

/**
 * Checks the choice before it is sent.
 *
 * @param count number of chosen mandates
 * @returns the German message, or undefined if it can be sent
 */
function choiceProblem(count: number): string | undefined {
  if (count === 0) {
    return 'Bitte mindestens ein Mandat wählen.';
  }
  return count > MAX_MANDATES ? 'Bitte höchstens 1.000 Mandate auf einmal übergeben.' : undefined;
}

/**
 * The form.
 *
 * @param props the properties
 * @returns the form with the renewed login and the button
 */
export function TransferForm(props: TransferFormProps): React.JSX.Element {
  const { candidates, absence = false, names = true, preselected, onOffer, onOutdated } = props;
  const formId = useId();
  const { state, refresh } = useSession();
  const [chosen, setChosen] = useState<ReadonlySet<string>>(
    new Set(preselected === undefined ? [] : [preselected]),
  );
  const [to, setTo] = useState('');
  const [reason, setReason] = useState<TransferReason | ''>(absence ? 'ABSENCE' : '');
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [result, setResult] = useState<Result | undefined>(undefined);
  const [busy, setBusy] = useState(false);
  const until = validRenewal(state?.reauthenticatedUntil);
  // After loading again, only what is still possible counts.
  const possible = new Set(
    candidates.mandates
      .filter((mandate) => chosen.has(mandate.id) && selectable(mandate, absence))
      .map(({ id }) => id),
  );

  /**
   * Shows why the offer failed; an expired login asks again, everything else loads the selection.
   *
   * @param error the error
   */
  function failed(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    setResult(refused(offerProblem(error)));
    if (error instanceof ApiProblem && error.code === 'REAUTHENTICATION_REQUIRED') {
      setRenewal('none');
      void refresh();
    } else {
      onOutdated();
    }
  }

  /** Checks and sends the offer. */
  async function send(): Promise<void> {
    const problem = choiceProblem(possible.size);
    if (problem !== undefined || reason === '') {
      setResult(problem === undefined ? undefined : refused(problem));
      return;
    }
    setBusy(true);
    setResult(undefined);
    try {
      await onOffer({ to, reason, mandateIds: [...possible] });
    } catch (error: unknown) {
      failed(error);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <form
        id={formId}
        onSubmit={(event) => {
          event.preventDefault();
          void send();
        }}
      >
        <MandateChoice
          mandates={candidates.mandates}
          chosen={possible}
          absence={absence}
          names={names}
          onChoose={setChosen}
        />
        <PersonField people={candidates.recipients} value={to} onChange={setTo} />
        <ReasonField value={reason} onChange={setReason} />
      </form>
      <p className="notice">
        Mit dem Mandat gehen alle Angaben über, auch interne Bemerkungen, Schreiben und Dokumente.
        {absence
          ? ' Nach der Annahme hat die bisherige Vertrauensperson keinen Zugriff mehr.'
          : ' Nach der Annahme haben Sie keinen Zugriff mehr.'}
      </p>
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Anbieten einer Übergabe bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      <ResultMessage result={result} />
      <button
        type="submit"
        form={formId}
        className="primary"
        disabled={busy || (until === undefined && renewal !== 'complete')}
      >
        Übergabe anbieten
      </button>
    </>
  );
}

/**
 * Choice of the new trusted person; the phone number tells people of the same name apart.
 *
 * @param props the properties
 * @param props.people who can take over mandates
 * @param props.value the chosen account, or empty
 * @param props.onChange chooses an account
 * @returns the field
 */
function PersonField(props: {
  readonly people: TransferCandidates['recipients'];
  readonly value: string;
  readonly onChange: (id: string) => void;
}): React.JSX.Element {
  const id = useId();
  const known = props.people.some((person) => person.id === props.value);
  return (
    <div className="field">
      <label htmlFor={id}>Neue Vertrauensperson</label>
      <select
        id={id}
        required
        value={known ? props.value : ''}
        onChange={(event) => {
          props.onChange(event.target.value);
        }}
      >
        <option value="">Bitte wählen</option>
        {props.people.map((person) => (
          <option key={person.id} value={person.id}>
            {person.name}, {person.phone}
          </option>
        ))}
      </select>
    </div>
  );
}

/**
 * Choice of the reason.
 *
 * @param props the properties
 * @param props.value the chosen reason, or empty
 * @param props.onChange chooses a reason
 * @returns the field
 */
function ReasonField(props: {
  readonly value: TransferReason | '';
  readonly onChange: (reason: TransferReason) => void;
}): React.JSX.Element {
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>Grund</label>
      <select
        id={id}
        required
        value={props.value}
        onChange={(event) => {
          props.onChange(event.target.value as TransferReason);
        }}
      >
        <option value="" disabled>
          Bitte wählen
        </option>
        {Object.entries(TRANSFER_REASONS).map(([reason, text]) => (
          <option key={reason} value={reason}>
            {text}
          </option>
        ))}
      </select>
    </div>
  );
}
