/**
 * Page `/verwaltung/positionsvorlagen`: the catalog of templates for positions (037 US2, US3;
 * FR-001 to FR-004, FR-012 to FR-016; contracts/ui.md).
 *
 * Templates are the same for all trusted persons and hold no data of mandates. They are withdrawn,
 * never deleted, so nothing here is final and no renewed login is needed (037 research R6). Search
 * and area work in the browser only.
 */
import { useEffect, useId, useRef, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { refused, ResultMessage, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';
import { KIND_LABELS } from '../mandates/positionsApi';
import {
  areaLabel,
  propertiesText,
  searchTemplates,
  templateAreas,
} from '../mandates/positionTemplates';
import { NO_FILTER, TemplateFilter } from '../mandates/TemplateFilter';
import { AdminPage } from './AdminPage';
import { PositionTemplateDialog } from './PositionTemplateDialog';
import { PositionTemplateHistory } from './PositionTemplateHistory';
import {
  adoptLegacyTemplates,
  getAdminPositionTemplates,
  getPositionTemplateHistory,
  templateProblemText,
  togglePositionTemplate,
  type AdminPositionTemplate,
  type AdminPositionTemplates,
  type PositionTemplateHistoryEntry,
} from './positionTemplatesApi';

/** Templates shown at once. */
const PAGE_SIZE = 50;

/** What is open above the page. */
type Open =
  | { readonly kind: 'form'; readonly template: AdminPositionTemplate | undefined }
  | { readonly kind: 'legacy' };

/**
 * The page.
 *
 * @returns the page
 */
export function PositionTemplatesPage(): React.JSX.Element {
  const [catalog, setCatalog] = useState<AdminPositionTemplates | undefined>(undefined);
  const [history, setHistory] = useState<readonly PositionTemplateHistoryEntry[]>([]);
  const [message, setMessage] = useState<Result | undefined>(undefined);
  const [open, setOpen] = useState<Open | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const [reloads, setReloads] = useState(0);
  const listHeading = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    let active = true;
    Promise.all([getAdminPositionTemplates(), getPositionTemplateHistory()]).then(
      ([loaded, entries]) => {
        if (active) {
          setCatalog(loaded);
          setHistory(entries);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused('Die Vorlagen konnten nicht geladen werden.'));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Shows what an action led to and loads the current state.
   *
   * @param result the result
   */
  function finish(result: Result): void {
    setOpen(undefined);
    setSending(false);
    setMessage(result);
    setReloads((count) => count + 1);
  }

  /**
   * Runs an action of the page and shows its result.
   *
   * @param action the action; its text is the message
   */
  async function run(action: () => Promise<string>): Promise<void> {
    setSending(true);
    setMessage(undefined);
    try {
      finish(succeeded(await action()));
    } catch (error: unknown) {
      if (!(error instanceof SessionEndedError)) {
        finish(refused(templateProblemText(error, false)));
      }
    }
  }

  /**
   * Withdraws a template or offers it again. The pressed button disappears with its row, so the focus
   * goes to the heading of the list.
   *
   * @param template the template
   */
  function toggle(template: AdminPositionTemplate): void {
    listHeading.current?.focus();
    void run(async () => {
      await togglePositionTemplate(template);
      return `Die Vorlage „${template.title}“ wurde ${template.active ? 'zurückgezogen' : 'wieder aufgenommen'}.`;
    });
  }

  return (
    <AdminPage>
      <h1>Positionsvorlagen</h1>
      <p>
        Aus diesen Vorlagen wählen die Vertrauenspersonen beim Hinzufügen einer Position. Änderungen
        gelten sofort für alle Vertrauenspersonen; bestehende Positionen bleiben, wie sie sind.
      </p>
      <p className="notice">Bitte keine Namen von Mitgliedern in Titel eintragen.</p>
      <ResultMessage result={message} />
      {catalog !== undefined && (
        <>
          <div className="actions">
            <button
              type="button"
              className="primary"
              onClick={() => {
                setMessage(undefined);
                setOpen({ kind: 'form', template: undefined });
              }}
            >
              Vorlage hinzufügen
            </button>
            {!catalog.legacyListComplete && (
              <button
                type="button"
                onClick={() => {
                  setMessage(undefined);
                  setOpen({ kind: 'legacy' });
                }}
              >
                Liste des Altsystems übernehmen
              </button>
            )}
          </div>
          <TemplateTable
            templates={catalog.templates}
            heading={listHeading}
            disabled={sending}
            onEdit={(template) => {
              setMessage(undefined);
              setOpen({ kind: 'form', template });
            }}
            onToggle={toggle}
          />
          <PositionTemplateHistory entries={history} />
        </>
      )}
      {open?.kind === 'form' && (
        <PositionTemplateDialog
          stored={open.template}
          onSaved={(title) => {
            finish(succeeded(`Die Vorlage „${title}“ wurde gespeichert.`));
          }}
          onOutdated={(text) => {
            finish(refused(text));
          }}
          onCancel={() => {
            setOpen(undefined);
          }}
        />
      )}
      {open?.kind === 'legacy' && (
        <ConfirmDialog
          title="Liste des Altsystems übernehmen"
          consequences={[
            'Alle Vorlagen des Altsystems, die noch fehlen, werden in den Katalog aufgenommen.',
            'Vorhandene Vorlagen bleiben unverändert.',
            'Nicht benötigte Vorlagen können Sie danach zurückziehen.',
          ]}
          confirmLabel="Liste übernehmen"
          reversible
          sending={sending}
          onConfirm={() =>
            void run(async () => {
              const added = await adoptLegacyTemplates();
              return added === 1
                ? '1 Vorlage wurde übernommen.'
                : `${String(added)} Vorlagen wurden übernommen.`;
            })
          }
          onCancel={() => {
            setOpen(undefined);
          }}
        />
      )}
    </AdminPage>
  );
}

/** Properties of {@link TemplateTable}. */
interface TemplateTableProps {
  /** The whole catalog. */
  readonly templates: readonly AdminPositionTemplate[];
  /** The heading, for the focus. */
  readonly heading: React.RefObject<HTMLHeadingElement | null>;
  /** Whether an action is running. */
  readonly disabled: boolean;
  /**
   * Opens the form.
   *
   * @param template the template
   */
  readonly onEdit: (template: AdminPositionTemplate) => void;
  /**
   * Withdraws a template or offers it again.
   *
   * @param template the template
   */
  readonly onToggle: (template: AdminPositionTemplate) => void;
}

/**
 * The list of templates with search and area.
 *
 * @param props the properties
 * @returns the section
 */
function TemplateTable(props: TemplateTableProps): React.JSX.Element {
  const { templates, heading, disabled, onEdit, onToggle } = props;
  const titleId = useId();
  const [filter, setFilter] = useState(NO_FILTER);
  const [withdrawn, setWithdrawn] = useState(false);
  const [limit, setLimit] = useState(PAGE_SIZE);
  const visible = templates.filter((template) => withdrawn || template.active);
  const hits = searchTemplates(visible, filter.text, filter.area);
  const shown = hits.slice(0, limit);
  return (
    <section aria-labelledby={titleId}>
      <h2 id={titleId} ref={heading} tabIndex={-1}>
        Vorlagen
      </h2>
      <TemplateFilter
        filter={filter}
        areas={templateAreas(templates)}
        onChange={(changed) => {
          setFilter(changed);
          setLimit(PAGE_SIZE);
        }}
      />
      <label>
        <input
          type="checkbox"
          checked={withdrawn}
          onChange={(event) => {
            setWithdrawn(event.target.checked);
          }}
        />
        Auch zurückgezogene zeigen
      </label>
      <p role="status">
        {hits.length === 0
          ? visible.length === 0
            ? 'Der Katalog ist noch leer.'
            : 'Keine Vorlage passt zu dieser Auswahl.'
          : `${String(shown.length)} von ${String(hits.length)} Vorlagen`}
      </p>
      {shown.length > 0 && (
        <TableScroll label="Tabelle der Vorlagen">
          <table aria-labelledby={titleId}>
            <thead>
              <tr>
                <th scope="col">Titel</th>
                <th scope="col">Bereich</th>
                <th scope="col">Art</th>
                <th scope="col">Eigenschaften</th>
                <th scope="col">
                  <span className="visually-hidden">Aktionen</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {shown.map((template) => (
                <tr key={template.id}>
                  <th scope="row">
                    {template.title}
                    {!template.active && (
                      <>
                        {' '}
                        <span className="badge">zurückgezogen</span>
                      </>
                    )}
                  </th>
                  <td>{areaLabel(template)}</td>
                  <td>{KIND_LABELS[template.kind]}</td>
                  <td>{propertiesText(template)}</td>
                  <td>
                    <div className="actions">
                      {template.active && (
                        <button
                          type="button"
                          aria-label={`Vorlage „${template.title}“ bearbeiten`}
                          disabled={disabled}
                          onClick={() => {
                            onEdit(template);
                          }}
                        >
                          Bearbeiten
                        </button>
                      )}
                      <button
                        type="button"
                        aria-label={`Vorlage „${template.title}“ ${template.active ? 'zurückziehen' : 'wieder aufnehmen'}`}
                        disabled={disabled}
                        onClick={() => {
                          onToggle(template);
                        }}
                      >
                        {template.active ? 'Zurückziehen' : 'Wieder aufnehmen'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
      {hits.length > shown.length && (
        <button
          type="button"
          onClick={() => {
            setLimit((current) => current + PAGE_SIZE);
          }}
        >
          Weitere anzeigen
        </button>
      )}
    </section>
  );
}
