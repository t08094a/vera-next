/**
 * Tests of the choice of room or standard group in the position form (spec 016 FR-004, FR-008).
 */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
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
  it('steht neben dem Mandat und beginnt mit der Überschrift (031 FR-020)', () => {
    render(<PositionForm mandate={MANDATE} onDone={vi.fn()} onCancel={vi.fn()} />);

    const form = screen.getByRole('dialog', { name: 'Position hinzufügen' });
    expect(form).not.toHaveAttribute('aria-modal');
    expect(within(form).getByRole('heading', { name: 'Position hinzufügen' })).toHaveFocus();
    expect(within(form).getByRole('button', { name: 'Speichern' })).toHaveClass('primary');
  });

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

  describe('Hinweis netto/brutto (018)', () => {
    /** The text for amounts without VAT. */
    const NET = 'Optierendes Mandat: Betrag netto (ohne Umsatzsteuer) eingeben.';
    /** The text for household contents. */
    const GROSS =
      'Häusliches Inventar: Betrag immer brutto (mit Umsatzsteuer) eingeben, auch bei optierenden Mandaten.';

    /**
     * The mandate with a value of „optierend“.
     *
     * @param vatDeductible the value
     * @returns the mandate
     */
    function withVat(vatDeductible: boolean | null): Mandate {
      return { ...MANDATE, content: { ...MANDATE.content, vatDeductible } };
    }

    it('zeigt bei optierend vor dem Betrag „netto“, bei 4 sofort „brutto“', async () => {
      render(<PositionForm mandate={withVat(true)} onDone={vi.fn()} onCancel={vi.fn()} />);

      const net = screen.getByText(NET);
      const amount = screen.getByLabelText(/^Betrag je Stück in Euro/);
      expect(amount.getAttribute('aria-describedby')).toContain(net.id);
      expect(net.compareDocumentPosition(amount) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();

      await userEvent.selectOptions(
        screen.getByLabelText(/Versicherungssumme/),
        'householdContents',
      );

      expect(screen.queryByText(NET)).toBeNull();
      const gross = screen.getByText(GROSS);
      expect(
        screen.getByLabelText(/^Betrag je Stück in Euro/).getAttribute('aria-describedby'),
      ).toContain(gross.id);
    });

    it('verweist bei Erntewerten am Preis auf den Hinweis', async () => {
      render(<PositionForm mandate={withVat(true)} onDone={vi.fn()} onCancel={vi.fn()} />);

      await userEvent.selectOptions(screen.getByLabelText(/Versicherungssumme/), 'harvestValue');
      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'GRAIN');

      const net = screen.getByText(NET);
      expect(
        screen.getByLabelText(/^Preis ohne Umsatzsteuer/).getAttribute('aria-describedby'),
      ).toContain(net.id);
    });

    it('zeigt bei nicht optierenden Mandaten keinen Hinweis', () => {
      for (const vat of [false, null]) {
        const { unmount } = render(
          <PositionForm mandate={withVat(vat)} onDone={vi.fn()} onCancel={vi.fn()} />,
        );
        expect(screen.queryByText(NET)).toBeNull();
        expect(screen.queryByText(GROSS)).toBeNull();
        unmount();
      }
    });
  });

  describe('Einzelstück über der Wertgrenze (019)', () => {
    /** The rules of today with the defaults. */
    const RULES = {
      valueLimit: '50000.00',
      outsideSharePercent: '50',
      depreciationPercent: '10',
      floor: '50000.00',
    };
    /** The mandate valid from 2021. */
    const FROM_2021: Mandate = {
      ...MANDATE,
      content: { ...MANDATE.content, validFrom: '2021-01-01' },
    };

    /**
     * Opens the form for a new position under a sum and types the amount.
     *
     * @param sum the sum
     * @param amount the amount as typed
     * @param mandate the mandate
     */
    async function typeAmount(
      sum: string,
      amount: string,
      mandate: Mandate = FROM_2021,
    ): Promise<void> {
      render(
        <PositionForm
          mandate={mandate}
          singleItemRules={RULES}
          onDone={vi.fn()}
          onCancel={vi.fn()}
        />,
      );
      await userEvent.selectOptions(screen.getByLabelText(/Versicherungssumme/), sum);
      await userEvent.type(screen.getByLabelText(/^Titel/), 'Mähdrescher');
      await userEvent.type(screen.getByLabelText(/^Betrag je Stück in Euro/), amount);
    }

    it('zeigt den Abschnitt in 2c über der Wertgrenze mit Bedingungen und Datum', async () => {
      await typeAmount('deadStockSingleItems', '140.000');

      const section = screen.getByRole('group', { name: /Einzelstück über 50.000 €/ });
      const outside = within(section).getByRole('group', {
        name: /Mehr als 50 % außerhalb des Versicherungsbetriebs eingesetzt/,
      });
      expect(within(outside).getByRole('radio', { name: 'Nein' })).toBeChecked();
      expect(
        within(section).getByRole('group', { name: /fremdarbeitenden Bruchteilsgemeinschaft/ }),
      ).toBeVisible();
      expect(within(section).getByLabelText(/^Erste Abschreibung zum/)).toHaveValue('2022-01-01');
      expect(within(section).getByLabelText(/^Bauart \/ Typ/)).toBeVisible();
      expect(within(section).getByLabelText(/^Preis in Euro/)).toBeVisible();
    });

    it('zeigt nichts bis zur Wertgrenze und außerhalb des Toten Inventars', async () => {
      await typeAmount('deadStockSingleItems', '50.000');
      expect(screen.queryByRole('group', { name: /Einzelstück/ })).toBeNull();
      await userEvent.selectOptions(screen.getByLabelText(/Versicherungssumme/), 'livestock');
      expect(screen.queryByRole('group', { name: /Einzelstück/ })).toBeNull();
    });

    it('fragt in 2a kein Datum ab und weist bei einer Bedingung auf 2c hin', async () => {
      await typeAmount('deadStock', '70.000');
      const section = screen.getByRole('group', { name: /Einzelstück/ });
      expect(within(section).queryByLabelText(/^Erste Abschreibung zum/)).toBeNull();
      expect(screen.queryByText(/gehört nach 2c/)).toBeNull();

      const outside = within(section).getByRole('group', { name: /außerhalb/ });
      await userEvent.click(within(outside).getByRole('radio', { name: 'Ja' }));

      expect(screen.getByText(/gehört nach 2c \(Totes Inventar Einzelstücke\)/)).toBeVisible();
    });

    it('weist bei gewerblichem Betrieb in 2b auf 2c hin', async () => {
      await typeAmount('deadStockCommercial', '70.000', {
        ...FROM_2021,
        content: { ...FROM_2021.content, commercialOperation: true },
      });
      expect(screen.getByText(/gehört nach 2c/)).toBeVisible();
    });

    it('zeigt die Zusatzangaben der Art Allgemein nicht bei Maschinen', async () => {
      await typeAmount('deadStockSingleItems', '140.000');
      await userEvent.selectOptions(screen.getByLabelText(/^Art/), 'MACHINE');
      const section = screen.getByRole('group', { name: /Einzelstück/ });
      expect(within(section).queryByLabelText(/^Bauart \/ Typ/)).toBeNull();
      expect(within(section).getByLabelText(/^Anschaffungsdatum/)).toBeVisible();
    });

    it('weist bei optierend am Preis auf netto hin', async () => {
      await typeAmount('deadStockSingleItems', '140.000', {
        ...FROM_2021,
        content: { ...FROM_2021.content, vatDeductible: true },
      });
      const net = screen.getByText(
        'Optierendes Mandat: Betrag netto (ohne Umsatzsteuer) eingeben.',
      );
      expect(screen.getByLabelText(/^Preis in Euro/).getAttribute('aria-describedby')).toContain(
        net.id,
      );
    });

    it('sendet die Angaben, in 2c mit Datum; unter der Wertgrenze ohne', async () => {
      const requests = stubServer({
        [`POST /api/mandates/${MANDATE.id}/positions`]: { status: 200, body: FROM_2021 },
      });
      await typeAmount('deadStockSingleItems', '140.000');
      await userEvent.type(screen.getByLabelText(/^Preis in Euro/), '119.000');
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

      expect(requests[0]?.body).toMatchObject({
        position: {
          insuredSum: 'deadStockSingleItems',
          quantity: '1',
          singleItem: {
            mostlyUsedOutside: false,
            contractingCommunity: false,
            firstDepreciationOn: '2022-01-01',
            price: '119000.00',
          },
        },
      });
    });

    it('sendet unter der Wertgrenze kein singleItem', async () => {
      const requests = stubServer({
        [`POST /api/mandates/${MANDATE.id}/positions`]: { status: 200, body: FROM_2021 },
      });
      await typeAmount('deadStockSingleItems', '20.000');
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

      expect(requests[0]?.body).toMatchObject({ position: { singleItem: null } });
    });

    it('zeigt Feldfehler des Servers am Feld', async () => {
      stubServer({
        [`POST /api/mandates/${MANDATE.id}/positions`]: {
          status: 422,
          body: {
            status: 422,
            code: 'VALIDATION_FAILED',
            errors: [{ field: 'singleItem.firstDepreciationOn', code: 'NOT_JANUARY_FIRST' }],
          },
        },
      });
      await typeAmount('deadStockSingleItems', '140.000');
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

      expect(await screen.findByText('Bitte einen 1. Januar wählen.')).toBeVisible();
    });

    it('lehnt in 2c eine Anzahl über 1 im Formular ab, ohne zu senden', async () => {
      const requests = stubServer({});
      await typeAmount('deadStockSingleItems', '140.000');
      const quantity = screen.getByLabelText(/^Anzahl/);
      await userEvent.clear(quantity);
      await userEvent.type(quantity, '3');
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

      expect(
        screen.getByText('Ein Einzelstück über der Wertgrenze hat die Anzahl 1.'),
      ).toBeVisible();
      expect(requests).toHaveLength(0);
    });

    it('behält gespeicherte Angaben unter der Wertgrenze', async () => {
      const requests = stubServer({
        [`PUT /api/mandates/${MANDATE.id}/positions/${'p'.repeat(22)}`]: {
          status: 200,
          body: FROM_2021,
        },
      });
      const stored = {
        id: 'p'.repeat(22),
        kind: 'GENERAL' as const,
        insuredSum: 'deadStockSingleItems',
        title: 'Mähdrescher',
        amount: '40000.00',
        quantity: '1',
        value: '40000.00',
        hasPhoto: false,
        singleItem: {
          mostlyUsedOutside: true,
          contractingCommunity: false,
          firstDepreciationOn: '2022-01-01',
        },
      };
      render(
        <PositionForm
          mandate={FROM_2021}
          position={stored}
          singleItemRules={RULES}
          onDone={vi.fn()}
          onCancel={vi.fn()}
        />,
      );

      expect(screen.getByRole('group', { name: /Einzelstück/ })).toBeVisible();
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
      const sent = requests.find((request) => request.call.startsWith('PUT'));
      expect(sent?.body).toMatchObject({
        position: { singleItem: { mostlyUsedOutside: true, firstDepreciationOn: '2022-01-01' } },
      });
    });

    it('erklärt fehlende Einzelstück-Angaben, wenn die Regeln nicht geladen sind', async () => {
      stubServer({
        [`POST /api/mandates/${MANDATE.id}/positions`]: {
          status: 422,
          body: {
            status: 422,
            code: 'VALIDATION_FAILED',
            errors: [{ field: 'singleItem', code: 'REQUIRED' }],
          },
        },
      });
      render(<PositionForm mandate={FROM_2021} onDone={vi.fn()} onCancel={vi.fn()} />);
      await userEvent.selectOptions(
        screen.getByLabelText(/Versicherungssumme/),
        'deadStockSingleItems',
      );
      await userEvent.type(screen.getByLabelText(/^Titel/), 'Mähdrescher');
      await userEvent.type(screen.getByLabelText(/^Betrag je Stück in Euro/), '140.000');
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

      expect(await screen.findByText(/Angaben zum Einzelstück nötig/)).toBeVisible();
    });
  });

  it('setzt einen Entwurf fort und markiert Abweichungen vom gespeicherten Stand (025)', async () => {
    const draft = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'POSITION',
      mandateId: MANDATE.id,
      objectId: null,
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
    };
    stubServer({
      'GET /api/drafts': { status: 200, body: { drafts: [draft] } },
      [`GET /api/drafts/${draft.id}`]: {
        status: 200,
        body: {
          ...draft,
          baseVersion: 0,
          mandateChanged: true,
          values: { title: 'Pflug', amount: '1.200,00' },
        },
      },
    });
    render(<PositionForm mandate={MANDATE} onDone={vi.fn()} onCancel={vi.fn()} />);

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(screen.getByLabelText(/^Titel/)).toHaveValue('Pflug');
    expect(screen.getAllByText('Gespeichert: leer').length).toBeGreaterThanOrEqual(2);
  });

  it('zeigt auch an Auswahlfeldern den gespeicherten Wert lesbar (025 FR-008)', async () => {
    const draft = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'POSITION',
      mandateId: MANDATE.id,
      objectId: null,
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
    };
    stubServer({
      'GET /api/drafts': { status: 200, body: { drafts: [draft] } },
      [`GET /api/drafts/${draft.id}`]: {
        status: 200,
        body: {
          ...draft,
          baseVersion: 0,
          mandateChanged: true,
          values: { kind: 'VEHICLE', vehicleType: 'TRACTOR', title: 'Schlepper' },
        },
      },
    });
    render(<PositionForm mandate={MANDATE} onDone={vi.fn()} onCancel={vi.fn()} />);

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(screen.getByLabelText(/^Art/)).toHaveAccessibleDescription(/Gespeichert: Allgemein/);
    expect(screen.getByLabelText(/^Fahrzeugart/)).toHaveAccessibleDescription(
      /Gespeichert: keine Angabe/,
    );
  });
});
