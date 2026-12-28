/**
 * Asks for the profile and prints or saves the document of a version (036 FR-005, FR-020 to FR-022;
 * contracts/ui.md „Dialog“).
 */
import { useEffect, useId, useRef, useState } from 'react';
import { Modal } from '../../shared/ui/Modal';
import {
  compositionText,
  getOutputProfiles,
  LIST_NAMES,
  type OutputKind,
  type OutputProfile,
  type OutputProfiles,
} from '../settings/outputProfilesApi';
import {
  isProfileGone,
  outputProblemText,
  produceOutput,
  type OutputTarget,
} from './produceOutput';

/** Texts of a kind. */
interface KindTexts {
  /** Title of the dialog. */
  readonly title: string;
  /** Name of the field with the profiles. */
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
    field: 'Druckprofil',
    mark: 'Favorit',
    action: 'Drucken',
  },
  PDF: {
    title: 'Versicherungsschein als PDF',
    field: 'PDF-Profil',
    mark: 'Standard',
    action: 'Herunterladen',
  },
};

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
  const [chosenId, setChosenId] = useState<string>();
  /** What is being done; without it nothing is. */
  const [progress, setProgress] = useState<string>();
  const [problem, setProblem] = useState<string>();
  const cancelButton = useRef<HTMLButtonElement>(null);
  const list = profiles?.[LIST_NAMES[kind]];
  const profile =
    list?.profiles.find(({ id }) => id === chosenId) ??
    list?.profiles.find(({ id }) => id === list.favouriteId);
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
   * @param profileId the chosen profile
   */
  async function produce(profileId: string): Promise<void> {
    const signal = begin();
    setProblem(undefined);
    setProgress('Wird geladen …');
    try {
      await produceOutput(target, {
        kind,
        profileId,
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
          setChosenId(undefined);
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
      {profile !== undefined && list !== undefined && (
        <ProfileChoice
          texts={texts}
          profiles={list.profiles}
          favouriteId={list.favouriteId}
          profile={profile}
          disabled={busy}
          onChoose={setChosenId}
        />
      )}
      {profile?.blankPages === true && kind === 'PRINT' && (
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
        {profile !== undefined && (
          <button
            type="button"
            className="primary"
            aria-disabled={busy}
            onClick={() => {
              if (!busy) {
                void produce(profile.id);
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

/** Properties of {@link ProfileChoice}. */
interface ProfileChoiceProps {
  /** Texts of the kind. */
  readonly texts: KindTexts;
  /** The profiles of the kind. */
  readonly profiles: readonly OutputProfile[];
  /** The marked profile. */
  readonly favouriteId: string;
  /** The chosen profile. */
  readonly profile: OutputProfile;
  /** Whether nothing can be chosen, while the document is prepared. */
  readonly disabled: boolean;
  /** Receives the chosen profile. */
  readonly onChoose: (id: string) => void;
}

/**
 * The field with the profiles and what the chosen one puts together.
 *
 * @param props the properties
 * @returns the field
 */
function ProfileChoice(props: ProfileChoiceProps): React.JSX.Element {
  const { texts, profiles, favouriteId, profile, disabled, onChoose } = props;
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>{texts.field}</label>
      <select
        id={id}
        value={profile.id}
        disabled={disabled}
        aria-describedby={`${id}-parts`}
        onChange={(event) => {
          onChoose(event.target.value);
        }}
      >
        {profiles.map((one) => (
          <option key={one.id} value={one.id}>
            {one.id === favouriteId ? `${one.name} (${texts.mark})` : one.name}
          </option>
        ))}
      </select>
      <p id={`${id}-parts`} className="hint">
        {compositionText(profile)}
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
