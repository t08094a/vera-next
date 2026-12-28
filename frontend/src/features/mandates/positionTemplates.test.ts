/**
 * Tests of search, areas and filling of the templates for positions (037 FR-005, FR-006,
 * contracts/ui.md).
 */
import { describe, expect, it } from 'vitest';
import { testMandate } from '../../test/mandates';
import { template, TEMPLATES } from '../../test/positionTemplates';
import type { Mandate } from './mandateFormValues';
import type { PositionGroup } from './positionGroups';
import {
  areaLabel,
  fillFromTemplate,
  groupHint,
  propertiesText,
  searchTemplates,
  templateAreas,
  templateGroups,
  type TemplateValues,
} from './positionTemplates';

/** Values of a new position as the form starts. */
const EMPTY: TemplateValues = {
  kind: 'GENERAL',
  insuredSum: 'deadStock',
  groupId: '',
  title: '',
  machineType: '',
  vehicleType: '',
  cropType: '',
  measureUnit: '',
};

/**
 * A group of the test mandate.
 *
 * @param id the letter of the ID
 * @param kind the kind
 * @param insuredSum the sum
 * @returns the group
 */
function group(
  id: string,
  kind: PositionGroup['kind'],
  insuredSum: PositionGroup['insuredSum'],
): PositionGroup {
  return { id: id.repeat(22), insuredSum, kind, name: id, sortOrder: null, buildingId: null };
}

/**
 * The template with a title.
 *
 * @param title the title
 * @returns the template
 */
function byTitle(title: string): (typeof TEMPLATES)[number] {
  const found = TEMPLATES.find((entry) => entry.title === title);
  if (found === undefined) {
    throw new RangeError(title);
  }
  return found;
}

/**
 * The titles of the hits.
 *
 * @param text the term
 * @param area the area
 * @returns the titles
 */
function titles(text: string, area = ''): readonly string[] {
  return searchTemplates(TEMPLATES, text, area).map((entry) => entry.title);
}

describe('searchTemplates', () => {
  it('findet Wortteile ohne Groß- und Kleinschreibung, genaue Titel zuerst', () => {
    expect(titles('GRUB')).toEqual(['Grubber', 'Federzahngrubber']);
    expect(titles('grubber')).toEqual(['Grubber', 'Federzahngrubber']);
  });

  it('findet Umlaute in beiden Schreibweisen und verlangt alle Wörter', () => {
    expect(titles('kuehl')).toEqual(['Kühlschrank']);
    expect(titles('kühl schrank')).toEqual(['Kühlschrank']);
    expect(titles('kühl grubber')).toEqual([]);
  });

  it('grenzt auf Summe und Gruppe ein', () => {
    expect(titles('', 'householdContents')).toEqual(['Kühlschrank']);
    expect(titles('', 'deadStock/CATTLE_STABLE')).toEqual(['Melkstand']);
    expect(titles('', 'deadStock')).toContain('Melkstand');
    expect(titles('grub', 'householdContents')).toEqual([]);
  });

  it('zeigt ohne Suche und Bereich alles in der Reihenfolge des Servers', () => {
    expect(titles('')).toEqual(TEMPLATES.map((entry) => entry.title));
    expect(titles(' - ')).toHaveLength(TEMPLATES.length);
  });
});

describe('großer Katalog', () => {
  it('durchsucht 2.000 Vorlagen innerhalb einer Sekunde (SC-004)', () => {
    const many = Array.from({ length: 2000 }, (_, index) =>
      template('x', `Kühlgerät für Milch und Vorräte ${String(index)}`),
    );

    const start = performance.now();
    const hits = searchTemplates(many, 'kuehl vorräte 1999', '');
    const elapsed = performance.now() - start;

    expect(hits).toHaveLength(1);
    expect(elapsed).toBeLessThan(1000);
  });
});

describe('templateAreas', () => {
  it('nennt nur Summen und Gruppen, die im Katalog vorkommen', () => {
    expect(templateAreas(TEMPLATES)).toEqual([
      { key: 'harvestValue', label: '1. Erntewerte', groups: [] },
      {
        key: 'deadStock',
        label: '2a) Totes Inventar',
        groups: [{ key: 'deadStock/CATTLE_STABLE', label: 'Rinderstall' }],
      },
      {
        key: 'householdContents',
        label: '4. Häusliches Inventar',
        groups: [{ key: 'householdContents/KITCHEN', label: 'Küche' }],
      },
    ]);
  });

  it('benennt Bereich und Eigenschaften einer Vorlage', () => {
    expect(areaLabel(byTitle('Kühlschrank'))).toBe('4. Häusliches Inventar, Küche');
    expect(areaLabel(byTitle('Grubber'))).toBe('2a) Totes Inventar');
    expect(propertiesText(byTitle('Grubber'))).toBe('Bodenbearbeitung, Saat und Pflege');
    expect(propertiesText(byTitle('Traktor'))).toBe('Traktor / Zugmaschine');
    expect(propertiesText(byTitle('Winterweizen'))).toBe('Getreide');
    expect(propertiesText(byTitle('Dieselkraftstoff'))).toBe('Menge in Liter (l)');
    expect(propertiesText(byTitle('Melkstand'))).toBe('');
  });
});

describe('templateGroups', () => {
  it('bietet Ställe nur unter 2a, Räume und Standardgruppen nur unter 4', () => {
    const stables = templateGroups('deadStock').map(([kind]) => kind);
    expect(stables).toEqual(['CATTLE_STABLE', 'PIG_STABLE', 'OTHER_STABLE']);
    const rooms = templateGroups('householdContents').map(([kind]) => kind);
    expect(rooms).toContain('KITCHEN');
    expect(rooms).toContain('HOUSEHOLD_NON_OWNER');
    expect(rooms).not.toContain('GENERAL');
    expect(templateGroups('livestock')).toEqual([]);
  });
});

describe('fillFromTemplate', () => {
  it('füllt Titel, Art, Summe und Eigenschaften', () => {
    expect(fillFromTemplate(EMPTY, byTitle('Grubber'), undefined, testMandate())).toEqual({
      ...EMPTY,
      title: 'Grubber',
      kind: 'MACHINE',
      machineType: 'SOIL_AND_CROP_CARE',
    });
    expect(fillFromTemplate(EMPTY, byTitle('Winterweizen'), undefined, testMandate())).toEqual({
      ...EMPTY,
      title: 'Winterweizen',
      kind: 'HARVEST',
      insuredSum: 'harvestValue',
      cropType: 'GRAIN',
    });
  });

  it('nimmt Vorbelegtes der vorigen Vorlage zurück und lässt Eigenes stehen', () => {
    const diesel = byTitle('Dieselkraftstoff');
    const chosen = fillFromTemplate(EMPTY, diesel, undefined, testMandate());

    expect(chosen.measureUnit).toBe('LITRE');
    expect(fillFromTemplate(chosen, byTitle('Melkstand'), diesel, testMandate()).measureUnit).toBe(
      '',
    );
    expect(
      fillFromTemplate(
        { ...chosen, measureUnit: 'TONNE' },
        byTitle('Melkstand'),
        diesel,
        testMandate(),
      ).measureUnit,
    ).toBe('TONNE');
  });

  it('wählt die einzige passende Gruppe', () => {
    const mandate: Mandate = {
      ...testMandate(),
      positionGroups: [
        group('r', 'CATTLE_STABLE', 'deadStock'),
        group('s', 'PIG_STABLE', 'deadStock'),
      ],
    };

    const filled = fillFromTemplate(EMPTY, byTitle('Melkstand'), undefined, mandate);

    expect(filled.groupId).toBe('r'.repeat(22));
    expect(groupHint(mandate, byTitle('Melkstand'), filled)).toBeUndefined();
  });

  it('wählt bei mehreren keine Gruppe und weist darauf hin, bis eine passende gewählt ist', () => {
    const mandate: Mandate = {
      ...testMandate(),
      positionGroups: [
        group('k', 'KITCHEN', 'householdContents'),
        group('l', 'KITCHEN', 'householdContents'),
      ],
    };
    const kitchen = byTitle('Kühlschrank');

    const filled = fillFromTemplate(EMPTY, kitchen, undefined, mandate);

    expect(filled.groupId).toBe('');
    expect(groupHint(mandate, kitchen, filled)).toBe(
      'Das Mandat hat mehrere Räume dieser Art. Bitte wählen Sie den passenden.',
    );
    expect(groupHint(mandate, kitchen, { ...filled, groupId: 'k'.repeat(22) })).toBeUndefined();
  });

  it('behält eine schon gewählte Gruppe, wenn sie passt', () => {
    const mandate: Mandate = {
      ...testMandate(),
      positionGroups: [
        group('r', 'CATTLE_STABLE', 'deadStock'),
        group('s', 'CATTLE_STABLE', 'deadStock'),
      ],
    };
    const own = { ...EMPTY, groupId: 's'.repeat(22) };

    expect(fillFromTemplate(own, byTitle('Melkstand'), undefined, mandate).groupId).toBe(
      own.groupId,
    );
    expect(fillFromTemplate(own, byTitle('Grubber'), undefined, mandate).groupId).toBe(own.groupId);
    expect(fillFromTemplate(own, byTitle('Grubber'), byTitle('Melkstand'), mandate).groupId).toBe(
      '',
    );
    expect(fillFromTemplate(own, byTitle('Kühlschrank'), undefined, mandate).groupId).toBe('');
  });

  it('weist auf einen fehlenden Raum oder Stall hin', () => {
    const kitchen = byTitle('Kühlschrank');
    const stable = byTitle('Melkstand');
    const mandate = testMandate();

    expect(groupHint(mandate, kitchen, { ...EMPTY, insuredSum: 'householdContents' })).toBe(
      'Das Mandat hat noch keinen Raum „Küche“. Sie können die Position trotzdem speichern und später zuordnen.',
    );
    expect(groupHint(mandate, stable, EMPTY)).toBe(
      'Das Mandat hat noch keinen Stall „Rinderstall“. Sie können die Position trotzdem speichern und später zuordnen.',
    );
    expect(groupHint(mandate, kitchen, EMPTY)).toBeUndefined();
    expect(groupHint(mandate, template('x', 'Ohne Gruppe'), EMPTY)).toBeUndefined();
  });
});
