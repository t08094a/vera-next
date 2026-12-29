/**
 * Choice of a valid template of one sum with search, to merge a proposal or to assign free positions
 * (048 FR-007, FR-017; contracts/ui.md). The search works in the browser only.
 */
import { useEffect, useId, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import {
  areaLabel,
  propertiesText,
  searchTemplates,
  type PositionTemplate,
} from '../mandates/positionTemplates';
import { listAssignableTemplates } from './proposalsApi';

/** Most hits shown at once. */
const MAX_HITS = 20;

/** Most characters of the term, as for titles. */
const MAX_TERM = 200;

/** Properties of {@link TemplateChoice}. */
export interface TemplateChoiceProps {
  /** The sum the template must belong to. */
  readonly insuredSum: PositionTemplate['insuredSum'];
  /** ID of the chosen template, if any. */
  readonly chosen: string | undefined;
  /** What the search starts with, for example the title of the proposal. */
  readonly term: string;
  /**
   * Called with the chosen template; undefined if the choice is no longer shown.
   *
   * @param template the template
   */
  readonly onChoose: (template: PositionTemplate | undefined) => void;
}

/**
 * The templates of the sum. A search without hits for the given title shows all, so that nobody has
 * to empty the field first.
 *
 * @param props the properties
 * @returns the search and the choice
 */
export function TemplateChoice(props: TemplateChoiceProps): React.JSX.Element {
  const { insuredSum, chosen, term, onChoose } = props;
  const id = useId();
  const [templates, setTemplates] = useState<readonly PositionTemplate[] | 'failed' | undefined>();
  const [text, setText] = useState('');

  useEffect(() => {
    let current = true;
    listAssignableTemplates().then(
      (loaded) => {
        if (current) {
          const own = loaded.filter((template) => template.insuredSum === insuredSum);
          setTemplates(own);
          setText(searchTemplates(own, term, '').length === 0 ? '' : term);
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setTemplates('failed');
        }
      },
    );
    return () => {
      current = false;
    };
  }, [insuredSum, term]);

  if (templates === undefined) {
    return <p role="status">Vorlagen werden geladen …</p>;
  }
  if (templates === 'failed') {
    return (
      <p role="alert">
        Die Vorlagen konnten nicht geladen werden. Bitte schließen Sie den Dialog und versuchen Sie
        es erneut.
      </p>
    );
  }
  if (templates.length === 0) {
    return <p>Zu dieser Summe gibt es noch keine Vorlage.</p>;
  }
  const hits = searchTemplates(templates, text, '');
  const further = hits.length - MAX_HITS;
  return (
    <>
      <div className="field">
        <label htmlFor={id}>Vorlage suchen</label>
        <input
          id={id}
          type="text"
          autoComplete="off"
          spellCheck={false}
          maxLength={MAX_TERM}
          value={text}
          onKeyDown={(event) => {
            // The hits are already there; the key would send the form around the field.
            if (event.key === 'Enter') {
              event.preventDefault();
            }
          }}
          onChange={(event) => {
            setText(event.target.value);
            onChoose(undefined);
          }}
        />
      </div>
      <p role="status">
        {hits.length === 0
          ? 'Keine passende Vorlage.'
          : hits.length === 1
            ? '1 Vorlage'
            : `${hits.length.toLocaleString('de-DE')} Vorlagen`}
      </p>
      {hits.length > 0 && (
        <fieldset>
          <legend>Vorlage</legend>
          {hits.slice(0, MAX_HITS).map((template) => (
            <label key={template.id}>
              <input
                type="radio"
                name={`${id}-template`}
                checked={template.id === chosen}
                onChange={() => {
                  onChoose(template);
                }}
              />
              {[template.title, areaLabel(template), propertiesText(template)]
                .filter((part) => part !== '')
                .join(', ')}
            </label>
          ))}
        </fieldset>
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
