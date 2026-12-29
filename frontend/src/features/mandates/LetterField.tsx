/**
 * Choice of a scanned letter (030 FR-011, contracts/ui.md: Schreiben). Format and size are checked
 * before anything is sent. The name of the file is shown only here and never sent.
 */
import { useId, useRef, useState } from 'react';
import { LETTER_NAMES, LETTER_TYPES, prepareLetter, type LetterKind } from './lettersApi';

/** State of the choice; a new choice replaces the previous one. */
export interface LetterChoice {
  /** Name of the chosen file, only for the display. */
  readonly name?: string;
  /** The checked content; missing without choice, while checking and after a refusal. */
  readonly content?: Blob;
  /** Why the chosen file cannot be taken, or why storing it failed. */
  readonly problem?: string;
  /** Whether the chosen file is still being prepared. */
  readonly busy: boolean;
}

/** The choice with its actions. */
export interface LetterChoiceControl extends LetterChoice {
  /**
   * Takes a file.
   *
   * @param file the chosen file
   */
  readonly choose: (file: File) => void;
  /**
   * Shows why the server refused the file.
   *
   * @param problem the German message
   */
  readonly refuse: (problem: string) => void;
  /** Takes the choice back. */
  readonly clear: () => void;
}

/**
 * Keeps the choice of a letter.
 *
 * @returns the choice and its actions
 */
export function useLetterChoice(): LetterChoiceControl {
  const [choice, setChoice] = useState<LetterChoice>({ busy: false });
  // Only the last choice counts, even if an earlier image is ready later.
  const last = useRef(0);

  /**
   * Checks a file and takes it.
   *
   * @param file the chosen file
   */
  function choose(file: File): void {
    last.current += 1;
    const own = last.current;
    setChoice({ busy: true });
    void prepareLetter(file).then((prepared) => {
      if (own === last.current) {
        setChoice(
          'problem' in prepared
            ? { busy: false, problem: prepared.problem }
            : { busy: false, name: file.name, content: prepared.content },
        );
      }
    });
  }

  /**
   * Drops the choice and shows why.
   *
   * @param problem the German message
   */
  function refuse(problem: string): void {
    last.current += 1;
    setChoice({ busy: false, problem });
  }

  /** Takes the choice back. */
  function clear(): void {
    last.current += 1;
    setChoice({ busy: false });
  }

  return { ...choice, choose, refuse, clear };
}

/** Properties of {@link LetterField}. */
export interface LetterFieldProps {
  /** Which letter is meant. */
  readonly kind: LetterKind;
  /** Whether the letter is voluntary, as while recording a termination. */
  readonly voluntary: boolean;
  /** The choice. */
  readonly choice: LetterChoiceControl;
  /** Whether the field is locked while something is sent. */
  readonly disabled: boolean;
}

/**
 * The field for a letter.
 *
 * @param props the properties
 * @returns the field with hint and problem
 */
export function LetterField(props: LetterFieldProps): React.JSX.Element {
  const { kind, voluntary, choice, disabled } = props;
  return (
    <ScanField
      label={`${LETTER_NAMES[kind]}${voluntary ? ' (freiwillig)' : ''}`}
      content="Bitte nur das Schreiben selbst hochladen, keine Sterbeurkunde und keine anderen Unterlagen."
      choice={choice}
      disabled={disabled}
    />
  );
}

/** Properties of {@link ScanField}. */
export interface ScanFieldProps {
  /** Label of the field. */
  readonly label: string;
  /** What belongs in the file and what does not. */
  readonly content: string;
  /** The choice. */
  readonly choice: LetterChoiceControl;
  /** Whether the field is locked while something is sent. */
  readonly disabled: boolean;
}

/**
 * The field for a scan or photo, for letters and signed documents (044 contracts/ui.md).
 *
 * @param props the properties
 * @returns the field with hint and problem
 */
export function ScanField(props: ScanFieldProps): React.JSX.Element {
  const { label, content, choice, disabled } = props;
  const id = useId();
  const refused = choice.problem !== undefined;
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <input
        id={id}
        type="file"
        accept={LETTER_TYPES.join(',')}
        disabled={disabled}
        aria-invalid={refused}
        aria-describedby={refused ? `${id}-problem ${id}-hint` : `${id}-hint`}
        onChange={(event) => {
          const file = event.target.files?.[0];
          event.target.value = '';
          if (file !== undefined) {
            choice.choose(file);
          }
        }}
      />
      <p id={`${id}-hint`} className="hint">
        Ein PDF bis 20 Seiten oder ein Bild, höchstens 10 MB. Mehrere Seiten bitte als ein PDF
        scannen. {content}
      </p>
      {refused && (
        <p id={`${id}-problem`} role="alert">
          {choice.problem}
        </p>
      )}
      <p role="status">
        {choice.busy && 'Datei wird geprüft …'}
        {choice.name !== undefined && `Gewählt: ${choice.name}`}
      </p>
      {choice.name !== undefined && (
        <button type="button" disabled={disabled} onClick={choice.clear}>
          Auswahl entfernen
        </button>
      )}
    </div>
  );
}
