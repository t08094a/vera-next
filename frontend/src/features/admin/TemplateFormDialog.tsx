/**
 * Dialog with the properties of a template for positions (037 FR-001, FR-002; contracts/ui.md). The
 * administration adds and changes templates with it; those who decide on proposals accept one or
 * assign free positions to a new template (048 FR-006, FR-017).
 *
 * It offers only what fits the sum and the kind: harvest values with crop type under 1, rooms under
 * 4, stables under 2a. The server checks everything again (FR-018).
 */
import { useState, type ReactNode } from 'react';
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
import { templateFieldErrors, type PositionTemplateInput } from './positionTemplatesApi';

/** Most characters of a title, as for positions. */
const MAX_TITLE = 200;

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

/** The properties the form starts with; missing ones are empty. */
export type InitialTemplate = Partial<Omit<PositionTemplate, 'id' | 'active'>>;

/** Properties of {@link TemplateFormDialog}. */
export interface TemplateFormDialogProps {
  /** Title of the dialog. */
  readonly title: string;
  /** Text of the button that sends the form. */
  readonly submitLabel: string;
  /** The properties the form starts with, if any. */
  readonly initial: InitialTemplate | undefined;
  /** Whether the sum is given and cannot be changed. */
  readonly fixedSum?: boolean;
  /** Codes of refusals after which the form is out of date. */
  readonly outdated: readonly string[];
  /** What to say above the fields. */
  readonly children?: ReactNode;
  /**
   * Sends the properties.
   *
   * @param input the properties
   */
  readonly save: (input: PositionTemplateInput) => Promise<unknown>;
  /**
   * Describes why the server refused them.
   *
   * @param error the error
   * @returns the German message
   */
  readonly problemText: (error: unknown) => string;
  /**
   * Called after saving.
   *
   * @param title the saved title
   */
  readonly onSaved: (title: string) => void;
  /**
   * Called if the form is out of date; nothing was saved.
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
 * @param stored the given properties, if any
 * @returns the values
 */
function initialValues(stored: InitialTemplate | undefined): TemplateFormValues {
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
export function TemplateFormDialog(props: TemplateFormDialogProps): React.JSX.Element {
  const { onSaved, onOutdated, onCancel } = props;
  const [values, setValues] = useState(() => initialValues(props.initial));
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
      await props.save(toInput(values));
      onSaved(values.title.trim());
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      const message = props.problemText(error);
      if (error instanceof ApiProblem && props.outdated.includes(error.code)) {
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
    <Modal title={props.title}>
      <form
        noValidate
        autoComplete="off"
        onSubmit={(event) => {
          event.preventDefault();
          void save();
        }}
      >
        {props.children}
        {props.fixedSum === true ? (
          <p>
            Summe: <strong>{sumLabel(values.insuredSum)}</strong>
          </p>
        ) : (
          choice('insuredSum', 'Summe', SUMS)
        )}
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
            {props.submitLabel}
          </button>
        </div>
      </form>
    </Modal>
  );
}
