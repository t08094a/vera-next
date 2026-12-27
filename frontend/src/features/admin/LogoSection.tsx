/**
 * Section „Logos“ of the page „Organisation“ (spec 022 FR-001 to FR-008, contracts/ui.md): one logo
 * for the program surface and one for the insurance certificate, and the maximum size of the files.
 *
 * A selected file is first checked by the server and only then shown as preview, as image from a
 * `data:` address (an SVG in an image never runs scripts). The sample certificate shows the
 * selected file without storing it, in the preview or as download (032 US5); only „Logo speichern“
 * takes it over, with renewed login.
 */
import { useEffect, useId, useState, type ChangeEvent, type SyntheticEvent } from 'react';
import { useOrganisation } from '../../app/OrganisationContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import {
  adminLogoUrl,
  changeLogoSettings,
  checkLogo,
  getAdminLetterhead,
  getAdminLogos,
  removeLogo,
  sampleWithLogo,
  saveLogo,
  type AdminLetterhead,
  type AdminLogo,
  type AdminLogos,
  type LetterheadChange,
  type LogoCheck,
  type LogoUsage,
} from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';
import { downloadSample, sampleFile, samplePreview } from './sampleDocument';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';

/** Bytes of one MB (decimal, 022 FR-008). */
const MEGABYTE = 1_000_000;

/** Bytes of the step of the maximum size: 0.1 MB. */
const STEP = 100_000;

/** Title and hint of each usage. */
const USAGES: readonly {
  readonly usage: LogoUsage;
  readonly title: string;
  readonly hint: string;
}[] = [
  {
    usage: 'certificate',
    title: 'Logo für den Versicherungsschein',
    hint: 'Steht links neben dem Vereinsnamen im Kopf jeder Seite, höchstens 40 × 25 mm. Gilt für Versionen, die danach abgeschlossen werden.',
  },
  {
    usage: 'program',
    title: 'Logo für die Programmoberfläche',
    hint: 'Steht in der Kopfzeile und auf der Anmeldeseite neben dem Namen der Organisation.',
  },
];

/**
 * The message of a refused file.
 *
 * @param code the code of the field error or problem
 * @param maxBytes the maximum size in force
 * @returns the German message
 */
function refusal(code: string, maxBytes: number): string | undefined {
  const messages: Readonly<Record<string, string>> = {
    TOO_LARGE: `Die Datei ist größer als ${megabytes(maxBytes)} MB.`,
    PAYLOAD_TOO_LARGE: `Die Datei ist größer als ${megabytes(maxBytes)} MB.`,
    UNSUPPORTED_TYPE: 'Nur PNG oder SVG.',
    FORBIDDEN_CONTENT: 'Das SVG enthält nicht erlaubte Inhalte.',
    TEXT_NOT_ALLOWED: 'Text im SVG bitte in Pfade umwandeln.',
    UNREADABLE: 'Die Datei kann nicht gelesen werden.',
    TOO_LONG_FOR_DOCUMENT: 'Mit diesem Logo ist der Kopf des Versicherungsscheins zu lang.',
    USAGE_LIMIT_EXCEEDED: 'Zu viele Versuche, bitte später erneut.',
  };
  return messages[code];
}

/**
 * A size in MB with one decimal place and a comma.
 *
 * @param bytes the size in bytes
 * @returns for example „1,0“
 */
function megabytes(bytes: number): string {
  return (bytes / MEGABYTE).toFixed(1).replace('.', ',');
}

/**
 * The file with the type the server expects; the type comes from the browser or the file name.
 *
 * @param file the selected file
 * @returns the file as PNG or SVG, or `undefined` for any other file
 */
function typed(file: File): Blob | undefined {
  const name = file.name.toLowerCase();
  if (file.type === 'image/png' || name.endsWith('.png')) {
    return new Blob([file], { type: 'image/png' });
  }
  if (file.type === 'image/svg+xml' || name.endsWith('.svg')) {
    return new Blob([file], { type: 'image/svg+xml' });
  }
  return undefined;
}

/**
 * Reads a file as `data:` address.
 *
 * @param file the file
 * @returns the address
 */
function dataUrl(file: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.addEventListener('load', function loaded(): void {
      resolve(typeof reader.result === 'string' ? reader.result : '');
    });
    reader.addEventListener('error', function failed(): void {
      reject(new Error('unreadable'));
    });
    reader.readAsDataURL(file);
  });
}

/**
 * The stored letterhead as it is sent for the sample certificate.
 *
 * @param stored the letterhead
 * @returns the letterhead to send
 */
function letterheadOf(stored: AdminLetterhead): LetterheadChange {
  return {
    version: stored.version,
    website: stored.website ?? null,
    managerName: stored.managerName ?? null,
    officeAddress: stored.officeAddress ?? null,
    officePhone: stored.officePhone ?? null,
    chairman: stored.chairman ?? null,
    board: stored.board ?? null,
    bankAccountHolder: stored.bankAccountHolder ?? null,
    bankIban: stored.bankIban ?? null,
    bankName: stored.bankName ?? null,
    mutualityText: stored.mutualityText,
    taxNoticeText: stored.taxNoticeText,
    receiptText: stored.receiptText,
  };
}

/** Properties of the section. */
export interface LogoSectionProps {
  /** Whether the administrator logged in again within the last minutes. */
  readonly renewed: boolean;
  /** Called when the server asks for a renewed login. */
  readonly onRenewalNeeded: () => void;
}

/**
 * The section with both logos and the maximum size.
 *
 * @param props the properties
 * @returns the section
 */
export function LogoSection(props: LogoSectionProps): React.JSX.Element {
  const id = useId();
  const [logos, setLogos] = useState<AdminLogos | undefined>(undefined);
  const [loadFailed, setLoadFailed] = useState(false);
  const [reloads, setReloads] = useState(0);
  const { reload } = useOrganisation();

  /**
   * Takes over the logos after a change; the header shows a new program logo at once.
   *
   * @param updated the logos after the change
   */
  function changed(updated: AdminLogos): void {
    setLogos(updated);
    void reload();
  }

  useEffect(() => {
    let active = true;
    getAdminLogos().then(
      (found) => {
        if (active) {
          setLogos(found);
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
   * Handles a failed change: renewed login, outdated version.
   *
   * @param error the error
   */
  function failed(error: unknown): void {
    if (needsRenewal(error)) {
      props.onRenewalNeeded();
    }
    if (error instanceof ApiProblem && error.code === 'STALE_VERSION') {
      setReloads((count) => count + 1);
    }
  }

  return (
    <section aria-labelledby={`${id}-title`} className="box">
      <h2 id={`${id}-title`}>Logos</h2>
      <p className="hint">
        PNG oder SVG. Ein SVG darf keinen Text, keine Skripte und keine Verweise auf andere Dateien
        enthalten; Schriftzüge bitte in Pfade umwandeln. Beide Logos sind freiwillig.
      </p>
      {loadFailed && <p className="failure">Die Logos konnten nicht geladen werden.</p>}
      {logos !== undefined &&
        USAGES.map(({ usage, title, hint }) => (
          <LogoPanel
            key={usage}
            usage={usage}
            title={title}
            hint={hint}
            logo={logos[usage]}
            maxBytes={logos.settings.maxBytes}
            renewed={props.renewed}
            onChanged={changed}
            onFailed={failed}
          />
        ))}
      {logos !== undefined && (
        <MaxSizeForm logos={logos} renewed={props.renewed} onChanged={setLogos} onFailed={failed} />
      )}
    </section>
  );
}

/** Properties of one logo. */
interface LogoPanelProps {
  readonly usage: LogoUsage;
  readonly title: string;
  readonly hint: string;
  readonly logo: AdminLogo;
  readonly maxBytes: number;
  readonly renewed: boolean;
  readonly onChanged: (logos: AdminLogos) => void;
  readonly onFailed: (error: unknown) => void;
}

/** A checked, not yet stored file. */
interface Selected {
  readonly file: Blob;
  readonly preview: string;
  readonly check: LogoCheck;
}

/**
 * One logo: current state, selection with check and preview, sample, storage and removal.
 *
 * @param props the properties
 * @returns the panel
 */
function LogoPanel(props: LogoPanelProps): React.JSX.Element {
  const id = useId();
  const [selected, setSelected] = useState<Selected | undefined>(undefined);
  const [error, setError] = useState<string | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [busy, setBusy] = useState(false);
  const [inputKey, setInputKey] = useState(0);
  const preview = useDocumentPreview();
  const current = adminLogoUrl(props.usage, props.logo);

  /**
   * Shows why an action failed: a refused file at the field, otherwise a message.
   *
   * @param failure the error
   */
  function show(failure: unknown): void {
    if (failure instanceof SessionEndedError) {
      return;
    }
    props.onFailed(failure);
    if (failure instanceof ApiProblem) {
      const field = failure.fieldErrors.find(
        (candidate) => candidate.field === 'logo' || candidate.field === 'certificateLogo',
      );
      const text = refusal(field?.code ?? failure.code, props.maxBytes);
      if (text !== undefined) {
        setError(text);
        return;
      }
      if (failure.fieldErrors.some((candidate) => candidate.field === 'documentHeader')) {
        setError(refusal('TOO_LONG_FOR_DOCUMENT', props.maxBytes));
        return;
      }
    }
    setMessage(refused(adminProblemText(failure)));
  }

  /** Clears selection and messages. */
  function reset(): void {
    setSelected(undefined);
    setError(undefined);
    setInputKey((key) => key + 1);
  }

  /**
   * Checks the selected file on the server and shows it after success.
   *
   * @param event the change of the file field
   */
  async function choose(event: ChangeEvent<HTMLInputElement>): Promise<void> {
    const file = event.target.files?.[0];
    setSelected(undefined);
    setError(undefined);
    setMessage(undefined);
    if (file === undefined) {
      return;
    }
    const blob = typed(file);
    if (blob === undefined) {
      setError(refusal('UNSUPPORTED_TYPE', props.maxBytes));
      return;
    }
    setBusy(true);
    try {
      const check = await checkLogo(props.usage, blob);
      setSelected({ file: blob, preview: await dataUrl(blob), check });
    } catch (failure: unknown) {
      show(failure);
    } finally {
      setBusy(false);
    }
  }

  /** Stores the checked file. */
  async function save(): Promise<void> {
    if (selected === undefined) {
      return;
    }
    setBusy(true);
    setMessage(undefined);
    try {
      props.onChanged(await saveLogo(props.usage, selected.file, props.logo.version));
      reset();
      setMessage(succeeded('Das Logo wurde gespeichert.'));
    } catch (failure: unknown) {
      show(failure);
    } finally {
      setBusy(false);
    }
  }

  /** Removes the stored logo. */
  async function remove(): Promise<void> {
    setBusy(true);
    setMessage(undefined);
    try {
      props.onChanged(await removeLogo(props.usage, props.logo.version));
      reset();
      setMessage(succeeded('Das Logo wurde entfernt.'));
    } catch (failure: unknown) {
      show(failure);
    } finally {
      setBusy(false);
    }
  }

  /**
   * Fetches the sample certificate with the selected file (FR-004) and shows or saves it (032 US5);
   * nothing is stored. A refused file is reported at the field, and nothing opens.
   *
   * @param deliver what to do with the sample; receives the function that fetches it
   */
  async function sample(
    deliver: (load: () => Promise<PreviewFile>) => Promise<void>,
  ): Promise<void> {
    if (busy || selected === undefined) {
      return;
    }
    const { type } = selected.check;
    const content = selected.preview.slice(selected.preview.indexOf(',') + 1);
    setBusy(true);
    setMessage(undefined);
    try {
      await deliver(async () => {
        const letterhead = letterheadOf(await getAdminLetterhead());
        return sampleFile(await sampleWithLogo(letterhead, { type, content }));
      });
    } catch (failure: unknown) {
      show(failure);
    } finally {
      setBusy(false);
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

  const fileId = `${id}-file`;
  return (
    <fieldset>
      <legend>{props.title}</legend>
      <p className="hint">{props.hint}</p>
      {current === undefined ? (
        <p>Kein Logo.</p>
      ) : (
        <p>
          <img src={current} alt={`Gespeichertes ${props.title}`} height={48} /> {props.logo.type},{' '}
          {props.logo.width} × {props.logo.height}
          {props.logo.lastChangedAt !== undefined &&
            `, zuletzt geändert am ${formatDateTime(props.logo.lastChangedAt)} von ${props.logo.lastChangedBy ?? ''}`}
        </p>
      )}
      <div className="field">
        <label htmlFor={fileId}>
          Datei auswählen (PNG oder SVG, höchstens {megabytes(props.maxBytes)} MB)
        </label>
        <input
          key={inputKey}
          id={fileId}
          type="file"
          accept="image/png,image/svg+xml,.png,.svg"
          disabled={busy}
          aria-invalid={error !== undefined}
          aria-describedby={error === undefined ? undefined : `${fileId}-error`}
          onChange={(event) => void choose(event)}
        />
        {error !== undefined && (
          <p id={`${fileId}-error`} className="field-error">
            {error}
          </p>
        )}
      </div>
      {selected !== undefined && (
        <p>
          <img src={selected.preview} alt={`Vorschau ${props.title}`} height={48} /> Vorschau:{' '}
          {selected.check.type}, {selected.check.width} × {selected.check.height}, noch nicht
          gespeichert.
        </p>
      )}
      <ResultMessage result={message} />
      <div className="actions">
        {props.usage === 'certificate' && (
          <>
            {/* Not `disabled` while busy: it would lose the focus that returns after the preview. */}
            <button
              type="button"
              disabled={selected === undefined}
              aria-disabled={busy}
              onClick={() => void sample(view)}
            >
              Probedokument mit diesem Logo ansehen
            </button>{' '}
            <button
              type="button"
              disabled={busy || selected === undefined}
              onClick={() => void sample(downloadSample)}
            >
              Probedokument mit diesem Logo herunterladen (PDF)
            </button>{' '}
          </>
        )}
        <button
          type="button"
          className={current === undefined ? 'primary' : 'danger'}
          disabled={!props.renewed || busy || selected === undefined}
          onClick={() => void save()}
        >
          Logo speichern
        </button>{' '}
        {current !== undefined && (
          <button
            type="button"
            className="danger"
            disabled={!props.renewed || busy}
            onClick={() => void remove()}
          >
            Logo entfernen
          </button>
        )}
      </div>
      {preview.dialog}
    </fieldset>
  );
}

/** Properties of the maximum size. */
interface MaxSizeFormProps {
  readonly logos: AdminLogos;
  readonly renewed: boolean;
  readonly onChanged: (logos: AdminLogos) => void;
  readonly onFailed: (error: unknown) => void;
}

/**
 * The maximum size of logo files (FR-008): 0.1 to 2.0 MB in steps of 0.1 MB.
 *
 * @param props the properties
 * @returns the form
 */
function MaxSizeForm(props: MaxSizeFormProps): React.JSX.Element {
  const id = useId();
  const [value, setValue] = useState(megabytes(props.logos.settings.maxBytes));
  const [error, setError] = useState<string | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [busy, setBusy] = useState(false);

  /**
   * Saves the maximum size.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setError(undefined);
    setMessage(undefined);
    const number = Number(value.replace(',', '.'));
    const bytes = Math.round((number * MEGABYTE) / STEP) * STEP;
    if (!Number.isFinite(number) || bytes < STEP || bytes > 2 * MEGABYTE) {
      setError('Bitte einen Wert von 0,1 bis 2,0 MB eingeben.');
      return;
    }
    setBusy(true);
    try {
      const saved = await changeLogoSettings(bytes, props.logos.settings.version);
      props.onChanged(saved);
      setValue(megabytes(saved.settings.maxBytes));
      setMessage(
        succeeded(
          'Die Höchstgröße wurde gespeichert. Sie gilt für Logos, die ab jetzt hochgeladen werden.',
        ),
      );
    } catch (failure: unknown) {
      if (failure instanceof SessionEndedError) {
        return;
      }
      props.onFailed(failure);
      if (failure instanceof ApiProblem && failure.fieldErrors.length > 0) {
        setError('Bitte einen Wert von 0,1 bis 2,0 MB eingeben.');
      } else {
        setMessage(refused(adminProblemText(failure)));
      }
    } finally {
      setBusy(false);
    }
  }

  const fieldId = `${id}-max`;
  return (
    <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
      <div className="field">
        <label htmlFor={fieldId}>Höchstgröße für Logos (MB)</label>
        <input
          id={fieldId}
          inputMode="decimal"
          value={value}
          aria-invalid={error !== undefined}
          aria-describedby={error === undefined ? undefined : `${fieldId}-error`}
          onChange={(event) => {
            setValue(event.target.value);
          }}
        />
        {error !== undefined && (
          <p id={`${fieldId}-error`} className="field-error">
            {error}
          </p>
        )}
      </div>
      <ResultMessage result={message} />
      <button type="submit" className="primary" disabled={!props.renewed || busy}>
        Höchstgröße speichern
      </button>
    </form>
  );
}
