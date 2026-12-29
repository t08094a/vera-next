/**
 * The form for the product information sheet in the EU layout (043 US1, FR-010 to FR-013;
 * contracts/ui.md): five fields of the head and nine sections. The server checks them.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { AnnexFormFrame, type AnnexFormActions } from './AnnexFormFrame';
import {
  HEAD_FIELDS,
  SECTION_FIELDS,
  SHEET_FIELDS,
  type ProductSheet,
  type SheetField,
  type SheetKey,
} from './productSheet';

/** Properties of {@link ProductSheetForm}. */
export interface ProductSheetFormProps extends AnnexFormActions<ProductSheet> {
  /** The texts to begin with. */
  readonly sheet: ProductSheet;
  /** Why the sheet was rejected: `sheet` for all of it, `sheet.<field>` for a field. */
  readonly errors: Readonly<Record<string, string>>;
}

/** An element in which a text is typed. */
type TextElement = HTMLInputElement | HTMLTextAreaElement;

/**
 * The form.
 *
 * @param props the properties
 * @returns the form
 */
export function ProductSheetForm(props: ProductSheetFormProps): React.JSX.Element {
  const { errors, ready, onPublish, onSample, onCancel } = props;
  const [sheet, setSheet] = useState(props.sheet);
  const elements = useRef(new Map<SheetKey, TextElement>());

  useEffect(() => {
    elements.current.get('company')?.focus();
  }, []);

  useEffect(() => {
    const wrong = SHEET_FIELDS.find(({ key }) => errors[`sheet.${key}`] !== undefined);
    if (wrong !== undefined) {
      elements.current.get(wrong.key)?.focus();
    }
  }, [errors]);

  /**
   * Shows fields of the sheet.
   *
   * @param fields the fields
   * @returns the fields with their texts
   */
  function inputs(fields: readonly SheetField[]): React.JSX.Element[] {
    return fields.map((field) => (
      <SheetInput
        key={field.key}
        field={field}
        text={sheet[field.key]}
        error={errors[`sheet.${field.key}`]}
        onText={(text) => {
          setSheet((before) => ({ ...before, [field.key]: text }));
        }}
        onElement={(element) => {
          if (element === null) {
            elements.current.delete(field.key);
          } else {
            elements.current.set(field.key, element);
          }
        }}
      />
    ));
  }

  return (
    <AnnexFormFrame
      content={sheet}
      changed={SHEET_FIELDS.some(({ key }) => sheet[key] !== props.sheet[key])}
      ready={ready}
      onPublish={onPublish}
      onSample={onSample}
      onCancel={onCancel}
    >
      <p>
        VERA druckt das Blatt im Layout der Verordnung (EU) 2017/1469: Titel, Überschriften und
        Bildzeichen stehen fest. Zwei Seiten sind die Regel, mehr als drei nicht erlaubt. Bitte in
        einfacher Sprache schreiben.
      </p>
      <fieldset>
        <legend>Kopf</legend>
        <p className="hint">Die Zulassungsnummer kommt aus „Verwaltung“ → „Organisation“.</p>
        {inputs(HEAD_FIELDS)}
      </fieldset>
      <fieldset>
        <legend>Abschnitte</legend>
        <p className="hint">
          In den neun Abschnitten gilt: Leerzeile: neuer Absatz. „# “ am Zeilenanfang:
          Zwischenüberschrift. „- “: Punkt mit dem Zeichen des Abschnitts. „+ “: wählbare
          Zusatzleistung, ohne Zeichen.
        </p>
        {inputs(SECTION_FIELDS)}
      </fieldset>
      {errors.sheet !== undefined && <p className="field-error">{errors.sheet}</p>}
    </AnnexFormFrame>
  );
}

/** Properties of {@link SheetInput}. */
interface SheetInputProps {
  /** The field. */
  readonly field: SheetField;
  /** The typed text. */
  readonly text: string;
  /** Why the text was rejected. */
  readonly error: string | undefined;
  /**
   * Takes the typed text.
   *
   * @param text the text
   */
  readonly onText: (text: string) => void;
  /**
   * Takes the element for the focus.
   *
   * @param element the element, `null` once it is gone
   */
  readonly onElement: (element: TextElement | null) => void;
}

/**
 * One field with its hint, the number of its characters and its error.
 *
 * @param props the properties
 * @returns the field
 */
function SheetInput(props: SheetInputProps): React.JSX.Element {
  const { field, text, error, onText, onElement } = props;
  const id = useId();
  const shared = {
    id,
    ref: onElement,
    autoComplete: 'off',
    'aria-required': true,
    'aria-invalid': error !== undefined,
    'aria-describedby': `${id}-hint ${id}-count${error === undefined ? '' : ` ${id}-error`}`,
    value: text,
    /** @inheritdoc */
    onChange: (event: React.ChangeEvent<TextElement>): void => {
      onText(event.target.value);
    },
  };
  return (
    <div className="field">
      <label htmlFor={id}>{field.label}</label>
      {field.rows === 1 ? (
        <input type="text" {...shared} />
      ) : (
        <textarea rows={field.rows} {...shared} />
      )}
      <p id={`${id}-hint`} className="hint">
        {field.hint}
      </p>
      <p id={`${id}-count`} className="hint">
        {text.length.toLocaleString('de-DE')} von {field.maxLength.toLocaleString('de-DE')} Zeichen
      </p>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      )}
    </div>
  );
}
