/**
 * Page `/mandate/neu`: creation of a mandate (US2, contracts/ui.md: Formulare; FR-021).
 *
 * The ID of the creation request is made once when the page opens, so a double submission of the
 * same form creates at most one mandate. After success the browser opens the new mandate. The
 * inputs are saved as draft while the user types; an open draft of a new mandate is offered before
 * an empty form appears (025 FR-002, FR-003, FR-004).
 */
import { useCallback, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { ApiProblem, apiRequest, type FieldError } from '../../shared/api/client';
import { DraftOffer } from '../drafts/DraftOffer';
import { DraftStatus } from '../drafts/DraftStatus';
import { fromDraftValues, toDraftValues } from '../drafts/draftFields';
import type { DraftTarget } from '../drafts/draftsApi';
import { useFormDraft } from '../drafts/useFormDraft';
import { useRequestedDraft } from '../drafts/useRequestedDraft';
import { MandateForm } from './MandateForm';
import {
  EMPTY_VALUES,
  type Mandate,
  type MandateFormValues,
  type MandateInput,
} from './mandateFormValues';
import {
  DETAILS_MISSING,
  DETAILS_UNREADABLE,
  useTrustedPerson,
} from '../settings/TrustedPersonContext';
import { RESTORE_PROBLEMS } from './restoreProblem';

/** The target of the creation form. */
const CREATE_TARGET: DraftTarget = { form: 'MANDATE_CREATE' };

/** Draft values of the empty form. */
const EMPTY_DRAFT = toDraftValues(EMPTY_VALUES);

/** Messages of the conflicts and limits of `createMandate`. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits 10 Mandate angelegt. Weitere Anlagen sind ab morgen möglich.',
  SETTINGS_INCOMPLETE:
    'Mandate können erst angelegt werden, wenn ein Administrator den Briefkopf des Versicherungsscheins unter „Organisation“ vollständig gepflegt hat.',
  TRUSTED_PERSON_INCOMPLETE: DETAILS_MISSING,
  MANDATE_NUMBERS_EXHAUSTED:
    'Es sind keine Mandatsnummern mehr frei. Bitte die Geschäftsstelle informieren.',
  SECURITY_EVENT_NOT_RECORDED:
    'Das Mandat wurde gespeichert, kann aber gerade nicht angezeigt werden. Bitte später die Mandatsliste öffnen.',
};

/**
 * The creation page.
 *
 * @returns the page
 */
export function MandateCreatePage(): React.JSX.Element {
  const navigate = useNavigate();
  const [creationRequestId] = useState(() => crypto.randomUUID());
  const [fieldErrors, setFieldErrors] = useState<readonly FieldError[]>([]);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [existingId, setExistingId] = useState<string | undefined>(undefined);
  const { complete, unreadable } = useTrustedPerson();
  const requested = useRequestedDraft();
  const draft = useFormDraft(
    complete === false ? undefined : CREATE_TARGET,
    EMPTY_DRAFT,
    undefined,
    requested,
  );
  const { report } = draft;
  const reportValues = useCallback(
    (values: MandateFormValues) => {
      report(toDraftValues(values));
    },
    [report],
  );

  /**
   * Sends the creation.
   *
   * @param content the content
   */
  async function create(content: MandateInput): Promise<void> {
    setMessage(undefined);
    try {
      const mandate = await apiRequest<Mandate>('POST', '/api/mandates', {
        creationRequestId,
        content,
      });
      await draft.control.markSaved({ mandateId: mandate.id });
      void navigate(`/mandate/${mandate.id}`);
    } catch (error: unknown) {
      if (!(error instanceof ApiProblem)) {
        setMessage('Das Mandat konnte nicht gespeichert werden. Bitte erneut versuchen.');
        return;
      }
      setFieldErrors(error.fieldErrors);
      if (error.code === 'ALREADY_CREATED') {
        setExistingId(error.mandateId);
        setMessage('Dieses Formular wurde bereits mit anderem Inhalt gespeichert.');
      } else if (error.fieldErrors.length === 0) {
        const text =
          PROBLEMS[error.code] ??
          'Das Mandat konnte nicht gespeichert werden. Bitte erneut versuchen.';
        // Both settings missing: name both (023 FR-007).
        setMessage(
          error.code === 'SETTINGS_INCOMPLETE' && complete === false
            ? `${text} ${unreadable ? DETAILS_UNREADABLE : DETAILS_MISSING}`
            : text,
        );
      }
    }
  }

  return (
    <section>
      <h1>Neues Mandat</h1>
      {message !== undefined && (
        <p role="alert">
          {message}{' '}
          {existingId !== undefined && (
            <Link to={`/mandate/${existingId}`}>Gespeichertes Mandat öffnen</Link>
          )}
        </p>
      )}
      {complete === false ? (
        unreadable ? (
          <p role="note" className="notice">
            {DETAILS_UNREADABLE}
          </p>
        ) : (
          <p role="note" className="notice">
            Bitte tragen Sie zuerst Ihren Namen und Ihre Telefonnummer in den{' '}
            <Link to="/einstellungen">Einstellungen</Link> ein. Sie stehen auf jedem
            Versicherungsschein; bis dahin können Sie keine Mandate anlegen.
          </p>
        )
      ) : draft.offer !== undefined ? (
        <DraftOffer
          savedAt={draft.offer.savedAt}
          mandateChanged={false}
          onContinue={draft.continueDraft}
          onDiscard={draft.discardOffer}
        />
      ) : (
        <>
          <DraftStatus
            status={draft.control.status}
            loadFailed={draft.phase === 'failed'}
            onRetry={draft.retry}
          />
          <MandateForm
            key={draft.formKey}
            {...(draft.startValues === undefined
              ? {}
              : { initial: fromDraftValues(EMPTY_VALUES, draft.startValues) })}
            onValuesChange={reportValues}
            documentsHandoverEditable
            submitLabel="Mandat anlegen"
            serverErrors={fieldErrors}
            onSubmit={create}
          />
        </>
      )}
    </section>
  );
}
