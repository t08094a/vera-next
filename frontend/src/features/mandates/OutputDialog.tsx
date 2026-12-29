/**
 * Asks for the profile or a single document and prints or saves it (036 FR-005, FR-020 to FR-022;
 * 041 FR-023, FR-025; contracts/ui.md „Dialog“).
 */
import { useEffect, useId, useRef, useState } from 'react';
import { Modal } from '../../shared/ui/Modal';
import {
  compositionText,
  DOCUMENT_NAMES,
  DOCUMENTS,
  getOutputProfiles,
  hasSepaForm,
  LIST_NAMES,
  SEPA_HINT,
  type OutputKind,
  type OutputProfile,
  type OutputProfiles,
} from '../settings/outputProfilesApi';
import {
  isProfileGone,
  outputProblemText,
  produceOutput,
  type OutputChoice,
  type OutputTarget,
} from './produceOutput';

/** Texts of a kind. */
interface KindTexts {
  /** Title of the dialog. */
  readonly title: string;
  /** Name of the field with the profiles and documents. */
  readonly field: string;
  /** Mark of the preselected profile. */
  readonly mark: string;
  /** The main action. */
  readonly action: string;
}

/** Texts for printing and saving. */
const TEXTS: Readonly<Record<OutputKind, KindTexts>> = {
  PRINT: {
    title: 'Versicherungsschein drucken',
    field: 'Druckprofil oder Dokument',
    mark: 'Favorit',
    action: 'Drucken',
  },
  PDF: {
    title: 'Versicherungsschein als PDF',
    field: 'PDF-Profil oder Dokument',
    mark: 'Standard',
    action: 'Herunterladen',
  },
};

/** Begins the value of a single document in the field; the ID of a profile is a word or a UUID. */
const DOCUMENT_VALUE = 'document:';

/** An entry of the field. */
interface Option extends Pick<OutputProfile, 'blankPages' | 'parts'> {
  /** Its value in the field. */
  readonly value: string;
  /** What to ask the server for. */
  readonly choice: OutputChoice;
}

/** The single documents, each once and without blank pages (041 FR-023). */
const SINGLE_DOCUMENTS: readonly Option[] = DOCUMENTS.map((document) => ({
  value: DOCUMENT_VALUE + document,
  choice: { document },
  blankPages: false,
  parts: [{ document, copies: 1 }],
}));

/** Properties of {@link OutputDialog}. */
export interface OutputDialogProps {
  /** For printing or as PDF. */
  readonly kind: OutputKind;
  /** The version. */
  readonly target: OutputTarget;
  /** Begins the work and hands over the signal that ends it. */
  readonly begin: () => AbortSignal;
  /** Ends the work and closes the dialog. */
  readonly onCancel: () => void;
  /** Closes the dialog after printing or saving. */
  readonly onDone: () => void;
}

/**
 * The dialog with the choice of the profile.
 *
 * @param props the properties
 * @returns the dialog
 */
export function OutputDialog(props: OutputDialogProps): React.JSX.Element {
  const { kind, target, begin, onCancel, onDone } = props;
  const texts = TEXTS[kind];
  const { profiles, failed, reload } = useOwnProfiles();
  const [chosen, setChosen] = useState<string>();
  /** What is being done; without it nothing is. */
  const [progress, setProgress] = useState<string>();
  const [problem, setProblem] = useState<string>();
  const cancelButton = useRef<HTMLButtonElement>(null);
  const list = profiles?.[LIST_NAMES[kind]];
  const options = list === undefined ? [] : [...list.profiles.map(optionOf), ...SINGLE_DOCUMENTS];
  const option =
    options.find(({ value }) => value === chosen) ??
    options.find(({ value }) => value === list?.favouriteId);
  const busy = progress !== undefined;

  // „Erneut versuchen“ disappears with its focus; without one the keys would no longer reach the dialog.
  useEffect(() => {
    if (document.activeElement === null || document.activeElement === document.body) {
      cancelButton.current?.focus();
    }
  }, [profiles, failed]);

  /**
   * Prints or saves, or says why not.
   *
   * @param choice the chosen profile or document
   */
  async function produce(choice: OutputChoice): Promise<void> {
    const signal = begin();
    setProblem(undefined);
    setProgress('Wird geladen …');
    try {
      await produceOutput(target, {
        kind,
        choice,
        signal,
        /** @inheritdoc */
        onProgress: (page, pageCount) => {
          setProgress(
            `Seite ${String(page)} von ${String(pageCount)} wird für den Druck vorbereitet …`,
          );
        },
      });
      if (!signal.aborted) {
        onDone();
      }
    } catch (error: unknown) {
      if (!signal.aborted) {
        setProgress(undefined);
        setProblem(outputProblemText(error));
        if (isProfileGone(error)) {
          setChosen(undefined);
          reload();
        }
      }
    }
  }

  return (
    <Modal
      title={texts.title}
      onKeyDown={(event) => {
        if (event.key === 'Escape') {
          event.preventDefault();
          event.stopPropagation();
          onCancel();
        }
      }}
    >
      <p>
        Mandat {target.mandateNumber}, Version {target.number}
      </p>
      {option !== undefined && list !== undefined && (
        <OutputField
          texts={texts}
          profiles={list.profiles}
          favouriteId={list.favouriteId}
          option={option}
          disabled={busy}
          onChoose={setChosen}
        />
      )}
      {option?.blankPages === true && kind === 'PRINT' && (
        <p>Bitte im Druckdialog den beidseitigen Druck wählen.</p>
      )}
      <p role="status">{progress ?? (profiles === undefined && !failed ? 'Wird geladen …' : '')}</p>
      {problem !== undefined && (
        <p role="alert" className="field-error">
          {problem}
        </p>
      )}
      {failed && (
        <div role="alert">
          <p>Die Profile konnten nicht geladen werden.</p>
          <button type="button" onClick={reload}>
            Erneut versuchen
          </button>
        </div>
      )}
      <div className="dialog-actions">
        <button ref={cancelButton} type="button" onClick={onCancel}>
          Abbrechen
        </button>
        {option !== undefined && (
          <button
            type="button"
            className="primary"
            aria-disabled={busy}
            onClick={() => {
              if (!busy) {
                void produce(option.choice);
              }
            }}
          >
            {texts.action}
          </button>
        )}
      </div>
    </Modal>
  );
}

/**
 * Turns a profile into an entry of the field.
 *
 * @param profile the profile
 * @returns the entry
 */
function optionOf(profile: OutputProfile): Option {
  const { id, blankPages, parts } = profile;
  return { value: id, choice: { profileId: id }, blankPages, parts };
}

/** Properties of {@link OutputField}. */
interface OutputFieldProps {
  /** Texts of the kind. */
  readonly texts: KindTexts;
  /** The profiles of the kind. */
  readonly profiles: readonly OutputProfile[];
  /** The marked profile. */
  readonly favouriteId: string;
  /** The chosen entry. */
  readonly option: Option;
  /** Whether nothing can be chosen, while the document is prepared. */
  readonly disabled: boolean;
  /** Receives the value of the chosen entry. */
  readonly onChoose: (value: string) => void;
}

/**
 * The field with the profiles and documents and what the chosen entry puts together.
 *
 * @param props the properties
 * @returns the field
 */
function OutputField(props: OutputFieldProps): React.JSX.Element {
  const { texts, profiles, favouriteId, option, disabled, onChoose } = props;
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>{texts.field}</label>
      <select
        id={id}
        value={option.value}
        disabled={disabled}
        aria-describedby={`${id}-parts`}
        onChange={(event) => {
          onChoose(event.target.value);
        }}
      >
        <optgroup label="Profile">
          {profiles.map((one) => (
            <option key={one.id} value={one.id}>
              {one.id === favouriteId ? `${one.name} (${texts.mark})` : one.name}
            </option>
          ))}
        </optgroup>
        <optgroup label="Einzelnes Dokument">
          {DOCUMENTS.map((document) => (
            <option key={document} value={DOCUMENT_VALUE + document}>
              {DOCUMENT_NAMES[document]}
            </option>
          ))}
        </optgroup>
      </select>
      <p id={`${id}-parts`} className="hint">
        {compositionText(option)}
        {hasSepaForm(option.parts) && `. ${SEPA_HINT}`}
      </p>
    </div>
  );
}

/** The own profiles as far as they are loaded. */
interface OwnProfiles {
  /** The profiles; those loaded before stay until the next ones are there. */
  readonly profiles: OutputProfiles | undefined;
  /** Whether they could not be loaded. */
  readonly failed: boolean;
  /** Loads them again. */
  readonly reload: () => void;
}

/**
 * Loads the own profiles for the open dialog.
 *
 * @returns the profiles
 */
function useOwnProfiles(): OwnProfiles {
  const [attempt, setAttempt] = useState(0);
  const [profiles, setProfiles] = useState<OutputProfiles>();
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let current = true;
    getOutputProfiles().then(
      (loaded) => {
        if (current) {
          setProfiles(loaded);
        }
      },
      () => {
        if (current) {
          setProfiles(undefined);
          setFailed(true);
        }
      },
    );
    return () => {
      current = false;
    };
  }, [attempt]);

  return {
    profiles,
    failed,
    /** @inheritdoc */
    reload: () => {
      setFailed(false);
      setAttempt((before) => before + 1);
    },
  };
}
