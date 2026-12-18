/**
 * Buildings under „4. Häusliches Inventar“ (spec 016 FR-006, FR-009, FR-013; contracts/ui.md).
 *
 * A new building comes last and gets its two standard groups from the server; the last building
 * cannot be deleted. Deleting a building with positions needs a confirmation and deletes its rooms,
 * standard groups and positions with their photos.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { Mandate } from './mandateFormValues';

/** A stored building as the server returns it. */
export type Building = components['schemas']['Building'];

/** Most buildings of a mandate (016 FR-013). */
export const MAX_BUILDINGS = 20;

/**
 * Path of the buildings of a mandate.
 *
 * @param mandateId the mandate
 * @returns the path
 */
function base(mandateId: string): string {
  return `/api/mandates/${encodeURIComponent(mandateId)}/buildings`;
}

/**
 * Creates a building at the end.
 *
 * @param mandate the mandate with its current version
 * @param name the name
 * @returns the mandate after the change
 */
export function createBuilding(mandate: Mandate, name: string): Promise<Mandate> {
  return apiRequest<Mandate>('POST', base(mandate.id), {
    version: mandate.version,
    building: { name },
  });
}

/**
 * Renames a building.
 *
 * @param mandate the mandate with its current version
 * @param buildingId the building
 * @param name the new name
 * @returns the mandate after the change
 */
export function updateBuilding(
  mandate: Mandate,
  buildingId: string,
  name: string,
): Promise<Mandate> {
  return apiRequest<Mandate>('PUT', `${base(mandate.id)}/${encodeURIComponent(buildingId)}`, {
    version: mandate.version,
    building: { name },
  });
}

/**
 * Deletes a building with its rooms, standard groups and positions (FR-009).
 *
 * @param mandate the mandate with its current version
 * @param buildingId the building
 * @param confirmContentsDeleted confirms that rooms and positions are deleted too
 * @returns the mandate after the change
 */
export function deleteBuilding(
  mandate: Mandate,
  buildingId: string,
  confirmContentsDeleted: boolean,
): Promise<Mandate> {
  return apiRequest<Mandate>(
    'DELETE',
    `${base(mandate.id)}/${encodeURIComponent(buildingId)}?version=${String(mandate.version)}&confirmContentsDeleted=${String(confirmContentsDeleted)}`,
  );
}

/**
 * The consequences of deleting a building, for the confirmation (contracts/ui.md).
 *
 * @param name the name of the building
 * @param rooms the number of its rooms
 * @param positions the number of its positions
 * @returns the sentences
 */
export function deleteBuildingConsequences(
  name: string,
  rooms: number,
  positions: number,
): readonly string[] {
  if (positions === 0) {
    return [`Das Gebäude „${name}“ wird gelöscht.`];
  }
  const roomText = rooms === 1 ? 'sein Raum' : `seine ${String(rooms)} Räume`;
  const positionText = positions === 1 ? 'die Position' : `alle ${String(positions)} Positionen`;
  return [
    `Das Gebäude „${name}“, ${roomText} und ${positionText} werden gelöscht, auch die Fotos.`,
    'Die Versicherungssumme wird neu berechnet.',
  ];
}

/** Messages of building problems by field and code. */
const BUILDING_MESSAGES: Readonly<Record<string, string>> = {
  'name:DUPLICATE': 'Diese Bezeichnung gibt es schon.',
  'buildings:TOO_MANY': `Ein Mandat kann höchstens ${String(MAX_BUILDINGS)} Gebäude haben.`,
  'buildings:LAST_BUILDING': 'Das letzte Gebäude lässt sich nicht löschen.',
  'building:CONFIRMATION_REQUIRED':
    'Bitte bestätigen, dass die Räume und Positionen des Gebäudes mitgelöscht werden.',
};

/**
 * German text of a building problem, if it is one.
 *
 * @param error the error
 * @returns the text, or undefined for other problems
 */
export function buildingProblemText(error: unknown): string | undefined {
  if (!(error instanceof ApiProblem)) {
    return undefined;
  }
  const field = error.fieldErrors[0];
  return field === undefined ? undefined : BUILDING_MESSAGES[`${field.field}:${field.code}`];
}
