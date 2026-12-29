/**
 * The summary of a version (spec 020 FR-011, #56): new, removed and changed positions with their
 * fields old and new, groups, rooms and buildings, single values and statements, the total insured
 * sum old and new. With a reset callback each element offers „Zurücksetzen“ (FR-010, #55).
 */
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import { REASON_NAMES, type ChangeReason } from './policyholderChangeApi';
import type { ResetKind, VersionSummary } from './versionsApi';
import './mandatePages.css';

/** Properties of the view. */
export interface VersionSummaryViewProps {
  /** The summary or preview. */
  readonly summary: VersionSummary;
  /** Resets an element of the open version; without it no buttons are shown. */
  readonly onReset?: (kind: ResetKind, itemId: string, name: string) => void;
  /** Whether a request is running; locks the buttons. */
  readonly busy?: boolean;
}

/** German names of the changes. */
const CHANGES: Readonly<Record<string, string>> = {
  ADDED: 'neu',
  CHANGED: 'geändert',
  RENAMED: 'umbenannt',
  REMOVED: 'entfernt',
};

/** German names of fields. */
const FIELDS: Readonly<Record<string, string>> = {
  title: 'Titel',
  amount: 'Betrag',
  quantity: 'Anzahl',
  insuredSum: 'Versicherungssumme',
  kind: 'Art',
  description: 'Beschreibung',
  publicNote: 'Bemerkung (öffentlich)',
  internalNote: 'Bemerkung (intern)',
  group: 'Gruppe',
  'policyholder.company': 'Firma',
  'policyholder.firstName': 'Vorname',
  'policyholder.lastName': 'Nachname',
  'policyholderChange.reason': 'Wechsel des Versicherungsnehmers',
  'policyholderChange.effectiveOn': 'Übergang am',
  'policyholderChange.knownOn': 'Erwerber wusste davon seit',
  vatDeductible: 'Optierend',
  commercialOperation: 'Versicherungsbetrieb ist gewerblich',
  'insuredSums.precautionaryCover': '5. Vorsorge',
  'insuredSums.fireBrigadeCosts': '6. Feuerwehrkosten',
  'insuredSums.clearanceAndSalvageCosts': '7. Aufräumungs- und Bergungskosten',
};

/**
 * Shows a value of a field.
 *
 * @param value the value as text
 * @returns the shown value
 */
function shown(value: string | null | undefined): string {
  if (value === null || value === undefined || value === '') {
    return '–';
  }
  if (value === 'true') {
    return 'Ja';
  }
  return value === 'false' ? 'Nein' : value;
}

/** Field with the reason of a change of the policyholder (042). */
const REASON_FIELD = 'policyholderChange.reason';

/** Fields with an ISO date. */
const DATE_FIELDS: ReadonlySet<string> = new Set([
  'policyholderChange.effectiveOn',
  'policyholderChange.knownOn',
]);

/**
 * Shows a single value, which may be a date or the reason of a change (042).
 *
 * @param field the field path
 * @param value the value as text
 * @returns the shown value
 */
function shownValue(field: string, value: string | null | undefined): string {
  if (value !== null && value !== undefined) {
    if (field === REASON_FIELD) {
      return REASON_NAMES[value as ChangeReason];
    }
    if (DATE_FIELDS.has(field)) {
      return formatDate(value);
    }
  }
  return shown(value);
}

/**
 * The name of a field.
 *
 * @param field the field path
 * @returns the German name
 */
function fieldName(field: string): string {
  return FIELDS[field] ?? field;
}

/**
 * The summary.
 *
 * @param props the properties
 * @returns the view
 */
export function VersionSummaryView(props: VersionSummaryViewProps): React.JSX.Element {
  const { summary, onReset, busy = false } = props;
  const empty =
    summary.positions.length === 0 &&
    summary.groups.length === 0 &&
    summary.buildings.length === 0 &&
    summary.values.length === 0;
  /**
   * The reset button of an element.
   *
   * @param kind the kind
   * @param id the ID
   * @param name the name for the label
   * @returns the button, or nothing
   */
  const resetButton = (kind: ResetKind, id: string, name: string): React.JSX.Element | null =>
    onReset === undefined ? null : (
      <button
        type="button"
        disabled={busy}
        aria-label={`${name} zurücksetzen`}
        onClick={() => {
          onReset(kind, id, name);
        }}
      >
        Zurücksetzen
      </button>
    );
  return (
    <div className="version-summary">
      {empty && <p>Keine Änderungen gegenüber dem Stand zu Beginn der Version.</p>}
      {summary.positions.length > 0 && (
        <>
          <h4>Positionen</h4>
          <ul>
            {summary.positions.map((position) => (
              <li key={position.id}>
                <strong>{CHANGES[position.change]}:</strong> {position.title}{' '}
                {resetButton('POSITION', position.id, position.title)}
                {position.change === 'CHANGED' && (
                  <ul>
                    {position.fields.map((field) => (
                      <li key={field.field}>
                        {fieldName(field.field)}: {shown(field.before)} → {shown(field.after)}
                      </li>
                    ))}
                  </ul>
                )}
              </li>
            ))}
          </ul>
        </>
      )}
      {summary.groups.length > 0 && (
        <>
          <h4>Gruppen und Räume</h4>
          <ul>
            {summary.groups.map((group) => (
              <li key={group.id}>
                <strong>{CHANGES[group.change]}:</strong>{' '}
                {group.change === 'RENAMED'
                  ? `${shown(group.before)} → ${shown(group.after)}`
                  : group.name}{' '}
                {resetButton('GROUP', group.id, group.name)}
              </li>
            ))}
          </ul>
        </>
      )}
      {summary.buildings.length > 0 && (
        <>
          <h4>Gebäude</h4>
          <ul>
            {summary.buildings.map((building) => (
              <li key={building.id}>
                <strong>{CHANGES[building.change]}:</strong>{' '}
                {building.change === 'RENAMED'
                  ? `${shown(building.before)} → ${shown(building.after)}`
                  : building.name}{' '}
                {resetButton('BUILDING', building.id, building.name)}
              </li>
            ))}
          </ul>
        </>
      )}
      {summary.values.length > 0 && (
        <>
          <h4>Angaben</h4>
          <ul>
            {summary.values.map((value) => (
              <li key={value.field}>
                {fieldName(value.field)}: {shownValue(value.field, value.before)} →{' '}
                {shownValue(value.field, value.after)}
              </li>
            ))}
          </ul>
        </>
      )}
      <p>
        Gesamte Versicherungssumme: {formatAmount(summary.totals.before)} € →{' '}
        {formatAmount(summary.totals.after)} €
      </p>
    </div>
  );
}
