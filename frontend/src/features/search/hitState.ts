/**
 * Texts of a found position (026 FR-009, FR-010): how it differs from the insurance valid today and
 * where the term was found.
 */
import { formatDate } from '../../shared/format/date';
import { statusText } from '../mandates/mandateStatus';
import type { PositionHit } from './searchApi';

/** Labels of the searched fields, as on the mandate page and in the form of a position. */
const FIELD_LABELS: Readonly<Record<string, string>> = {
  description: 'Beschreibung',
  publicNote: 'Bemerkung extern',
  internalNote: 'Bemerkung intern',
  'vehicle.registrationPlate': 'Kennzeichen',
  'vehicle.vin': 'FIN',
  'vehicle.manufacturer': 'Hersteller',
  'vehicle.model': 'Modell',
  'vehicle.vehicleType': 'Fahrzeugart',
  'machine.serialNumber': 'Seriennummer',
  'machine.manufacturer': 'Fabrikat',
  'machine.model': 'Typ',
  'machine.variant': 'Ausführung',
  'machine.yearOfManufacture': 'Baujahr',
  'machine.machineType': 'Maschinenart',
  'singleItem.registrationPlate': 'Kennzeichen',
  'singleItem.serialNumber': 'Seriennummer',
  'singleItem.model': 'Bauart/Typ',
  'singleItem.yearOfManufacture': 'Baujahr',
  'harvest.cropType': 'Fruchtart',
};

/**
 * A place where the term was found; without text, as for the internal remark, only its name.
 *
 * @param match the place
 * @returns the text
 */
export function matchText(match: PositionHit['matches'][number]): string {
  const label = FIELD_LABELS[match.field] ?? 'Angabe der Position';
  return match.text === null || match.text === undefined
    ? `gefunden in: ${label}`
    : `${label}: ${match.text}`;
}

/**
 * The mark of a position (data-model.md: Kennzeichnung).
 *
 * @param hit the hit
 * @returns the text, or undefined if it is insured today as shown
 */
export function stateText(hit: PositionHit): string | undefined {
  const version = String(hit.stateVersion ?? '');
  const date =
    hit.stateDate === null || hit.stateDate === undefined ? '' : formatDate(hit.stateDate);
  switch (hit.state) {
    case 'CURRENT':
      return undefined;
    case 'DRAFT_ADDED':
      return 'Entwurf – noch nicht abgeschlossen';
    case 'DRAFT_CHANGED':
      return 'in der offenen Version geändert';
    case 'DRAFT_REMOVED':
      return 'in der offenen Version entfernt';
    case 'VALID_FROM':
      return `gilt ab ${date}`;
    case 'ENDS_ON':
      return `entfällt ab ${date}`;
    case 'CHANGES_ON':
      return `ändert sich ab ${date}`;
    case 'NO_LONGER_INSURED':
      return `nicht mehr versichert, zuletzt in Version ${version}; seit ${date}`;
    case 'EARLIER_VERSION':
      return `frühere Fassung aus Version ${version}`;
  }
}

/**
 * The status of the mandate of a hit, as in the list of mandates.
 *
 * @param hit the hit
 * @returns the text, or undefined for an active mandate without termination
 */
export function mandateText(hit: PositionHit): string | undefined {
  const text = statusText(
    hit.archived ? 'ARCHIVED' : 'ACTIVE',
    hit.terminationKind,
    hit.terminationEndsOn,
  );
  return text === 'aktiv' ? undefined : text;
}

/**
 * The address of a hit; it holds only random IDs and the version number (FR-011).
 *
 * @param hit the hit
 * @returns path and fragment
 */
export function hitPath(hit: PositionHit): string {
  const version =
    hit.versionNumber === null || hit.versionNumber === undefined
      ? ''
      : `/version/${String(hit.versionNumber)}`;
  return `/mandate/${hit.mandateId}${version}#position-${hit.positionId}`;
}
