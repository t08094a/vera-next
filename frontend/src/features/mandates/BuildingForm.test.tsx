/**
 * Tests of buildings in the positions section: dialog, sections with subtotal, order and deletion
 * (spec 016 US3; contracts/ui.md; tasks.md T042, T043).
 */
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import type { PositionGroup } from './positionGroups';
import { PositionsSection } from './PositionsSection';
import type { Position } from './positionsApi';

/** Path of the buildings. */
const BUILDINGS = `/api/mandates/${MANDATE_ID}/buildings`;

/** Path of the order. */
const ORDER = `/api/mandates/${MANDATE_ID}/household-order`;

const HOUSE = 'w'.repeat(22);
const OLD = 'a'.repeat(22);

/**
 * A group under 4.
 *
 * @param id the id letter
 * @param kind the kind
 * @param name the name
 * @param buildingId the building
 * @returns the group
 */
function household(
  id: string,
  kind: PositionGroup['kind'],
  name: string,
  buildingId: string,
): PositionGroup {
  return {
    id: id.repeat(22),
    insuredSum: 'householdContents',
    kind,
    name,
    sortOrder: null,
    buildingId,
  };
}

/**
 * The two standard groups of a building.
 *
 * @param letters two id letters
 * @param buildingId the building
 * @returns the groups
 */
function standard(letters: string, buildingId: string): PositionGroup[] {
  return [
    household(letters.charAt(0), 'HOUSEHOLD_MISC', 'Sonstiges häusliches Inventar', buildingId),
    household(
      letters.charAt(1),
      'HOUSEHOLD_NON_OWNER',
      'Nicht Hauseigent. o. häusliches Inventar',
      buildingId,
    ),
  ];
}

/**
 * A position under 4.
 *
 * @param id the id letter
 * @param title the title
 * @param groupId the group
 * @returns the position
 */
function position(id: string, title: string, groupId: string): Position {
  return {
    id: id.repeat(22),
    kind: 'GENERAL',
    insuredSum: 'householdContents',
    title,
    amount: '100.00',
    quantity: '1',
    value: '100.00',
    sortOrder: null,
    description: null,
    internalNote: null,
    publicNote: null,
    hasPhoto: false,
    groupId,
  };
}

const KITCHEN = household('k', 'KITCHEN', 'Küche', HOUSE);
const STUDY = household('s', 'STUDY', 'Büro', OLD);

/** One building with a kitchen. */
const ONE: Mandate = {
  ...testMandate(),
  positionGroups: [KITCHEN, ...standard('mn', HOUSE)],
  buildings: [{ id: HOUSE, name: 'Wohnhaus' }],
};

/** Wohnhaus with kitchen and Altenteil with study and a position. */
const TWO: Mandate = {
  ...testMandate(),
  positionGroups: [KITCHEN, ...standard('mn', HOUSE), STUDY, ...standard('op', OLD)],
  positions: [position('x', 'Schreibtisch', STUDY.id), position('y', 'Truhe', 'o'.repeat(22))],
  buildings: [
    { id: HOUSE, name: 'Wohnhaus' },
    { id: OLD, name: 'Altenteil' },
  ],
};

describe('Gebäude', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt ein einzelnes Gebäude nicht und bietet keine Gebäudeschaltflächen an', () => {
    render(<PositionsSection mandate={ONE} editable reduced={false} onChanged={vi.fn()} />);

    expect(screen.queryByRole('region', { name: 'Wohnhaus' })).toBeNull();
    expect(screen.queryByRole('button', { name: /Gebäude „Wohnhaus“/ })).toBeNull();
    expect(screen.getByRole('button', { name: 'Gebäude hinzufügen' })).toBeVisible();
  });

  it('legt ein zweites Gebäude an, mit Hinweis auf den Namen des bisherigen', async () => {
    const changed = vi.fn();
    const requests = stubServer({ [`POST ${BUILDINGS}`]: { status: 200, body: TWO } });
    render(<PositionsSection mandate={ONE} editable reduced={false} onChanged={changed} />);

    await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));
    const dialog = screen.getByRole('dialog', { name: 'Gebäude hinzufügen' });
    expect(
      within(dialog).getByText(
        'Das bisherige Gebäude heißt „Wohnhaus“. Sie können es danach umbenennen.',
      ),
    ).toBeVisible();
    await userEvent.type(within(dialog).getByLabelText(/^Bezeichnung/), 'Altenteil');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    expect(requests.find((r) => r.call === `POST ${BUILDINGS}`)?.body).toEqual({
      version: 2,
      building: { name: 'Altenteil' },
    });
  });

  it('steht neben dem Mandat und gibt den Fokus danach zurück (031 FR-020)', async () => {
    stubServer({});
    render(<PositionsSection mandate={ONE} editable reduced={false} onChanged={vi.fn()} />);
    const opener = screen.getByRole('button', { name: 'Gebäude hinzufügen' });
    await userEvent.click(opener);

    const form = screen.getByRole('dialog', { name: 'Gebäude hinzufügen' });
    expect(form).not.toHaveAttribute('aria-modal');
    expect(within(form).getByRole('heading')).toHaveFocus();
    expect(within(form).getByRole('button', { name: 'Speichern' })).toHaveClass('primary');

    await userEvent.click(within(form).getByRole('button', { name: 'Abbrechen' }));
    expect(opener).toHaveFocus();
  });

  it('zeigt mehrere Gebäude als Abschnitte mit Zwischensumme, Räumen und Standardgruppen', () => {
    render(<PositionsSection mandate={TWO} editable reduced={false} onChanged={vi.fn()} />);

    const old = screen.getByRole('region', { name: 'Altenteil' });
    expect(within(old).getByText('Altenteil: Zwischensumme 200,00 €')).toBeVisible();
    expect(within(old).getByRole('region', { name: 'Büro (Arbeitszimmer/Büro)' })).toBeVisible();
    expect(within(old).getByText('Truhe')).toBeVisible();
    const house = screen.getByRole('region', { name: 'Wohnhaus' });
    expect(house.classList.contains('print-hidden')).toBe(true);
    expect(old.classList.contains('print-hidden')).toBe(false);
    expect(screen.getByRole('button', { name: 'Gebäude „Wohnhaus“ nach oben' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Gebäude „Altenteil“ nach unten' })).toBeDisabled();
  });

  it('verschiebt ein Gebäude mit „Nach oben“', async () => {
    const changed = vi.fn();
    const requests = stubServer({ [`PUT ${ORDER}`]: { status: 200, body: TWO } });
    render(<PositionsSection mandate={TWO} editable reduced={false} onChanged={changed} />);

    await userEvent.click(screen.getByRole('button', { name: 'Gebäude „Altenteil“ nach oben' }));

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    expect(requests.find((r) => r.call === `PUT ${ORDER}`)?.body).toEqual({
      version: 2,
      order: {
        buildings: [
          { buildingId: OLD, roomIds: [STUDY.id] },
          { buildingId: HOUSE, roomIds: [KITCHEN.id] },
        ],
      },
    });
  });

  it('löscht ein Gebäude nach Bestätigung mit Anzahl Räume und Positionen', async () => {
    const changed = vi.fn();
    const requests = stubServer({
      [`DELETE ${BUILDINGS}/${OLD}?version=2&confirmContentsDeleted=true`]: {
        status: 200,
        body: ONE,
      },
    });
    render(<PositionsSection mandate={TWO} editable reduced={false} onChanged={changed} />);

    await userEvent.click(screen.getByRole('button', { name: 'Gebäude „Altenteil“ löschen' }));
    const dialog = screen.getByRole('alertdialog');
    expect(
      within(dialog).getByText(
        'Das Gebäude „Altenteil“, sein Raum und alle 2 Positionen werden gelöscht, auch die Fotos.',
      ),
    ).toBeVisible();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Gebäude löschen' }));

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    expect(requests).toHaveLength(1);
  });

  it('benennt ein Gebäude um', async () => {
    const requests = stubServer({ [`PUT ${BUILDINGS}/${HOUSE}`]: { status: 200, body: TWO } });
    render(<PositionsSection mandate={TWO} editable reduced={false} onChanged={vi.fn()} />);

    await userEvent.click(screen.getByRole('button', { name: 'Gebäude „Wohnhaus“ bearbeiten' }));
    const dialog = screen.getByRole('dialog', { name: 'Gebäude bearbeiten' });
    const name = within(dialog).getByLabelText(/^Bezeichnung/);
    expect(name).toHaveValue('Wohnhaus');
    await userEvent.clear(name);
    await userEvent.type(name, 'Haupthaus');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === `PUT ${BUILDINGS}/${HOUSE}`)?.body).toEqual({
        version: 2,
        building: { name: 'Haupthaus' },
      });
    });
  });

  describe('Entwurf (025)', () => {
    /** A draft of a new building of the mandate. */
    const DRAFT = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'BUILDING',
      mandateId: MANDATE_ID,
      objectId: null,
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
    };

    /** The draft with its values. */
    const DETAIL = {
      status: 200,
      body: { ...DRAFT, baseVersion: 1, mandateChanged: false, values: { name: 'Altenteil' } },
    };

    it('bietet einen Entwurf im Dialog an und setzt ihn fort', async () => {
      stubServer({
        'GET /api/drafts': { status: 200, body: { drafts: [DRAFT] } },
        [`GET /api/drafts/${DRAFT.id}`]: DETAIL,
      });
      render(<PositionsSection mandate={ONE} editable reduced={false} onChanged={vi.fn()} />);

      await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));
      const dialog = screen.getByRole('dialog', { name: 'Gebäude hinzufügen' });
      await userEvent.click(
        await within(dialog).findByRole('button', { name: 'Entwurf fortsetzen' }),
      );

      expect(within(dialog).getByLabelText(/^Bezeichnung/)).toHaveValue('Altenteil');
    });

    it('bindet den Entwurf nach dem Anlegen an das neue Gebäude', async () => {
      const requests = stubServer({
        'GET /api/drafts': { status: 200, body: { drafts: [] } },
        'PUT /api/drafts': { status: 200, body: { id: DRAFT.id, savedAt: DRAFT.savedAt } },
        [`POST /api/drafts/${DRAFT.id}/saved`]: { status: 204 },
        [`POST ${BUILDINGS}`]: { status: 200, body: TWO },
      });
      render(<PositionsSection mandate={ONE} editable reduced={false} onChanged={vi.fn()} />);
      await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));
      const dialog = screen.getByRole('dialog', { name: 'Gebäude hinzufügen' });
      await waitFor(() => {
        expect(requests.map((r) => r.call)).toContain('GET /api/drafts');
      });

      await userEvent.type(within(dialog).getByLabelText(/^Bezeichnung/), 'Altenteil');
      expect(
        await within(dialog).findByText(/Entwurf gesichert um/, {}, { timeout: 4000 }),
      ).toBeVisible();
      await userEvent.click(within(dialog).getByRole('button', { name: 'Speichern' }));

      await waitFor(() => {
        expect(requests.find((r) => r.call === `POST /api/drafts/${DRAFT.id}/saved`)?.body).toEqual(
          {
            mandateId: MANDATE_ID,
            objectId: OLD,
          },
        );
      });
    });

    it('öffnet den Dialog eines über die Adresse genannten Entwurfs', async () => {
      stubServer({ [`GET /api/drafts/${DRAFT.id}`]: DETAIL });
      const handled = vi.fn();
      render(
        <PositionsSection
          mandate={ONE}
          editable
          reduced={false}
          onChanged={vi.fn()}
          requestedDraft={{ id: DRAFT.id, handled }}
        />,
      );

      const dialog = await screen.findByRole('dialog', { name: 'Gebäude hinzufügen' });
      expect(
        await within(dialog).findByRole('button', { name: 'Entwurf fortsetzen' }),
      ).toBeVisible();
      expect(handled).toHaveBeenCalled();
    });

    it('öffnet ihn nicht unter einer Rückfrage, die sonst gesperrt wäre (031 FR-024)', async () => {
      stubServer({ [`GET /api/drafts/${DRAFT.id}`]: DETAIL });
      const handled = vi.fn();
      render(
        <>
          <PositionsSection
            mandate={ONE}
            editable
            reduced={false}
            onChanged={vi.fn()}
            requestedDraft={{ id: DRAFT.id, handled }}
          />
          <ConfirmDialog
            title="Kündigen"
            mandateNumber="10042"
            policyholder="Erika Mustermann"
            consequences={[]}
            confirmLabel="Kündigen"
            onConfirm={vi.fn()}
            onCancel={vi.fn()}
          />
        </>,
      );

      await waitFor(() => {
        expect(handled).toHaveBeenCalled();
      });
      expect(screen.queryByRole('dialog', { name: 'Gebäude hinzufügen' })).toBeNull();
    });
  });
});
