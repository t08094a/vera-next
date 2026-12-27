/**
 * Section „Briefkopf und Texte des Versicherungsscheins“ of the page „Organisation“ (spec 021
 * FR-011, FR-018, contracts/ui.md): letterhead and fixed texts of the insurance certificate.
 * Changes apply to versions closed afterwards; documents of earlier versions stay as they are.
 * Without the parts marked as needed no mandate can be created (FR-021); a sample certificate shows
 * the entered letterhead before it is stored (FR-020), in the preview or as download (032 US5).
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { formatDateTime } from '../../shared/format/date';
import {
  changeLetterhead,
  getAdminLetterhead,
  sampleLetterheadDocument,
  type AdminLetterhead,
  type LetterheadChange,
} from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';
import { downloadSample, sampleFile, samplePreview } from './sampleDocument';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';

/** Fields of the form. */
type Field = Exclude<keyof LetterheadChange, 'version'>;

/** Label, limit and kind of each field. */
const FIELDS: readonly {
  readonly field: Field;
  readonly label: string;
  readonly max: number;
  readonly lines?: boolean;
  /** The server refuses to store the letterhead without it (the three texts). */
  readonly required?: boolean;
  /** Without it no mandate can be created and no version closed (021 FR-011, FR-021). */
  readonly needed?: boolean;
}[] = [
  { field: 'website', label: 'Webadresse des Vereins', max: 200 },
  { field: 'managerName', label: 'Geschäftsführer', max: 200, needed: true },
  {
    field: 'officeAddress',
    label: 'Anschrift der Geschäftsstelle',
    max: 300,
    lines: true,
    needed: true,
  },
  { field: 'officePhone', label: 'Telefon der Geschäftsstelle', max: 30, needed: true },
  { field: 'chairman', label: '1. Vorsitzender', max: 200, needed: true },
  { field: 'board', label: 'Weitere Mitglieder des Vorstands', max: 500, lines: true },
  { field: 'bankAccountHolder', label: 'Bankverbindung: Kontoinhaber', max: 70, needed: true },
  { field: 'bankIban', label: 'Bankverbindung: IBAN', max: 42, needed: true },
  { field: 'bankName', label: 'Bankverbindung: Bank', max: 100, needed: true },
  {
    field: 'mutualityText',
    label: 'Satz zur Inhaltsversicherung auf Gegenseitigkeit',
    max: 500,
    lines: true,
    required: true,
  },
  {
    field: 'taxNoticeText',
    label: 'Hinweis § 35 der Satzung',
    max: 500,
    lines: true,
    required: true,
  },
  { field: 'receiptText', label: 'Empfangsbestätigung', max: 500, lines: true, required: true },
];

/** Messages of field errors by code. */
const CODES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte einen Text eingeben.',
  TOO_LONG: 'Der Text ist zu lang.',
  INVALID_CHARACTERS: 'Bitte nur druckbare Zeichen verwenden.',
  INVALID_IBAN: 'Die IBAN entspricht nicht den Regeln.',
};

/** Messages of a letterhead that does not fit on the certificate (FR-020), by field. */
const LAYOUT: Readonly<Record<string, string>> = {
  documentHeader:
    'Der Kopf des Versicherungsscheins passt mit diesen Angaben nicht auf die Seite. Bitte Vorstand, Geschäftsstelle oder Webadresse kürzen.',
  documentFooter:
    'Der Fuß von Seite 1 passt mit diesen Angaben nicht auf die Seite. Bitte Geschäftsstelle oder Bankverbindung kürzen.',
};

/** Values as typed. */
type Values = Readonly<Record<Field, string>>;

/**
 * The typed values of a stored letterhead.
 *
 * @param stored the letterhead
 * @returns the values, empty for missing fields
 */
function valuesOf(stored: AdminLetterhead): Values {
  const entries = FIELDS.map(({ field }) => [field, stored[field] ?? ''] as const);
  return Object.fromEntries(entries) as Values;
}

/**
 * Whether a needed part is still empty in the stored letterhead.
 *
 * @param stored the letterhead
 * @returns whether mandates are still blocked
 */
function incomplete(stored: AdminLetterhead): boolean {
  return FIELDS.some(({ field, needed }) => needed === true && (stored[field] ?? '') === '');
}

/**
 * The change to send: trimmed values, empty optional fields as `null`.
 *
 * @param values the typed values
 * @param version the version read before
 * @returns the change
 */
function changeOf(values: Values, version: number): LetterheadChange {
  const change: Record<string, unknown> = { version };
  for (const { field, required } of FIELDS) {
    const value = values[field].trim();
    change[field] = value === '' && required !== true ? null : value;
  }
  return change as LetterheadChange;
}

/** Properties of the section. */
export interface LetterheadSectionProps {
  /** Whether the administrator logged in again within the last minutes. */
  readonly renewed: boolean;
  /** Called when the server asks for a renewed login. */
  readonly onRenewalNeeded: () => void;
}

/**
 * The section.
 *
 * @param props the properties
 * @returns the section
 */
export function LetterheadSection(props: LetterheadSectionProps): React.JSX.Element {
  const id = useId();
  const [loaded, setLoaded] = useState<AdminLetterhead | undefined>(undefined);
  const [values, setValues] = useState<Values | undefined>(undefined);
  const [errors, setErrors] = useState<Partial<Record<Field, string>>>({});
  const [layout, setLayout] = useState<readonly string[]>([]);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [loadFailed, setLoadFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const preview = useDocumentPreview();

  useEffect(() => {
    let active = true;
    getAdminLetterhead().then(
      (found) => {
        if (active) {
          setLoaded(found);
          setValues(valuesOf(found));
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setLoadFailed(true);
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Changes one value.
   *
   * @param field the field
   * @param value the typed value
   */
  function edit(field: Field, value: string): void {
    setValues((current) => (current === undefined ? current : { ...current, [field]: value }));
  }

  /**
   * Shows why saving or the sample failed: field errors, a head or foot that does not fit.
   *
   * @param error the error
   */
  function showProblem(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (needsRenewal(error)) {
      props.onRenewalNeeded();
    }
    if (error instanceof ApiProblem) {
      const found: Partial<Record<Field, string>> = {};
      const overflow: string[] = [];
      for (const fieldError of error.fieldErrors) {
        const field = FIELDS.find((candidate) => candidate.field === fieldError.field)?.field;
        const fit = LAYOUT[fieldError.field];
        if (fit !== undefined) {
          overflow.push(fit);
        } else if (field !== undefined && found[field] === undefined) {
          found[field] = CODES[fieldError.code] ?? 'Bitte die Eingabe prüfen.';
        }
      }
      setErrors(found);
      setLayout(overflow);
      if (error.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
    setMessage(refused(adminProblemText(error)));
  }

  /** Clears the messages of an earlier attempt. */
  function clearMessages(): void {
    setErrors({});
    setLayout([]);
    setMessage(undefined);
  }

  /**
   * Saves the letterhead.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined || values === undefined) {
      return;
    }
    setSaving(true);
    clearMessages();
    try {
      const saved = await changeLetterhead(changeOf(values, loaded.version));
      setLoaded(saved);
      setValues(valuesOf(saved));
      setMessage(
        succeeded(
          'Der Briefkopf wurde gespeichert. Er gilt für Versionen, die ab jetzt abgeschlossen werden.',
        ),
      );
    } catch (error: unknown) {
      showProblem(error);
    } finally {
      setSaving(false);
    }
  }

  /**
   * Fetches a sample certificate with the entered, not yet stored letterhead and shows or saves it
   * (FR-020; 032 US5). Invalid values are reported at their fields, and nothing opens.
   *
   * @param deliver what to do with the sample; receives the function that fetches it
   */
  async function sample(
    deliver: (load: () => Promise<PreviewFile>) => Promise<void>,
  ): Promise<void> {
    if (saving || loaded === undefined || values === undefined) {
      return;
    }
    const change = changeOf(values, loaded.version);
    setSaving(true);
    clearMessages();
    try {
      await deliver(async () => sampleFile(await sampleLetterheadDocument(change)));
    } catch (error: unknown) {
      showProblem(error);
    } finally {
      setSaving(false);
    }
  }

  /**
   * Opens the preview of the sample.
   *
   * @param load fetches the sample
   * @returns when the preview is open
   */
  function view(load: () => Promise<PreviewFile>): Promise<void> {
    return preview.openLoaded(samplePreview(load));
  }

  return (
    <section aria-labelledby={`${id}-title`} className="box">
      <h2 id={`${id}-title`}>Briefkopf und Texte des Versicherungsscheins</h2>
      <p className="hint">
        Erscheinen auf dem Versicherungsschein (Seite 1 und Kopf des Inhalts). Änderungen gelten für
        Versionen, die danach abgeschlossen werden; bereits erzeugte Dokumente bleiben unverändert.
      </p>
      {loaded?.lastChangedAt !== undefined && (
        <p>
          Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von {loaded.lastChangedBy}.
        </p>
      )}
      {loadFailed && <p className="failure">Der Briefkopf konnte nicht geladen werden.</p>}
      {loaded !== undefined && incomplete(loaded) && (
        <p role="note" className="warning">
          Der Briefkopf ist noch unvollständig. Bis alle Pflichtangaben (*) gespeichert sind, können
          keine Mandate angelegt und keine Versionen abgeschlossen werden.
        </p>
      )}
      <ResultMessage result={message} />
      {layout.map((text) => (
        <p key={text} className="field-error">
          {text}
        </p>
      ))}
      {values !== undefined && (
        <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
          {FIELDS.map(({ field, label, max, lines, required, needed }) => {
            const fieldId = `${id}-${field}`;
            const error = errors[field];
            const common = {
              id: fieldId,
              name: field,
              maxLength: max,
              autoComplete: 'off',
              'aria-required': required === true,
              'aria-invalid': error !== undefined,
              'aria-describedby': error === undefined ? undefined : `${fieldId}-error`,
              value: values[field],
            };
            return (
              <div className="field" key={field}>
                <label htmlFor={fieldId}>
                  {label}
                  {required === true || needed === true ? ' *' : ''}
                </label>
                {lines === true ? (
                  <textarea
                    {...common}
                    onChange={(event) => {
                      edit(field, event.target.value);
                    }}
                  />
                ) : (
                  <input
                    {...common}
                    onChange={(event) => {
                      edit(field, event.target.value);
                    }}
                  />
                )}
                {error !== undefined && (
                  <p id={`${fieldId}-error`} className="field-error">
                    {error}
                  </p>
                )}
              </div>
            );
          })}
          <p className="hint">* Pflichtangabe</p>
          <div className="actions">
            <button type="submit" className="primary" disabled={!props.renewed || saving}>
              Briefkopf speichern
            </button>{' '}
            {/* Not `disabled`: it would lose the focus that returns to it after the preview. */}
            <button type="button" aria-disabled={saving} onClick={() => void sample(view)}>
              Probedokument ansehen
            </button>{' '}
            <button type="button" disabled={saving} onClick={() => void sample(downloadSample)}>
              Probedokument herunterladen (PDF)
            </button>
          </div>
        </form>
      )}
      {preview.dialog}
    </section>
  );
}
