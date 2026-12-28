/**
 * Area „Aus der Auswahlliste“ of the position form (037 US1, FR-005 to FR-010; contracts/ui.md).
 *
 * A new position offers search and area; the hits are buttons, so keyboard and screen readers need
 * nothing special (FR-008). A stored position only names its template, because its origin never
 * changes (FR-009). Titles are shown as text only.
 */
import { useId, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { NO_FILTER, TemplateFilter } from './TemplateFilter';
import {
  areaLabel,
  searchTemplates,
  templateAreas,
  type PositionTemplate,
} from './positionTemplates';
import type { Catalog } from './usePositionTemplates';

/** Most hits shown at once. */
const MAX_HITS = 20;

/** Properties of {@link PositionTemplatePicker}. */
export interface PositionTemplatePickerProps {
  /** The catalog. */
  readonly catalog: Catalog;
  /** The chosen template, if any. */
  readonly chosen: PositionTemplate | undefined;
  /** Its ID, known without the catalog from a continued draft (025); empty without one. */
  readonly templateId: string;
  /** What to say about the room or stable of the chosen template. */
  readonly hint: string | undefined;
  /** Why the server refused the template. */
  readonly error: string | undefined;
  /**
   * Called with a chosen template, or with undefined for a position without template.
   *
   * @param template the template
   */
  readonly onChoose: (template: PositionTemplate | undefined) => void;
}

/**
 * The choice of a template for a new position; nothing with an empty catalog (FR-007).
 *
 * @param props the properties
 * @returns the area
 */
export function PositionTemplatePicker(
  props: PositionTemplatePickerProps,
): React.JSX.Element | null {
  const { catalog, chosen, templateId, hint, error, onChoose } = props;
  const searchField = useRef<HTMLInputElement>(null);
  const [searching, setSearching] = useState(false);
  if (catalog === undefined) {
    return <p role="status">Auswahlliste wird geladen …</p>;
  }
  if (catalog === 'failed') {
    return (
      <>
        <p role="status" className="notice">
          Die Auswahlliste konnte nicht geladen werden. Sie können die Position frei eintragen.
        </p>
        {templateId !== '' && <PositionOrigin catalog={catalog} templateId={templateId} />}
      </>
    );
  }
  const offered = catalog.filter((template) => template.active);
  if (offered.length === 0 && chosen === undefined) {
    return null;
  }

  /**
   * Shows the search and puts the focus there, because the pressed button may be gone.
   *
   * @param change what else changes
   */
  function search(change?: () => void): void {
    flushSync(() => {
      setSearching(true);
      change?.();
    });
    searchField.current?.focus();
  }

  return (
    <fieldset>
      <legend>Aus der Auswahlliste</legend>
      {chosen !== undefined && (
        <>
          <p>
            Vorlage: <strong>{chosen.title}</strong>
          </p>
          <div className="actions">
            {!searching && (
              <button
                type="button"
                onClick={() => {
                  search();
                }}
              >
                Andere Vorlage
              </button>
            )}
            <button
              type="button"
              onClick={() => {
                search(() => {
                  onChoose(undefined);
                });
              }}
            >
              Ohne Vorlage
            </button>
          </div>
        </>
      )}
      {hint !== undefined && (
        <p role="status" className="notice">
          {hint}
        </p>
      )}
      {error !== undefined && (
        <p role="alert" className="field-error">
          {error}
        </p>
      )}
      {(chosen === undefined || searching) && (
        <TemplateSearch
          templates={offered}
          searchField={searchField}
          onChoose={(template) => {
            setSearching(false);
            onChoose(template);
          }}
        />
      )}
    </fieldset>
  );
}

/** Properties of {@link TemplateSearch}. */
interface TemplateSearchProps {
  /** The templates on offer. */
  readonly templates: readonly PositionTemplate[];
  /** The search field, for the focus. */
  readonly searchField: React.RefObject<HTMLInputElement | null>;
  /**
   * Called with the chosen template.
   *
   * @param template the template
   */
  readonly onChoose: (template: PositionTemplate) => void;
}

/**
 * The announced number of hits.
 *
 * @param count the number
 * @returns the text
 */
function countText(count: number): string {
  if (count === 0) {
    return 'Keine passende Vorlage. Sie können die Position unten frei eintragen.';
  }
  return count === 1 ? '1 Vorlage gefunden.' : `${String(count)} Vorlagen gefunden.`;
}

/**
 * Search, area and hits. Without term and area there are no hits, so the form stays short.
 *
 * @param props the properties
 * @returns the search
 */
function TemplateSearch(props: TemplateSearchProps): React.JSX.Element {
  const { templates, searchField, onChoose } = props;
  const [filter, setFilter] = useState(NO_FILTER);
  const countId = useId();
  const active = filter.text.trim() !== '' || filter.area !== '';
  const hits = active ? searchTemplates(templates, filter.text, filter.area) : [];
  const further = hits.length - MAX_HITS;
  return (
    <>
      <TemplateFilter
        filter={filter}
        areas={templateAreas(templates)}
        searchField={searchField}
        onChange={setFilter}
      />
      <p role="status" id={countId}>
        {active ? countText(hits.length) : ''}
      </p>
      {hits.length > 0 && (
        <ul className="template-hits" aria-labelledby={countId}>
          {hits.slice(0, MAX_HITS).map((template) => (
            <li key={template.id}>
              <button
                type="button"
                onClick={() => {
                  onChoose(template);
                }}
              >
                {template.title}
                <br />
                <span className="hint">{areaLabel(template)}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
      {further > 0 && (
        <p>
          {further === 1 ? 'Eine weitere Vorlage.' : `Weitere ${String(further)} Vorlagen.`} Bitte
          genauer suchen.
        </p>
      )}
    </>
  );
}

/** Properties of {@link PositionOrigin}. */
export interface PositionOriginProps {
  /** The catalog. */
  readonly catalog: Catalog;
  /** The template of the position. */
  readonly templateId: string;
}

/**
 * The origin of a stored position with the title its template has today (FR-010).
 *
 * @param props the properties
 * @returns the text; nothing while the catalog is loading
 */
export function PositionOrigin(props: PositionOriginProps): React.JSX.Element | null {
  const { catalog, templateId } = props;
  if (catalog === undefined) {
    return null;
  }
  const template =
    catalog === 'failed' ? undefined : catalog.find((entry) => entry.id === templateId);
  if (template === undefined) {
    return (
      <p className="hint">
        Aus einer Vorlage der Auswahlliste. Ihr Titel konnte nicht geladen werden.
      </p>
    );
  }
  return (
    <p>
      {`Aus der Vorlage „${template.title}“${template.active ? '' : ' (nicht mehr in der Liste)'}`}
    </p>
  );
}
