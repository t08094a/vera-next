/**
 * Tests of rooms, stables and free groups in the positions section (spec 015 US1 to US3) and of
 * the standard groups of the household contents (spec 016 US1).
 */
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import { kindLabel, type PositionGroup } from './positionGroups';
import { PositionGroupForm } from './PositionGroupForm';
import { deleteGroupConsequences, PositionsSection } from './PositionsSection';
import type { Position } from './positionsApi';

/** Path of the groups. */
const GROUPS = `/api/mandates/${MANDATE_ID}/position-groups`;

/** Path of the positions. */
const POSITIONS = `/api/mandates/${MANDATE_ID}/positions`;

/** The ID of the first building. */
const BUILDING = 'h'.repeat(22);

/** The kitchen. */
const KITCHEN: PositionGroup = {
  id: 'k'.repeat(22),
  insuredSum: 'householdContents',
  kind: 'KITCHEN',
  name: 'Küche',
  sortOrder: null,
  buildingId: BUILDING,
};

/** „Sonstiges häusliches Inventar“ of the first building. */
const MISC: PositionGroup = {
  id: 'm'.repeat(22),
  insuredSum: 'householdContents',
  kind: 'HOUSEHOLD_MISC',
  name: 'Sonstiges häusliches Inventar',
  sortOrder: null,
  buildingId: BUILDING,
};

/** „Nicht Hauseigent. o. häusliches Inventar“ of the first building. */
const NON_OWNER: PositionGroup = {
  id: 'n'.repeat(22),
  insuredSum: 'householdContents',
  kind: 'HOUSEHOLD_NON_OWNER',
  name: 'Nicht Hauseigent. o. häusliches Inventar',
  sortOrder: null,
  buildingId: BUILDING,
};

/** A stable. */
const STABLE: PositionGroup = {
  id: 's'.repeat(22),
  insuredSum: 'deadStock',
  kind: 'CATTLE_STABLE',
  name: 'Rinderstall Nord',
  sortOrder: '1',
};

/**
 * A general position.
 *
 * @param id the id letter
 * @param title the title
 * @param value the value
 * @param groupId the group
 * @param insuredSum the sum
 * @returns the position
 */
function position(
  id: string,
  title: string,
  value: string,
  groupId: string | null,
  insuredSum = 'householdContents',
): Position {
  return {
    id: id.repeat(22),
    kind: 'GENERAL',
    insuredSum,
    title,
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
 * @param version the version
 * @returns the mandate
 */
function mandateWith(groups: PositionGroup[], positions: Position[], version = 2): Mandate {
  return {
    ...testMandate({ version }),
    positionGroups: groups,
    positions,
    buildings: [{ id: BUILDING, name: 'Wohnhaus' }],
  };
}

describe('Räume, Ställe und Gruppen', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt Räume, dann die Standardgruppen; Positionen ohne Raum stehen in „Sonstiges“', () => {
    render(
      <PositionsSection
        mandate={mandateWith(
          [KITCHEN, MISC, NON_OWNER],
          [position('a', 'Herd', '800.00', KITCHEN.id), position('b', 'Sofa', '1200.00', null)],
        )}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    const kitchen = screen.getByRole('region', { name: 'Küche' });
    expect(within(kitchen).getByText('Küche: Zwischensumme 800,00 €')).toBeVisible();
    expect(within(kitchen).getByText('Herd')).toBeVisible();
    const misc = screen.getByRole('region', { name: 'Sonstiges häusliches Inventar' });
    expect(within(misc).getByText('Sofa')).toBeVisible();
    const nonOwner = screen.getByRole('region', {
      name: 'Nicht Hauseigent. o. häusliches Inventar',
    });
    expect(within(nonOwner).getByText('Keine Positionen zugeordnet.')).toBeVisible();
    expect(screen.queryByRole('region', { name: 'ohne Raum' })).toBeNull();
    expect(screen.getByRole('button', { name: 'Raum „Küche“ bearbeiten' })).toBeVisible();
    expect(screen.queryByRole('button', { name: /Sonstiges häusliches Inventar/ })).toBeNull();
    expect(screen.queryByRole('button', { name: /Nicht Hauseigent/ })).toBeNull();
  });

  it('zeigt einen leeren Stall auch ohne Positionen unter 2a', () => {
    render(
      <PositionsSection
        mandate={mandateWith([STABLE], [])}
        editable={false}
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    const stable = screen.getByRole('region', { name: 'Rinderstall Nord (Rinderstall)' });
    expect(within(stable).getByText('Keine Positionen zugeordnet.')).toBeVisible();
    expect(screen.queryByRole('button', { name: /bearbeiten/ })).toBeNull();
    expect(screen.getByText(/Zwischensumme 2a bis 2c/)).toBeVisible();
  });

  it('steht als Formular neben dem Mandat (031 FR-020)', async () => {
    render(
      <PositionsSection mandate={testMandate()} editable reduced={false} onChanged={vi.fn()} />,
    );
    await userEvent.click(screen.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }));

    const form = screen.getByRole('dialog');
    expect(form).not.toHaveAttribute('aria-modal');
    expect(within(form).getByRole('heading')).toHaveFocus();
    expect(within(form).getByRole('button', { name: 'Speichern' })).toHaveClass('primary');
  });

  it('legt einen Raum an, mit der Art als vorbelegter Bezeichnung', async () => {
    const changed = vi.fn();
    const requests = stubServer({
      [`POST ${GROUPS}`]: { status: 200, body: mandateWith([KITCHEN], [], 3) },
    });
    render(
      <PositionsSection
        mandate={mandateWith([], [])}
        editable
        reduced={false}
        onChanged={changed}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }));
    const dialog = screen.getByRole('dialog', { name: 'Raum hinzufügen' });
    expect(within(dialog).getByLabelText(/^Bezeichnung/)).toHaveValue('Wohnzimmer');
    await userEvent.selectOptions(within(dialog).getByLabelText(/^Art/), 'CHILDRENS_ROOM');
    expect(within(dialog).getByLabelText(/^Bezeichnung/)).toHaveValue('Kinderzimmer');
    await userEvent.type(within(dialog).getByLabelText(/^Bezeichnung/), ' Anna');
    // Under 4 the order is by drag and drop (016 FR-006b), so there is no sort order.
    expect(within(dialog).queryByLabelText('Sortierreihenfolge')).toBeNull();
    expect(
      within(dialog).queryByRole('option', { name: 'Sonstiges häusliches Inventar' }),
    ).toBeNull();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    expect(requests.find((r) => r.call === `POST ${GROUPS}`)?.body).toEqual({
      version: 2,
      group: {
        insuredSum: 'householdContents',
        kind: 'CHILDRENS_ROOM',
        name: 'Kinderzimmer Anna',
        sortOrder: null,
        buildingId: BUILDING,
      },
    });
  });

  it('meldet eine schon vergebene Bezeichnung im Gebäude (016 FR-007)', async () => {
    stubServer({
      [`POST ${GROUPS}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'name', code: 'DUPLICATE' }],
        },
      },
    });
    render(
      <PositionsSection
        mandate={mandateWith([MISC, NON_OWNER], [])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }));
    const dialog = screen.getByRole('dialog', { name: 'Raum hinzufügen' });
    await userEvent.clear(within(dialog).getByLabelText(/^Bezeichnung/));
    await userEvent.type(
      within(dialog).getByLabelText(/^Bezeichnung/),
      'Sonstiges häusliches Inventar',
    );
    await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

    expect(
      await within(dialog).findAllByText('Diese Bezeichnung gibt es in diesem Gebäude schon.'),
    ).not.toHaveLength(0);
  });

  it('bietet unter Summen ohne Raum- oder Stallarten keine Art an', async () => {
    const requests = stubServer({
      [`POST ${GROUPS}`]: {
        status: 422,
        body: {
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'name', code: 'DUPLICATE' }],
        },
      },
    });
    render(
      <PositionsSection
        mandate={mandateWith([], [])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }));
    await userEvent.selectOptions(screen.getByLabelText(/^Versicherungssumme/), 'deadStock');
    expect(screen.getByLabelText(/^Bezeichnung/)).toHaveValue('Rinderstall');
    await userEvent.selectOptions(screen.getByLabelText(/^Versicherungssumme/), 'livestock');
    expect(screen.queryByLabelText(/^Art/)).toBeNull();
    expect(screen.getByLabelText(/^Bezeichnung/)).toHaveValue('Gruppe');
    await userEvent.clear(screen.getByLabelText(/^Bezeichnung/));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(screen.getByText('Bitte ausfüllen.')).toBeVisible();
    // Only the lookup of an open draft (025 FR-004); nothing was sent for the group.
    expect(requests.filter((r) => r.call !== 'GET /api/drafts')).toHaveLength(0);

    await userEvent.type(screen.getByLabelText(/^Bezeichnung/), 'Milchvieh');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(
      await screen.findAllByText('Diese Bezeichnung gibt es unter dieser Summe schon.'),
    ).toHaveLength(2);
  });

  it('ändert einen Stall, ohne die Summe anzubieten', async () => {
    const requests = stubServer({
      [`PUT ${GROUPS}/${STABLE.id}`]: { status: 200, body: mandateWith([STABLE], [], 3) },
    });
    render(
      <PositionsSection
        mandate={mandateWith([STABLE], [])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    await userEvent.click(
      screen.getByRole('button', { name: 'Gruppe „Rinderstall Nord“ bearbeiten' }),
    );
    expect(screen.queryByLabelText(/^Versicherungssumme/)).toBeNull();
    await userEvent.clear(screen.getByLabelText(/^Bezeichnung/));
    await userEvent.type(screen.getByLabelText(/^Bezeichnung/), 'Rinderstall Süd');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === `PUT ${GROUPS}/${STABLE.id}`)?.body).toMatchObject({
        group: { insuredSum: 'deadStock', kind: 'CATTLE_STABLE', name: 'Rinderstall Süd' },
      });
    });
  });

  it('löscht einen Raum nach Bestätigung mit seinen Positionen', async () => {
    const changed = vi.fn();
    const call = `DELETE ${GROUPS}/${KITCHEN.id}?version=2&confirmPositionsDeleted=true`;
    stubServer({ [call]: { status: 200, body: mandateWith([], [], 3) } });
    render(
      <PositionsSection
        mandate={mandateWith([KITCHEN], [position('a', 'Herd', '800.00', KITCHEN.id)])}
        editable
        reduced={false}
        onChanged={changed}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Raum „Küche“ löschen' }));
    expect(
      screen.getByText('Der Raum und seine Position werden gelöscht, auch die Fotos.'),
    ).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Raum löschen' }));

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
  });

  it('zeigt Fehler beim Löschen einer Gruppe', async () => {
    stubServer({});
    render(
      <PositionsSection
        mandate={mandateWith([STABLE], [])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    await userEvent.click(
      screen.getByRole('button', { name: 'Gruppe „Rinderstall Nord“ löschen' }),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Gruppe löschen' }));

    expect(await screen.findByRole('alert')).toBeVisible();
  });

  it('beschreibt die Folgen des Löschens', () => {
    const positions = [
      position('a', 'A', '1.00', STABLE.id, 'deadStock'),
      position('b', 'B', '1.00', STABLE.id, 'deadStock'),
    ];
    expect(deleteGroupConsequences(STABLE, positions)[0]).toBe(
      'Die Gruppe und ihre 2 Positionen werden gelöscht, auch die Fotos.',
    );
    expect(deleteGroupConsequences(KITCHEN, [])).toEqual([
      'Der Raum wird gelöscht. Er enthält keine Positionen.',
    ]);
    expect(deleteGroupConsequences(STABLE, [])).toEqual([
      'Die Gruppe wird gelöscht. Sie enthält keine Positionen.',
    ]);
  });

  it('ordnet eine Position einem Raum zu und leert die Auswahl beim Wechsel der Summe', async () => {
    const requests = stubServer({
      [`POST ${POSITIONS}`]: { status: 200, body: mandateWith([KITCHEN], [], 3) },
    });
    render(
      <PositionsSection
        mandate={mandateWith([KITCHEN], [])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
    expect(screen.queryByLabelText('Raum')).toBeNull();
    await userEvent.selectOptions(
      screen.getByLabelText(/^Versicherungssumme/),
      'householdContents',
    );
    await userEvent.selectOptions(screen.getByLabelText('Raum'), KITCHEN.id);
    await userEvent.selectOptions(screen.getByLabelText(/^Versicherungssumme/), 'livestock');
    await userEvent.selectOptions(
      screen.getByLabelText(/^Versicherungssumme/),
      'householdContents',
    );
    expect(screen.getByLabelText('Raum')).toHaveValue('');
    await userEvent.selectOptions(screen.getByLabelText('Raum'), KITCHEN.id);
    await userEvent.type(screen.getByLabelText(/^Titel/), 'Herd');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '800');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(
        (
          requests.find((r) => r.call === `POST ${POSITIONS}`)?.body as {
            position: Record<string, unknown>;
          }
        ).position,
      ).toMatchObject({ insuredSum: 'householdContents', groupId: KITCHEN.id });
    });
  });

  it('bietet bei mehreren Gebäuden die Auswahl „Gebäude“ an und verschiebt den Raum (016)', async () => {
    const second = 'z'.repeat(22);
    const requests = stubServer({
      [`PUT ${GROUPS}/${KITCHEN.id}`]: { status: 200, body: mandateWith([KITCHEN], [], 3) },
    });
    const mandate: Mandate = {
      ...mandateWith([KITCHEN, MISC, NON_OWNER], []),
      buildings: [
        { id: BUILDING, name: 'Wohnhaus' },
        { id: second, name: 'Altenteil' },
      ],
    };
    render(<PositionsSection mandate={mandate} editable reduced={false} onChanged={vi.fn()} />);

    await userEvent.click(screen.getByRole('button', { name: 'Raum „Küche“ bearbeiten' }));
    const dialog = screen.getByRole('dialog');
    const building = within(dialog).getByLabelText(/^Gebäude/);
    expect(building).toHaveValue(BUILDING);
    await userEvent.selectOptions(building, second);
    await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === `PUT ${GROUPS}/${KITCHEN.id}`)?.body).toMatchObject({
        group: { buildingId: second },
      });
    });
  });

  it('wählt beim Anlegen das erste Gebäude vor', async () => {
    const mandate: Mandate = {
      ...mandateWith([MISC, NON_OWNER], []),
      buildings: [
        { id: BUILDING, name: 'Wohnhaus' },
        { id: 'z'.repeat(22), name: 'Altenteil' },
      ],
    };
    render(<PositionsSection mandate={mandate} editable reduced={false} onChanged={vi.fn()} />);

    await userEvent.click(screen.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }));

    expect(within(screen.getByRole('dialog')).getByLabelText(/^Gebäude/)).toHaveValue(BUILDING);
  });

  it('zeigt an gleichnamigen Räumen einen Hinweis auf den Namenskonflikt (016 FR-007a)', () => {
    const second: PositionGroup = { ...KITCHEN, id: 'q'.repeat(22), name: 'KÜCHE' };
    render(
      <PositionsSection
        mandate={mandateWith([KITCHEN, second, MISC, NON_OWNER], [])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    const hints = screen
      .getAllByRole('status')
      .filter((element) => element.textContent.startsWith('Namenskonflikt'));
    expect(hints).toHaveLength(2);
    expect(hints[0]).toHaveTextContent(
      'Namenskonflikt: In diesem Gebäude gibt es mehrere Räume „Küche“. Bitte den Raum umbenennen.',
    );
    expect(hints[0]).toHaveClass('name-conflict');
  });

  it('weist im Raumdialog auf einen vergebenen Namen hin und speichert trotzdem', async () => {
    const changed = vi.fn();
    const requests = stubServer({
      [`POST ${GROUPS}`]: { status: 200, body: mandateWith([KITCHEN], [], 3) },
    });
    render(
      <PositionsSection
        mandate={mandateWith([KITCHEN, MISC, NON_OWNER], [])}
        editable
        reduced={false}
        onChanged={changed}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }));
    const dialog = screen.getByRole('dialog', { name: 'Raum hinzufügen' });
    await userEvent.selectOptions(within(dialog).getByLabelText(/^Art/), 'KITCHEN');

    expect(
      within(dialog).getByText(
        'Diesen Namen hat schon ein anderer Raum in diesem Gebäude. Bitte einen eindeutigen Namen wählen, zum Beispiel „Küche 2“.',
      ),
    ).toBeVisible();
    await userEvent.type(within(dialog).getByLabelText(/^Bezeichnung/), ' 2');
    expect(within(dialog).queryByText(/Diesen Namen hat schon/)).toBeNull();
    await userEvent.clear(within(dialog).getByLabelText(/^Bezeichnung/));
    await userEvent.type(within(dialog).getByLabelText(/^Bezeichnung/), 'küche');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    expect(requests.find((r) => r.call === `POST ${GROUPS}`)?.body).toMatchObject({
      group: { name: 'küche' },
    });
  });

  it('zeigt nach Änderung des Mandats die gespeicherte Art lesbar (025 FR-008)', async () => {
    const draft = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'POSITION_GROUP',
      mandateId: MANDATE_ID,
      objectId: STABLE.id,
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
    };
    stubServer({
      'GET /api/drafts': { status: 200, body: { drafts: [draft] } },
      [`GET /api/drafts/${draft.id}`]: {
        status: 200,
        body: {
          ...draft,
          baseVersion: 1,
          mandateChanged: true,
          values: {
            insuredSum: STABLE.insuredSum,
            kind: 'OTHER',
            name: STABLE.name,
            sortOrder: '',
          },
        },
      },
    });
    render(
      <PositionGroupForm
        mandate={mandateWith([STABLE], [])}
        group={STABLE}
        onDone={vi.fn()}
        onCancel={vi.fn()}
      />,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(screen.getByLabelText(/^Art/)).toHaveAccessibleDescription(
      new RegExp(`Gespeichert: ${kindLabel(STABLE.kind)}`),
    );
  });
});
