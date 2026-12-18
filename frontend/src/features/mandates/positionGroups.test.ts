/**
 * Tests of the grouping of positions into rooms, stables and free groups (spec 015), and of the
 * standard groups of the household contents (spec 016).
 */
import { describe, expect, it } from 'vitest';
import { ApiProblem } from '../../shared/api/client';
import { testMandate } from '../../test/mandates';
import type { Mandate } from './mandateFormValues';
import {
  conflictingRoomIds,
  GROUP_SUMS,
  groupHeading,
  groupProblemText,
  groupsAllowed,
  groupWord,
  householdDefaultGroupId,
  householdSections,
  isStandardKind,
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
    buildingId: 'H'.repeat(22),
    ...extra,
  };
}

/** The ID of the first building in the tests. */
const BUILDING = 'H'.repeat(22);

/** „Sonstiges häusliches Inventar“ of the first building. */
const MISC = group('m', { kind: 'HOUSEHOLD_MISC', name: 'Sonstiges häusliches Inventar' });

/** „Nicht Hauseigent. o. häusliches Inventar“ of the first building. */
const NON_OWNER = group('n', {
  kind: 'HOUSEHOLD_NON_OWNER',
  name: 'Nicht Hauseigent. o. häusliches Inventar',
});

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
  return {
    ...testMandate(),
    positionGroups: groups,
    positions,
    buildings: [{ id: BUILDING, name: 'Wohnhaus' }],
  };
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

  it('bietet die Standardgruppen nie als Art an und kennt ihre Bezeichnungen (016)', () => {
    const offered = kindsFor('householdContents').map(([code]) => code);
    expect(offered).not.toContain('HOUSEHOLD_MISC');
    expect(offered).not.toContain('HOUSEHOLD_NON_OWNER');
    expect(kindLabel('HOUSEHOLD_MISC')).toBe('Sonstiges häusliches Inventar');
    expect(kindLabel('HOUSEHOLD_NON_OWNER')).toBe('Nicht Hauseigent. o. häusliches Inventar');
    expect(isStandardKind('HOUSEHOLD_MISC')).toBe(true);
    expect(isStandardKind('KITCHEN')).toBe(false);
    expect(groupHeading(MISC)).toBe('Sonstiges häusliches Inventar');
  });

  it('benennt Räume unter 4 und Gruppen anderswo', () => {
    expect(groupWord('householdContents')).toBe('Raum');
    expect(groupWord('deadStock')).toBe('Gruppe');
    expect(ungroupedLabel('householdContents')).toBe('Sonstiges häusliches Inventar');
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

  it('teilt Summe 4 in Räume, dann die Standardgruppen, ohne „ohne Raum“ (016)', () => {
    const kitchen = group('a');
    const living = group('b', { kind: 'LIVING_ROOM', name: 'Wohnzimmer' });
    const mandate = mandateWith(
      [kitchen, living, MISC, NON_OWNER],
      [
        position('p', '100.50', kitchen.id),
        position('q', '200.00', kitchen.id),
        position('r', '50.00', MISC.id),
        position('s', '70.00', 'x'.repeat(22)),
        position('t', '999.00', null, 'livestock'),
      ],
    );

    const parts = partsOf(mandate, 'householdContents');

    expect(parts.map((part) => part.group?.name)).toEqual([
      'Küche',
      'Wohnzimmer',
      'Sonstiges häusliches Inventar',
      'Nicht Hauseigent. o. häusliches Inventar',
    ]);
    expect(parts.map((part) => part.subtotal)).toEqual(['300.50', '0.00', '120.00', '0.00']);
    expect(partsOf(mandate, 'livestock')).toEqual([]);
  });

  it('teilt andere Summen nach Gruppen und zeigt „ohne Gruppe“ nur bei Bedarf', () => {
    const stable = group('a', { insuredSum: 'deadStock', kind: 'CATTLE_STABLE', buildingId: null });
    const withLoose = mandateWith(
      [stable],
      [position('p', '1.00', stable.id, 'deadStock'), position('q', '2.00', null, 'deadStock')],
    );
    const allGrouped = mandateWith([stable], [position('p', '1.00', stable.id, 'deadStock')]);

    expect(partsOf(withLoose, 'deadStock').map((part) => part.group?.name)).toEqual([
      'Küche',
      undefined,
    ]);
    expect(partsOf(allGrouped, 'deadStock')).toHaveLength(1);
  });

  it('gliedert Summe 4 nach Gebäuden mit Zwischensumme, bei einem Gebäude ein Abschnitt (016)', () => {
    const second = 'A'.repeat(22);
    const kitchen = group('a');
    const study = group('b', { kind: 'STUDY', name: 'Büro', buildingId: second });
    const secondMisc = group('c', {
      kind: 'HOUSEHOLD_MISC',
      name: 'Sonstiges häusliches Inventar',
      buildingId: second,
    });
    const secondNonOwner = group('d', {
      kind: 'HOUSEHOLD_NON_OWNER',
      name: 'Nicht Hauseigent. o. häusliches Inventar',
      buildingId: second,
    });
    const mandate: Mandate = {
      ...mandateWith(
        [kitchen, MISC, NON_OWNER, study, secondMisc, secondNonOwner],
        [
          position('p', '100.00', kitchen.id),
          position('q', '50.00', study.id),
          position('r', '20.00', 'x'.repeat(22)),
        ],
      ),
      buildings: [
        { id: BUILDING, name: 'Wohnhaus' },
        { id: second, name: 'Altenteil' },
      ],
    };

    const sections = householdSections(mandate);

    expect(sections.map((section) => section.building.name)).toEqual(['Wohnhaus', 'Altenteil']);
    expect(sections.map((section) => section.subtotal)).toEqual(['120.00', '50.00']);
    expect(sections[1]?.parts.map((part) => part.group?.name)).toEqual([
      'Büro',
      'Sonstiges häusliches Inventar',
      'Nicht Hauseigent. o. häusliches Inventar',
    ]);
    expect(householdSections(mandateWith([kitchen, MISC, NON_OWNER], []))).toHaveLength(1);
  });

  it('erkennt gleichnamige Räume im selben Gebäude als Namenskonflikt (016 FR-007a)', () => {
    const kitchen = group('a');
    const second = group('b', { name: ' KÜCHE ' });
    const other = group('c', { name: 'Küche', buildingId: 'A'.repeat(22) });
    const stable = group('d', {
      insuredSum: 'deadStock',
      kind: 'GENERAL',
      name: 'Küche',
      buildingId: null,
    });
    const stable2 = { ...stable, id: 'e'.repeat(22) };

    const conflicts = conflictingRoomIds(
      mandateWith([kitchen, second, other, MISC, NON_OWNER, stable, stable2], []),
    );

    expect([...conflicts].sort()).toEqual([kitchen.id, second.id].sort());
    expect(conflictingRoomIds(mandateWith([kitchen, other], [])).size).toBe(0);
  });

  it('wählt „Sonstiges häusliches Inventar“ des ersten Gebäudes vor (016 FR-004)', () => {
    expect(householdDefaultGroupId(mandateWith([MISC, NON_OWNER], []))).toBe(MISC.id);
    expect(householdDefaultGroupId(testMandate())).toBeUndefined();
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
