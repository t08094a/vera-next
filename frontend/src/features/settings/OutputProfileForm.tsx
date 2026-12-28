/**
 * The form for a profile (036 FR-003, FR-004; contracts/ui.md „Formular für ein Profil“). Of a given
 * profile only the blank pages can be changed. The server checks everything.
 */
import { useId, useRef, useState, type SyntheticEvent } from 'react';
import { DiscardQuestion } from '../../shared/UnsavedChanges';
import { Modal } from '../../shared/ui/Modal';
import { refused, ResultMessage } from '../../shared/ui/ResultMessage';
import type { ProfileDraft } from './outputProfileChanges';
import { DocumentRows, type PartRow } from './OutputProfileRows';
import type { ProfileErrors } from './outputProfileProblems';
import { compositionText } from './outputProfilesApi';

/** Longest name; the server checks it. */
const MAX_NAME = 60;

/** Why a profile was not stored. */
export interface ProfileRefusal {
  /** The message above the form. */
  readonly text: string;
  /** The messages at the fields. */
  readonly errors: ProfileErrors;
}

/** Properties of {@link OutputProfileForm}. */
export interface OutputProfileFormProps {
  /** Title of the dialog. */
  readonly title: string;
  /** The profile to begin with. */
  readonly draft: ProfileDraft;
  /** Stores the profile; answers why not, or nothing if it is stored. */
  readonly onSave: (draft: ProfileDraft) => Promise<ProfileRefusal | undefined>;
  /** Closes the form without saving. */
  readonly onCancel: () => void;
}

/**
 * The dialog with the form.
 *
 * @param props the properties
 * @returns the dialog
 */
export function OutputProfileForm(props: OutputProfileFormProps): React.JSX.Element {
  const { title, draft, onSave, onCancel } = props;
  const id = useId();
  const form = useRef<HTMLFormElement>(null);
  const [name, setName] = useState(draft.name);
  const [blankPages, setBlankPages] = useState(draft.blankPages);
  const [rows, setRows] = useState<readonly PartRow[]>(() =>
    draft.parts.map((part, key) => ({ ...part, key })),
  );
  const [touched, setTouched] = useState(false);
  const [asking, setAsking] = useState(false);
  const [saving, setSaving] = useState(false);
  const [refusal, setRefusal] = useState<ProfileRefusal>();
  const errors = refusal?.errors ?? {};

  /**
   * Stores the profile and shows why not.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (saving) {
      return;
    }
    setSaving(true);
    setRefusal(undefined);
    const parts = rows.map(({ document, copies }) => ({ document, copies }));
    const found = await onSave({ ...draft, name: name.trim(), blankPages, parts });
    setSaving(false);
    setRefusal(found);
  }

  /** Closes the form, after a question if something was entered. */
  function cancel(): void {
    if (saving) {
      return;
    }
    if (touched) {
      setAsking(true);
    } else {
      onCancel();
    }
  }

  return (
    <Modal
      title={title}
      onKeyDown={(event) => {
        if (event.key === 'Escape') {
          event.preventDefault();
          event.stopPropagation();
          cancel();
        }
      }}
    >
      <ResultMessage result={refusal === undefined ? undefined : refused(refusal.text)} />
      <form
        ref={form}
        method="post"
        autoComplete="off"
        onSubmit={(event) => void save(event)}
        onReset={onCancel}
        onChange={() => {
          setTouched(true);
        }}
      >
        {draft.predefined ? (
          <p>{compositionText({ ...draft, blankPages: false })}</p>
        ) : (
          <>
            <NameField value={name} error={errors.name} onChange={setName} />
            <DocumentRows
              rows={rows}
              errors={errors}
              onChange={(changed) => {
                setTouched(true);
                setRows(changed);
              }}
            />
          </>
        )}
        <div className="field">
          <label>
            <input
              type="checkbox"
              checked={blankPages}
              aria-describedby={`${id}-blank`}
              onChange={(event) => {
                setBlankPages(event.target.checked);
              }}
            />{' '}
            Leerseiten einfügen
          </label>
          <p id={`${id}-blank`} className="hint">
            Jedes Dokument beginnt dann auf einer Vorderseite. Für beidseitigen Druck.
          </p>
        </div>
        <div className="dialog-actions">
          <button type="button" onClick={cancel}>
            Abbrechen
          </button>
          <button type="submit" className="primary" aria-disabled={saving}>
            Speichern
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
    </Modal>
  );
}

/** Properties of {@link NameField}. */
interface NameFieldProps {
  /** The typed name. */
  readonly value: string;
  /** Why it was rejected. */
  readonly error: string | undefined;
  /** Receives the typed name. */
  readonly onChange: (value: string) => void;
}

/**
 * The field for the name.
 *
 * @param props the properties
 * @returns the field
 */
function NameField(props: NameFieldProps): React.JSX.Element {
  const { value, error, onChange } = props;
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>Name</label>
      <input
        id={id}
        maxLength={MAX_NAME}
        aria-required="true"
        aria-invalid={error !== undefined}
        aria-describedby={error === undefined ? `${id}-hint` : `${id}-hint ${id}-error`}
        value={value}
        onChange={(event) => {
          onChange(event.target.value);
        }}
      />
      <p id={`${id}-hint`} className="hint">
        Bitte keine Namen von Mitgliedern eintragen.
      </p>
      {error !== undefined && (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      )}
    </div>
  );
}
