/**
 * Dialog to add or change a group of positions: a room, a stable or a free group (spec 015
 * US1 to US3, contracts/ui.md).
 *
 * Under 4 a room belongs to a building: with several buildings the dialog offers the choice, a
 * new room starts in the first building, and changing it moves the room (016 FR-007, FR-008).
 *
 * A new group chooses its sum (1 to 4, not the single values); a stored group keeps it. The kind
 * offers rooms under 4 and stables under 2a, plus „Gruppe“ everywhere; with only „Gruppe“ the
 * choice is hidden. The name starts as the label of the kind and may be changed. The server
 * checks everything again (FR-002 to FR-004, FR-009).
 */
import { useId, useState } from 'react';
import { ApiProblem } from '../../shared/api/client';
import { DraftOffer } from '../drafts/DraftOffer';
import { DraftStatus } from '../drafts/DraftStatus';
import { addedId, useDialogDraft } from '../drafts/useDialogDraft';
import type { RequestedDraft } from '../drafts/useFormDraft';
import { Field } from './MandateForm';
import type { Mandate, SumField } from './mandateFormValues';
import {
  createGroup,
  GROUP_SUMS,
  groupProblemText,
  groupWord,
  kindLabel,
  kindsFor,
  roomNameTaken,
  updateGroup,
  type GroupKind,
  type PositionGroup,
} from './positionGroups';
import { FIELD_MESSAGES, positionProblemText } from './positionsApi';
import { sumLabel } from './sumGroups';
import { policyholderName } from './policyholderName';

/** Properties of the dialog. */
export interface PositionGroupFormProps {
  /** The mandate with its current version. */
  readonly mandate: Mandate;
  /** The group to change; missing for a new group. */
  readonly group?: PositionGroup | undefined;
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

/** PositionGroupFormValues of the form as typed. */
export interface PositionGroupFormValues {
  insuredSum: SumField;
  kind: GroupKind;
  name: string;
  sortOrder: string;
  /** The building of a room under 4 (016 FR-005), else empty. */
  buildingId: string;
}

/** The sum with buildings, where the order is by drag and drop (016 FR-006b). */
const HOUSEHOLD: SumField = 'householdContents';

/** Most characters of a name (data-model.md PositionGroup.name). */
const MAX_NAME = 100;

/**
 * The first kind of a sum: a room or stable kind where there are some, else „Gruppe“.
 *
 * @param field the sum
 * @returns the kind
 */
function firstKind(field: SumField): GroupKind {
  return kindsFor(field)[0]?.[0] ?? 'GENERAL';
}

/**
 * The values of a stored group, or of a new one under „4. Häusliches Inventar“ in the first
 * building.
 *
 * @param group the group, if any
 * @param mandate the mandate
 * @returns the values
 */
function initialValues(
  group: PositionGroup | undefined,
  mandate: Mandate,
): PositionGroupFormValues {
  const firstBuilding = mandate.buildings?.[0]?.id ?? '';
  if (group !== undefined) {
    return {
      insuredSum: group.insuredSum as SumField,
      kind: group.kind,
      name: group.name,
      sortOrder: group.sortOrder ?? '',
      buildingId: group.buildingId ?? firstBuilding,
    };
  }
  const kind = firstKind(HOUSEHOLD);
  return {
    insuredSum: HOUSEHOLD,
    kind,
    name: kindLabel(kind),
    sortOrder: '',
    buildingId: firstBuilding,
  };
}

/**
 * The group dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function PositionGroupForm(props: PositionGroupFormProps): React.JSX.Element {
  const { mandate, group, onDone, onCancel } = props;
  const titleId = useId();
  const [saved] = useState<PositionGroupFormValues>(() => initialValues(group, mandate));
  const [values, setValues] = useState<PositionGroupFormValues>(saved);
  const draft = useDialogDraft(
    {
      form: 'POSITION_GROUP',
      mandateId: mandate.id,
      ...(group === undefined ? {} : { objectId: group.id }),
    },
    saved,
    mandate.version,
    values,
    setValues,
    props.requestedDraft,
  );

  /**
   * The saved value of a choice that differs from a continued draft, as shown in the form
   * (025 FR-008).
   *
   * @param key the field
   * @param label the label of a value, if known
   * @returns the text, or undefined if the field does not differ
   */
  function savedChoice(
    key: keyof PositionGroupFormValues,
    label: (value: string) => string | undefined,
  ): string | undefined {
    const value = draft.hints[key];
    if (value === undefined) {
      return undefined;
    }
    return label(value) ?? value;
  }
  const household = values.insuredSum === HOUSEHOLD;
  const buildings = mandate.buildings ?? [];
  // Same names are allowed under 4, but the user is asked to choose another one (016 FR-007a).
  const nameTaken =
    household &&
    values.name.trim() !== '' &&
    roomNameTaken(mandate, values.buildingId, values.name, group?.id);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const kinds = kindsFor(values.insuredSum);
  const word = groupWord(values.insuredSum);

  /**
   * Changes the kind; the name follows it unless the user changed it.
   *
   * @param kind the chosen kind
   */
  function setKind(kind: GroupKind): void {
    setValues((current) => ({
      ...current,
      kind,
      name: followsKind(current) ? kindLabel(kind) : current.name,
    }));
  }

  /**
   * Changes the sum of a new group; the kind starts again with the first kind of the sum.
   *
   * @param field the chosen sum
   */
  function setSum(field: SumField): void {
    setValues((current) => {
      const kind = firstKind(field);
      return {
        ...current,
        insuredSum: field,
        kind,
        name: followsKind(current) ? kindLabel(kind) : current.name,
      };
    });
  }

  /** Checks the name, then saves. */
  async function save(): Promise<void> {
    const name = values.name.trim();
    const local: Record<string, string> = {};
    if (name === '') {
      local.name = FIELD_MESSAGES.REQUIRED ?? '';
    } else if (name.length > MAX_NAME) {
      local.name = FIELD_MESSAGES.LENGTH ?? '';
    }
    setErrors(local);
    if (Object.keys(local).length > 0) {
      return;
    }
    setSending(true);
    setFailure(undefined);
    const input = {
      insuredSum: values.insuredSum,
      kind: values.kind,
      name,
      sortOrder: household || values.sortOrder.trim() === '' ? null : values.sortOrder.trim(),
      buildingId: household ? values.buildingId : null,
    };
    try {
      const changed =
        group === undefined
          ? await createGroup(mandate, input)
          : await updateGroup(mandate, group.id, input);
      const created = addedId(mandate.positionGroups ?? [], changed.positionGroups ?? []);
      await draft.control.markSaved(
        group === undefined && created !== undefined
          ? { mandateId: mandate.id, objectId: created }
          : undefined,
      );
      onDone(changed);
    } catch (error: unknown) {
      const text = groupProblemText(error, values.insuredSum) ?? positionProblemText(error);
      if (error instanceof ApiProblem && error.fieldErrors.length > 0) {
        const fromServer: Record<string, string> = {};
        for (const fieldError of error.fieldErrors) {
          fromServer[fieldError.field] =
            groupProblemText(error, values.insuredSum) ?? FIELD_MESSAGES[fieldError.code] ?? text;
        }
        setErrors(fromServer);
      }
      setFailure(text);
      setSending(false);
    }
  }

  return (
    <div className="dialog-backdrop">
      <div role="dialog" aria-modal="true" aria-labelledby={titleId} className="dialog">
        <h2 id={titleId}>{group === undefined ? `${word} hinzufügen` : `${word} ändern`}</h2>
        <p>
          Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
          <strong>{policyholderName(mandate.content.policyholder)}</strong>
        </p>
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
            {group === undefined ? (
              <Field
                label="Versicherungssumme"
                required
                error={errors.insuredSum}
                saved={savedChoice('insuredSum', (field) => sumLabel(field as SumField))}
              >
                {(id, describedBy) => (
                  <select
                    id={id}
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    value={values.insuredSum}
                    onChange={(event) => {
                      const chosen = GROUP_SUMS.find((field) => field === event.target.value);
                      if (chosen !== undefined) {
                        setSum(chosen);
                      }
                    }}
                  >
                    {GROUP_SUMS.map((field) => (
                      <option key={field} value={field}>
                        {sumLabel(field)}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
            ) : (
              <p>
                Versicherungssumme: <strong>{sumLabel(values.insuredSum)}</strong>
              </p>
            )}
            {household && buildings.length > 1 && (
              <Field
                label="Gebäude"
                saved={savedChoice(
                  'buildingId',
                  (id) => buildings.find((building) => building.id === id)?.name,
                )}
                required
                hint="Ändern verschiebt den Raum mit seinen Positionen ans Ende des Gebäudes."
                error={errors.buildingId}
              >
                {(id, describedBy) => (
                  <select
                    id={id}
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    value={values.buildingId}
                    onChange={(event) => {
                      const buildingId = event.target.value;
                      setValues((current) => ({ ...current, buildingId }));
                    }}
                  >
                    {buildings.map((building) => (
                      <option key={building.id} value={building.id}>
                        {building.name}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
            )}
            {kinds.length > 1 && (
              <Field
                label="Art"
                required
                error={errors.kind}
                saved={savedChoice('kind', (kind) => kindLabel(kind as GroupKind))}
              >
                {(id, describedBy) => (
                  <select
                    id={id}
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    value={values.kind}
                    onChange={(event) => {
                      const chosen = kinds.find(([code]) => code === event.target.value);
                      if (chosen !== undefined) {
                        setKind(chosen[0]);
                      }
                    }}
                  >
                    {kinds.map(([code, label]) => (
                      <option key={code} value={code}>
                        {label}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
            )}
            <Field
              label="Bezeichnung"
              required
              hint="z. B. „Kinderzimmer Anna“ oder „Rinderstall Nord“"
              error={errors.name}
              saved={draft.hints.name}
            >
              {(id, describedBy) => (
                <input
                  id={id}
                  type="text"
                  autoComplete="off"
                  maxLength={MAX_NAME}
                  aria-describedby={describedBy === '' ? undefined : describedBy}
                  aria-invalid={errors.name === undefined ? undefined : true}
                  value={values.name}
                  onChange={(event) => {
                    const name = event.target.value;
                    setValues((current) => ({ ...current, name }));
                  }}
                />
              )}
            </Field>
            {nameTaken && (
              <p role="status" className="name-conflict">
                Diesen Namen hat schon ein anderer Raum in diesem Gebäude. Bitte einen eindeutigen
                Namen wählen, zum Beispiel „{values.name.trim()} 2“.
              </p>
            )}
            {!household && (
              <Field
                label="Sortierreihenfolge"
                hint="optional, ganze Zahl 0 bis 9999; kleinere Zahlen stehen weiter oben"
                error={errors.sortOrder}
                saved={draft.hints.sortOrder}
              >
                {(id, describedBy) => (
                  <input
                    id={id}
                    type="text"
                    inputMode="numeric"
                    autoComplete="off"
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    aria-invalid={errors.sortOrder === undefined ? undefined : true}
                    value={values.sortOrder}
                    onChange={(event) => {
                      const sortOrder = event.target.value;
                      setValues((current) => ({ ...current, sortOrder }));
                    }}
                  />
                )}
              </Field>
            )}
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

/**
 * Whether the name is still empty or the label of the kind.
 *
 * @param values the values
 * @returns true if the name may follow the kind
 */
function followsKind(values: PositionGroupFormValues): boolean {
  return values.name.trim() === '' || values.name === kindLabel(values.kind);
}
