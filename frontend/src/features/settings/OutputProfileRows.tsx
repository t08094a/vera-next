/** The sequence of documents in the form for a profile (036 FR-004; contracts/ui.md „Dokumente“). */
import { useId, useRef } from 'react';
import type { ProfileErrors } from './outputProfileProblems';
import {
  DOCUMENT_NAMES,
  DOCUMENTS,
  hasSepaForm,
  SEPA_HINT,
  type OutputPart,
} from './outputProfilesApi';

/** The numbers of copies to choose from; the server checks them. */
const COPIES = [1, 2, 3, 4, 5, 6, 7, 8, 9];

/** An entry with a stable key while editing. */
export type PartRow = OutputPart & { readonly key: number };

/** Properties of {@link DocumentRows}. */
export interface DocumentRowsProps {
  /** The entries in their order. */
  readonly rows: readonly PartRow[];
  /** The messages at the fields, for example `parts[1].copies`. */
  readonly errors: ProfileErrors;
  /** Receives the changed entries. */
  readonly onChange: (rows: readonly PartRow[]) => void;
}

/**
 * The entries with their order.
 *
 * @param props the properties
 * @returns the group of fields
 */
export function DocumentRows(props: DocumentRowsProps): React.JSX.Element {
  const { rows, errors, onChange } = props;
  const addButton = useRef<HTMLButtonElement>(null);

  /**
   * Swaps an entry with the next one.
   *
   * @param index the upper one
   */
  function swap(index: number): void {
    const [upper, lower] = [rows[index], rows[index + 1]];
    if (upper !== undefined && lower !== undefined) {
      onChange([...rows.slice(0, index), lower, upper, ...rows.slice(index + 2)]);
    }
  }

  return (
    <fieldset>
      <legend>Dokumente</legend>
      {rows.map((row, index) => (
        <DocumentRow
          key={row.key}
          row={row}
          position={index + 1}
          last={index === rows.length - 1}
          error={errors[`parts[${String(index)}].document`]}
          copiesError={errors[`parts[${String(index)}].copies`]}
          onChange={(changed) => {
            onChange(rows.map((one) => (one.key === row.key ? changed : one)));
          }}
          onUp={() => {
            swap(index - 1);
          }}
          onDown={() => {
            swap(index);
          }}
          onRemove={() => {
            onChange(rows.filter(({ key }) => key !== row.key));
            // Its own button is gone; without a focus the keys would no longer reach the dialog.
            addButton.current?.focus();
          }}
        />
      ))}
      {hasSepaForm(rows) && <p className="hint">{SEPA_HINT}</p>}
      {errors.parts !== undefined && (
        <p role="alert" className="field-error">
          {errors.parts}
        </p>
      )}
      <button
        ref={addButton}
        type="button"
        onClick={() => {
          const key = Math.max(-1, ...rows.map((row) => row.key)) + 1;
          onChange([...rows, { key, document: 'CERTIFICATE', copies: 1 }]);
        }}
      >
        Dokument hinzufügen
      </button>
    </fieldset>
  );
}

/** Properties of {@link DocumentRow}. */
interface DocumentRowProps {
  /** The entry. */
  readonly row: PartRow;
  /** Its place, from 1. */
  readonly position: number;
  /** Whether it is the last one. */
  readonly last: boolean;
  /** Why the document was rejected. */
  readonly error: string | undefined;
  /** Why the number was rejected. */
  readonly copiesError: string | undefined;
  /** Receives the changed entry. */
  readonly onChange: (row: PartRow) => void;
  /** Moves it up. */
  readonly onUp: () => void;
  /** Moves it down. */
  readonly onDown: () => void;
  /** Removes it. */
  readonly onRemove: () => void;
}

/**
 * One entry.
 *
 * @param props the properties
 * @returns the fields with the buttons
 */
function DocumentRow(props: DocumentRowProps): React.JSX.Element {
  const { row, position, last, error, copiesError, onChange, onUp, onDown, onRemove } = props;
  return (
    <div className="profile-row">
      <SelectField
        label={`Dokument ${String(position)}`}
        value={row.document}
        options={DOCUMENTS.map((document) => [document, DOCUMENT_NAMES[document]])}
        error={error}
        onChange={(value) => {
          const document = DOCUMENTS.find((one) => one === value);
          if (document !== undefined) {
            onChange({ ...row, document });
          }
        }}
      />
      <SelectField
        label={`Anzahl ${String(position)}`}
        value={String(row.copies)}
        options={COPIES.map((copies) => [String(copies), String(copies)])}
        error={copiesError}
        onChange={(value) => {
          onChange({ ...row, copies: Number(value) });
        }}
      />
      <div className="actions">
        <RowButton text="Nach oben" position={position} idle={position === 1} onClick={onUp} />
        <RowButton text="Nach unten" position={position} idle={last} onClick={onDown} />
        <RowButton text="Entfernen" position={position} idle={false} onClick={onRemove} />
      </div>
    </div>
  );
}

/** Properties of {@link SelectField}. */
interface SelectFieldProps {
  /** The label. */
  readonly label: string;
  /** The chosen value. */
  readonly value: string;
  /** Values with their texts. */
  readonly options: readonly (readonly [string, string])[];
  /** Why the value was rejected. */
  readonly error: string | undefined;
  /** Receives the chosen value. */
  readonly onChange: (value: string) => void;
}

/**
 * A choice with its label and error.
 *
 * @param props the properties
 * @returns the field
 */
function SelectField(props: SelectFieldProps): React.JSX.Element {
  const { label, value, options, error, onChange } = props;
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <select
        id={id}
        value={value}
        aria-invalid={error !== undefined}
        aria-describedby={error === undefined ? undefined : `${id}-error`}
        onChange={(event) => {
          onChange(event.target.value);
        }}
      >
        {options.map(([key, text]) => (
          <option key={key} value={key}>
            {text}
          </option>
        ))}
      </select>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      )}
    </div>
  );
}

/** Properties of {@link RowButton}. */
interface RowButtonProps {
  /** The visible text. */
  readonly text: string;
  /** Place of the entry, for screen readers. */
  readonly position: number;
  /** Whether it has no effect at the moment; it keeps its focus. */
  readonly idle: boolean;
  /** Its action. */
  readonly onClick: () => void;
}

/**
 * A button of an entry.
 *
 * @param props the properties
 * @returns the button
 */
function RowButton(props: RowButtonProps): React.JSX.Element {
  const { text, position, idle, onClick } = props;
  return (
    <button
      type="button"
      aria-label={`${text}, Dokument ${String(position)}`}
      aria-disabled={idle}
      onClick={() => {
        if (!idle) {
          onClick();
        }
      }}
    >
      {text}
    </button>
  );
}
