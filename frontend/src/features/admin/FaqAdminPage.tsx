/**
 * Page "Häufige Fragen" of the administration (038 US2, FR-005 to FR-011; contracts/ui.md).
 *
 * Administrators maintain the questions and answers all trusted persons read. The whole list is
 * saved at once with a renewed login; the server checks it and keeps the history on the page
 * "Organisation". There are no drafts: nothing typed here stays in the browser (plan T-F6).
 */
import { useEffect, useRef, useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { formatDateTime } from '../../shared/format/date';
import { ResultMessage } from '../../shared/ui/ResultMessage';
import { reportFormChange } from '../../shared/UnsavedChanges';
import { Renewal } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import { changeFaq, getAdminFaq, type AdminFaq } from './organisationApi';
import { RuleField } from './RuleField';
import { useRuleSetting } from './useRuleSetting';

/** The texts of an entry. */
type Texts = AdminFaq['entries'][number];

/** An entry in the form. */
interface EntryValues extends Texts {
  /** Identifies the entry while its position changes. */
  readonly key: number;
  /** Whether the entry is unfolded. */
  readonly open: boolean;
}

/** Most entries (038 FR-006); the server checks it too. */
const MAX_ENTRIES = 50;

/** ID of the button that adds an entry, for the focus after a removal. */
const ADD_BUTTON = 'faq-add';

/** Messages of the field errors by code. */
const CODE_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  TOO_SHORT: 'Der Text ist zu kurz.',
  TOO_LONG: 'Der Text ist zu lang.',
  INVALID_CHARACTERS:
    'Der Text enthält unsichtbare Zeichen, zum Beispiel Tabulatoren. Bitte neu eintippen.',
  DUPLICATE: 'Diese Frage gibt es in diesem Thema schon.',
  TOO_MANY: 'Es sind höchstens 50 Fragen möglich.',
  TOTAL_TOO_LONG: 'Alle Texte zusammen dürfen höchstens 20.000 Zeichen haben.',
};

/** Messages of this page that replace the general ones. */
const PROBLEM_MESSAGES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die markierten Angaben prüfen.',
  STALE_VERSION:
    'Die Fragen wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** Fields of an entry with label, hint and kind. */
const FIELDS = [
  { name: 'topic', label: 'Thema', hint: '2 bis 60 Zeichen', type: 'text' },
  { name: 'question', label: 'Frage', hint: '3 bis 200 Zeichen', type: 'text' },
  { name: 'answer', label: 'Antwort', hint: '3 bis 3.000 Zeichen', type: 'lines' },
] as const;

/**
 * ID of the element with an entry.
 *
 * @param key the key of the entry
 * @returns the ID
 */
function elementId(key: number): string {
  return `faq-${String(key)}`;
}

/**
 * The page.
 *
 * @returns the page
 */
export function FaqAdminPage(): React.JSX.Element {
  const [entries, setEntries] = useState<readonly EntryValues[]>([]);
  const nextKey = useRef(0);
  const focusNext = useRef<string | undefined>(undefined);
  const setting = useRuleSetting<AdminFaq>({
    load: getAdminFaq,
    /**
     * Puts the entries into the form, all folded.
     *
     * @param faq the questions
     */
    onRules: (faq) => {
      setEntries(faq.entries.map((texts) => ({ ...texts, key: nextKey.current++, open: false })));
    },
    codeMessages: CODE_MESSAGES,
    problemMessages: PROBLEM_MESSAGES,
  });
  const { loaded, fieldErrors } = setting;

  // Adding, moving and removing change where the focused element is, or whether it exists.
  useEffect(() => {
    if (focusNext.current !== undefined) {
      document.querySelector<HTMLElement>(focusNext.current)?.focus();
      focusNext.current = undefined;
    }
  }, [entries]);

  /**
   * Changes an entry.
   *
   * @param key the entry
   * @param values the changed values
   */
  function change(key: number, values: Partial<EntryValues>): void {
    setEntries((current) =>
      current.map((entry) => (entry.key === key ? { ...entry, ...values } : entry)),
    );
  }

  /** Adds an empty, unfolded entry at the end and moves the focus into it. */
  function add(): void {
    const key = nextKey.current++;
    focusNext.current = `#${elementId(key)} input`;
    setEntries((current) => [...current, { topic: '', question: '', answer: '', key, open: true }]);
  }

  /**
   * Swaps an entry with its neighbour; the focus stays with the moved entry.
   *
   * @param index the entry
   * @param target the position of the neighbour
   */
  function move(index: number, target: number): void {
    const moved = entries[index];
    const neighbour = entries[target];
    if (moved === undefined || neighbour === undefined) {
      return;
    }
    focusNext.current = `#${elementId(moved.key)} summary`;
    setEntries(
      entries.map((entry, at) => (at === index ? neighbour : at === target ? moved : entry)),
    );
  }

  /**
   * Removes an entry; it is gone for good only after saving.
   *
   * @param key the entry
   */
  function remove(key: number): void {
    focusNext.current = `#${ADD_BUTTON}`;
    setEntries((current) => current.filter((entry) => entry.key !== key));
  }

  /**
   * Saves the list.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined) {
      return;
    }
    await setting.save(
      () =>
        changeFaq({
          version: loaded.version,
          entries: entries.map(({ topic, question, answer }) => ({ topic, question, answer })),
        }),
      'Die häufigen Fragen wurden gespeichert. Vertrauenspersonen sehen sie ab sofort.',
    );
  }

  return (
    <AdminPage>
      <h1>Häufige Fragen</h1>
      <p>
        Diese Fragen und Antworten sehen alle Vertrauenspersonen im Hauptmenü unter „Häufige
        Fragen“. Tragen Sie deshalb keine Namen und keine Angaben aus Mandaten ein.
      </p>
      <p>
        Fragen mit gleich geschriebenem Thema stehen zusammen. Antworten sind reiner Text; Absätze
        entstehen durch Leerzeilen.
      </p>
      {loaded?.lastChangedAt !== undefined && (
        <p>
          Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von {loaded.lastChangedBy}.
          Frühere Stände stehen im Änderungsverlauf der Seite{' '}
          <Link to="/verwaltung/organisation">Organisation</Link>.
        </p>
      )}
      {loaded !== undefined && loaded.lastChangedAt === undefined && (
        <p className="hint">Es gelten die mitgelieferten Fragen. Sie wurden noch nicht geändert.</p>
      )}
      <ResultMessage result={setting.message} />
      <Renewal
        {...setting.renewal}
        purpose="Vor dem Speichern der Fragen bitte erneut mit Passwort und Passkey anmelden."
      />
      {loaded !== undefined && (
        <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
          {entries.map((entry, index) => (
            <EntryFields
              key={entry.key}
              entry={entry}
              index={index}
              last={index === entries.length - 1}
              errors={fieldErrors}
              onChange={(values) => {
                change(entry.key, values);
              }}
              onMove={(target) => {
                move(index, target);
              }}
              onRemove={() => {
                remove(entry.key);
              }}
            />
          ))}
          {entries.length === 0 && <p>Es sind keine Fragen eingetragen.</p>}
          {fieldErrors.entries !== undefined && (
            <p className="field-error">{fieldErrors.entries}</p>
          )}
          <div className="actions">
            <button
              id={ADD_BUTTON}
              type="button"
              disabled={entries.length >= MAX_ENTRIES}
              onClick={(event) => {
                reportFormChange(event.currentTarget);
                add();
              }}
            >
              Frage hinzufügen
            </button>
          </div>
          <div className="actions">
            <button type="submit" className="primary" disabled={!setting.ready}>
              Fragen speichern
            </button>
          </div>
        </form>
      )}
    </AdminPage>
  );
}

/** Properties of {@link EntryFields}. */
interface EntryFieldsProps {
  /** The entry. */
  readonly entry: EntryValues;
  /** Its position in the list, from 0. */
  readonly index: number;
  /** Whether it is the last one. */
  readonly last: boolean;
  /** Message per field path of the whole list. */
  readonly errors: Readonly<Record<string, string>>;
  /**
   * Called for changed values.
   *
   * @param values the changed values
   */
  readonly onChange: (values: Partial<EntryValues>) => void;
  /**
   * Called to move the entry.
   *
   * @param target the new position
   */
  readonly onMove: (target: number) => void;
  /** Called to remove the entry. */
  readonly onRemove: () => void;
}

/**
 * One entry, folded to its topic and question. An entry with an error is unfolded.
 *
 * @param props the properties
 * @returns the entry
 */
function EntryFields(props: EntryFieldsProps): React.JSX.Element {
  const { entry, index, last, errors, onChange, onMove, onRemove } = props;
  const path = `entries[${String(index)}]`;
  const name = `Frage ${String(index + 1)}`;
  const faulty = FIELDS.some((field) => errors[`${path}.${field.name}`] !== undefined);
  return (
    <details
      id={elementId(entry.key)}
      open={entry.open || faulty}
      onToggle={(event) => {
        onChange({ open: event.currentTarget.open });
      }}
    >
      <summary>
        {index + 1}.{' '}
        {entry.question.trim() === '' ? 'Neue Frage' : `${entry.topic}: ${entry.question}`}
      </summary>
      {FIELDS.map((field) => (
        <RuleField
          key={field.name}
          label={field.label}
          hint={field.hint}
          type={field.type}
          error={errors[`${path}.${field.name}`]}
          value={entry[field.name]}
          onChange={(text) => {
            onChange({ [field.name]: text });
          }}
        />
      ))}
      <div className="actions">
        <button
          type="button"
          disabled={index === 0}
          aria-label={`${name} nach oben`}
          onClick={(event) => {
            reportFormChange(event.currentTarget);
            onMove(index - 1);
          }}
        >
          Nach oben
        </button>
        <button
          type="button"
          disabled={last}
          aria-label={`${name} nach unten`}
          onClick={(event) => {
            reportFormChange(event.currentTarget);
            onMove(index + 1);
          }}
        >
          Nach unten
        </button>
        <button
          type="button"
          aria-label={`${name} entfernen`}
          onClick={(event) => {
            reportFormChange(event.currentTarget);
            onRemove();
          }}
        >
          Entfernen
        </button>
      </div>
    </details>
  );
}
