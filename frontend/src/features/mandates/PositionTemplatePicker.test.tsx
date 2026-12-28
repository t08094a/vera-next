/**
 * Tests of the choice of a template in the position form (037 US1, FR-005 to FR-010;
 * contracts/ui.md).
 */
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { GRUBBER_ID, template, TEMPLATES } from '../../test/positionTemplates';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import { PositionForm } from './PositionForm';
import type { Position } from './positionsApi';
import type { PositionTemplate } from './positionTemplates';

/** Request of the catalog. */
const CATALOG = 'GET /api/position-templates';

/** Request that creates a position. */
const CREATE = `POST /api/mandates/${MANDATE_ID}/positions`;

/**
 * Opens the form with a catalog.
 *
 * @param templates the catalog
 * @param mandate the mandate
 * @param position the position to change, if any
 * @param extra further answers
 * @returns the recorded requests
 */
function open(
  templates: readonly PositionTemplate[] = TEMPLATES,
  mandate: Mandate = testMandate(),
  position?: Position,
  extra: Readonly<Record<string, StubAnswer>> = {},
): StubRequest[] {
  const requests = stubServer({
    [CATALOG]: { status: 200, body: { templates } },
    [CREATE]: { status: 200, body: mandate },
    ...extra,
  });
  render(
    <PositionForm mandate={mandate} position={position} onDone={vi.fn()} onCancel={vi.fn()} />,
  );
  return requests;
}

/**
 * Searches and chooses a template.
 *
 * @param term the term
 * @param title the title of the template
 */
async function choose(term: string, title: string): Promise<void> {
  const field = await screen.findByLabelText('Vorlage suchen');
  await userEvent.clear(field);
  await userEvent.type(field, term);
  await userEvent.click(screen.getByRole('button', { name: new RegExp(`^${title}`) }));
}

/**
 * The input of the created position.
 *
 * @param requests the recorded requests
 * @returns the input
 */
function sent(requests: readonly StubRequest[]): unknown {
  return (requests.find(({ call }) => call === CREATE)?.body as { position: unknown }).position;
}

/**
 * The answers of the server for an open draft of a position.
 *
 * @param values the values of the draft
 * @param objectId the stored position, if any
 * @returns the answers
 */
function openDraft(
  values: Readonly<Record<string, string>>,
  objectId: string | null = null,
): Record<string, StubAnswer> {
  const draft = {
    id: 'D'.repeat(22),
    form: 'POSITION',
    mandateId: MANDATE_ID,
    objectId,
    state: 'OPEN',
    savedAt: '2026-12-28T08:05:00Z',
  };
  return {
    'GET /api/drafts': { status: 200, body: { drafts: [draft] } },
    [`GET /api/drafts/${draft.id}`]: {
      status: 200,
      body: { ...draft, baseVersion: testMandate().version, mandateChanged: false, values },
    },
  };
}

/** A stored position from the template „Grubber“. */
const STORED = {
  id: 'p'.repeat(22),
  kind: 'GENERAL',
  insuredSum: 'deadStock',
  title: 'Alter Grubber',
  amount: '100.00',
  quantity: '1',
  value: '100.00',
  templateId: GRUBBER_ID,
} as Position;

describe('Auswahlliste im Positionsformular', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('füllt die Angaben aus und merkt sich die Vorlage', async () => {
    const requests = open();

    await choose('grub', 'Grubber');

    const title = screen.getByLabelText(/^Titel/);
    expect(title).toHaveValue('Grubber');
    expect(title).toHaveFocus();
    expect(screen.getByLabelText(/^Art/)).toHaveValue('MACHINE');
    expect(screen.getByLabelText('Maschinenart')).toHaveValue('SOIL_AND_CROP_CARE');
    expect(screen.getByText('Grubber', { selector: 'strong' })).toBeVisible();

    await userEvent.type(screen.getByLabelText(/^Fabrikat/), 'Lemken');
    await userEvent.type(title, ' alt');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '1000');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(sent(requests)).toMatchObject({
      templateId: GRUBBER_ID,
      title: 'Grubber alt',
      kind: 'MACHINE',
      machine: { manufacturer: 'Lemken', machineType: 'SOIL_AND_CROP_CARE' },
    });
  });

  it('zeigt Treffer mit Bereich erst nach Suche oder Auswahl eines Bereichs', async () => {
    open();
    const area = await screen.findByLabelText('Bereich');
    expect(screen.queryByRole('list')).toBeNull();

    await userEvent.selectOptions(area, 'deadStock/CATTLE_STABLE');

    expect(within(screen.getByRole('list')).getAllByRole('button')).toHaveLength(1);
    expect(screen.getByRole('button', { name: /Melkstand/ })).toHaveTextContent(
      '2a) Totes Inventar, Rinderstall',
    );
    expect(screen.getByText('1 Vorlage gefunden.')).toHaveAttribute('role', 'status');
  });

  it('bietet zurückgezogene Vorlagen nicht an und nennt den Weg ohne Vorlage', async () => {
    open();

    await userEvent.type(await screen.findByLabelText('Vorlage suchen'), 'video');

    expect(screen.queryByRole('list')).toBeNull();
    expect(
      screen.getByText('Keine passende Vorlage. Sie können die Position unten frei eintragen.'),
    ).toHaveAttribute('role', 'status');
  });

  it('zeigt höchstens 20 Treffer und sagt, dass es weitere gibt', async () => {
    const many = Array.from({ length: 32 }, (_, index) => ({
      ...template('x', `Pflug ${String(index)}`),
      id: String(index).padStart(22, 'x'),
    }));
    open(many);

    await userEvent.type(await screen.findByLabelText('Vorlage suchen'), 'pflug');

    expect(within(screen.getByRole('list')).getAllByRole('button')).toHaveLength(20);
    expect(screen.getByText('32 Vorlagen gefunden.')).toBeVisible();
    expect(screen.getByText('Weitere 12 Vorlagen. Bitte genauer suchen.')).toBeVisible();
  });

  it('sendet mit der Eingabetaste im Suchfeld das Formular nicht ab', async () => {
    const requests = open();

    await userEvent.type(await screen.findByLabelText('Vorlage suchen'), 'grub{Enter}');

    expect(requests.map(({ call }) => call)).toEqual([CATALOG]);
    expect(screen.queryByText('Bitte ausfüllen.')).toBeNull();
    expect(screen.getByRole('list')).toBeVisible();
  });

  it('ersetzt die Vorlage und lässt den Betrag stehen', async () => {
    open();
    await choose('grub', 'Grubber');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '1000');

    await userEvent.click(screen.getByRole('button', { name: 'Andere Vorlage' }));
    expect(screen.getByLabelText('Vorlage suchen')).toHaveFocus();
    await choose('trak', 'Traktor');

    expect(screen.getByLabelText(/^Titel/)).toHaveValue('Traktor');
    expect(screen.getByLabelText('Fahrzeugart')).toHaveValue('TRACTOR');
    expect(screen.getByLabelText(/^Betrag je Stück/)).toHaveValue('1000');
  });

  it('nimmt die Auswahl zurück, behält die Angaben und speichert ohne Vorlage', async () => {
    const requests = open();
    await choose('melk', 'Melkstand');

    await userEvent.click(screen.getByRole('button', { name: 'Ohne Vorlage' }));

    expect(screen.getByLabelText('Vorlage suchen')).toHaveFocus();
    expect(screen.getByLabelText(/^Titel/)).toHaveValue('Melkstand');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '1000');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(sent(requests)).toMatchObject({ title: 'Melkstand', templateId: null });
  });

  it('schickt eine vorbelegte Einheit ohne Menge nicht mit', async () => {
    const requests = open();
    await choose('diesel', 'Dieselkraftstoff');
    expect(screen.getByLabelText('Einheit')).toHaveValue('LITRE');

    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '1000');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(sent(requests)).toMatchObject({ title: 'Dieselkraftstoff', measure: null });
  });

  it('weist auf einen fehlenden Raum hin', async () => {
    open();

    await choose('kühl', 'Kühlschrank');

    expect(screen.getByText(/Das Mandat hat noch keinen Raum „Küche“/)).toBeVisible();
    expect(screen.getByLabelText(/Versicherungssumme/)).toHaveValue('householdContents');
  });

  it('nennt den Grund, wenn der Server die Vorlage nicht kennt', async () => {
    open(TEMPLATES, testMandate(), undefined, {
      [CREATE]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'templateId', code: 'UNKNOWN' }],
        },
      },
    });
    await choose('melk', 'Melkstand');
    await userEvent.type(screen.getByLabelText(/^Betrag je Stück/), '1000');

    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    expect(
      await screen.findByText(
        'Diese Vorlage gibt es nicht mehr. Bitte eine andere wählen oder ohne Vorlage speichern.',
      ),
    ).toHaveAttribute('role', 'alert');
  });

  it('lässt den Bereich bei leerem Katalog weg', async () => {
    const requests = open([]);

    await vi.waitFor(() => {
      expect(requests).toHaveLength(1);
      expect(screen.queryByText('Aus der Auswahlliste')).toBeNull();
    });
    expect(screen.getByLabelText(/^Titel/)).toBeVisible();
  });

  it('bleibt bei einem Ladefehler für freie Positionen nutzbar', async () => {
    open([], testMandate(), undefined, {
      [CATALOG]: { status: 500, body: { status: 500, code: 'INTERNAL_ERROR' } },
    });

    expect(
      await screen.findByText(
        'Die Auswahlliste konnte nicht geladen werden. Sie können die Position frei eintragen.',
      ),
    ).toBeVisible();
    expect(screen.getByLabelText(/^Titel/)).toBeEnabled();
  });

  it('nennt beim Ändern den heutigen Titel der Vorlage und bietet keine Auswahl', async () => {
    open(TEMPLATES, { ...testMandate(), positions: [STORED] }, STORED);

    expect(await screen.findByText('Aus der Vorlage „Grubber“')).toBeVisible();
    expect(screen.queryByLabelText('Vorlage suchen')).toBeNull();
  });

  it('kennzeichnet beim Ändern eine zurückgezogene Vorlage', async () => {
    const position = { ...STORED, templateId: 'v'.repeat(22) };
    open(TEMPLATES, { ...testMandate(), positions: [position] }, position);

    expect(
      await screen.findByText('Aus der Vorlage „Videogerät“ (nicht mehr in der Liste)'),
    ).toBeVisible();
  });

  it('lädt den Katalog beim Ändern einer freien Position nicht', () => {
    const position = { ...STORED, templateId: null };
    const requests = open(TEMPLATES, { ...testMandate(), positions: [position] }, position);

    expect(requests).toEqual([]);
  });

  it('behält die Vorlage in einem fortgesetzten Entwurf und lässt geänderte Angaben stehen', async () => {
    const draft = openDraft({
      templateId: GRUBBER_ID,
      title: 'Grubber alt',
      kind: 'GENERAL',
      amount: '1000',
    });
    const requests = open(TEMPLATES, testMandate(), undefined, draft);

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(await screen.findByText('Grubber', { selector: 'strong' })).toBeVisible();
    expect(screen.getByLabelText(/^Titel/)).toHaveValue('Grubber alt');
    expect(screen.getByLabelText(/^Art/)).toHaveValue('GENERAL');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(sent(requests)).toMatchObject({ title: 'Grubber alt', templateId: GRUBBER_ID });
  });

  it('behält die Vorlage eines Entwurfs auch, wenn die Auswahlliste nicht lädt', async () => {
    const requests = open([], testMandate(), undefined, {
      ...openDraft({ templateId: GRUBBER_ID, title: 'Grubber', amount: '1000' }),
      [CATALOG]: { status: 500, body: { status: 500, code: 'INTERNAL_ERROR' } },
    });

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(
      await screen.findByText(
        'Aus einer Vorlage der Auswahlliste. Ihr Titel konnte nicht geladen werden.',
      ),
    ).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(sent(requests)).toMatchObject({ templateId: GRUBBER_ID });
  });

  it('zeigt eine zurückgezogene Vorlage eines Entwurfs, auch wenn es keine andere gibt', async () => {
    const withdrawn = template('v', 'Videogerät', { active: false });
    open(
      [withdrawn],
      testMandate(),
      undefined,
      openDraft({ templateId: withdrawn.id, title: 'Videogerät' }),
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(await screen.findByText('Videogerät', { selector: 'strong' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Ohne Vorlage' })).toBeVisible();
  });

  it('nennt die Herkunft auch im fortgesetzten Entwurf einer vorhandenen Position und schickt sie nicht', async () => {
    const mandate = { ...testMandate(), positions: [STORED] };
    const change = `PUT /api/mandates/${MANDATE_ID}/positions/${STORED.id}`;
    const requests = open(TEMPLATES, mandate, STORED, {
      ...openDraft({ templateId: GRUBBER_ID, title: 'Grubber neu', amount: '100' }, STORED.id),
      [change]: { status: 200, body: mandate },
    });

    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));

    expect(await screen.findByText('Aus der Vorlage „Grubber“')).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    const input = (requests.find(({ call }) => call === change)?.body as { position: object })
      .position;
    expect(input).toMatchObject({ title: 'Grubber neu' });
    expect(input).not.toHaveProperty('templateId');
  });
});
