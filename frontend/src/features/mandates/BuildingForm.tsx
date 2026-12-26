/**
 * Dialog to add or rename a building under „4. Häusliches Inventar“ (spec 016 FR-006;
 * contracts/ui.md „Dialog Gebäude“).
 *
 * A new building comes last and gets its two standard groups from the server. When the second
 * building is added, the dialog says how the first one is called, because from then on the
 * buildings are shown. The server checks everything again (FR-006, FR-013). The name is saved as
 * draft while the user types (025 FR-001).
 */
import { useCallback, useId, useState } from 'react';
import { ApiProblem } from '../../shared/api/client';
import { buildingProblemText, createBuilding, updateBuilding, type Building } from './buildings';
import { DraftOffer } from '../drafts/DraftOffer';
import { DraftStatus } from '../drafts/DraftStatus';
import { addedId, useDialogDraft } from '../drafts/useDialogDraft';
import type { RequestedDraft } from '../drafts/useFormDraft';
import { Field } from './MandateForm';
import type { Mandate } from './mandateFormValues';
import { FIELD_MESSAGES, positionProblemText } from './positionsApi';
import { policyholderName } from './policyholderName';

/** Properties of the dialog. */
export interface BuildingFormProps {
  /** The mandate with its current version. */
  readonly mandate: Mandate;
  /** The building to rename; missing for a new building. */
  readonly building?: Building | undefined;
  /**
   * Called with the mandate after saving.
   *
   * @param mandate the changed mandate
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
  /** A draft named in the address of the page, to offer (025 research R8). */
  readonly requestedDraft?: RequestedDraft | undefined;
}

/** Most characters of a name (data-model.md Building.name). */
const MAX_NAME = 100;

/**
 * The building dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function BuildingForm(props: BuildingFormProps): React.JSX.Element {
  const { mandate, building, onDone, onCancel } = props;
  const titleId = useId();
  const [saved] = useState(() => ({ name: building?.name ?? '' }));
  const [values, setValues] = useState(saved);
  const name = values.name;
  const setName = useCallback((text: string) => {
    setValues({ name: text });
  }, []);
  const draft = useDialogDraft(
    {
      form: 'BUILDING',
      mandateId: mandate.id,
      ...(building === undefined ? {} : { objectId: building.id }),
    },
    saved,
    mandate.version,
    values,
    setValues,
    props.requestedDraft,
  );
  const [error, setError] = useState<string | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const buildings = mandate.buildings ?? [];
  const first = buildings[0];
  const addsSecond = building === undefined && buildings.length === 1 && first !== undefined;

  /** Checks the name, then saves. */
  async function save(): Promise<void> {
    const trimmed = name.trim();
    if (trimmed === '') {
      setError(FIELD_MESSAGES.REQUIRED ?? '');
      return;
    }
    if (trimmed.length > MAX_NAME) {
      setError(FIELD_MESSAGES.LENGTH ?? '');
      return;
    }
    setError(undefined);
    setSending(true);
    setFailure(undefined);
    try {
      const changed =
        building === undefined
          ? await createBuilding(mandate, trimmed)
          : await updateBuilding(mandate, building.id, trimmed);
      const created = addedId(buildings, changed.buildings ?? []);
      await draft.control.markSaved(
        building === undefined && created !== undefined
          ? { mandateId: mandate.id, objectId: created }
          : undefined,
      );
      onDone(changed);
    } catch (problem: unknown) {
      const text = buildingProblemText(problem) ?? positionProblemText(problem);
      if (problem instanceof ApiProblem && problem.fieldErrors[0]?.field === 'name') {
        setError(text);
      }
      setFailure(text);
      setSending(false);
    }
  }

  return (
    <div className="dialog-backdrop">
      <div role="dialog" aria-modal="true" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>{building === undefined ? 'Gebäude hinzufügen' : 'Gebäude bearbeiten'}</h2>
        <p>
          Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{policyholderName(mandate.content.policyholder)}</strong>
        </p>
        {addsSecond && (
          <p>Das bisherige Gebäude heißt „{first.name}“. Sie können es danach umbenennen.</p>
        )}
        {draft.offer !== undefined ? (
          <DraftOffer
            savedAt={draft.offer.savedAt}
            mandateChanged={draft.offer.mandateChanged}
            onContinue={draft.continueDraft}
            onDiscard={draft.discardOffer}
          />
        ) : (
          <form
            noValidate
            onSubmit={(event) => {
              event.preventDefault();
              void save();
            }}
          >
            <DraftStatus
              status={draft.control.status}
              loadFailed={draft.phase === 'failed'}
              onRetry={draft.retry}
            />
            <Field
              label="Bezeichnung"
              required
              hint="z. B. „Altenteil“"
              error={error}
              saved={draft.hints.name}
            >
              {(id, describedBy) => (
                <input
                  id={id}
                  type="text"
                  autoComplete="off"
                  maxLength={MAX_NAME}
                  aria-describedby={describedBy === '' ? undefined : describedBy}
                  aria-invalid={error === undefined ? undefined : true}
                  value={name}
                  onChange={(event) => {
                    setName(event.target.value);
                  }}
                />
              )}
            </Field>
            {failure !== undefined && <p role="alert">{failure}</p>}
            <div className="dialog-actions">
              <button type="button" onClick={onCancel}>
                Abbrechen
              </button>
              <button type="submit" disabled={sending}>
                Speichern
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
