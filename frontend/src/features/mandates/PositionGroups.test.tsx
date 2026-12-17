/**
 * Tests of rooms, stables and free groups in the positions section (spec 015 US1 to US3).
 */
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import type { PositionGroup } from './positionGroups';
import { deleteGroupConsequences, PositionsSection } from './PositionsSection';
import type { Position } from './positionsApi';

/** Path of the groups. */
const GROUPS = `/api/mandates/${MANDATE_ID}/position-groups`;

/** Path of the positions. */
const POSITIONS = `/api/mandates/${MANDATE_ID}/positions`;

/** The kitchen. */
const KITCHEN: PositionGroup = {
  id: 'k'.repeat(22),
  insuredSum: 'householdContents',
  kind: 'KITCHEN',
  name: 'Küche',
  sortOrder: null,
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
  return { ...testMandate({ version }), positionGroups: groups, positions };
}

describe('Räume, Ställe und Gruppen', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt Positionen unter ihrem Raum mit Zwischensumme und danach „ohne Raum“', () => {
    render(
      <PositionsSection
        mandate={mandateWith(
          [KITCHEN],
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
    const rest = screen.getByRole('region', { name: 'ohne Raum' });
    expect(within(rest).getByText('Sofa')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Raum „Küche“ bearbeiten' })).toBeVisible();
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
    await userEvent.type(within(dialog).getByLabelText('Sortierreihenfolge'), '3');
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
        sortOrder: '3',
      },
    });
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
    expect(requests).toHaveLength(0);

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

  it('löscht einen Raum nach Bestätigung; seine Positionen bleiben', async () => {
    const changed = vi.fn();
    const call = `DELETE ${GROUPS}/${KITCHEN.id}?version=2&confirmPositionsUngrouped=true`;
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
      screen.getByText(
        'Der Raum enthält 1 Position. Sie bleibt erhalten und steht danach ohne Raum.',
      ),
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
      'Die Gruppe enthält 2 Positionen. Sie bleiben erhalten und stehen danach ohne Gruppe.',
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
});
