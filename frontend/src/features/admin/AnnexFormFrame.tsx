/**
 * Frame of the forms for an annex (041 US1, FR-011, FR-014; 043 FR-014): publishing, the sample and
 * the question before typed text is lost. The typed text stays in the memory of the page only.
 */
import { useRef, useState, type ReactNode, type SyntheticEvent } from 'react';
import { DiscardQuestion } from '../../shared/UnsavedChanges';
import { useReturnFocus } from '../../shared/ui/useReturnFocus';

/** What the page does with the content of a form. */
export interface AnnexFormActions<T> {
  /** Whether publishing is possible: login renewed and nothing being saved. */
  readonly ready: boolean;
  /**
   * Publishes the content.
   *
   * @param content the typed content
   */
  readonly onPublish: (content: T) => Promise<void>;
  /**
   * Shows a sample with the content.
   *
   * @param content the typed content
   */
  readonly onSample: (content: T) => Promise<void>;
  /** Closes the form without publishing. */
  readonly onCancel: () => void;
}

/** Properties of {@link AnnexFormFrame}. */
export interface AnnexFormFrameProps<T> extends AnnexFormActions<T> {
  /** The typed content. */
  readonly content: T;
  /** Whether something was typed that would be lost. */
  readonly changed: boolean;
  /** The fields. */
  readonly children: ReactNode;
}

/**
 * The form with its buttons.
 *
 * @param props the properties
 * @returns the form
 */
export function AnnexFormFrame<T>(props: AnnexFormFrameProps<T>): React.JSX.Element {
  const { content, changed, ready, onPublish, onSample, onCancel, children } = props;
  const form = useRef<HTMLFormElement>(null);
  const [asking, setAsking] = useState(false);
  const [sampling, setSampling] = useState(false);
  useReturnFocus(form);

  /**
   * Publishes the content.
   *
   * @param event the submit event
   */
  function publish(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault();
    void onPublish(content);
  }

  /** Shows the sample, one at a time. */
  async function sample(): Promise<void> {
    if (!sampling) {
      setSampling(true);
      await onSample(content);
      setSampling(false);
    }
  }

  return (
    <>
      <form ref={form} method="post" autoComplete="off" onSubmit={publish} onReset={onCancel}>
        {children}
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
              if (changed) {
                setAsking(true);
              } else {
                form.current?.reset();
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
