/**
 * Filter of the mandate list (028 contracts/ui.md: Filter): a field that takes effect while typing
 * and the choice of the status. It looks and works like the filter of the positions (029).
 */
import { useEffect, useId, useRef, useState } from 'react';
import { FILTER_DELAY_MS, filterProblem } from '../search/filterTerm';
import '../search/search.css';
import type { ListedStatus } from './mandateListApi';
import { useMandateListSelection } from './MandateListContext';

/** The choices of the status in their order. */
const STATUSES: readonly { readonly value: ListedStatus; readonly label: string }[] = [
  { value: 'RUNNING', label: 'Laufende' },
  { value: 'TERMINATED', label: 'Nur gekündigte' },
  { value: 'ARCHIVED', label: 'Archivierte' },
  { value: 'ALL', label: 'Alle' },
];

/**
 * Lets the typed text take effect after a short pause; a term that cannot filter lists all.
 *
 * @returns why the text does not filter, or undefined
 */
function useTypedTerm(): string | undefined {
  const { choice, select } = useMandateListSelection();
  const { text } = choice;
  const { query } = choice.request;
  const [settled, setSettled] = useState(text);
  useEffect(() => {
    const timer = setTimeout(() => {
      setSettled(text);
      const term = text.trim();
      const next = filterProblem(term) === undefined ? term : '';
      if (next !== query) {
        select({ query: next });
      }
    }, FILTER_DELAY_MS);
    return () => {
      clearTimeout(timer);
    };
  }, [text, query, select]);
  // An emptied field has no problem, also before the pause is over.
  return text === '' ? undefined : filterProblem(settled.trim());
}

/**
 * The choice of the status.
 *
 * @param props the properties
 * @param props.id the ID of the element
 * @returns the label and the choice
 */
function StatusSelect({ id }: { readonly id: string }): React.JSX.Element {
  const { choice, select } = useMandateListSelection();
  return (
    <div className="field">
      <label htmlFor={id}>Status</label>
      <select
        id={id}
        value={choice.request.status}
        onChange={(event) => {
          select({ status: event.target.value as ListedStatus });
        }}
      >
        {STATUSES.map(({ value, label }) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
    </div>
  );
}

/**
 * Field, status and reset.
 *
 * @returns the filter
 */
export function MandateListFilter(): React.JSX.Element {
  const { choice, setText, reset } = useMandateListSelection();
  const id = useId();
  const field = useRef<HTMLInputElement>(null);
  const problem = useTypedTerm();
  const changed = choice.text !== '' || choice.request.status !== 'RUNNING';
  return (
    <div className="mandate-filter filter-only">
      <div className="field">
        <label htmlFor={`${id}-text`}>Mandate filtern</label>
        <input
          ref={field}
          id={`${id}-text`}
          type="text"
          value={choice.text}
          autoComplete="off"
          spellCheck={false}
          aria-invalid={problem !== undefined}
          aria-describedby={problem === undefined ? `${id}-hint` : `${id}-problem ${id}-hint`}
          onChange={(event) => {
            setText(event.target.value);
          }}
        />
        {problem !== undefined && (
          <p id={`${id}-problem`} role="alert">
            {problem}
          </p>
        )}
        <p id={`${id}-hint`} className="hint">
          Mandatsnummer, Name, Firma, PLZ oder Ort
        </p>
      </div>
      <StatusSelect id={`${id}-status`} />
      {changed && (
        <button
          type="button"
          onClick={() => {
            reset();
            field.current?.focus();
          }}
        >
          Filter zurücksetzen
        </button>
      )}
    </div>
  );
}
