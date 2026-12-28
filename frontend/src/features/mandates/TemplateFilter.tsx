/**
 * Search and area that narrow a list of templates, in the position form and in the administration
 * (037 FR-005, contracts/ui.md). Both work in the browser only.
 */
import type { RefObject } from 'react';
import { Field } from './MandateForm';
import type { TemplateArea } from './positionTemplates';

/** What a list of templates is narrowed to. */
export interface TemplateFilterValue {
  /** The term as entered. */
  readonly text: string;
  /** The key of the area; empty for all. */
  readonly area: string;
}

/** The filter that shows everything. */
export const NO_FILTER: TemplateFilterValue = { text: '', area: '' };

/** Most characters of the term; longer ones find nothing, because titles are not longer. */
const MAX_TERM = 200;

/** Properties of {@link TemplateFilter}. */
export interface TemplateFilterProps {
  /** The current filter. */
  readonly filter: TemplateFilterValue;
  /** The areas to choose from. */
  readonly areas: readonly TemplateArea[];
  /** The search field, for the focus. */
  readonly searchField?: RefObject<HTMLInputElement | null>;
  /**
   * Called with every change.
   *
   * @param filter the new filter
   */
  readonly onChange: (filter: TemplateFilterValue) => void;
}

/**
 * The two fields.
 *
 * @param props the properties
 * @returns the fields
 */
export function TemplateFilter(props: TemplateFilterProps): React.JSX.Element {
  const { filter, areas, searchField, onChange } = props;
  return (
    <>
      <Field label="Vorlage suchen">
        {(id) => (
          <input
            ref={searchField}
            id={id}
            type="text"
            autoComplete="off"
            spellCheck={false}
            maxLength={MAX_TERM}
            value={filter.text}
            onKeyDown={(event) => {
              // The hits are already there; the key would send the form around the field.
              if (event.key === 'Enter') {
                event.preventDefault();
              }
            }}
            onChange={(event) => {
              onChange({ ...filter, text: event.target.value });
            }}
          />
        )}
      </Field>
      <Field label="Bereich">
        {(id) => (
          <select
            id={id}
            value={filter.area}
            onChange={(event) => {
              onChange({ ...filter, area: event.target.value });
            }}
          >
            <option value="">Alle Bereiche</option>
            {areas.map((area) =>
              area.groups.length === 0 ? (
                <option key={area.key} value={area.key}>
                  {area.label}
                </option>
              ) : (
                <optgroup key={area.key} label={area.label}>
                  <option value={area.key}>Alles unter {area.label}</option>
                  {area.groups.map((group) => (
                    <option key={group.key} value={group.key}>
                      {group.label}
                    </option>
                  ))}
                </optgroup>
              ),
            )}
          </select>
        )}
      </Field>
    </>
  );
}
