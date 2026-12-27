/**
 * Tests of the positions on the detail page and of the position dialog (spec 010 T017, T018; spec
 * 011).
 */
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { saveFile } from '../../shared/ui/saveFile';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubLayout, testDocument } from '../../test/preview';
import { holdAnswer, stubServer, type StubAnswer } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import { PositionsSection } from './PositionsSection';
import type { PositionGroup } from './positionGroups';
import type { Position } from './positionsApi';

vi.mock('../../shared/ui/saveFile', () => ({ saveFile: vi.fn() }));
vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));

/** Path of the positions. */
const POSITIONS = `/api/mandates/${MANDATE_ID}/positions`;

/** ID of the test position. */
const POSITION_ID = 'p'.repeat(22);

/**
 * A Kfz position.
 *
 * @param extra changed fields
 * @returns the position
 */
function tractor(extra: Partial<Position> = {}): Position {
  return {
    id: POSITION_ID,
    kind: 'VEHICLE',
    insuredSum: 'deadStock',
    title: 'Traktor',
    amount: '25000.00',
    quantity: '2',
    value: '50000.00',
    sortOrder: null,
    description: null,
    internalNote: 'nur intern',
    publicNote: 'für den VN',
    hasPhoto: false,
    vehicle: {
      registrationPlate: 'AN-XY 123',
      manufacturer: 'Fendt',
      model: '724 Vario',
      vehicleType: 'TRACTOR',
      firstRegistration: '2019-04-01',
      vin: null,
    },
    ...extra,
  };
}

/**
 * A machine position with a measure.
 *
 * @returns the position
 */
function machine(): Position {
  return {
    id: 'm'.repeat(22),
    kind: 'MACHINE',
    insuredSum: 'deadStock',
    title: 'Güllefass',
    amount: '12000.00',
    quantity: '1',
    value: '12000.00',
    sortOrder: null,
    description: null,
    internalNote: null,
    publicNote: null,
    hasPhoto: false,
    vehicle: null,
    machine: {
      manufacturer: 'Kotte',
      model: 'PT 18.500',
      serialNumber: 'K-123',
      yearOfManufacture: '2015',
      variant: null,
      machineType: 'LOADING_AND_TRANSPORT',
    },
    measure: { value: '18.5', unit: 'CUBIC_METRE' },
  };
}

/**
 * A mandate with the given positions.
 *
 * @param positions the positions
 * @param version the version
 * @returns the mandate
 */
function withPositions(positions: Position[], version = 2): Mandate {
  const mandate = testMandate({ version });
  return {
    ...mandate,
    positions,
    content: {
      ...mandate.content,
      insuredSums: { ...mandate.content.insuredSums, deadStock: '50000.00' },
    },
  };
}

describe('PositionsSection', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt Positionen gruppiert nach Summe mit Betrag × Anzahl und Kfz-Angaben', () => {
    render(
      <PositionsSection
        mandate={withPositions([tractor()])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    const group = screen.getByRole('region', { name: '2a) Totes Inventar' });
    expect(within(group).getByText(/50\.000,00 €/, { selector: 'h3' })).toBeVisible();
    expect(within(group).getByText('2 × 25.000,00 € = 50.000,00 €')).toBeVisible();
    expect(within(group).getByText('AN-XY 123')).toBeVisible();
    expect(within(group).getByText('Fendt, 724 Vario, Traktor / Zugmaschine')).toBeVisible();
    expect(within(group).getByText('01.04.2019')).toBeVisible();
    expect(within(group).getByText('nur intern')).toBeVisible();
  });

  it('kennzeichnet aus dem Altsystem übernommene Positionen zur Prüfung (024 FR-008)', () => {
    render(
      <PositionsSection
        mandate={withPositions([
          tractor({ importReview: true }),
          tractor({ id: 'q'.repeat(22), title: 'Gespeichert', importReview: false }),
        ])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    expect(
      within(screen.getByRole('article', { name: 'Traktor' })).getByText(
        'Aus dem Altsystem übernommen – bitte prüfen',
      ),
    ).toBeVisible();
    expect(
      within(screen.getByRole('article', { name: 'Gespeichert' })).queryByText(
        /Aus dem Altsystem übernommen/,
      ),
    ).toBeNull();
  });

  it('kennzeichnet bei optierend die Überschriften netto bzw. bei 4 brutto (018)', () => {
    const building = 'w'.repeat(22);
    const misc: PositionGroup = {
      id: 's'.repeat(22),
      insuredSum: 'householdContents',
      kind: 'HOUSEHOLD_MISC',
      name: 'Sonstiges häusliches Inventar',
      sortOrder: null,
      buildingId: building,
    };
    const optierend = withPositions([
      tractor(),
      tractor({ id: 'h'.repeat(22), insuredSum: 'householdContents', groupId: misc.id }),
    ]);
    render(
      <PositionsSection
        mandate={{
          ...optierend,
          positionGroups: [misc],
          buildings: [{ id: building, name: 'Wohnhaus' }],
          content: { ...optierend.content, vatDeductible: true },
        }}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    const deadStock = screen.getByRole('region', { name: '2a) Totes Inventar' });
    expect(within(deadStock).getByText('netto', { selector: 'h3 span' })).toBeVisible();
    const household = screen.getByRole('region', { name: '4. Häusliches Inventar' });
    expect(within(household).getByText('brutto', { selector: 'h3 span' })).toBeVisible();
  });

  it('kennzeichnet bei nicht optierenden Mandaten keine Überschrift (018)', () => {
    render(
      <PositionsSection
        mandate={withPositions([tractor()])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    expect(screen.queryByText(/^(netto|brutto)$/, { selector: 'h3 span' })).toBeNull();
  });

  it('druckt unter 4 keine leeren Räume und Standardgruppen und keine Schaltflächen (016)', () => {
    const building = 'h'.repeat(22);
    /**
     * A group under 4 of the first building.
     *
     * @param id the id letter
     * @param kind the kind
     * @param name the name
     * @returns the group
     */
    const household = (id: string, kind: PositionGroup['kind'], name: string): PositionGroup => ({
      id: id.repeat(22),
      insuredSum: 'householdContents',
      kind,
      name,
      sortOrder: null,
      buildingId: building,
    });
    const kitchen = household('k', 'KITCHEN', 'Küche');
    const mandate: Mandate = {
      ...withPositions([tractor({ insuredSum: 'householdContents', groupId: kitchen.id })]),
      positionGroups: [
        kitchen,
        household('c', 'CELLAR', 'Keller'),
        household('s', 'HOUSEHOLD_MISC', 'Sonstiges häusliches Inventar'),
        household('n', 'HOUSEHOLD_NON_OWNER', 'Nicht Hauseigent. o. häusliches Inventar'),
        {
          id: 't'.repeat(22),
          insuredSum: 'deadStock',
          kind: 'CATTLE_STABLE',
          name: 'Stall',
          sortOrder: null,
          buildingId: null,
        },
      ],
      buildings: [{ id: building, name: 'Wohnhaus' }],
    };

    render(<PositionsSection mandate={mandate} editable reduced={false} onChanged={vi.fn()} />);

    /**
     * Whether a part is not printed.
     *
     * @param name the accessible name of the part
     * @returns true if hidden in print
     */
    const hidden = (name: string): boolean =>
      screen.getByRole('region', { name }).classList.contains('print-hidden');
    expect(hidden('Küche')).toBe(false);
    expect(hidden('Keller')).toBe(true);
    expect(hidden('Sonstiges häusliches Inventar')).toBe(true);
    expect(hidden('Nicht Hauseigent. o. häusliches Inventar')).toBe(true);
    expect(hidden('Stall (Rinderstall)')).toBe(false);
    expect(screen.getByRole('region', { name: 'Positionen' })).toHaveClass('positions-section');
  });

  it('zeigt Gruppe 2 mit Zwischensumme (012)', () => {
    render(
      <PositionsSection
        mandate={withPositions([tractor()])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    expect(
      screen.getByText(/^2\. Totes Inventar: Zwischensumme 2a bis 2c 50\.000,00/),
    ).toBeVisible();
  });

  it('bietet im Dialog keine Einzelwerte an, 2a bis 2c unter Gruppe 2 (012)', async () => {
    render(
      <PositionsSection mandate={withPositions([])} editable reduced={false} onChanged={vi.fn()} />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
    const select = screen.getByLabelText(/^Versicherungssumme/);
    const options = within(select)
      .getAllByRole('option')
      .map((option) => option.textContent);
    expect(options).toEqual([
      '1. Erntewerte',
      '2a) Totes Inventar',
      '2b) Totes Inventar Gewerbebetrieb',
      '2c) Totes Inventar Einzelstücke',
      '3. Lebendes Inventar',
      '4. Häusliches Inventar',
    ]);
    expect(within(select).getByRole('group', { name: '2. Totes Inventar' })).toBeInTheDocument();
  });

  it('bietet bei archivierten Mandaten keine Änderung an', () => {
    render(
      <PositionsSection
        mandate={withPositions([tractor()])}
        editable={false}
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    expect(screen.queryByRole('button', { name: 'Position hinzufügen' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Ändern' })).toBeNull();
  });

  it('legt eine Kfz-Position an und sendet Betrag im API-Format', async () => {
    const changed = vi.fn();
    const requests = stubServer({
      [`POST ${POSITIONS}`]: { status: 200, body: withPositions([tractor()], 3) },
    });
    render(
      <PositionsSection mandate={withPositions([])} editable reduced={false} onChanged={changed} />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
    await userEvent.selectOptions(screen.getByLabelText(/^Art/), 'VEHICLE');
    await userEvent.type(screen.getByLabelText(/^Titel/), 'Traktor');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '25.000,00');
    await userEvent.type(screen.getByLabelText('Anzahl'), '{Backspace}2');
    await userEvent.type(screen.getByLabelText('Amtliches Kennzeichen'), 'AN-XY 123');
    await userEvent.selectOptions(screen.getByLabelText('Fahrzeugart'), 'TRACTOR');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    const body = requests.find((r) => r.call === `POST ${POSITIONS}`)?.body as {
      version: number;
      position: Record<string, unknown>;
    };
    expect(body.version).toBe(2);
    expect(body.position).toMatchObject({
      kind: 'VEHICLE',
      insuredSum: 'deadStock',
      title: 'Traktor',
      amount: '25000.00',
      quantity: '2',
      vehicle: { registrationPlate: 'AN-XY 123', vehicleType: 'TRACTOR', vin: null },
    });
  });

  it('prüft Titel und Betrag vor dem Senden', async () => {
    const requests = stubServer({});
    render(
      <PositionsSection mandate={withPositions([])} editable reduced={false} onChanged={vi.fn()} />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '1.5');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(screen.getByText('Bitte ausfüllen.')).toBeVisible();
    expect(screen.getByText(/Der Betrag ist mehrdeutig/)).toBeVisible();
    expect(requests).toHaveLength(0);
  });

  it('verlangt die Bestätigung, bevor Fahrzeugangaben entfernt werden', async () => {
    const requests = stubServer({
      [`PUT ${POSITIONS}/${POSITION_ID}`]: {
        status: 200,
        body: withPositions([tractor({ kind: 'GENERAL', vehicle: null })], 3),
      },
    });
    render(
      <PositionsSection
        mandate={withPositions([tractor()])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Ändern' }));
    await userEvent.selectOptions(screen.getByLabelText(/^Art/), 'GENERAL');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(
      screen.getByText(/^Bitte bestätigen, dass Fahrzeugangaben .* entfernt werden\.$/),
    ).toBeVisible();
    expect(requests).toHaveLength(0);

    await userEvent.click(screen.getByLabelText(/Fahrzeugangaben .* entfernen/));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(requests).toHaveLength(1);
    });
    expect(requests[0]?.body).toMatchObject({
      version: 2,
      confirmDetailsRemoval: true,
      position: { kind: 'GENERAL', vehicle: null },
    });
  });

  it('zeigt Maschinenangaben und Menge, mit Hinweis auf doppelte Seriennummer', () => {
    const barrel = machine();
    render(
      <PositionsSection
        mandate={withPositions([barrel, { ...barrel, id: 'q'.repeat(22), title: 'Zweites Fass' }])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    const article = screen.getByRole('article', { name: 'Güllefass' });
    expect(within(article).getByText('Maschine', { selector: '.badge' })).toBeTruthy();
    expect(within(article).getByText('Kotte, PT 18.500, Lade- und Transportgerät')).toBeVisible();
    expect(within(article).getByText('K-123')).toBeVisible();
    expect(within(article).getByText('2015')).toBeVisible();
    expect(within(article).getByText('18,5 m³')).toBeVisible();
    expect(
      within(article).getByText('Diese Seriennummer kommt im Mandat mehrfach vor.'),
    ).toBeVisible();
  });

  it('legt eine Maschine mit Menge an', async () => {
    const requests = stubServer({
      [`POST ${POSITIONS}`]: { status: 200, body: withPositions([machine()], 3) },
    });
    render(
      <PositionsSection mandate={withPositions([])} editable reduced={false} onChanged={vi.fn()} />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
    await userEvent.selectOptions(screen.getByLabelText(/^Art/), 'MACHINE');
    await userEvent.type(screen.getByLabelText(/^Titel/), 'Güllefass');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '12.000,00');
    await userEvent.type(screen.getByLabelText(/^Fabrikat/), 'Kotte');
    await userEvent.type(screen.getByLabelText('Baujahr'), '2015');
    await userEvent.type(screen.getByLabelText('Menge'), '18,5');
    await userEvent.selectOptions(screen.getByLabelText('Einheit'), 'CUBIC_METRE');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    await waitFor(() => {
      expect(requests).toHaveLength(1);
    });
    expect(requests[0]?.body).toMatchObject({
      position: {
        kind: 'MACHINE',
        amount: '12000.00',
        vehicle: null,
        machine: { manufacturer: 'Kotte', yearOfManufacture: '2015', serialNumber: null },
        measure: { value: '18.5', unit: 'CUBIC_METRE' },
      },
    });
  });

  it('bietet bei Kfz keine Menge an und fragt vor dem Entfernen der Maschinenangaben', async () => {
    const requests = stubServer({});
    render(
      <PositionsSection
        mandate={withPositions([machine()])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Ändern' }));
    expect(screen.getByLabelText('Menge')).toHaveValue('18,5');
    await userEvent.selectOptions(screen.getByLabelText(/^Art/), 'VEHICLE');
    expect(screen.queryByLabelText('Menge')).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(
      screen.getByText(/^Bitte bestätigen, dass Maschinenangaben .* und Menge entfernt werden\.$/),
    ).toBeVisible();
    expect(requests).toHaveLength(0);
  });

  it('zeigt Fehler des Servers am Feld', async () => {
    stubServer({
      [`POST ${POSITIONS}`]: {
        status: 422,
        body: {
          code: 'VALIDATION_FAILED',
          fieldErrors: [{ field: 'vehicle.registrationPlate', code: 'PLATE_OR_VIN_REQUIRED' }],
        },
      },
    });
    render(
      <PositionsSection mandate={withPositions([])} editable reduced={false} onChanged={vi.fn()} />,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
    await userEvent.selectOptions(screen.getByLabelText(/^Art/), 'VEHICLE');
    await userEvent.type(screen.getByLabelText(/^Titel/), 'Anhänger');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '500');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(await screen.findAllByText(/Kennzeichen oder Fahrzeug-Identnummer/)).not.toHaveLength(0);
  });

  it('lehnt Fotos in anderen Formaten ab, ohne zu senden', () => {
    const requests = stubServer({});
    render(
      <PositionsSection
        mandate={withPositions([tractor()])}
        editable
        reduced={false}
        onChanged={vi.fn()}
      />,
    );

    fireEvent.change(screen.getByLabelText('Foto hinzufügen'), {
      target: { files: [new File(['<svg/>'], 'bild.svg', { type: 'image/svg+xml' })] },
    });

    expect(screen.getByRole('alert')).toHaveTextContent('JPEG oder PNG');
    expect(requests).toHaveLength(0);
  });

  it('lädt ein Foto hoch und zeigt das Vorschaubild', async () => {
    const changed = vi.fn();
    const requests = stubServer({
      [`PUT ${POSITIONS}/${POSITION_ID}/photo?version=2`]: {
        status: 200,
        body: withPositions([tractor({ hasPhoto: true })], 3),
      },
    });
    render(
      <PositionsSection
        mandate={withPositions([tractor()])}
        editable
        reduced={false}
        onChanged={changed}
      />,
    );

    fireEvent.change(screen.getByLabelText('Foto hinzufügen'), {
      target: {
        files: [new File([new Uint8Array([0xff, 0xd8, 0xff])], 'a.jpg', { type: 'image/jpeg' })],
      },
    });

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    expect(requests[0]?.call).toBe(`PUT ${POSITIONS}/${POSITION_ID}/photo?version=2`);
  });

  it('zeigt Bemerkungen nach Ablauf der Aufbewahrung nicht mehr', () => {
    render(
      <PositionsSection
        mandate={withPositions([tractor({ hasPhoto: true })])}
        editable={false}
        reduced
        onChanged={vi.fn()}
      />,
    );

    expect(screen.queryByText('nur intern')).toBeNull();
    expect(screen.getByRole('img', { name: 'Foto ansehen: Traktor' })).toHaveAttribute(
      'src',
      `${POSITIONS}/${POSITION_ID}/photo?size=THUMBNAIL&v=2`,
    );
  });

  describe('Foto ansehen (032 US4)', () => {
    /** The large photo. */
    const PHOTO = `GET ${POSITIONS}/${POSITION_ID}/photo?size=FULL&v=2`;

    /** The mandate with the photo. */
    const MANDATE = withPositions([tractor({ hasPhoto: true })]);

    /** The number of the mandate as the page shows it. */
    const NUMBER = String(MANDATE.mandateNumber);

    beforeEach(() => {
      stubLayout({ width: 500, wide: true });
      vi.mocked(saveFile).mockReset();
      vi.mocked(openPreviewDocument)
        .mockReset()
        .mockResolvedValue(testDocument(1, { kind: 'IMAGE' }));
    });

    /**
     * Shows the position with its photo.
     *
     * @returns the thumbnail
     */
    function thumbnail(): HTMLElement {
      render(
        <PositionsSection mandate={MANDATE} editable={false} reduced={false} onChanged={vi.fn()} />,
      );
      return screen.getByRole('button', { name: 'Foto ansehen: Traktor' });
    }

    it('öffnet das Foto mit dem Titel der Position in VERA (FR-002, FR-004, FR-033)', async () => {
      const requests = stubServer({ [PHOTO]: { status: 200, body: {} } });
      const button = thumbnail();
      expect(screen.queryByRole('link')).toBeNull();
      await userEvent.hover(button);
      button.focus();
      expect(requests).toEqual([]);

      await userEvent.click(button);

      const dialog = await screen.findByRole('dialog', { name: 'Foto' });
      expect(within(dialog).getByText(`Mandat ${NUMBER}, Traktor`)).toBeVisible();
      expect(await within(dialog).findByText('Foto: Traktor')).toHaveClass('visually-hidden');
      expect(vi.mocked(openPreviewDocument).mock.calls[0]?.[1]).toBe('VERA');
      expect(requests).toHaveLength(1);
    });

    it('speichert es ohne neuen Abruf und ohne den Titel im Namen (FR-010, FR-013)', async () => {
      const requests = stubServer({ [PHOTO]: { status: 200, body: {} } });
      await userEvent.click(thumbnail());

      await userEvent.click(await screen.findByRole('button', { name: 'Herunterladen' }));

      expect(saveFile).toHaveBeenCalledExactlyOnceWith(expect.any(Blob), `Foto-${NUMBER}.jpg`);
      expect(requests).toHaveLength(1);
    });

    it.each([
      [404, 'NOT_FOUND', 'Dieses Foto gibt es nicht mehr. Bitte die Seite neu laden.'],
      [503, 'UNAVAILABLE', 'Das Foto konnte nicht geladen werden. Bitte später erneut versuchen.'],
    ])('nennt bei %i den Grund und versucht es erneut (FR-031)', async (status, code, text) => {
      stubServer({ [PHOTO]: { status, body: { status, code } } });
      await userEvent.click(thumbnail());

      expect(await screen.findByRole('alert')).toHaveTextContent(text);

      stubServer({ [PHOTO]: { status: 200, body: {} } });
      await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));
      expect(await screen.findByRole('button', { name: 'Drehen' })).toBeVisible();
      expect(screen.queryByRole('alert')).toBeNull();
    });
  });

  describe('Erntewerte (014)', () => {
    /**
     * A harvest value position.
     *
     * @param extra changed fields
     * @returns the position
     */
    function harvest(extra: Partial<Position> = {}): Position {
      return {
        id: 'h'.repeat(22),
        kind: 'HARVEST',
        insuredSum: 'harvestValue',
        title: 'Getreide',
        amount: '14100.00',
        quantity: '1',
        value: '14100.00',
        sortOrder: null,
        description: null,
        internalNote: null,
        publicNote: null,
        hasPhoto: false,
        vehicle: null,
        machine: null,
        measure: null,
        harvest: {
          cropType: 'GRAIN',
          area: '12.5',
          yieldPerHectare: '65.5',
          yieldUnit: null,
          quantity: null,
          price: '17.2',
          unroundedAmount: '14082.50',
        },
        ...extra,
      };
    }

    /**
     * A mandate with positions under sum 1.
     *
     * @param positions the positions
     * @param vatDeductible whether the mandate is optierend
     * @returns the mandate
     */
    function harvestMandate(positions: Position[], vatDeductible = false): Mandate {
      const mandate = withPositions(positions);
      return { ...mandate, content: { ...mandate.content, vatDeductible } };
    }

    it('bietet unter Summe 1 nur Erntewert an und rechnet den Betrag', async () => {
      const requests = stubServer({
        [`POST ${POSITIONS}`]: { status: 200, body: harvestMandate([harvest()]) },
      });
      render(
        <PositionsSection
          mandate={harvestMandate([])}
          editable
          reduced={false}
          onChanged={vi.fn()}
        />,
      );

      await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
      await userEvent.selectOptions(screen.getByLabelText(/^Versicherungssumme/), 'harvestValue');
      expect(screen.queryByLabelText(/^Art/)).toBeNull();
      expect(screen.getByText('Erntewert')).toBeVisible();
      expect(screen.queryByLabelText('Anzahl')).toBeNull();
      expect(screen.queryByLabelText('Menge')).toBeNull();

      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'GRAIN');
      expect(screen.getByLabelText(/^Titel/)).toHaveValue('Getreide');
      await userEvent.type(screen.getByLabelText(/^Fläche \(ha\)/), '70');
      await userEvent.type(screen.getByLabelText(/^Ertrag \(dt je ha\)/), '80');
      await userEvent.type(screen.getByLabelText(/^Preis \(€ je dt\)/), '20');
      expect(screen.getByRole('status')).toHaveTextContent('Betrag: 112.000,00 €');
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

      await waitFor(() => {
        expect(requests.filter((request) => request.call.startsWith('POST'))).toHaveLength(1);
      });
      expect(requests.find((request) => request.call.startsWith('POST'))?.body).toMatchObject({
        position: {
          kind: 'HARVEST',
          insuredSum: 'harvestValue',
          title: 'Getreide',
          measure: null,
          harvest: {
            cropType: 'GRAIN',
            area: '70.00',
            yieldPerHectare: '80.00',
            yieldUnit: null,
            quantity: null,
            price: '20.00',
          },
        },
      });
    });

    it('verlangt bei Sonderkultur Bezeichnung und Einheit', async () => {
      const requests = stubServer({});
      render(
        <PositionsSection
          mandate={harvestMandate([])}
          editable
          reduced={false}
          onChanged={vi.fn()}
        />,
      );

      await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
      await userEvent.selectOptions(screen.getByLabelText(/^Versicherungssumme/), 'harvestValue');
      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'SPECIAL_CROP');
      expect(screen.getByLabelText(/^Bezeichnung/)).toHaveValue('');
      await userEvent.type(screen.getByLabelText(/^Fläche/), '10');
      await userEvent.type(screen.getByLabelText(/^Ertrag/), '2.000');
      await userEvent.type(screen.getByLabelText(/^Preis/), '6,50');
      await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

      expect(screen.getAllByText('Bitte ausfüllen.')).toHaveLength(2);
      expect(requests.filter((request) => request.call.startsWith('POST'))).toHaveLength(0);

      await userEvent.selectOptions(screen.getByLabelText(/^Einheit/), 'KILOGRAM');
      expect(screen.getByLabelText(/^Ertrag \(kg je ha\)/)).toBeVisible();
      expect(screen.getByRole('status')).toHaveTextContent('Betrag: 130.000,00 €');
    });

    it('zeigt bei optierenden Mandaten Nettopreis und ungerundeten Wert', async () => {
      stubServer({});
      render(
        <PositionsSection
          mandate={harvestMandate([], true)}
          editable
          reduced={false}
          onChanged={vi.fn()}
        />,
      );

      await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
      await userEvent.selectOptions(screen.getByLabelText(/^Versicherungssumme/), 'harvestValue');
      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'GRAIN');
      await userEvent.type(screen.getByLabelText(/^Fläche/), '12,5');
      await userEvent.type(screen.getByLabelText(/^Ertrag/), '65,5');
      await userEvent.type(screen.getByLabelText(/^Preis ohne Umsatzsteuer \(€ je dt\)/), '17,20');
      const status = screen.getByRole('status');
      expect(status).toHaveTextContent('Betrag: 14.100,00 €');
      expect(status).toHaveTextContent(
        'Preis ohne Umsatzsteuer, Betrag auf volle 50 € aufgerundet (ungerundet 14.082,50 €)',
      );
    });

    it('zeigt Referenzwerte nur als Hinweis und setzt sie nie ein', async () => {
      stubServer({
        'GET /api/reference-values': {
          status: 200,
          body: {
            yields: [
              { culture: 'GRAIN', harvestYear: 2026, yieldPerHectare: '69.9' },
              { culture: 'POTATOES', harvestYear: 2026, yieldPerHectare: '421.3' },
              { culture: 'SUGAR_BEET', harvestYear: 2025, yieldPerHectare: '793' },
            ],
            prices: {
              issueMonth: '2026-11',
              calendarWeek: 48,
              editedOn: '2026-12-01',
              adoptedAt: '2026-12-03T05:15:00Z',
              prices: {
                WHEAT_BREAD: '19.00',
                MALTING_BARLEY: '21.40',
                FEED_BARLEY: '15.90',
                GRAIN_MAIZE: '18.10',
                RAPESEED: '47.00',
                SOYBEANS: '39.80',
              },
            },
          },
        },
      });
      const { container } = render(
        <PositionsSection
          mandate={harvestMandate([])}
          editable
          reduced={false}
          onChanged={vi.fn()}
        />,
      );

      await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
      await userEvent.selectOptions(screen.getByLabelText(/^Versicherungssumme/), 'harvestValue');
      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'GRAIN');

      expect(
        await screen.findByText(
          'Durchschnitt Deutschland 2026: 69,9 dt/ha. Quelle: Statistisches Bundesamt ' +
            '(Destatis), GENESIS-Online 41241-0001, Datenlizenz by-2-0',
        ),
      ).toHaveClass('reference-hint');
      expect(
        screen.getByText(
          'LfL-Preistelegramm 11/2026 (KW 48), netto (ohne Umsatzsteuer): B-Weizen 19,00 €/dt, ' +
            'Braugerste 21,40 €/dt, Futtergerste 15,90 €/dt, Körnermais 18,10 €/dt, ' +
            'Raps 47,00 €/dt, Sojabohnen 39,80 €/dt. Quelle: LfL Bayern; Datenbasis: ' +
            'BBV-Marktberichtstelle, AMI, LfL-IBA, LfL-IQE',
        ),
      ).toBeVisible();
      expect(screen.getByLabelText(/^Ertrag/)).toHaveValue('');
      expect(screen.getByLabelText(/^Preis/)).toHaveValue('');

      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'ROOT_CROPS');
      expect(
        screen.getByText(
          /^Durchschnitt Deutschland: Kartoffeln 421,3 dt\/ha \(2026\), Zuckerrüben 793,0 dt\/ha \(2025\)\./,
        ),
      ).toBeVisible();
      expect(container.querySelectorAll('.reference-hint')).toHaveLength(1);

      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'PURCHASED_FEED');
      expect(
        screen.getByText(/netto \(ohne Umsatzsteuer\): Futtergerste 15,90 €\/dt\./),
      ).toBeVisible();
      expect(container.querySelectorAll('.reference-hint')).toHaveLength(1);

      await userEvent.selectOptions(screen.getByLabelText(/^Fruchtart/), 'STRAW');
      expect(container.querySelectorAll('.reference-hint')).toHaveLength(0);
    });

    it('zeigt Rechnung, Hinweis und darunter-Zeilen in der Liste', () => {
      const stocks = harvest({
        id: 's'.repeat(22),
        title: 'Vorräte aus alter Ernte',
        amount: '10000.00',
        value: '10000.00',
        harvest: {
          cropType: 'OLD_HARVEST_STOCKS',
          area: null,
          yieldPerHectare: null,
          yieldUnit: null,
          quantity: null,
          price: null,
          unroundedAmount: null,
        },
      });
      render(
        <PositionsSection
          mandate={harvestMandate([harvest(), stocks], true)}
          editable={false}
          reduced={false}
          onChanged={vi.fn()}
        />,
      );

      const group = screen.getByRole('region', { name: /Erntewerte/ });
      expect(within(group).getByText('12,5 ha × 65,5 dt/ha × 17,20 €/dt')).toBeVisible();
      expect(
        within(group).getByText(
          'Preis ohne Umsatzsteuer, Betrag auf volle 50 € aufgerundet (ungerundet 14.082,50 €)',
        ),
      ).toBeVisible();
      expect(
        within(group).getByText('darunter Vorräte aus alter Ernte: 10.000,00 €'),
      ).toBeVisible();
      expect(within(group).queryByText(/darunter Aufräumarbeiten/)).toBeNull();
    });
  });

  describe('Hinweis „gehört nach 2c“ (019 FR-018)', () => {
    /**
     * A general position with single item details.
     *
     * @param insuredSum the sum
     * @param outside used mostly outside the farm
     * @returns the position
     */
    function item(insuredSum: string, outside: boolean): Position {
      return {
        id: POSITION_ID,
        kind: 'GENERAL',
        insuredSum,
        title: 'Mähdrescher',
        amount: '70000.00',
        quantity: '1',
        value: '70000.00',
        hasPhoto: false,
        singleItem: { mostlyUsedOutside: outside, contractingCommunity: false },
      };
    }

    it('zeigt den Hinweis an einer Position in 2a mit einer Bedingung', () => {
      render(
        <PositionsSection
          mandate={withPositions([item('deadStock', true)])}
          editable
          reduced={false}
          onChanged={vi.fn()}
        />,
      );
      expect(screen.getByText(/gehört nach 2c \(Totes Inventar Einzelstücke\)/)).toBeVisible();
    });

    it('zeigt keinen Hinweis ohne Bedingung oder in 2c', () => {
      render(
        <PositionsSection
          mandate={withPositions([item('deadStock', false)])}
          editable
          reduced={false}
          onChanged={vi.fn()}
        />,
      );
      expect(screen.queryByText(/gehört nach 2c/)).toBeNull();
    });
  });

  describe('Dialog während einer laufenden Änderung (#130)', () => {
    /** The upload of a photo. */
    const UPLOAD = `PUT ${POSITIONS}/${POSITION_ID}/photo?version=2`;

    /**
     * Shows a position and starts the upload of its photo; the answer is held back.
     *
     * @param answer the answer of the server
     * @returns the callback of changes and what lets the answer through
     */
    function startUpload(answer: StubAnswer): {
      changed: ReturnType<typeof vi.fn>;
      release: () => void;
    } {
      const changed = vi.fn();
      stubServer({ [UPLOAD]: answer });
      const release = holdAnswer(UPLOAD);
      render(
        <PositionsSection
          mandate={withPositions([tractor()])}
          editable
          reduced={false}
          onChanged={changed}
        />,
      );
      fireEvent.change(screen.getByLabelText('Foto hinzufügen'), {
        target: {
          files: [new File([new Uint8Array([0xff, 0xd8, 0xff])], 'a.jpg', { type: 'image/jpeg' })],
        },
      });
      return { changed, release };
    }

    it('lässt einen anderen Dialog mit seinen Eingaben offen, wenn die Änderung fertig ist', async () => {
      const { changed, release } = startUpload({
        status: 200,
        body: withPositions([tractor({ hasPhoto: true })], 3),
      });
      await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));
      await userEvent.type(screen.getByLabelText(/^Bezeichnung/), 'Altenteil');

      release();

      await waitFor(() => {
        expect(changed).toHaveBeenCalledOnce();
      });
      expect(screen.getByRole('dialog', { name: 'Gebäude hinzufügen' })).toBeVisible();
      expect(screen.getByLabelText(/^Bezeichnung/)).toHaveValue('Altenteil');
    });

    it('lässt ihn auch offen, wenn die Änderung scheitert, und zeigt den Fehler', async () => {
      const { release } = startUpload({ status: 404, body: { status: 404, code: 'NOT_FOUND' } });
      await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));

      release();

      expect(await screen.findByRole('alert')).toBeVisible();
      expect(screen.getByRole('dialog', { name: 'Gebäude hinzufügen' })).toBeVisible();
    });

    it('schließt nach dem Löschen nur die eigene Bestätigung', async () => {
      const changed = vi.fn();
      const remove = `DELETE ${POSITIONS}/${POSITION_ID}?version=2`;
      stubServer({ [remove]: { status: 200, body: withPositions([], 3) } });
      const release = holdAnswer(remove);
      render(
        <PositionsSection
          mandate={withPositions([tractor()])}
          editable
          reduced={false}
          onChanged={changed}
        />,
      );
      await userEvent.click(screen.getByRole('button', { name: 'Löschen' }));
      await userEvent.click(screen.getByRole('button', { name: 'Position löschen' }));
      await userEvent.click(screen.getByRole('button', { name: 'Gebäude hinzufügen' }));

      release();

      await waitFor(() => {
        expect(changed).toHaveBeenCalledOnce();
      });
      expect(screen.queryByRole('alertdialog')).toBeNull();
      expect(screen.getByRole('dialog', { name: 'Gebäude hinzufügen' })).toBeVisible();
    });
  });

  it('entfernt ein Foto nach Bestätigung und schließt sie danach (#130)', async () => {
    const changed = vi.fn();
    const requests = stubServer({
      [`DELETE ${POSITIONS}/${POSITION_ID}/photo?version=2`]: {
        status: 200,
        body: withPositions([tractor()], 3),
      },
    });
    render(
      <PositionsSection
        mandate={withPositions([tractor({ hasPhoto: true })])}
        editable
        reduced={false}
        onChanged={changed}
      />,
    );
    await userEvent.click(screen.getByRole('button', { name: 'Foto entfernen' }));
    await userEvent.click(
      within(screen.getByRole('alertdialog')).getByRole('button', { name: 'Foto entfernen' }),
    );

    await waitFor(() => {
      expect(changed).toHaveBeenCalledOnce();
    });
    expect(requests).toHaveLength(1);
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });
});
