/**
 * Dialog to add or change a group of positions: a room, a stable or a free group (spec 015
 * US1 to US3, contracts/ui.md).
 *
 * A new group chooses its sum (1 to 4, not the single values); a stored group keeps it. The kind
 * offers rooms under 4 and stables under 2a, plus „Gruppe“ everywhere; with only „Gruppe“ the
 * choice is hidden. The name starts as the label of the kind and may be changed. The server
 * checks everything again (FR-002 to FR-004, FR-009).
 */
import { useId, useState } from 'react';
import { ApiProblem } from '../../shared/api/client';
import { Field } from './MandateForm';
import type { Mandate, SumField } from './mandateFormValues';
import {
  createGroup,
  GROUP_SUMS,
  groupProblemText,
  groupWord,
  kindLabel,
  kindsFor,
  updateGroup,
  type GroupKind,
  type PositionGroup,
} from './positionGroups';
import { FIELD_MESSAGES, positionProblemText } from './positionsApi';
import { sumLabel } from './sumGroups';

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
}

/** Values of the form as typed. */
interface Values {
  insuredSum: SumField;
  kind: GroupKind;
  name: string;
  sortOrder: string;
}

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
 * The values of a stored group, or of a new one under „4. Häusliches Inventar“.
 *
 * @param group the group, if any
 * @returns the values
 */
function initialValues(group: PositionGroup | undefined): Values {
  if (group !== undefined) {
    return {
      insuredSum: group.insuredSum as SumField,
      kind: group.kind,
      name: group.name,
      sortOrder: group.sortOrder ?? '',
    };
  }
  const insuredSum: SumField = 'householdContents';
  const kind = firstKind(insuredSum);
  return { insuredSum, kind, name: kindLabel(kind), sortOrder: '' };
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
  const [values, setValues] = useState<Values>(() => initialValues(group));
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
      sortOrder: values.sortOrder.trim() === '' ? null : values.sortOrder.trim(),
    };
    try {
      onDone(
        group === undefined
          ? await createGroup(mandate, input)
          : await updateGroup(mandate, group.id, input),
      );
    } catch (error: unknown) {
      const text = groupProblemText(error) ?? positionProblemText(error);
      if (error instanceof ApiProblem && error.fieldErrors.length > 0) {
        const fromServer: Record<string, string> = {};
        for (const fieldError of error.fieldErrors) {
          fromServer[fieldError.field] =
            groupProblemText(error) ?? FIELD_MESSAGES[fieldError.code] ?? text;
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
          <strong>{mandate.content.policyholder.name}</strong>
        </p>
        <form
          noValidate
          onSubmit={(event) => {
            event.preventDefault();
            void save();
          }}
        >
          {group === undefined ? (
            <Field label="Versicherungssumme" required error={errors.insuredSum}>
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
          {kinds.length > 1 && (
            <Field label="Art" required error={errors.kind}>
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
          <Field
            label="Sortierreihenfolge"
            hint="optional, ganze Zahl 0 bis 9999; kleinere Zahlen stehen weiter oben"
            error={errors.sortOrder}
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
function followsKind(values: Values): boolean {
  return values.name.trim() === '' || values.name === kindLabel(values.kind);
}
