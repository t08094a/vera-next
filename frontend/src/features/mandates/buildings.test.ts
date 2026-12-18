/**
 * Tests of the requests and texts of buildings (spec 016 FR-006, FR-009, FR-013; tasks.md T040).
 */
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiProblem } from '../../shared/api/client';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import {
  buildingProblemText,
  createBuilding,
  deleteBuilding,
  deleteBuildingConsequences,
  updateBuilding,
} from './buildings';
import type { Mandate } from './mandateFormValues';

/** Path of the buildings. */
const BUILDINGS = `/api/mandates/${MANDATE_ID}/buildings`;

/** The mandate with version 2. */
const MANDATE: Mandate = testMandate();

describe('buildings', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('legt an, benennt um und löscht mit der Version des Mandats', async () => {
    const requests = stubServer({
      [`POST ${BUILDINGS}`]: { status: 200, body: MANDATE },
      [`PUT ${BUILDINGS}/${'b'.repeat(22)}`]: { status: 200, body: MANDATE },
      [`DELETE ${BUILDINGS}/${'b'.repeat(22)}?version=2&confirmContentsDeleted=true`]: {
        status: 200,
        body: MANDATE,
      },
    });

    await createBuilding(MANDATE, 'Altenteil');
    await updateBuilding(MANDATE, 'b'.repeat(22), 'Haupthaus');
    await deleteBuilding(MANDATE, 'b'.repeat(22), true);

    expect(requests.map((request) => request.call)).toEqual([
      `POST ${BUILDINGS}`,
      `PUT ${BUILDINGS}/${'b'.repeat(22)}`,
      `DELETE ${BUILDINGS}/${'b'.repeat(22)}?version=2&confirmContentsDeleted=true`,
    ]);
    expect(requests[0]?.body).toEqual({ version: 2, building: { name: 'Altenteil' } });
    expect(requests[1]?.body).toEqual({ version: 2, building: { name: 'Haupthaus' } });
  });

  it('übersetzt die Fehler der Gebäude', () => {
    /**
     * A problem with one field error.
     *
     * @param field the field
     * @param code the code
     * @returns the problem
     */
    const problem = (field: string, code: string): ApiProblem =>
      new ApiProblem(422, 'VALIDATION_FAILED', undefined, [{ field, code }]);

    expect(buildingProblemText(problem('name', 'DUPLICATE'))).toBe(
      'Diese Bezeichnung gibt es schon.',
    );
    expect(buildingProblemText(problem('buildings', 'TOO_MANY'))).toBe(
      'Ein Mandat kann höchstens 20 Gebäude haben.',
    );
    expect(buildingProblemText(problem('buildings', 'LAST_BUILDING'))).toBe(
      'Das letzte Gebäude lässt sich nicht löschen.',
    );
    expect(buildingProblemText(new Error('x'))).toBeUndefined();
  });

  it('beschreibt die Folgen des Löschens mit Anzahl Räume und Positionen', () => {
    expect(deleteBuildingConsequences('Altenteil', 0, 0)).toEqual([
      'Das Gebäude „Altenteil“ wird gelöscht.',
    ]);
    expect(deleteBuildingConsequences('Altenteil', 3, 12)).toEqual([
      'Das Gebäude „Altenteil“, seine 3 Räume und alle 12 Positionen werden gelöscht, auch die Fotos.',
      'Die Versicherungssumme wird neu berechnet.',
    ]);
    expect(deleteBuildingConsequences('Altenteil', 1, 1)).toEqual([
      'Das Gebäude „Altenteil“, sein Raum und die Position werden gelöscht, auch die Fotos.',
      'Die Versicherungssumme wird neu berechnet.',
    ]);
  });
});
