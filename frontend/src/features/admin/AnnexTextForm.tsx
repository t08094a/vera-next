/**
 * The form for the text of an annex (041 US1, FR-011, FR-014; contracts/ui.md). The typed text stays in
 * the memory of the page only; the server checks it.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { AnnexFormFrame, type AnnexFormActions } from './AnnexFormFrame';
import type { AnnexKind } from './annexesApi';

/** Longest text; the server checks it. */
const MAX_LENGTH = 20_000;

/** What VERA puts above every text. */
const SUBJECT = 'Über dem Text stehen Name, Anschrift und Mandatsnummer.';

/** What VERA adds to the text, per annex. */
const ADDED: Readonly<Record<AnnexKind, string>> = {
  PRODUCT_INFORMATION: SUBJECT,
  CONSULTATION_RECORD: SUBJECT,
  RECEIPT: `${SUBJECT} Unter dem Text folgen die Liste der Unterlagen und zwei Zeilen für Unterschriften.`,
  PRIVACY_NOTICE: SUBJECT,
  SEPA_MANDATE: `${SUBJECT} Darunter stehen die Angaben zum Zahlungsempfänger, unter dem Text die Bankverbindung und die Zeile für die Unterschrift.`,
};

/** Properties of {@link AnnexTextForm}. */
export interface AnnexTextFormProps extends AnnexFormActions<string> {
  /** The annex. */
  readonly kind: AnnexKind;
  /** The text to begin with. */
  readonly text: string;
  /** Why the text was rejected. */
  readonly error: string | undefined;
}

/**
 * The form.
 *
 * @param props the properties
 * @returns the form
 */
export function AnnexTextForm(props: AnnexTextFormProps): React.JSX.Element {
  const { kind, error, ready, onPublish, onSample, onCancel } = props;
  const id = useId();
  const field = useRef<HTMLTextAreaElement>(null);
  const [text, setText] = useState(props.text);

  useEffect(() => {
    field.current?.focus();
  }, []);

  return (
    <AnnexFormFrame
      content={text}
      changed={text !== props.text}
      ready={ready}
      onPublish={onPublish}
      onSample={onSample}
      onCancel={onCancel}
    >
      <div className="field">
        <label htmlFor={id}>Text</label>
        <textarea
          ref={field}
          id={id}
          rows={16}
          autoComplete="off"
          aria-required="true"
          aria-invalid={error !== undefined}
          aria-describedby={`${id}-rules ${id}-count${error === undefined ? '' : ` ${id}-error`}`}
          value={text}
          onChange={(event) => {
            setText(event.target.value);
          }}
        />
        <p id={`${id}-rules`} className="hint">
          Leerzeile: neuer Absatz. „# “ am Zeilenanfang: Überschrift. „- “: Aufzählung. Zeile aus
          ___: Schreiblinie. {ADDED[kind]}
        </p>
        <p id={`${id}-count`} className="hint">
          {text.length.toLocaleString('de-DE')} von {MAX_LENGTH.toLocaleString('de-DE')} Zeichen
        </p>
        {error !== undefined && (
          <p id={`${id}-error`} className="field-error">
            {error}
          </p>
        )}
      </div>
    </AnnexFormFrame>
  );
}
