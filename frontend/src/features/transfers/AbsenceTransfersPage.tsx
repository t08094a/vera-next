/**
 * Pages `/geschaeftsstelle/uebergaben` and `/verwaltung/uebergaben`: a „Geschäftsführer“ or an
 * administrator hands over the mandates of a locked account (049 US4, FR-013 to FR-017;
 * contracts/ui.md: „Mandate bei Ausfall übergeben“).
 */
import { useCallback, useId, useState } from 'react';
import { useSession } from '../../app/SessionContext';
import { SessionEndedError } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { AdminPage } from '../admin/AdminPage';
import { LoadState } from './LoadState';
import { TransferForm } from './TransferForm';
import { TransferTable } from './TransferTable';
import {
  listAbsenceCandidates,
  listAbsenceTransfers,
  offerAbsenceTransfer,
  withdrawAbsenceTransfer,
  type AbsenceTransfer,
  type AbsenceTransfers,
} from './transferApi';
import { decisionProblem, mandateCount } from './transferTexts';
import { useLoaded } from './useLoaded';

/**
 * The page of the office.
 *
 * @returns the page
 */
export function OfficeAbsencePage(): React.JSX.Element {
  return (
    <section>
      <AbsenceContent />
    </section>
  );
}

/**
 * The page of the administration.
 *
 * @returns the page beside the navigation of the administration
 */
export function AdminAbsencePage(): React.JSX.Element {
  return (
    <AdminPage>
      <AbsenceContent />
    </AdminPage>
  );
}

/**
 * What both pages show; only a „Geschäftsführer“ gets names of policyholders from the server.
 *
 * @returns heading, form and list
 */
function AbsenceContent(): React.JSX.Element {
  const loaded = useLoaded(
    listAbsenceTransfers,
    'Die Übergaben konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
  );
  const { value, reload } = loaded;
  const [person, setPerson] = useState('');
  const [result, setResult] = useState<Result | undefined>(undefined);
  return (
    <>
      <h1>Mandate bei Ausfall übergeben</h1>
      <p>
        Ist eine Vertrauensperson verstorben oder kann sie nicht mehr handeln, sperrt ein
        Administrator ihr Konto. Danach lassen sich ihre Mandate hier übergeben.
      </p>
      <ResultMessage result={result} />
      <LoadState loaded={loaded} progress="Übergaben werden geladen …" />
      {value !== undefined && (
        <>
          <LockedPersonField persons={value.persons} value={person} onChange={setPerson} />
          {value.persons.some(({ id }) => id === person) && (
            <LockedMandates
              key={person}
              from={person}
              onOffered={() => {
                setPerson('');
                setResult(
                  succeeded(
                    'Die Übergabe ist angeboten. Sie wirkt, sobald die neue Vertrauensperson sie annimmt.',
                  ),
                );
                reload();
              }}
            />
          )}
          {value.transfers.length > 0 && (
            <StaffTransfers
              transfers={value.transfers}
              onResult={(next) => {
                setResult(next);
                reload();
              }}
            />
          )}
        </>
      )}
    </>
  );
}

/**
 * Choice of the locked account.
 *
 * @param props the properties
 * @param props.persons locked accounts with mandates
 * @param props.value the chosen account, or empty
 * @param props.onChange chooses an account
 * @returns the field, or the text that nobody is locked
 */
function LockedPersonField(props: {
  readonly persons: AbsenceTransfers['persons'];
  readonly value: string;
  readonly onChange: (id: string) => void;
}): React.JSX.Element {
  const id = useId();
  if (props.persons.length === 0) {
    return <p>Zurzeit gibt es kein gesperrtes Konto mit Mandaten.</p>;
  }
  return (
    <div className="field">
      <label htmlFor={id}>Gesperrte Vertrauensperson</label>
      <select
        id={id}
        value={props.value}
        onChange={(event) => {
          props.onChange(event.target.value);
        }}
      >
        <option value="">Bitte wählen</option>
        {props.persons.map((person) => (
          <option key={person.id} value={person.id}>
            {person.name} ({mandateCount(person.mandateCount)})
          </option>
        ))}
      </select>
    </div>
  );
}

/**
 * The form for the mandates of a locked account.
 *
 * @param props the properties
 * @param props.from the locked account
 * @param props.onOffered called after the offer
 * @returns the form, once the mandates are loaded
 */
function LockedMandates(props: {
  readonly from: string;
  readonly onOffered: () => void;
}): React.JSX.Element {
  const { from, onOffered } = props;
  const { state } = useSession();
  const load = useCallback(() => listAbsenceCandidates(from), [from]);
  const loaded = useLoaded(
    load,
    'Die Mandate konnten nicht geladen werden. Bitte versuchen Sie es erneut.',
  );
  const { value } = loaded;
  return (
    <>
      <LoadState loaded={loaded} progress="Mandate werden geladen …" />
      {value?.recipients.length === 0 && (
        <p>Es gibt keine andere Vertrauensperson, die Mandate übernehmen kann.</p>
      )}
      {value !== undefined && value.recipients.length > 0 && (
        <TransferForm
          candidates={value}
          absence
          names={state?.roles?.includes('OFFICE_MANAGER') === true}
          onOffer={async (offer) => {
            await offerAbsenceTransfer(from, offer);
            onOffered();
          }}
          onOutdated={loaded.reload}
        />
      )}
    </>
  );
}

/**
 * The transfers after an absence; an open one can be taken back.
 *
 * @param props the properties
 * @param props.transfers the transfers
 * @param props.onResult tells what became of a withdrawal
 * @returns the table and the question
 */
function StaffTransfers(props: {
  readonly transfers: readonly AbsenceTransfer[];
  readonly onResult: (result: Result) => void;
}): React.JSX.Element {
  const { transfers, onResult } = props;
  const [question, setQuestion] = useState<AbsenceTransfer | undefined>(undefined);
  const [sending, setSending] = useState(false);

  /**
   * Takes an offer back.
   *
   * @param transfer the transfer
   */
  async function withdraw(transfer: AbsenceTransfer): Promise<void> {
    setSending(true);
    try {
      await withdrawAbsenceTransfer(transfer.id);
      onResult(succeeded('Die Übergabe ist zurückgezogen.'));
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        onResult(refused(decisionProblem(error)));
      }
    } finally {
      setSending(false);
      setQuestion(undefined);
    }
  }

  return (
    <>
      <h2>Übergaben</h2>
      <TransferTable transfers={transfers} onWithdraw={setQuestion} />
      {question !== undefined && (
        <ConfirmDialog
          title="Übergabe zurückziehen"
          subject={`${mandateCount(question.mandateNumbers.length)} von ${question.from} an ${question.to}`}
          consequences={['Die Mandate bleiben beim gesperrten Konto und lassen sich neu anbieten.']}
          confirmLabel="Zurückziehen"
          reversible
          sending={sending}
          onConfirm={() => void withdraw(question)}
          onCancel={() => {
            setQuestion(undefined);
          }}
        />
      )}
    </>
  );
}
