/**
 * Choice of one own mandate by number or name for a question (050 US3, FR-005; contracts/ui.md). The
 * term goes in the body of the request, never in an address, and nothing is kept in the browser.
 */
import { useCallback, useId, useState, type Ref } from 'react';
import { LoadState } from '../../shared/ui/LoadState';
import { useLoaded } from '../../shared/ui/useLoaded';
import { listMandates, listProblem, type MandatePage } from '../mandates/mandateListApi';
import { filterProblem } from '../search/filterTerm';

/** Properties of {@link MandatePicker}. */
export interface MandatePickerProps {
  /** The choice, to lead back to it. */
  readonly ref?: Ref<HTMLSelectElement>;
  /** ID of the chosen mandate, or empty. */
  readonly value: string;
  /** Why the choice was refused. */
  readonly error: string | undefined;
  /** Takes over the choice; empty after a new search. */
  readonly onChoose: (mandateId: string) => void;
}

/**
 * Lists own mandates of every status by number.
 *
 * @param query the term, or empty for all
 * @returns the first page
 */
function findMandates(query: string): Promise<MandatePage> {
  return listMandates(
    { query, status: 'ALL', sort: 'MANDATE_NUMBER', direction: 'ASC', page: 0 },
    new AbortController().signal,
  );
}

/**
 * Search and choice.
 *
 * @param props the properties
 * @returns both fields
 */
export function MandatePicker(props: MandatePickerProps): React.JSX.Element {
  const [query, setQuery] = useState('');
  const load = useCallback(() => findMandates(query), [query]);
  const loaded = useLoaded(load, listProblem);
  return (
    <div aria-busy={loaded.busy}>
      <SearchField
        onSearch={(term) => {
          props.onChoose('');
          setQuery(term);
        }}
      />
      <LoadState loaded={loaded} progress="Mandate werden geladen …" />
      {loaded.value !== undefined && <MandateSelect {...props} mandates={loaded.value} />}
    </div>
  );
}

/**
 * The field for the term; the Enter key searches instead of sending the form around it.
 *
 * @param props the properties
 * @param props.onSearch searches for a valid term
 * @returns field and button
 */
function SearchField(props: { readonly onSearch: (term: string) => void }): React.JSX.Element {
  const id = useId();
  const [text, setText] = useState('');
  const [problem, setProblem] = useState<string | undefined>(undefined);

  /** Checks the term and searches. */
  function search(): void {
    const term = text.trim();
    const found = filterProblem(term);
    setProblem(found);
    if (found === undefined) {
      props.onSearch(term);
    }
  }

  return (
    <div className="field">
      <label htmlFor={id}>Nummer oder Name</label>
      <input
        id={id}
        type="text"
        autoComplete="off"
        spellCheck={false}
        value={text}
        aria-invalid={problem === undefined ? undefined : true}
        aria-describedby={problem === undefined ? undefined : `${id}-error`}
        onChange={(event) => {
          setText(event.target.value);
        }}
        onKeyDown={(event) => {
          if (event.key === 'Enter') {
            event.preventDefault();
            search();
          }
        }}
      />{' '}
      <button type="button" onClick={search}>
        Suchen
      </button>
      {problem !== undefined && (
        <p id={`${id}-error`} className="field-error" role="alert">
          {problem}
        </p>
      )}
    </div>
  );
}

/**
 * The choice among the found mandates.
 *
 * @param props the properties of the picker with the found mandates
 * @returns the choice, or a message without a mandate
 */
function MandateSelect(
  props: MandatePickerProps & { readonly mandates: MandatePage },
): React.JSX.Element {
  const { ref, value, error, onChoose, mandates } = props;
  const { items, totalItems } = mandates;
  const id = useId();
  if (items.length === 0) {
    return <p role={error === undefined ? undefined : 'alert'}>Kein Mandat gefunden.</p>;
  }
  return (
    <div className="field">
      <label htmlFor={id}>Mandat</label>
      <select
        ref={ref}
        id={id}
        value={value}
        aria-invalid={error === undefined ? undefined : true}
        aria-describedby={error === undefined ? undefined : `${id}-error`}
        onChange={(event) => {
          onChoose(event.target.value);
        }}
      >
        <option value="">Bitte wählen</option>
        {items.map((mandate) => (
          <option key={mandate.id} value={mandate.id}>
            {mandate.mandateNumber}, {mandate.policyholderName}
          </option>
        ))}
      </select>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error" role="alert">
          {error}
        </p>
      )}
      {totalItems > items.length && (
        <p className="hint">
          Es werden {items.length} von {totalItems.toLocaleString('de-DE')} Mandaten gezeigt. Bitte
          grenzen Sie die Suche ein.
        </p>
      )}
    </div>
  );
}
