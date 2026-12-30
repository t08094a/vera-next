/**
 * Dialog to add or change a template for positions (037 US2, FR-001, FR-002; contracts/ui.md).
 */
import {
  savePositionTemplate,
  templateProblemText,
  type AdminPositionTemplate,
} from './positionTemplatesApi';
import { TemplateFormDialog } from './TemplateFormDialog';

/** Refusals after which the shown template is out of date. */
const OUTDATED: readonly string[] = ['STALE_VERSION', 'NOT_ACTIVE', 'NOT_FOUND'];

/** Properties of {@link PositionTemplateDialog}. */
export interface PositionTemplateDialogProps {
  /** The template to change; undefined for a new one. */
  readonly stored: AdminPositionTemplate | undefined;
  /**
   * Called after saving.
   *
   * @param title the saved title
   */
  readonly onSaved: (title: string) => void;
  /**
   * Called if the template changed meanwhile; nothing was saved.
   *
   * @param message what happened
   */
  readonly onOutdated: (message: string) => void;
  /** Called on cancel; nothing was saved. */
  readonly onCancel: () => void;
}

/**
 * The dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function PositionTemplateDialog(props: PositionTemplateDialogProps): React.JSX.Element {
  const { stored, onSaved, onOutdated, onCancel } = props;
  return (
    <TemplateFormDialog
      title={stored === undefined ? 'Vorlage hinzufügen' : 'Vorlage bearbeiten'}
      submitLabel="Speichern"
      initial={stored}
      outdated={OUTDATED}
      save={(input) => savePositionTemplate(stored, input)}
      problemText={(error) => templateProblemText(error, true)}
      onSaved={onSaved}
      onOutdated={onOutdated}
      onCancel={onCancel}
    />
  );
}
