/**
 * Page `/mandate/neu`: creation of a mandate (US2, contracts/ui.md: Formulare; FR-021).
 *
 * The ID of the creation request is made once when the page opens, so a double submission of the
 * same form creates at most one mandate. After success the browser opens the new mandate.
 */
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { ApiProblem, apiRequest, type FieldError } from '../../shared/api/client';
import { MandateForm } from './MandateForm';
import type { Mandate, MandateInput } from './mandateFormValues';
import { RESTORE_PROBLEMS } from './restoreProblem';

/** Messages of the conflicts and limits of `createMandate`. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits 10 Mandate angelegt. Weitere Anlagen sind ab morgen möglich.',
  SETTINGS_INCOMPLETE:
    'Mandate können erst angelegt werden, wenn ein Administrator den Briefkopf des Versicherungsscheins unter „Organisation“ vollständig gepflegt hat.',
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
        setMessage(
          PROBLEMS[error.code] ??
            'Das Mandat konnte nicht gespeichert werden. Bitte erneut versuchen.',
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
      <MandateForm
        documentsHandoverEditable
        submitLabel="Mandat anlegen"
        serverErrors={fieldErrors}
        onSubmit={create}
      />
    </section>
  );
}
