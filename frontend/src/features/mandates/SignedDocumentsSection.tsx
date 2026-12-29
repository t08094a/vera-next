/**
 * Section „Unterschriebene Dokumente“ of the mandate page (044 US1 to US3, contracts/ui.md): list,
 * preview, download, storing and removing. It loads by itself, so the mandate stays usable if the
 * list fails.
 */
import { useEffect, useRef, useState } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDay } from '../../shared/format/date';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { refused, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { saveFile } from '../../shared/ui/saveFile';
import { formatDeadline } from './DeletionDialog';
import { letterDetails } from './lettersApi';
import type { Mandate } from './mandateFormValues';
import { policyholderName } from './policyholderName';
import { SignedDocumentDialog } from './SignedDocumentDialog';
import {
  documentName,
  documentProblemText,
  documentReadProblemText,
  documentTitle,
  downloadDocument,
  listDocuments,
  removeDocument,
  type SignedDocument,
  type SignedDocumentList,
} from './signedDocumentsApi';
import './mandatePages.css';

/** Properties of {@link SignedDocumentsSection}. */
export interface SignedDocumentsSectionProps {
  /** The mandate; the list loads again when its version changes. */
  readonly mandate: Mandate;
}

/** State of the list; while loading again the last list stays visible. */
interface Loaded {
  readonly list?: SignedDocumentList;
  readonly failed: boolean;
}

/** The loaded list with its changes. */
interface Documents extends Loaded {
  /** Loads the list again. */
  readonly reload: () => void;
  /**
   * Takes a change over without a further reading access.
   *
   * @param change the change of the documents
   */
  readonly change: (
    change: (documents: readonly SignedDocument[]) => readonly SignedDocument[],
  ) => void;
}

/**
 * Loads the documents of a mandate.
 *
 * @param mandate the mandate
 * @returns the list and its changes
 */
function useDocuments(mandate: Mandate): Documents {
  const { id, version } = mandate;
  const [loaded, setLoaded] = useState<Loaded>({ failed: false });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let current = true;
    listDocuments(id).then(
      (list) => {
        if (current) {
          setLoaded({ list, failed: false });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setLoaded({ failed: true });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [id, version, attempt]);

  /** Loads the list again. */
  function reload(): void {
    setAttempt((count) => count + 1);
  }

  /**
   * Takes a change over.
   *
   * @param changed the documents after the change
   */
  function change(
    changed: (documents: readonly SignedDocument[]) => readonly SignedDocument[],
  ): void {
    setLoaded((state) =>
      state.list === undefined
        ? state
        : { ...state, list: { ...state.list, documents: [...changed(state.list.documents)] } },
    );
  }

  return { ...loaded, reload, change };
}

/**
 * The section.
 *
 * @param props the properties
 * @returns the section
 */
export function SignedDocumentsSection(props: SignedDocumentsSectionProps): React.JSX.Element {
  const { mandate } = props;
  const { list, failed, reload, change } = useDocuments(mandate);
  const [storing, setStoring] = useState(false);
  const [result, setResult] = useState<Result | undefined>(undefined);
  const message = useRef<HTMLParagraphElement>(null);

  useEffect(() => {
    // The button that opened the dialog may be gone, so the result gets the focus.
    if (result !== undefined) {
      message.current?.focus();
    }
  }, [result]);

  return (
    <section aria-label="Unterschriebene Dokumente" className="box">
      <h2>Unterschriebene Dokumente</h2>
      {list === undefined && !failed && <p aria-busy="true">Dokumente werden geladen …</p>}
      {failed && (
        <>
          <p role="alert">Die unterschriebenen Dokumente konnten nicht geladen werden.</p>
          <button type="button" onClick={reload}>
            Erneut laden
          </button>
        </>
      )}
      {result !== undefined && (
        <p
          ref={message}
          role="status"
          tabIndex={-1}
          className={result.failed ? 'failure' : 'success'}
        >
          {result.text}
        </p>
      )}
      {list?.documents.length === 0 && <p>Noch kein unterschriebenes Dokument abgelegt.</p>}
      {list !== undefined && list.documents.length > 0 && (
        <ul className="versions">
          {list.documents.map((document) => (
            <DocumentItem
              key={document.id}
              mandate={mandate}
              document={document}
              onStart={() => {
                setResult(undefined);
              }}
              onRemoved={() => {
                change((documents) => documents.filter((other) => other.id !== document.id));
                setResult(succeeded('Das Dokument ist entfernt.'));
              }}
              onMissing={(problem) => {
                setResult(refused(problem));
                reload();
              }}
            />
          ))}
        </ul>
      )}
      {list?.addable === true && (
        <div className="actions print-hidden">
          <button
            type="button"
            onClick={() => {
              setResult(undefined);
              setStoring(true);
            }}
          >
            Dokument ablegen
          </button>
        </div>
      )}
      {storing && list !== undefined && (
        <SignedDocumentDialog
          mandate={mandate}
          versions={list.versions}
          onDone={(document) => {
            change((documents) => [document, ...documents]);
            setStoring(false);
            setResult(succeeded('Das Dokument ist abgelegt.'));
          }}
          onCancel={() => {
            setStoring(false);
          }}
        />
      )}
    </section>
  );
}

/** Properties of {@link DocumentItem}. */
interface DocumentItemProps {
  /** The mandate. */
  readonly mandate: Mandate;
  /** The document. */
  readonly document: SignedDocument;
  /** Called when an action starts, so the message of the last one disappears. */
  readonly onStart: () => void;
  /** Called after the document was removed. */
  readonly onRemoved: () => void;
  /**
   * Called if the server no longer has the document.
   *
   * @param problem the German message
   */
  readonly onMissing: (problem: string) => void;
}

/**
 * One document with its actions.
 *
 * @param props the properties
 * @returns the list item
 */
function DocumentItem(props: DocumentItemProps): React.JSX.Element {
  const { mandate, document, onStart, onRemoved, onMissing } = props;
  const preview = useDocumentPreview();
  const [removing, setRemoving] = useState(false);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const name = documentName(document);
  const stored = `abgelegt am ${formatDay(document.storedAt)}`;
  const removableUntil = document.removableUntil ?? undefined;

  /**
   * Fetches the document; every call stands in the log as a reading access.
   *
   * @returns the document with the name for saving
   */
  async function load(): Promise<PreviewFile> {
    const file = await downloadDocument(mandate.id, document.id);
    return {
      blob: file.blob,
      fileName: file.fileName ?? `Dokument-${String(mandate.mandateNumber)}`,
    };
  }

  /** Shows the document above the page; it comes from someone else (032 FR-021). */
  function view(): void {
    const { versionNumber } = document;
    onStart();
    setProblem(undefined);
    preview.open({
      title: documentTitle(document),
      details: [
        `Mandat ${String(mandate.mandateNumber)}`,
        ...(versionNumber === null || versionNumber === undefined
          ? []
          : [`Version ${String(versionNumber)}`]),
        stored,
      ],
      origin: 'FOREIGN',
      load,
      describeProblem: documentReadProblemText,
    });
  }

  /**
   * Runs a request and shows why it failed.
   *
   * @param request the request
   * @param describe describes an error of this request
   */
  async function run(
    request: () => Promise<void>,
    describe: (error: unknown) => string,
  ): Promise<void> {
    onStart();
    setBusy(true);
    setProblem(undefined);
    try {
      await request();
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.code === 'NOT_FOUND') {
        onMissing(describe(error));
      } else {
        setProblem(describe(error));
      }
    } finally {
      setBusy(false);
    }
  }

  /** Downloads the document without a preview. */
  async function download(): Promise<void> {
    const file = await load();
    saveFile(file.blob, file.fileName);
  }

  /** Removes the document after the confirmation. */
  async function remove(): Promise<void> {
    setRemoving(false);
    await removeDocument(mandate.id, document.id);
    onRemoved();
  }

  return (
    <li>
      <button type="button" className="link" disabled={busy} onClick={view}>
        {`${name} (${letterDetails(document)})`}
      </button>
      <span>{stored}</span>
      <span className="actions print-hidden">
        <button
          type="button"
          aria-label={`${name} herunterladen`}
          disabled={busy}
          onClick={() => void run(download, documentReadProblemText)}
        >
          Herunterladen
        </button>
        {document.removable && (
          <button
            type="button"
            aria-label={`${name} entfernen`}
            disabled={busy}
            onClick={() => {
              setRemoving(true);
            }}
          >
            Entfernen
          </button>
        )}
        {removableUntil !== undefined && (
          <span className="hint">möglich bis {formatDeadline(removableUntil)} Uhr</span>
        )}
      </span>
      {problem !== undefined && <span role="alert">{problem}</span>}
      {preview.dialog}
      {removing && (
        <ConfirmDialog
          title="Dokument entfernen"
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          subject={name}
          consequences={['Die Datei wird gelöscht.']}
          confirmLabel="Dokument entfernen"
          onConfirm={() => void run(remove, documentProblemText)}
          onCancel={() => {
            setRemoving(false);
          }}
        />
      )}
    </li>
  );
}
