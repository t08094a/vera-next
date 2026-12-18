/**
 * Tests of the order of the household contents after a drop or a step (spec 016 FR-006a, FR-006b;
 * research R13).
 */
import { describe, expect, it } from 'vitest';
import { testMandate } from '../../test/mandates';
import { afterDrop, afterStep, layoutOf, type HouseholdLayout } from './householdOrder';
import type { PositionGroup } from './positionGroups';

/** Wohnhaus with kitchen, living room and bath; Altenteil with study; Scheune without rooms. */
const LAYOUT: HouseholdLayout = [
  { buildingId: 'W', roomIds: ['kitchen', 'living', 'bath'] },
  { buildingId: 'A', roomIds: ['study'] },
  { buildingId: 'S', roomIds: [] },
];

describe('householdOrder', () => {
  it('liest die Gliederung aus dem Mandat: Gebäude, je Gebäude die Räume ohne Standardgruppen', () => {
    /**
     * A group under 4.
     *
     * @param id the id
     * @param kind the kind
     * @param buildingId the building
     * @returns the group
     */
    const group = (id: string, kind: PositionGroup['kind'], buildingId: string): PositionGroup => ({
      id,
      insuredSum: 'householdContents',
      kind,
      name: id,
      sortOrder: null,
      buildingId,
    });
    const mandate = {
      ...testMandate(),
      buildings: [
        { id: 'W', name: 'Wohnhaus' },
        { id: 'A', name: 'Altenteil' },
      ],
      positionGroups: [
        group('kitchen', 'KITCHEN', 'W'),
        group('miscW', 'HOUSEHOLD_MISC', 'W'),
        group('study', 'STUDY', 'A'),
        group('miscA', 'HOUSEHOLD_MISC', 'A'),
        { ...group('stable', 'CATTLE_STABLE', 'W'), insuredSum: 'deadStock', buildingId: null },
      ],
    };

    expect(layoutOf(mandate)).toEqual([
      { buildingId: 'W', roomIds: ['kitchen'] },
      { buildingId: 'A', roomIds: ['study'] },
    ]);
  });

  it('ordnet einen Raum im selben Gebäude an der oberen oder unteren Kante ein', () => {
    expect(
      afterDrop(LAYOUT, { type: 'room', id: 'bath' }, { type: 'room', id: 'kitchen', edge: 'top' }),
    ).toEqual([{ buildingId: 'W', roomIds: ['bath', 'kitchen', 'living'] }, LAYOUT[1], LAYOUT[2]]);
    expect(
      afterDrop(
        LAYOUT,
        { type: 'room', id: 'kitchen' },
        { type: 'room', id: 'living', edge: 'bottom' },
      ),
    ).toEqual([{ buildingId: 'W', roomIds: ['living', 'kitchen', 'bath'] }, LAYOUT[1], LAYOUT[2]]);
  });

  it('ergibt nichts, wenn der Raum an seinem Platz abgelegt wird (keine Anfrage)', () => {
    expect(
      afterDrop(
        LAYOUT,
        { type: 'room', id: 'living' },
        { type: 'room', id: 'kitchen', edge: 'bottom' },
      ),
    ).toBeUndefined();
    expect(
      afterDrop(LAYOUT, { type: 'room', id: 'bath' }, { type: 'buildingEnd', id: 'W' }),
    ).toBeUndefined();
  });

  it('setzt einen Raum, der auf eine Standardgruppe fällt, als letzten Raum davor', () => {
    expect(
      afterDrop(LAYOUT, { type: 'room', id: 'kitchen' }, { type: 'buildingEnd', id: 'W' }),
    ).toEqual([{ buildingId: 'W', roomIds: ['living', 'bath', 'kitchen'] }, LAYOUT[1], LAYOUT[2]]);
  });

  it('nennt jedes Gebäude und jeden Raum genau einmal', () => {
    const result = afterDrop(
      LAYOUT,
      { type: 'room', id: 'kitchen' },
      { type: 'room', id: 'bath', edge: 'top' },
    );

    const rooms = (result ?? []).flatMap((building) => building.roomIds);
    expect(new Set(rooms).size).toBe(rooms.length);
    expect(rooms.sort()).toEqual(['bath', 'kitchen', 'living', 'study']);
    expect(result?.map((building) => building.buildingId)).toEqual(['W', 'A', 'S']);
  });

  it('verschiebt einen Raum in ein anderes Gebäude, auch in eines ohne Räume (US3)', () => {
    expect(
      afterDrop(LAYOUT, { type: 'room', id: 'living' }, { type: 'room', id: 'study', edge: 'top' }),
    ).toEqual([
      { buildingId: 'W', roomIds: ['kitchen', 'bath'] },
      { buildingId: 'A', roomIds: ['living', 'study'] },
      LAYOUT[2],
    ]);
    expect(
      afterDrop(LAYOUT, { type: 'room', id: 'living' }, { type: 'buildingEnd', id: 'S' }),
    ).toEqual([
      { buildingId: 'W', roomIds: ['kitchen', 'bath'] },
      LAYOUT[1],
      { buildingId: 'S', roomIds: ['living'] },
    ]);
  });

  it('ordnet Gebäude an der Kante eines anderen Gebäudes ein (US3)', () => {
    expect(
      afterDrop(
        LAYOUT,
        { type: 'building', id: 'A' },
        { type: 'building', id: 'W', edge: 'top' },
      )?.map((building) => building.buildingId),
    ).toEqual(['A', 'W', 'S']);
    expect(
      afterDrop(
        LAYOUT,
        { type: 'building', id: 'A' },
        { type: 'room', id: 'kitchen', edge: 'top' },
      ),
    ).toBeUndefined();
  });

  it('verschiebt mit „Nach oben“/„Nach unten“ um einen Platz, nicht über den Rand', () => {
    expect(afterStep(LAYOUT, { type: 'room', id: 'living' }, -1)?.[0]?.roomIds).toEqual([
      'living',
      'kitchen',
      'bath',
    ]);
    expect(afterStep(LAYOUT, { type: 'room', id: 'kitchen' }, -1)).toBeUndefined();
    expect(afterStep(LAYOUT, { type: 'room', id: 'bath' }, 1)).toBeUndefined();
    expect(
      afterStep(LAYOUT, { type: 'building', id: 'W' }, 1)?.map((building) => building.buildingId),
    ).toEqual(['A', 'W', 'S']);
    expect(afterStep(LAYOUT, { type: 'building', id: 'S' }, 1)).toBeUndefined();
  });
});
