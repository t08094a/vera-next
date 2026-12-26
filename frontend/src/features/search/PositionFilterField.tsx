/**
 * Field that narrows the list of positions below it while typing (029 contracts/ui.md: Filterfeld).
 * It never sends anything; the search for positions (026) has its own field.
 */
import { useId, useRef } from 'react';
import type { PositionFilter } from './usePositionFilter';
import './search.css';

/** Properties of {@link PositionFilterField}. */
export interface PositionFilterFieldProps {
  /** The filter of the page. */
  readonly filter: PositionFilter;
  /** Whether the page shows sums of positions, which stay those of all positions (FR-007). */
  readonly sumsNote?: boolean;
  /** A further message, for example that a saved position is hidden (FR-012). */
  readonly notice?: string | undefined;
}

/**
 * The announced result.
 *
 * @param filter the filter
 * @param sumsNote whether to mention the sums
 * @returns the text; empty without active filter
 */
function resultText(filter: PositionFilter, sumsNote: boolean): string {
  if (!filter.active) {
    return '';
  }
  const count = `${String(filter.count)} von ${String(filter.total)} Positionen`;
  if (filter.count === 0) {
    return `Keine Position passt zum Filter (${count}).`;
  }
  return sumsNote ? `${count}. Die Summen gelten für alle Positionen.` : count;
}

/**
 * The field with count and reset.
 *
 * @param props the properties
 * @returns the field
 */
export function PositionFilterField(props: PositionFilterFieldProps): React.JSX.Element {
  const { filter, sumsNote = false, notice } = props;
  const id = useId();
  const field = useRef<HTMLInputElement>(null);
  const { problem } = filter;
  const result = resultText(filter, sumsNote);
  return (
    <div className="position-filter filter-only">
      <label htmlFor={`${id}-text`}>Positionsliste filtern</label>{' '}
      <input
        ref={field}
        id={`${id}-text`}
        type="text"
        value={filter.text}
        autoComplete="off"
        spellCheck={false}
        aria-invalid={problem !== undefined}
        aria-describedby={problem === undefined ? `${id}-hint` : `${id}-problem ${id}-hint`}
        onChange={(event) => {
          filter.setText(event.target.value);
        }}
      />{' '}
      {filter.text !== '' && (
        <button
          type="button"
          onClick={() => {
            filter.reset();
            field.current?.focus();
          }}
        >
          Filter zurücksetzen
        </button>
      )}
      {problem !== undefined && (
        <p id={`${id}-problem`} role="alert">
          {problem}
        </p>
      )}
      <p id={`${id}-hint`} className="hint">
        Zeigt beim Tippen nur passende Positionen dieser Liste, zum Beispiel nach Kennzeichen,
        Hersteller oder Bezeichnung.
      </p>
      <div role="status">
        {result !== '' && <p>{result}</p>}
        {notice !== undefined && <p>{notice}</p>}
      </div>
    </div>
  );
}
