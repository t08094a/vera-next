/**
 * Page „Anlagen zum Antrag“ of the administration (041 US1, FR-010 to FR-015; 043 US1, FR-010 to
 * FR-014; contracts/ui.md).
 *
 * Administrators maintain the text of each annex, for the product information sheet the fields of the
 * EU layout. Publishing makes a new version with a renewed login;
 * earlier versions stay readable, because members received them. There are no drafts: nothing typed
 * here stays in the browser.
 */
import { Fragment, useId, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { Modal } from '../../shared/ui/Modal';
import { refused, ResultMessage, type Result } from '../../shared/ui/ResultMessage';
import { Renewal } from '../auth/Renewal';
import { AdminPage } from './AdminPage';
import {
  ANNEX_NAMES,
  getAnnexTexts,
  getAnnexTextVersion,
  publishAnnexText,
  sampleAnnex,
  type AnnexContent,
  type AnnexKind,
  type AnnexText,
  type AnnexTexts,
  type AnnexTextState,
} from './annexesApi';
import { AnnexTextForm } from './AnnexTextForm';
import { adminProblemText } from './problems';
import { EMPTY_SHEET, SHEET_FIELDS } from './productSheet';
import { ProductSheetForm } from './ProductSheetForm';
import { samplePreview } from './sampleDocument';
import { useRuleSetting } from './useRuleSetting';

/** Messages of the field errors by code; the whole sheet has its own limit (043 FR-012). */
const CODE_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte einen Text eingeben.',
  TOO_LONG: 'Der Text ist zu lang. Die Grenze steht unter dem Feld.',
  'sheet:TOO_LONG': 'Das Blatt ist zu lang. Zusammen sind 20.000 Zeichen erlaubt.',
  TOO_MANY_LINES: 'Der Text hat zu viele Zeilen.',
  ITEM_REQUIRED: 'Hier braucht es mindestens einen Punkt, also eine Zeile, die mit „- “ beginnt.',
  TOO_MANY_PAGES: 'Das Blatt hat mehr als drei Seiten. Bitte kürzen.',
  INVALID_CHARACTERS:
    'Der Text enthält Zeichen, die sich nicht drucken lassen, zum Beispiel Emojis oder Tabulatoren.',
};

/** Messages of this page that replace the general ones. */
const PROBLEM_MESSAGES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte den Text prüfen.',
  STALE_VERSION:
    'Der Text wurde inzwischen von jemand anderem geändert. Ihre Eingabe steht noch im Feld. Die neue Fassung steht unter „Fassungen“.',
  USAGE_LIMIT_EXCEEDED:
    'Sie haben heute bereits 50-mal veröffentlicht. Bitte versuchen Sie es morgen erneut.',
};

/** Does nothing: the form keeps what was typed, whatever is loaded. */
function keepForm(): void {
  // The state of the page is taken from the hook.
}

/**
 * The number of the current version.
 *
 * @param annexes the annexes
 * @param kind the annex
 * @returns the number, 0 without a text
 */
function currentNumber(annexes: AnnexTexts, kind: AnnexKind): number {
  return annexes.annexes.find((annex) => annex.kind === kind)?.current?.number ?? 0;
}

/**
 * The page.
 *
 * @returns the page
 */
export function AnnexesPage(): React.JSX.Element {
  const [editing, setEditing] = useState<AnnexKind>();
  const setting = useRuleSetting<AnnexTexts>({
    load: getAnnexTexts,
    onRules: keepForm,
    codeMessages: CODE_MESSAGES,
    problemMessages: PROBLEM_MESSAGES,
  });
  const preview = useDocumentPreview();
  const { loaded } = setting;

  /**
   * Publishes the content of an annex and closes its form.
   *
   * @param kind the annex
   * @param content the typed content
   */
  async function publish(kind: AnnexKind, content: AnnexContent): Promise<void> {
    if (loaded === undefined) {
      return;
    }
    const before = currentNumber(loaded, kind);
    await setting.save(
      async () => {
        const saved = await publishAnnexText(kind, content, before);
        setEditing(undefined);
        return { annexes: loaded.annexes.map((annex) => (annex.kind === kind ? saved : annex)) };
      },
      (saved) => {
        const number = currentNumber(saved, kind);
        return number === before
          ? 'Der Text ist unverändert. Es gibt keine neue Fassung.'
          : `Fassung ${String(number)} ist veröffentlicht und gilt ab sofort.`;
      },
    );
  }

  /**
   * Shows a sample with the typed content; a rejected text is reported at its field.
   *
   * @param kind the annex
   * @param content the typed content
   */
  async function sample(kind: AnnexKind, content: AnnexContent): Promise<void> {
    await setting.attempt(() =>
      preview.openLoaded(
        samplePreview(async () => {
          const file = await sampleAnnex(kind, content);
          return {
            blob: file.blob,
            fileName: file.fileName ?? `Probedokument-${ANNEX_NAMES[kind]}.pdf`,
          };
        }),
      ),
    );
  }

  /** Closes the form without publishing. */
  function cancel(): void {
    setting.clear();
    setEditing(undefined);
  }

  /**
   * The form of an annex, for the product information sheet with the fields of the EU layout.
   *
   * @param annex the annex
   * @returns the form
   */
  function form(annex: AnnexTextState): React.JSX.Element {
    const { kind, current } = annex;
    return kind === 'PRODUCT_INFORMATION' ? (
      <ProductSheetForm
        sheet={current?.sheet ?? EMPTY_SHEET}
        errors={setting.fieldErrors}
        ready={setting.ready}
        onPublish={(sheet) => publish(kind, { sheet })}
        onSample={(sheet) => sample(kind, { sheet })}
        onCancel={cancel}
      />
    ) : (
      <AnnexTextForm
        kind={kind}
        text={current?.text ?? ''}
        error={setting.fieldErrors.text}
        ready={setting.ready}
        onPublish={(text) => publish(kind, { text })}
        onSample={(text) => sample(kind, { text })}
        onCancel={cancel}
      />
    );
  }

  return (
    <AdminPage>
      <h1>Anlagen zum Antrag</h1>
      <p>
        Diese Texte erhalten alle Mitglieder. Bitte keine Angaben zu einzelnen Personen eintragen.
        Name, Anschrift und Mandatsnummer setzt VERA selbst ein, beim SEPA-Lastschriftmandat auch
        Zahlungsempfänger, Gläubiger-ID und Bankverbindung.
      </p>
      <ResultMessage result={setting.message} />
      <Renewal
        {...setting.renewal}
        purpose="Vor dem Veröffentlichen bitte erneut mit Passwort und Passkey anmelden."
      />
      {loaded?.annexes.map((annex) => (
        <AnnexSection
          key={annex.kind}
          annex={annex}
          idle={editing !== undefined}
          onEdit={() => {
            setting.clear();
            setEditing(annex.kind);
          }}
          form={editing === annex.kind ? form(annex) : undefined}
        />
      ))}
      {preview.dialog}
    </AdminPage>
  );
}

/** Properties of {@link AnnexSection}. */
interface AnnexSectionProps {
  /** The annex. */
  readonly annex: AnnexTextState;
  /** Whether a form is open, so that no second one can be opened. */
  readonly idle: boolean;
  /** Opens the form. */
  readonly onEdit: () => void;
  /** The open form of this annex. */
  readonly form: React.JSX.Element | undefined;
}

/**
 * One annex with its state, its versions and the form.
 *
 * @param props the properties
 * @returns the section
 */
function AnnexSection(props: AnnexSectionProps): React.JSX.Element {
  const { annex, idle, onEdit, form } = props;
  const id = useId();
  const name = ANNEX_NAMES[annex.kind];
  const { current } = annex;
  return (
    <section aria-labelledby={id} className="box">
      <h2 id={id}>{name}</h2>
      <p>
        {current === null
          ? 'Noch kein Text. Diese Anlage lässt sich nicht ausgeben.'
          : `Fassung ${String(current.number)}, gültig seit ${formatDateTime(current.publishedAt)}`}
      </p>
      {annex.kind === 'PRODUCT_INFORMATION' && current?.text !== undefined && (
        <p role="note" className="notice">
          Diese Fassung ist ein einfacher Text. Im EU-Layout erscheint das Blatt, sobald Sie es neu
          eingeben und veröffentlichen.
        </p>
      )}
      <div className="actions">
        <button
          type="button"
          disabled={idle}
          aria-label={`${name}: ${current === null ? 'Text eingeben' : 'Bearbeiten'}`}
          onClick={onEdit}
        >
          {current === null ? 'Text eingeben' : 'Bearbeiten'}
        </button>
      </div>
      {form}
      {annex.versions.length > 0 && <Versions annex={annex} />}
    </section>
  );
}

/**
 * All versions of an annex, folded; each can be read (FR-011).
 *
 * @param props the properties
 * @param props.annex the annex
 * @returns the list
 */
function Versions({ annex }: { readonly annex: AnnexTextState }): React.JSX.Element {
  const [shown, setShown] = useState<AnnexText>();
  const [message, setMessage] = useState<Result>();
  const name = ANNEX_NAMES[annex.kind];

  /**
   * Loads a version and shows it.
   *
   * @param number its number
   */
  async function view(number: number): Promise<void> {
    setMessage(undefined);
    try {
      setShown(await getAnnexTextVersion(annex.kind, number));
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        setMessage(refused(adminProblemText(error)));
      }
    }
  }

  return (
    <details>
      <summary>Fassungen</summary>
      <ResultMessage result={message} />
      <ul>
        {annex.versions.map(({ number, publishedAt }) => (
          <li key={number}>
            Fassung {number}, veröffentlicht {formatDateTime(publishedAt)}{' '}
            <button
              type="button"
              aria-label={`Ansehen, ${name}, Fassung ${String(number)}`}
              onClick={() => void view(number)}
            >
              Ansehen
            </button>
          </li>
        ))}
      </ul>
      {shown !== undefined && (
        <VersionText
          title={`${name}, Fassung ${String(shown.number)}`}
          version={shown}
          onClose={() => {
            setShown(undefined);
          }}
        />
      )}
    </details>
  );
}

/** Properties of {@link VersionText}. */
interface VersionTextProps {
  /** Title of the dialog. */
  readonly title: string;
  /** The version. */
  readonly version: AnnexText;
  /** Closes the dialog. */
  readonly onClose: () => void;
}

/**
 * The text of a version as it was typed.
 *
 * @param props the properties
 * @returns the dialog
 */
function VersionText(props: VersionTextProps): React.JSX.Element {
  const { title, version, onClose } = props;
  return (
    <Modal
      title={title}
      onKeyDown={(event) => {
        if (event.key === 'Escape') {
          event.preventDefault();
          event.stopPropagation();
          onClose();
        }
      }}
    >
      <p>Veröffentlicht {formatDateTime(version.publishedAt)}</p>
      {version.sheet === undefined ? (
        <div className="preserve-lines">{version.text}</div>
      ) : (
        <dl>
          {SHEET_FIELDS.map(({ key, label }) => (
            <Fragment key={key}>
              <dt>{label}</dt>
              <dd className="preserve-lines">{version.sheet?.[key]}</dd>
            </Fragment>
          ))}
        </dl>
      )}
      <div className="dialog-actions">
        <button type="button" onClick={onClose}>
          Schließen
        </button>
      </div>
    </Modal>
  );
}
