/**
 * Dialog „Unterschriebenes Dokument ablegen“ (044 FR-001 to FR-008, contracts/ui.md): kind, label,
 * version and file. After a refusal everything entered stays; only a refused file must be chosen
 * again.
 */
import { useId, useState } from 'react';
import { ApiProblem } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { ScanField, useLetterChoice } from './LetterField';
import type { Mandate } from './mandateFormValues';
import { policyholderName } from './policyholderName';
import {
  DOCUMENT_KINDS,
  documentProblemText,
  MAX_LABEL,
  storeDocument,
  versionName,
  type ClosedVersion,
  type SignedDocument,
  type SignedDocumentKind,
} from './signedDocumentsApi';

/** What belongs in the file. */
const CONTENT =
  'Bitte nur das unterschriebene Dokument dieses Mandats hochladen, keine Ausweise und keine Gesundheitsangaben.';

/** Warning before a document is added to an archived mandate (FR-021). */
const ARCHIVED = 'Das Dokument lässt sich danach nur 24 Stunden lang entfernen.';

/** Hint without a closed version (FR-003). */
const NO_CERTIFICATE =
  'Ein Versicherungsschein lässt sich erst ablegen, wenn eine Version abgeschlossen ist.';

/** Status of a request with a file that is too large. */
const PAYLOAD_TOO_LARGE = 413;

/** Properties of {@link SignedDocumentDialog}. */
export interface SignedDocumentDialogProps {
  /** The mandate. */
  readonly mandate: Mandate;
  /** The closed versions, the newest first. */
  readonly versions: readonly ClosedVersion[];
  /**
   * Called after storing.
   *
   * @param document the stored document
   */
  readonly onDone: (document: SignedDocument) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
}

/** A refusal that does not concern the file. */
interface Problem {
  /** The field, if any. */
  readonly field: string | undefined;
  /** The German message. */
  readonly text: string;
}

/**
 * The dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function SignedDocumentDialog(props: SignedDocumentDialogProps): React.JSX.Element {
  const { mandate, versions, onDone, onCancel } = props;
  // A lifted version counts only if there is no other one.
  const latest = (versions.find((version) => !version.lifted) ?? versions[0])?.number;
  const [kind, setKind] = useState<SignedDocumentKind>(
    latest === undefined ? 'SEPA_MANDATE' : 'CERTIFICATE',
  );
  const [label, setLabel] = useState('');
  const [chosenVersion, setChosenVersion] = useState<number | undefined>(undefined);
  const [problem, setProblem] = useState<Problem | undefined>(undefined);
  const [sending, setSending] = useState(false);
  // The mandate can be archived while the page is open; the server then asks for the confirmation.
  const [archived, setArchived] = useState(mandate.status === 'ARCHIVED');
  const file = useLetterChoice();
  // The certificate always belongs to a version, the last one unless chosen otherwise.
  const version = chosenVersion ?? (kind === 'CERTIFICATE' ? latest : undefined);

  /**
   * Shows a refusal where it belongs.
   *
   * @param error the error
   */
  function refuse(error: unknown): void {
    const text = documentProblemText(error);
    const field = error instanceof ApiProblem ? error.fieldErrors[0]?.field : undefined;
    if (field === 'file' || (error instanceof ApiProblem && error.status === PAYLOAD_TOO_LARGE)) {
      file.refuse(text);
    } else {
      setArchived(archived || field === 'confirmed');
      setProblem({ field, text });
    }
  }

  /** Stores the document. */
  async function confirm(): Promise<void> {
    if (file.content === undefined) {
      return;
    }
    setProblem(undefined);
    setSending(true);
    try {
      const details = {
        kind,
        versionNumber: version ?? null,
        label: kind === 'OTHER' ? label.trim() : null,
        confirmed: archived,
      };
      onDone(await storeDocument(mandate.id, details, file.content));
    } catch (error: unknown) {
      refuse(error);
      setSending(false);
    }
  }

  return (
    <ConfirmDialog
      title="Unterschriebenes Dokument ablegen"
      mandateNumber={String(mandate.mandateNumber)}
      policyholder={policyholderName(mandate.content.policyholder)}
      consequences={archived ? [ARCHIVED] : []}
      confirmLabel="Dokument speichern"
      reversible
      confirmDisabled={file.content === undefined || (kind === 'OTHER' && label.trim() === '')}
      sending={sending}
      onConfirm={() => void confirm()}
      onCancel={onCancel}
    >
      <KindField
        kind={kind}
        certificate={latest !== undefined}
        disabled={sending}
        onChange={(changed) => {
          setKind(changed);
          setProblem(undefined);
        }}
      />
      {kind === 'OTHER' && (
        <LabelField
          label={label}
          disabled={sending}
          problem={problem?.field === 'label' ? problem.text : undefined}
          onChange={setLabel}
        />
      )}
      {latest !== undefined && (
        <VersionField
          version={version}
          versions={versions}
          required={kind === 'CERTIFICATE'}
          disabled={sending}
          onChange={setChosenVersion}
        />
      )}
      <ScanField label="Datei" content={CONTENT} choice={file} disabled={sending} />
      {problem !== undefined && problem.field !== 'label' && <p role="alert">{problem.text}</p>}
    </ConfirmDialog>
  );
}

/**
 * The choice of the kind.
 *
 * @param props the properties
 * @param props.kind the chosen kind
 * @param props.certificate whether a certificate can be stored
 * @param props.disabled whether the field is locked
 * @param props.onChange called with the new kind
 * @returns the field
 */
function KindField(props: {
  readonly kind: SignedDocumentKind;
  readonly certificate: boolean;
  readonly disabled: boolean;
  readonly onChange: (kind: SignedDocumentKind) => void;
}): React.JSX.Element {
  const id = useId();
  const kinds = (Object.keys(DOCUMENT_KINDS) as SignedDocumentKind[]).filter(
    (kind) => props.certificate || kind !== 'CERTIFICATE',
  );
  return (
    <div className="field">
      <label htmlFor={id}>Art</label>
      <select
        id={id}
        value={props.kind}
        disabled={props.disabled}
        aria-describedby={props.certificate ? undefined : `${id}-hint`}
        onChange={(event) => {
          props.onChange(event.target.value as SignedDocumentKind);
        }}
      >
        {kinds.map((kind) => (
          <option key={kind} value={kind}>
            {DOCUMENT_KINDS[kind]}
          </option>
        ))}
      </select>
      {!props.certificate && (
        <p id={`${id}-hint`} className="hint">
          {NO_CERTIFICATE}
        </p>
      )}
    </div>
  );
}

/**
 * The label of another document.
 *
 * @param props the properties
 * @param props.label the entered label
 * @param props.disabled whether the field is locked
 * @param props.problem why the server refused it
 * @param props.onChange called with the new label
 * @returns the field
 */
function LabelField(props: {
  readonly label: string;
  readonly disabled: boolean;
  readonly problem: string | undefined;
  readonly onChange: (label: string) => void;
}): React.JSX.Element {
  const id = useId();
  const refused = props.problem !== undefined;
  return (
    <div className="field">
      <label htmlFor={id}>Bezeichnung</label>
      <input
        id={id}
        type="text"
        autoComplete="off"
        maxLength={MAX_LABEL}
        value={props.label}
        disabled={props.disabled}
        aria-invalid={refused}
        aria-describedby={refused ? `${id}-problem` : undefined}
        onChange={(event) => {
          props.onChange(event.target.value);
        }}
      />
      {refused && (
        <p id={`${id}-problem`} className="field-error" role="alert">
          {props.problem}
        </p>
      )}
    </div>
  );
}

/**
 * The choice of the version.
 *
 * @param props the properties
 * @param props.version the chosen version, if any
 * @param props.versions the closed versions, the newest first
 * @param props.required whether the document must belong to a version
 * @param props.disabled whether the field is locked
 * @param props.onChange called with the new version
 * @returns the field
 */
function VersionField(props: {
  readonly version: number | undefined;
  readonly versions: readonly ClosedVersion[];
  readonly required: boolean;
  readonly disabled: boolean;
  readonly onChange: (version: number | undefined) => void;
}): React.JSX.Element {
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>Version</label>
      <select
        id={id}
        value={props.version === undefined ? '' : String(props.version)}
        disabled={props.disabled}
        onChange={(event) => {
          const { value } = event.target;
          props.onChange(value === '' ? undefined : Number(value));
        }}
      >
        {!props.required && <option value="">keine Zuordnung</option>}
        {props.versions.map((version) => (
          <option key={version.number} value={String(version.number)}>
            {versionName(version)}
          </option>
        ))}
      </select>
    </div>
  );
}
