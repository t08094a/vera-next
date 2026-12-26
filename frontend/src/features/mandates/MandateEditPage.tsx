/**
 * Page `/mandate/:id/bearbeiten`: change of an own active mandate (US4, FR-025, FR-026,
 * contracts/ui.md: Formulare).
 *
 * The form starts with the stored values. If the mandate was changed in the meantime
 * (`STALE_VERSION`), the page says so and offers to reload; the own inputs are not saved
 * automatically. Archived mandates cannot be changed (FR-028). The inputs are saved as draft while
 * the user types; an existing draft is offered first (025 FR-002, FR-004).
 */
import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import {
  ApiProblem,
  apiRequest,
  SessionEndedError,
  type FieldError,
} from '../../shared/api/client';
import { DraftOffer } from '../drafts/DraftOffer';
import { DraftStatus } from '../drafts/DraftStatus';
import { fromDraftValues, toDraftValues } from '../drafts/draftFields';
import type { DraftTarget } from '../drafts/draftsApi';
import { useFormDraft } from '../drafts/useFormDraft';
import { useRequestedDraft } from '../drafts/useRequestedDraft';
import { MandateForm } from './MandateForm';
import {
  EMPTY_VALUES,
  fromInput,
  type Mandate,
  type MandateFormValues,
  type MandateInput,
} from './mandateFormValues';
import { RESTORE_PROBLEMS } from './restoreProblem';
import { policyholderName } from './policyholderName';

/** Messages of failed loads and saves. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  NOT_FOUND: 'Dieses Mandat gibt es nicht oder es gehört nicht zu Ihren Mandaten.',
  ARCHIVED: 'Dieses Mandat ist archiviert und kann nicht mehr geändert werden.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits 20 Änderungen gespeichert. Weitere Änderungen sind ab morgen möglich.',
};

/** Message for a save on an outdated state. */
const STALE =
  'Das Mandat wurde inzwischen geändert. Ihre Eingaben wurden nicht gespeichert. Laden Sie den aktuellen Stand neu und tragen Sie Ihre Änderungen erneut ein.';

/** Result of loading the mandate, remembered with ID and load counter. */
interface Loaded {
  readonly key: string;
  readonly mandate?: Mandate;
  readonly failure?: string;
}

/**
 * The edit page.
 *
 * @returns the page
 */
export function MandateEditPage(): React.JSX.Element {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const [reloads, setReloads] = useState(0);
  const key = `${id}:${String(reloads)}`;
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);
  const [fieldErrors, setFieldErrors] = useState<readonly FieldError[]>([]);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [stale, setStale] = useState(false);
  const shown = loaded?.key === key ? loaded : undefined;
  const loadedMandate = shown?.mandate;
  const savedValues = useMemo(
    () => (loadedMandate === undefined ? EMPTY_VALUES : fromInput(loadedMandate.content)),
    [loadedMandate],
  );
  const savedDraft = useMemo(() => toDraftValues(savedValues), [savedValues]);
  const target = useMemo<DraftTarget | undefined>(
    () =>
      loadedMandate === undefined || loadedMandate.status === 'ARCHIVED'
        ? undefined
        : { form: 'MANDATE_EDIT', mandateId: loadedMandate.id },
    [loadedMandate],
  );
  const requested = useRequestedDraft();
  const draft = useFormDraft(target, savedDraft, loadedMandate?.version, requested);
  const { report } = draft;
  const reportValues = useCallback(
    (values: MandateFormValues) => {
      report(toDraftValues(values));
    },
    [report],
  );

  useEffect(() => {
    let current = true;
    apiRequest<Mandate>('GET', `/api/mandates/${encodeURIComponent(id)}`).then(
      (mandate) => {
        if (current) {
          setLoaded({ key, mandate });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setLoaded({
            key,
            failure:
              (error instanceof ApiProblem ? PROBLEMS[error.code] : undefined) ??
              'Das Mandat konnte nicht geladen werden. Bitte später erneut versuchen.',
          });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [id, key]);

  /** Loads the current state and discards the own inputs. */
  function reload(): void {
    setStale(false);
    setMessage(undefined);
    setFieldErrors([]);
    setReloads((count) => count + 1);
  }

  /**
   * Saves the change.
   *
   * @param mandate the mandate the change is based on
   * @param content the changed content
   * @param positionsVatRate the rate the positions are converted with (010 FR-030)
   */
  async function save(
    mandate: Mandate,
    content: MandateInput,
    positionsVatRate?: string,
  ): Promise<void> {
    setMessage(undefined);
    try {
      await apiRequest<Mandate>('PUT', `/api/mandates/${encodeURIComponent(mandate.id)}`, {
        version: mandate.version,
        content,
        ...(positionsVatRate === undefined ? {} : { positionsVatRate }),
      });
      await draft.control.markSaved();
      void navigate(`/mandate/${mandate.id}`);
    } catch (error: unknown) {
      if (!(error instanceof ApiProblem)) {
        setMessage('Die Änderung konnte nicht gespeichert werden. Bitte erneut versuchen.');
        return;
      }
      setFieldErrors(error.fieldErrors);
      if (error.code === 'STALE_VERSION') {
        setStale(true);
      } else if (error.fieldErrors.length === 0) {
        setMessage(
          PROBLEMS[error.code] ??
            'Die Änderung konnte nicht gespeichert werden. Bitte erneut versuchen.',
        );
      }
    }
  }

  const mandate = shown?.mandate;
  if (shown?.failure !== undefined || mandate?.status === 'ARCHIVED') {
    return (
      <section>
        <h1>Mandat bearbeiten</h1>
        <p role="alert">{shown?.failure ?? PROBLEMS.ARCHIVED}</p>
        <Link to={mandate === undefined ? '/mandate' : `/mandate/${mandate.id}`}>Zurück</Link>
      </section>
    );
  }
  if (mandate === undefined) {
    return (
      <section>
        <h1>Mandat bearbeiten</h1>
        <p aria-busy="true">Mandat wird geladen …</p>
      </section>
    );
  }

  return (
    <section>
      <h1>Mandat {mandate.mandateNumber} bearbeiten</h1>
      {stale && (
        <div role="alert">
          <p>{STALE}</p>
          <button type="button" onClick={reload}>
            Aktuellen Stand laden
          </button>
        </div>
      )}
      {message !== undefined && <p role="alert">{message}</p>}
      {draft.offer !== undefined ? (
        <DraftOffer
          savedAt={draft.offer.savedAt}
          mandateChanged={draft.offer.mandateChanged}
          onContinue={draft.continueDraft}
          onDiscard={draft.discardOffer}
        />
      ) : (
        <>
          <p>
            Gesamte Versicherungssumme neu und alt berechnet das System beim Speichern;
            Mandatsnummer und Zuständigkeit sind nicht änderbar.
          </p>
          <DraftStatus
            status={draft.control.status}
            loadFailed={draft.phase === 'failed'}
            onRetry={draft.retry}
          />
          <MandateForm
            key={`${mandate.id}:${String(mandate.version)}:${String(reloads)}:${String(draft.formKey)}`}
            initial={
              draft.startValues === undefined
                ? savedValues
                : fromDraftValues(savedValues, draft.startValues)
            }
            onValuesChange={reportValues}
            savedHints={draft.hints}
            documentsHandoverEditable={mandate.documentsHandoverEditable === true}
            submitLabel="Änderungen speichern"
            serverErrors={fieldErrors}
            onSubmit={(content, positionsVatRate) => save(mandate, content, positionsVatRate)}
            stored={{
              mandateNumber: mandate.mandateNumber,
              policyholderName: policyholderName(mandate.content.policyholder),
              positions: mandate.positions ?? [],
            }}
            locked={{
              certificate: mandate.openVersion === undefined,
              validFrom: mandate.openVersion?.number !== 1,
            }}
          />
        </>
      )}
      <Link to={`/mandate/${mandate.id}`}>Abbrechen</Link>
    </section>
  );
}
