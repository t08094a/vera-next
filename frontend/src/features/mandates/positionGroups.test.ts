/**
 * Tests of the grouping of positions into rooms, stables and free groups (spec 015).
 */
import { describe, expect, it } from 'vitest';
import { ApiProblem } from '../../shared/api/client';
import { testMandate } from '../../test/mandates';
import type { Mandate } from './mandateFormValues';
import {
  GROUP_SUMS,
  groupHeading,
  groupProblemText,
  groupsAllowed,
  groupWord,
  kindLabel,
  kindsFor,
  partsOf,
  ungroupedLabel,
  type PositionGroup,
} from './positionGroups';
import type { Position } from './positionsApi';

/**
 * A group.
 *
 * @param id the id letter
 * @param extra changed fields
 * @returns the group
 */
function group(id: string, extra: Partial<PositionGroup> = {}): PositionGroup {
  return {
    id: id.repeat(22),
    insuredSum: 'householdContents',
    kind: 'KITCHEN',
    name: 'Küche',
    sortOrder: null,
    ...extra,
  };
}

/**
 * A general position.
 *
 * @param id the id letter
 * @param value the value
 * @param groupId the group, if any
 * @param insuredSum the sum
 * @returns the position
 */
function position(
  id: string,
  value: string,
  groupId: string | null,
  insuredSum = 'householdContents',
): Position {
  return {
    id: id.repeat(22),
    kind: 'GENERAL',
    insuredSum,
    title: `Position ${id}`,
    amount: value,
    quantity: '1',
    value,
    sortOrder: null,
    description: null,
    internalNote: null,
    publicNote: null,
    hasPhoto: false,
    groupId,
  };
}

/**
 * A mandate with groups and positions.
 *
 * @param groups the groups
 * @param positions the positions
 * @returns the mandate
 */
function mandateWith(groups: PositionGroup[], positions: Position[]): Mandate {
  return { ...testMandate(), positionGroups: groups, positions };
}

describe('positionGroups', () => {
  it('erlaubt Gruppen unter allen Summen mit Positionen, nicht unter den Einzelwerten', () => {
    expect(GROUP_SUMS).toEqual([
      'harvestValue',
      'deadStock',
      'deadStockCommercial',
      'deadStockSingleItems',
      'livestock',
      'householdContents',
    ]);
    expect(groupsAllowed('fireBrigadeCosts')).toBe(false);
  });

  it('bietet Raumarten unter 4, Stallarten unter 2a und sonst nur „Gruppe“ an', () => {
    expect(kindsFor('householdContents').map(([code]) => code)).toContain('BATHROOM');
    expect(kindsFor('householdContents').at(-1)?.[0]).toBe('GENERAL');
    expect(kindsFor('deadStock').map(([code]) => code)).toEqual([
      'CATTLE_STABLE',
      'PIG_STABLE',
      'OTHER_STABLE',
      'GENERAL',
    ]);
    expect(kindsFor('livestock')).toEqual([['GENERAL', 'Gruppe']]);
    expect(kindLabel('CATTLE_STABLE')).toBe('Rinderstall');
  });

  it('benennt Räume unter 4 und Gruppen anderswo', () => {
    expect(groupWord('householdContents')).toBe('Raum');
    expect(groupWord('deadStock')).toBe('Gruppe');
    expect(ungroupedLabel('householdContents')).toBe('ohne Raum');
    expect(ungroupedLabel('livestock')).toBe('ohne Gruppe');
  });

  it('zeigt die Art in Klammern, wenn sie von der Bezeichnung abweicht', () => {
    expect(groupHeading(group('a'))).toBe('Küche');
    expect(
      groupHeading(
        group('b', { insuredSum: 'deadStock', kind: 'CATTLE_STABLE', name: 'Rinderstall Nord' }),
      ),
    ).toBe('Rinderstall Nord (Rinderstall)');
    expect(groupHeading(group('c', { kind: 'GENERAL', name: 'Altenteil' }))).toBe('Altenteil');
  });

  it('teilt die Positionen einer Summe nach Gruppen mit Zwischensummen', () => {
    const kitchen = group('a');
    const living = group('b', { kind: 'LIVING_ROOM', name: 'Wohnzimmer' });
    const mandate = mandateWith(
      [kitchen, living],
      [
        position('p', '100.50', kitchen.id),
        position('q', '200.00', kitchen.id),
        position('r', '50.00', null),
        position('s', '70.00', 'x'.repeat(22)),
        position('t', '999.00', null, 'livestock'),
      ],
    );

    const parts = partsOf(mandate, 'householdContents');

    expect(parts.map((part) => part.group?.name)).toEqual(['Küche', 'Wohnzimmer', undefined]);
    expect(parts.map((part) => part.subtotal)).toEqual(['300.50', '0.00', '120.00']);
    expect(partsOf(mandate, 'livestock')).toEqual([]);
  });

  it('lässt „ohne Gruppe“ weg, wenn alle Positionen in Gruppen stehen', () => {
    const kitchen = group('a');
    const parts = partsOf(
      mandateWith([kitchen], [position('p', '1.00', kitchen.id)]),
      'householdContents',
    );

    expect(parts).toHaveLength(1);
  });

  it('übersetzt Fehler der Gruppen', () => {
    expect(
      groupProblemText(
        new ApiProblem(422, 'VALIDATION_FAILED', undefined, [{ field: 'name', code: 'DUPLICATE' }]),
      ),
    ).toBe('Diese Bezeichnung gibt es unter dieser Summe schon.');
    expect(groupProblemText(new ApiProblem(409, 'STALE_VERSION', undefined, []))).toBeUndefined();
    expect(groupProblemText(new Error('x'))).toBeUndefined();
  });
});
