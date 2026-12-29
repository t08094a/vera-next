/**
 * Page `/mandate/:id/wechsel`: change of the policyholder by farm transfer or inheritance (042 US1,
 * FR-001 to FR-006; contracts/ui.md).
 *
 * The form starts empty, because nothing of the previous policyholder passes to the new one
 * (FR-005); only a change that is still open is filled in to be corrected. There are no drafts:
 * leaving the page with inputs asks first, and nothing gets into the storage of the browser.
 */
import { useEffect, useId, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import {
  ApiProblem,
  apiRequest,
  SessionEndedError,
  type FieldError,
} from '../../shared/api/client';
import { errorOf } from './fieldMessages';
import { Field, MandateForm } from './MandateForm';
import { fromInput, type HolderInput, type Mandate } from './mandateFormValues';
import {
  changePolicyholder,
  openChange,
  policyholderChangeable,
  policyholderChangeProblem,
  REASON_NAMES,
  type ChangeFacts,
  type ChangeReason,
} from './policyholderChangeApi';
import { policyholderName } from './policyholderName';
import './mandatePages.css';

/** Nothing entered yet. */
const NO_FACTS: ChangeFacts = { reason: '', effectiveOn: '', knownOn: '' };

/** The reasons in the order of the choice. */
const REASONS: readonly ChangeReason[] = ['FARM_TRANSFER', 'INHERITANCE'];

/** Result of loading a mandate, remembered with its ID. */
interface Loaded {
  readonly id: string;
  readonly mandate?: Mandate;
  readonly failure?: string;
}

/**
 * The page.
 *
 * @returns the page
 */
export function PolicyholderChangePage(): React.JSX.Element {
  const { id = '' } = useParams();
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);
  const shown = loaded?.id === id ? loaded : undefined;

  useEffect(() => {
    let current = true;
    apiRequest<Mandate>('GET', `/api/mandates/${encodeURIComponent(id)}`).then(
      (mandate) => {
        if (current) {
          setLoaded({ id, mandate });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setLoaded({
            id,
            failure:
              error instanceof ApiProblem && error.code === 'NOT_FOUND'
                ? policyholderChangeProblem(error)
                : 'Das Mandat konnte nicht geladen werden. Bitte später erneut versuchen.',
          });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [id]);

  const mandate = shown?.mandate;
  if (mandate !== undefined && policyholderChangeable(mandate)) {
    return <ChangeForm key={mandate.id} mandate={mandate} />;
  }
  const failure =
    mandate === undefined
      ? shown?.failure
      : 'Bei diesem Mandat lässt sich der Versicherungsnehmer nicht wechseln.';
  return (
    <section>
      <h1>Versicherungsnehmer wechseln</h1>
      {failure === undefined ? (
        <p aria-busy="true">Mandat wird geladen …</p>
      ) : (
        <>
          <p role="alert">{failure}</p>
          <Link to={mandate === undefined ? '/mandate' : `/mandate/${mandate.id}`}>Zurück</Link>
        </>
      )}
    </section>
  );
}

/**
 * The form of a mandate whose policyholder can be changed.
 *
 * @param props the properties
 * @param props.mandate the mandate
 * @returns the form with its hints
 */
function ChangeForm({ mandate }: { readonly mandate: Mandate }): React.JSX.Element {
  const navigate = useNavigate();
  const [open] = useState(() => openChange(mandate));
  const [facts, setFacts] = useState<ChangeFacts>(() =>
    open === undefined
      ? NO_FACTS
      : { reason: open.reason, effectiveOn: open.effectiveOn, knownOn: open.knownOn ?? '' },
  );
  const [errors, setErrors] = useState<readonly FieldError[]>([]);
  const [problem, setProblem] = useState<string | undefined>(undefined);

  /**
   * Saves the change and shows the mandate.
   *
   * @param holder the new policyholder
   */
  async function save(holder: HolderInput): Promise<void> {
    setProblem(undefined);
    setErrors([]);
    try {
      await changePolicyholder(mandate, facts, holder);
      void navigate(`/mandate/${mandate.id}`);
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.fieldErrors.length > 0) {
        setErrors(error.fieldErrors);
      } else {
        setProblem(policyholderChangeProblem(error));
      }
    }
  }

  return (
    <section>
      <h1>
        {open === undefined ? 'Versicherungsnehmer wechseln' : 'Wechsel ändern'}: Mandat{' '}
        {mandate.mandateNumber}
      </h1>
      <p>
        Bisheriger Versicherungsnehmer:{' '}
        <strong>
          {open?.previousPolicyholder ?? policyholderName(mandate.content.policyholder)}
        </strong>
      </p>
      <p>
        Mandatsnummer, Positionen und Bemerkungen bleiben. Der Wechsel gehört zur Version des
        Versicherungsscheins in Bearbeitung und gilt erst, wenn sie abgeschlossen ist; bis dahin
        zählt der bisherige Versicherungsnehmer für Beitrag und Export.
      </p>
      <p role="note" className="notice">
        Die Einzugsermächtigung des bisherigen Versicherungsnehmers gilt für den neuen nicht. Für
        einen Einzug muss er selbst ein SEPA-Lastschriftmandat unterschreiben.
      </p>
      {problem !== undefined && <p role="alert">{problem}</p>}
      <MandateForm
        {...(open === undefined ? {} : { initial: fromInput(mandate.content) })}
        submitLabel="Wechsel speichern"
        serverErrors={errors}
        lead={<FactsFields facts={facts} errors={errors} onChange={setFacts} />}
        onSubmit={save}
      />
      <Link to={`/mandate/${mandate.id}`}>Abbrechen</Link>
    </section>
  );
}

/** Properties of {@link FactsFields}. */
interface FactsFieldsProps {
  /** Reason and days as typed. */
  readonly facts: ChangeFacts;
  /** Field errors of the last answer of the server. */
  readonly errors: readonly FieldError[];
  /**
   * Called with every change.
   *
   * @param facts the changed facts
   */
  readonly onChange: (facts: ChangeFacts) => void;
}

/**
 * Reason and days of the change; the server checks them.
 *
 * @param props the properties
 * @param props.facts reason and days as typed
 * @param props.errors the field errors of the last answer
 * @param props.onChange called with every change
 * @returns the fields
 */
function FactsFields({ facts, errors, onChange }: FactsFieldsProps): React.JSX.Element {
  const hintId = useId();
  return (
    <fieldset aria-describedby={facts.reason === 'INHERITANCE' ? hintId : undefined}>
      <legend>Wechsel</legend>
      <Field label="Grund" required error={errorOf(errors, 'reason')}>
        {(id, describedBy) => (
          <select
            id={id}
            name="reason"
            autoComplete="off"
            aria-required
            aria-invalid={describedBy.includes('error')}
            aria-describedby={describedBy}
            value={facts.reason}
            onChange={(event) => {
              onChange({ ...facts, reason: event.target.value as ChangeReason | '' });
            }}
          >
            <option value="">Bitte auswählen</option>
            {REASONS.map((reason) => (
              <option key={reason} value={reason}>
                {REASON_NAMES[reason]}
              </option>
            ))}
          </select>
        )}
      </Field>
      {facts.reason === 'INHERITANCE' && (
        <p id={hintId} className="hint">
          Eine Erbengemeinschaft bitte ins Feld „Firma“ eintragen, zum Beispiel „Erbengemeinschaft
          Erika Mustermann“.
        </p>
      )}
      <Field
        label="Übergang am"
        required
        hint={
          facts.reason === 'INHERITANCE'
            ? 'Todestag'
            : 'Tag, an dem Hof und Vertrag übergegangen sind'
        }
        error={errorOf(errors, 'effectiveOn')}
      >
        {(id, describedBy) => (
          <input
            id={id}
            name="effectiveOn"
            type="date"
            autoComplete="off"
            aria-required
            aria-invalid={describedBy.includes('error')}
            aria-describedby={describedBy}
            value={facts.effectiveOn}
            onChange={(event) => {
              onChange({ ...facts, effectiveOn: event.target.value });
            }}
          />
        )}
      </Field>
      {facts.reason === 'FARM_TRANSFER' && (
        <Field
          label="Erwerber wusste davon seit"
          hint="Nur ausfüllen, wenn der Erwerber erst nach dem Übergang von der Versicherung erfuhr. Von diesem Tag an läuft die Frist für seine außerordentliche Kündigung."
          error={errorOf(errors, 'knownOn')}
        >
          {(id, describedBy) => (
            <input
              id={id}
              name="knownOn"
              type="date"
              autoComplete="off"
              aria-invalid={describedBy.includes('error')}
              aria-describedby={describedBy}
              value={facts.knownOn}
              onChange={(event) => {
                onChange({ ...facts, knownOn: event.target.value });
              }}
            />
          )}
        </Field>
      )}
    </fieldset>
  );
}
