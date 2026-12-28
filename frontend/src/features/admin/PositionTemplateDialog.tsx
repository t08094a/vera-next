/**
 * Dialog to add or change a template for positions (037 US2, FR-001, FR-002; contracts/ui.md).
 *
 * It offers only what fits the sum and the kind: harvest values with crop type under 1, rooms under
 * 4, stables under 2a. The server checks everything again (FR-018).
 */
import { useState } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { Modal } from '../../shared/ui/Modal';
import { CROP_TYPES } from '../mandates/harvest';
import { Field } from '../mandates/MandateForm';
import { GROUP_SUMS } from '../mandates/positionGroups';
import {
  KIND_LABELS,
  MACHINE_TYPES,
  MEASURE_UNITS,
  VEHICLE_TYPES,
  type PositionKind,
} from '../mandates/positionsApi';
import { templateGroups, type PositionTemplate } from '../mandates/positionTemplates';
import { sumLabel } from '../mandates/sumGroups';
import {
  savePositionTemplate,
  templateFieldErrors,
  templateProblemText,
  type AdminPositionTemplate,
  type PositionTemplateInput,
} from './positionTemplatesApi';

/** Most characters of a title, as for positions. */
const MAX_TITLE = 200;

/** Refusals after which the shown template is out of date. */
const OUTDATED: readonly string[] = ['STALE_VERSION', 'NOT_ACTIVE', 'NOT_FOUND'];

/** The values of the form; empty means missing. */
interface TemplateFormValues {
  readonly insuredSum: PositionTemplate['insuredSum'];
  readonly group: string;
  readonly title: string;
  readonly kind: PositionKind;
  readonly machineType: string;
  readonly vehicleType: string;
  readonly cropType: string;
  readonly measureUnit: string;
}

/** A choice of a list. */
interface Choice {
  readonly value: string;
  readonly label: string;
}

/** The sums with positions. */
const SUMS: readonly Choice[] = GROUP_SUMS.map((sum) => ({ value: sum, label: sumLabel(sum) }));

/** The kinds outside the harvest values. */
const KINDS: readonly Choice[] = (['GENERAL', 'VEHICLE', 'MACHINE'] as const).map((kind) => ({
  value: kind,
  label: KIND_LABELS[kind],
}));

/** The crop types. */
const CROPS: readonly Choice[] = CROP_TYPES.map(({ code, label }) => ({ value: code, label }));

/** Properties of {@link PositionTemplateDialog}. */
export interface PositionTemplateDialogProps {
  /** The template to change; undefined for a new one. */
  readonly stored: AdminPositionTemplate | undefined;
  /**
   * Called after saving.
   *
   * @param title the saved title
   */
  readonly onSaved: (title: string) => void;
  /**
   * Called if the template changed meanwhile; nothing was saved.
   *
   * @param message what happened
   */
  readonly onOutdated: (message: string) => void;
  /** Called on cancel; nothing was saved. */
  readonly onCancel: () => void;
}

/**
 * The values the form starts with.
 *
 * @param stored the stored template, if any
 * @returns the values
 */
function initialValues(stored: AdminPositionTemplate | undefined): TemplateFormValues {
  return {
    insuredSum: stored?.insuredSum ?? 'deadStock',
    group: stored?.group ?? '',
    title: stored?.title ?? '',
    kind: stored?.kind ?? 'GENERAL',
    machineType: stored?.machineType ?? '',
    vehicleType: stored?.vehicleType ?? '',
    cropType: stored?.cropType ?? '',
    measureUnit: stored?.measureUnit ?? '',
  };
}

/**
 * The properties to send: only those of the kind, so that a choice of another kind made before does
 * not get the template refused.
 *
 * @param values the values
 * @returns the input
 */
function toInput(values: TemplateFormValues): PositionTemplateInput {
  /**
   * A property, if the kind has it and it is chosen.
   *
   * @param value the value
   * @param kinds the kinds that have it
   * @returns the value, or null
   */
  const only = (value: string, ...kinds: readonly PositionKind[]): string | null =>
    value !== '' && kinds.includes(values.kind) ? value : null;
  return {
    insuredSum: values.insuredSum,
    group: values.group === '' ? null : values.group,
    title: values.title.trim(),
    kind: values.kind,
    machineType: only(values.machineType, 'MACHINE'),
    vehicleType: only(values.vehicleType, 'VEHICLE'),
    cropType: only(values.cropType, 'HARVEST'),
    measureUnit: only(values.measureUnit, 'GENERAL', 'MACHINE'),
    // The choices come from the lists of the generated types; the server checks them again.
  } as PositionTemplateInput;
}

/**
 * The dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function PositionTemplateDialog(props: PositionTemplateDialogProps): React.JSX.Element {
  const { stored, onSaved, onOutdated, onCancel } = props;
  const [values, setValues] = useState(() => initialValues(stored));
  const [errors, setErrors] = useState<Readonly<Record<string, string>>>({});
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const harvest = values.kind === 'HARVEST';
  const groups = templateGroups(values.insuredSum);

  /**
   * Changes the sum: its groups differ, and only harvest values belong under 1.
   *
   * @param value the chosen sum
   */
  function setSum(value: string): void {
    const sum = GROUP_SUMS.find((field) => field === value) as
      TemplateFormValues['insuredSum'] | undefined;
    if (sum === undefined) {
      return;
    }
    setValues((current) => ({
      ...current,
      insuredSum: sum,
      group: '',
      kind:
        sum === 'harvestValue' ? 'HARVEST' : current.kind === 'HARVEST' ? 'GENERAL' : current.kind,
    }));
  }

  /** Sends the template. */
  async function save(): Promise<void> {
    setSending(true);
    setFailure(undefined);
    setErrors({});
    try {
      await savePositionTemplate(stored, toInput(values));
      onSaved(values.title.trim());
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      const message = templateProblemText(error, true);
      if (error instanceof ApiProblem && OUTDATED.includes(error.code)) {
        onOutdated(message);
        return;
      }
      setErrors(templateFieldErrors(error));
      setFailure(message);
      setSending(false);
    }
  }

  /**
   * A choice from a fixed list.
   *
   * @param key the value; also the field of its errors
   * @param label the label
   * @param choices the choices
   * @param empty label of the empty choice; without it the value is required
   * @returns the field
   */
  function choice(
    key: Exclude<keyof TemplateFormValues, 'title'>,
    label: string,
    choices: readonly Choice[],
    empty?: string,
  ): React.JSX.Element {
    return (
      <Field label={label} required={empty === undefined} error={errors[key]}>
        {(id, describedBy) => (
          <select
            id={id}
            aria-describedby={describedBy === '' ? undefined : describedBy}
            aria-invalid={errors[key] === undefined ? undefined : true}
            value={values[key]}
            onChange={(event) => {
              const { value } = event.target;
              if (key === 'insuredSum') {
                setSum(value);
              } else {
                setValues((current) => ({ ...current, [key]: value }));
              }
            }}
          >
            {(empty !== undefined || values[key] === '') && (
              <option value="">{empty ?? 'bitte wählen'}</option>
            )}
            {choices.map(({ value, label: text }) => (
              <option key={value} value={value}>
                {text}
              </option>
            ))}
          </select>
        )}
      </Field>
    );
  }

  return (
    <Modal title={stored === undefined ? 'Vorlage hinzufügen' : 'Vorlage bearbeiten'}>
      <form
        noValidate
        autoComplete="off"
        onSubmit={(event) => {
          event.preventDefault();
          void save();
        }}
      >
        {choice('insuredSum', 'Summe', SUMS)}
        {groups.length > 0 &&
          choice(
            'group',
            'Raum oder Stall',
            groups.map(([value, label]) => ({ value, label })),
            'ohne Festlegung',
          )}
        <Field
          label="Titel"
          required
          hint="Für alle Vertrauenspersonen sichtbar; keine Namen von Mitgliedern"
          error={errors.title}
        >
          {(id, describedBy) => (
            <input
              id={id}
              type="text"
              autoComplete="off"
              maxLength={MAX_TITLE}
              aria-describedby={describedBy}
              aria-invalid={errors.title === undefined ? undefined : true}
              value={values.title}
              onChange={(event) => {
                const title = event.target.value;
                setValues((current) => ({ ...current, title }));
              }}
            />
          )}
        </Field>
        {!harvest && choice('kind', 'Art', KINDS)}
        {harvest && choice('cropType', 'Fruchtart', CROPS)}
        {values.kind === 'MACHINE' &&
          choice('machineType', 'Maschinenart', MACHINE_TYPES, 'keine Angabe')}
        {values.kind === 'VEHICLE' &&
          choice('vehicleType', 'Fahrzeugart', VEHICLE_TYPES, 'keine Angabe')}
        {(values.kind === 'GENERAL' || values.kind === 'MACHINE') &&
          choice('measureUnit', 'Einheit der Menge', MEASURE_UNITS, 'keine Angabe')}
        {failure !== undefined && <p role="alert">{failure}</p>}
        <div className="dialog-actions">
          <button type="button" onClick={onCancel}>
            Abbrechen
          </button>
          <button type="submit" className="primary" disabled={sending}>
            Speichern
          </button>
        </div>
      </form>
    </Modal>
  );
}
