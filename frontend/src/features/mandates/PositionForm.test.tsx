/**
 * Tests of the choice of room or standard group in the position form (spec 016 FR-004, FR-008).
 */
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { testMandate } from '../../test/mandates';
import type { Mandate } from './mandateFormValues';
import { PositionForm } from './PositionForm';
import type { PositionGroup } from './positionGroups';

/** The ID of the first building. */
const BUILDING = 'h'.repeat(22);

/**
 * A group under „4. Häusliches Inventar“ of the first building.
 *
 * @param id the id letter
 * @param kind the kind
 * @param name the name
 * @returns the group
 */
function household(id: string, kind: PositionGroup['kind'], name: string): PositionGroup {
  return {
    id: id.repeat(22),
    insuredSum: 'householdContents',
    kind,
    name,
    sortOrder: null,
    buildingId: BUILDING,
  };
}

/** „Sonstiges häusliches Inventar“. */
const MISC = household('m', 'HOUSEHOLD_MISC', 'Sonstiges häusliches Inventar');

/** A mandate with a kitchen and the two standard groups. */
const MANDATE: Mandate = {
  ...testMandate(),
  positionGroups: [
    household('k', 'KITCHEN', 'Küche'),
    MISC,
    household('n', 'HOUSEHOLD_NON_OWNER', 'Nicht Hauseigent. o. häusliches Inventar'),
  ],
  buildings: [{ id: BUILDING, name: 'Wohnhaus' }],
};

describe('PositionForm', () => {
  it('bietet unter 4 Räume und Standardgruppen an, ohne „ohne Raum“, vorbelegt (016)', async () => {
    render(<PositionForm mandate={MANDATE} onDone={vi.fn()} onCancel={vi.fn()} />);

    await userEvent.selectOptions(screen.getByLabelText(/Versicherungssumme/), 'householdContents');

    const room = screen.getByLabelText('Raum');
    expect(room).toHaveValue(MISC.id);
    const options = Array.from((room as HTMLSelectElement).options).map((option) => option.text);
    expect(options).toEqual([
      'Küche',
      'Sonstiges häusliches Inventar',
      'Nicht Hauseigent. o. häusliches Inventar',
    ]);
  });

  it('behält unter anderen Summen „ohne Gruppe“', () => {
    const stable: PositionGroup = {
      id: 's'.repeat(22),
      insuredSum: 'deadStock',
      kind: 'CATTLE_STABLE',
      name: 'Stall',
      sortOrder: null,
      buildingId: null,
    };
    render(
      <PositionForm
        mandate={{ ...MANDATE, positionGroups: [...(MANDATE.positionGroups ?? []), stable] }}
        onDone={vi.fn()}
        onCancel={vi.fn()}
      />,
    );

    const group = screen.getByLabelText('Gruppe');
    expect(group).toHaveValue('');
    expect(Array.from((group as HTMLSelectElement).options).map((o) => o.text)).toEqual([
      'ohne Gruppe',
      'Stall',
    ]);
  });

  it('gliedert die Auswahl bei mehreren Gebäuden nach Gebäude, Namen nur als Text (016)', async () => {
    const second = 's'.repeat(22);
    const mandate: Mandate = {
      ...MANDATE,
      positionGroups: [
        ...(MANDATE.positionGroups ?? []),
        {
          ...household('o', 'HOUSEHOLD_MISC', 'Sonstiges häusliches Inventar'),
          buildingId: second,
        },
      ],
      buildings: [
        { id: BUILDING, name: 'Wohnhaus' },
        { id: second, name: '<script>alert(1)</script>' },
      ],
    };
    render(<PositionForm mandate={mandate} onDone={vi.fn()} onCancel={vi.fn()} />);

    await userEvent.selectOptions(screen.getByLabelText(/Versicherungssumme/), 'householdContents');

    const room = screen.getByLabelText<HTMLSelectElement>('Raum');
    const groups = Array.from(room.querySelectorAll('optgroup'));
    expect(groups.map((group) => group.label)).toEqual(['Wohnhaus', '<script>alert(1)</script>']);
    expect(groups[1]?.querySelectorAll('option')).toHaveLength(1);
    expect(document.querySelector('script')).toBeNull();
    expect(room).toHaveValue(MISC.id);
  });
});
