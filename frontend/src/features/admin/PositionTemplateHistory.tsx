/**
 * History of the catalog of templates (037 FR-014; contracts/ui.md).
 */
import { useId } from 'react';
import { formatDateTime } from '../../shared/format/date';
import { TableScroll } from '../../shared/ui/TableScroll';
import { CROP_TYPES } from '../mandates/harvest';
import { SUM_FIELDS } from '../mandates/mandateFormValues';
import { kindLabel, type GroupKind } from '../mandates/positionGroups';
import { KIND_LABELS, MACHINE_TYPES, MEASURE_UNITS, VEHICLE_TYPES } from '../mandates/positionsApi';
import { sumLabel } from '../mandates/sumGroups';
import type { PositionTemplateHistoryEntry } from './positionTemplatesApi';

/** One changed field. */
type Change = PositionTemplateHistoryEntry['changes'][number];

/** Labels of the actions. */
const ACTIONS: Readonly<Record<PositionTemplateHistoryEntry['action'], string>> = {
  CREATED: 'angelegt',
  CHANGED: 'geändert',
  WITHDRAWN: 'zurückgezogen',
  RESTORED: 'wieder aufgenommen',
  LEGACY_LIST_ADOPTED: 'Liste des Altsystems übernommen',
  PROPOSAL_ACCEPTED: 'aus einem Vorschlag angelegt',
  PROPOSAL_MERGED: 'Vorschlag zusammengeführt',
  PROPOSAL_REJECTED: 'Vorschlag abgelehnt',
  POSITIONS_ASSIGNED: 'freie Positionen zugeordnet',
  ASSIGNMENTS_REMOVED: 'Zuordnung aufgehoben',
};

/** Labels of the fields. */
const FIELDS: Readonly<Record<Change['field'], string>> = {
  insuredSum: 'Summe',
  group: 'Raum oder Stall',
  title: 'Titel',
  kind: 'Art',
  machineType: 'Maschinenart',
  vehicleType: 'Fahrzeugart',
  cropType: 'Fruchtart',
  measureUnit: 'Einheit der Menge',
};

/** Labels of the stored constants by field; a title is shown as it is. */
const VALUES: Readonly<Partial<Record<Change['field'], ReadonlyMap<string, string>>>> = {
  insuredSum: new Map(SUM_FIELDS.map((sum) => [sum, sumLabel(sum)])),
  kind: new Map(Object.entries(KIND_LABELS)),
  machineType: new Map(MACHINE_TYPES.map(({ value, label }) => [value, label])),
  vehicleType: new Map(VEHICLE_TYPES.map(({ value, label }) => [value, label])),
  cropType: new Map(CROP_TYPES.map(({ code, label }) => [code, label])),
  measureUnit: new Map(MEASURE_UNITS.map(({ value, label }) => [value, label])),
};

/**
 * A stored value as text.
 *
 * @param field the field
 * @param value the value, if any
 * @returns the label in quotation marks, or „leer“
 */
function valueText(field: Change['field'], value: string | null | undefined): string {
  if (value === null || value === undefined) {
    return 'leer';
  }
  const label = field === 'group' ? kindLabel(value as GroupKind) : VALUES[field]?.get(value);
  return `„${label ?? value}“`;
}

/**
 * A changed field as text.
 *
 * @param change the change
 * @param created whether the template was new, so it had no values before
 * @returns for example „Titel: „Grubber“, bisher „Kultivator““
 */
function changeText(change: Change, created: boolean): string {
  const after = `${FIELDS[change.field]}: ${valueText(change.field, change.after)}`;
  return created ? after : `${after}, bisher ${valueText(change.field, change.before)}`;
}

/**
 * What an entry concerns.
 *
 * @param entry the entry
 * @returns the title of the template, the number of templates or positions, or a dash
 */
function subjectText(entry: PositionTemplateHistoryEntry): string {
  if (entry.count === undefined) {
    return entry.title ?? '–';
  }
  const count = entry.count.toLocaleString('de-DE');
  if (entry.title === undefined) {
    return `${count} Vorlagen`;
  }
  return `${entry.title}, ${entry.count === 1 ? '1 Position' : `${count} Positionen`}`;
}

/** Actions that create a template, so it had no values before. */
const CREATING: ReadonlySet<PositionTemplateHistoryEntry['action']> = new Set([
  'CREATED',
  'PROPOSAL_ACCEPTED',
]);

/**
 * The table of the newest changes.
 *
 * @param props the properties
 * @param props.entries the entries, newest first
 * @returns the section
 */
export function PositionTemplateHistory({
  entries,
}: {
  readonly entries: readonly PositionTemplateHistoryEntry[];
}): React.JSX.Element {
  const titleId = useId();
  return (
    <section aria-labelledby={titleId}>
      <h2 id={titleId}>Verlauf</h2>
      {entries.length === 0 ? (
        <p>Noch keine Änderungen.</p>
      ) : (
        <TableScroll label="Tabelle der Änderungen">
          <table aria-labelledby={titleId}>
            <thead>
              <tr>
                <th scope="col">Zeitpunkt</th>
                <th scope="col">Von</th>
                <th scope="col">Aktion</th>
                <th scope="col">Vorlage</th>
                <th scope="col">Angaben</th>
              </tr>
            </thead>
            <tbody>
              {entries.map((entry, index) => (
                <tr key={index}>
                  <td>{formatDateTime(entry.occurredAt)}</td>
                  <td>{entry.userName}</td>
                  <td>{ACTIONS[entry.action]}</td>
                  <td>{subjectText(entry)}</td>
                  <td>
                    {entry.changes.map((change) => (
                      <div key={change.field}>{changeText(change, CREATING.has(entry.action))}</div>
                    ))}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
    </section>
  );
}
