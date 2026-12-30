/**
 * Assigns rows of the evaluation to a template that exists or is created with it (048 US4, FR-017,
 * FR-018; contracts/ui.md: „Sonstige Positionen“).
 */
import { useRef, useState } from 'react';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { Modal } from '../../shared/ui/Modal';
import { refused, succeeded, type Result } from '../../shared/ui/ResultMessage';
import { TemplateFormDialog, type InitialTemplate } from '../admin/TemplateFormDialog';
import { areaLabel, type PositionTemplate } from '../mandates/positionTemplates';
import {
  assignOtherPositions,
  otherPositionsProblemText,
  OUTDATED_CODES,
  positionsText,
  type OtherPositionsRow,
} from './otherPositionsApi';
import { TemplateChoice } from './TemplateChoice';

/** Properties of {@link AssignmentDialog}. */
export interface AssignmentDialogProps {
  /** The first chosen row; its title is the suggestion. */
  readonly first: OtherPositionsRow;
  /** All chosen rows, of one sum. */
  readonly rows: readonly OtherPositionsRow[];
  /**
   * Called when the evaluation has to be loaded again.
   *
   * @param result what happened
   */
  readonly onDone: (result: Result) => void;
  /** Called on cancel; nothing was assigned. */
  readonly onCancel: () => void;
}

/**
 * The properties a new template starts with: those the rows have in common.
 *
 * @param first the first chosen row
 * @param rows all chosen rows
 * @returns the properties
 */
function initialTemplate(
  first: OtherPositionsRow,
  rows: readonly OtherPositionsRow[],
): InitialTemplate {
  const { insuredSum, title, group } = first;
  const kind = insuredSum === 'harvestValue' ? 'HARVEST' : 'GENERAL';
  const common = group !== undefined && rows.every((row) => row.group === group);
  return common ? { insuredSum, title, kind, group } : { insuredSum, title, kind };
}

/**
 * The dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function AssignmentDialog(props: AssignmentDialogProps): React.JSX.Element {
  const { first, rows, onDone, onCancel } = props;
  const [creating, setCreating] = useState(false);
  const [template, setTemplate] = useState<PositionTemplate | undefined>(undefined);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  // A ref, because the message after saving comes from the same call as the request.
  const assigned = useRef(0);

  /**
   * Assigns to the chosen template.
   *
   * @param chosen the template
   */
  async function assign(chosen: PositionTemplate): Promise<void> {
    setProblem(undefined);
    setSending(true);
    try {
      const count = await assignOtherPositions(rows, { templateId: chosen.id });
      onDone(succeeded(resultText(count, chosen.title)));
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      const message = otherPositionsProblemText(error);
      if (error instanceof ApiProblem && OUTDATED_CODES.includes(error.code)) {
        onDone(refused(message));
        return;
      }
      setProblem(message);
      setSending(false);
    }
  }

  if (creating) {
    return (
      <TemplateFormDialog
        title="Neuer Vorlage zuordnen"
        submitLabel="Vorlage anlegen und zuordnen"
        initial={initialTemplate(first, rows)}
        fixedSum
        outdated={OUTDATED_CODES}
        save={async (input) => {
          assigned.current = await assignOtherPositions(rows, { template: input });
        }}
        problemText={otherPositionsProblemText}
        onSaved={(title) => {
          onDone(succeeded(resultText(assigned.current, title)));
        }}
        onOutdated={(message) => {
          onDone(refused(message));
        }}
        onCancel={onCancel}
      >
        <ChosenRows rows={rows} />
      </TemplateFormDialog>
    );
  }
  return (
    <Modal title="Vorlage zuordnen">
      <form
        noValidate
        autoComplete="off"
        onSubmit={(event) => {
          event.preventDefault();
          if (template === undefined) {
            setProblem('Bitte wählen Sie eine Vorlage oder legen Sie eine neue an.');
            return;
          }
          void assign(template);
        }}
      >
        <ChosenRows rows={rows} />
        <TemplateChoice
          insuredSum={first.insuredSum}
          term={first.title}
          chosen={template?.id}
          onChoose={setTemplate}
        />
        {problem !== undefined && <p role="alert">{problem}</p>}
        <div className="dialog-actions">
          <button type="button" disabled={sending} onClick={onCancel}>
            Abbrechen
          </button>
          <button
            type="button"
            disabled={sending}
            onClick={() => {
              setCreating(true);
            }}
          >
            Neue Vorlage
          </button>
          <button type="submit" className="primary" disabled={sending}>
            Zuordnen
          </button>
        </div>
      </form>
    </Modal>
  );
}

/**
 * The message after an assignment.
 *
 * @param count the number of positions
 * @param title the title of the template
 * @returns the text
 */
function resultText(count: number, title: string): string {
  return `${positionsText(count)} der Vorlage „${title}“ zugeordnet.`;
}

/**
 * Names the chosen rows, also those a search hides at the moment.
 *
 * @param props the properties
 * @param props.rows the rows
 * @returns the list with what an assignment changes
 */
function ChosenRows({ rows }: { readonly rows: readonly OtherPositionsRow[] }): React.JSX.Element {
  return (
    <>
      <p>
        Die Positionen werden nur mit der Vorlage verknüpft. Mandate, Beträge und
        Versicherungsscheine bleiben unverändert.
      </p>
      <ul>
        {rows.map((row) => (
          <li key={`${row.group ?? ''}/${row.key}`}>
            {row.title}, {areaLabel(row)}: {positionsText(row.count)}
          </li>
        ))}
      </ul>
    </>
  );
}
