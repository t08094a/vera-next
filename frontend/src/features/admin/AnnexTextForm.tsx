/**
 * The form for the text of an annex (041 US1, FR-011, FR-014; contracts/ui.md). The typed text stays in
 * the memory of the page only; the server checks it.
 */
import { useEffect, useId, useRef, useState, type SyntheticEvent } from 'react';
import { DiscardQuestion } from '../../shared/UnsavedChanges';
import { useReturnFocus } from '../../shared/ui/useReturnFocus';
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
export interface AnnexTextFormProps {
  /** The annex. */
  readonly kind: AnnexKind;
  /** The text to begin with. */
  readonly text: string;
  /** Why the text was rejected. */
  readonly error: string | undefined;
  /** Whether publishing is possible: login renewed and nothing being saved. */
  readonly ready: boolean;
  /**
   * Publishes the text.
   *
   * @param text the typed text
   */
  readonly onPublish: (text: string) => Promise<void>;
  /**
   * Shows a sample with the text.
   *
   * @param text the typed text
   */
  readonly onSample: (text: string) => Promise<void>;
  /** Closes the form without publishing. */
  readonly onCancel: () => void;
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
  const form = useRef<HTMLFormElement>(null);
  const field = useRef<HTMLTextAreaElement>(null);
  const [text, setText] = useState(props.text);
  const [asking, setAsking] = useState(false);
  const [sampling, setSampling] = useState(false);
  useReturnFocus(form);

  useEffect(() => {
    field.current?.focus();
  }, []);

  /**
   * Publishes the text.
   *
   * @param event the submit event
   */
  function publish(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault();
    void onPublish(text);
  }

  /** Shows the sample, one at a time. */
  async function sample(): Promise<void> {
    if (!sampling) {
      setSampling(true);
      await onSample(text);
      setSampling(false);
    }
  }

  return (
    <>
      <form ref={form} method="post" autoComplete="off" onSubmit={publish} onReset={onCancel}>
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
        <div className="actions">
          <button type="submit" className="primary" disabled={!ready}>
            Veröffentlichen
          </button>{' '}
          {/* Not `disabled`: it would lose the focus that returns to it after the preview. */}
          <button type="button" aria-disabled={sampling} onClick={() => void sample()}>
            Probedokument ansehen
          </button>{' '}
          <button
            type="button"
            onClick={() => {
              if (text === props.text) {
                form.current?.reset();
              } else {
                setAsking(true);
              }
            }}
          >
            Abbrechen
          </button>
        </div>
      </form>
      {asking && (
        <DiscardQuestion
          onBack={() => {
            setAsking(false);
          }}
          onDiscard={() => {
            // Tells the guard of the page that these inputs are gone.
            form.current?.reset();
          }}
        />
      )}
    </>
  );
}
