/**
 * Tests of page, zoom, rotation and layout of the preview (032 FR-006, FR-007, FR-009, FR-014;
 * data-model.md „ViewState“, research R6).
 */
import { describe, expect, it } from 'vitest';
import {
  ZOOM_STEPS,
  currentPage,
  goTo,
  initialView,
  pageFromInput,
  pagesToDraw,
  rotated,
  withLayout,
  zoomText,
  zoomTo,
  zoomedIn,
  zoomedOut,
  type PageBox,
  type ViewState,
} from './viewState';

/** A view in the middle of a document. */
const VIEW: ViewState = { page: 3, zoom: 2, rotation: 90, layout: 'SCROLL' };

/** Three pages of 100 with a gap of 10 between them. */
const BOXES: readonly PageBox[] = [
  { page: 1, top: 0, bottom: 100 },
  { page: 2, top: 110, bottom: 210 },
  { page: 3, top: 220, bottom: 320 },
];

it('beginnt auf Seite 1 in Seitenbreite, ungedreht', () => {
  expect(initialView('SINGLE')).toEqual({ page: 1, zoom: 1, rotation: 0, layout: 'SINGLE' });
});

describe('Seite', () => {
  it('ändert nur die Seite', () => {
    expect(goTo(VIEW, 5, 12)).toEqual({ ...VIEW, page: 5 });
  });

  it.each([0, 13, -1, 1.5, Number.NaN])('bleibt bei der ungültigen Seite %s stehen', (page) => {
    expect(goTo(VIEW, page, 12)).toBe(VIEW);
  });

  it.each([
    ['1', 1],
    ['12', 12],
    [' 7 ', 7],
    ['007', 7],
  ])('liest „%s“ als Seite %d', (text, page) => {
    expect(pageFromInput(text, 12)).toBe(page);
  });

  it.each(['', '0', '13', '-1', '1,5', '1.5', '1e1', 'drei', '9'.repeat(30)])(
    'lehnt „%s“ ab',
    (text) => {
      expect(pageFromInput(text, 12)).toBeUndefined();
    },
  );
});

describe('Zoom', () => {
  it('geht in Stufen bis zum Vierfachen und zurück', () => {
    expect(ZOOM_STEPS).toEqual([1, 1.25, 1.5, 2, 3, 4]);
    const up = [initialView('SCROLL')];
    for (let step = 0; step < 6; step += 1) {
      up.push(zoomedIn(up.at(-1) ?? VIEW));
    }
    expect(up.map(({ zoom }) => zoom)).toEqual([1, 1.25, 1.5, 2, 3, 4, 4]);

    const down = [up.at(-1) ?? VIEW];
    for (let step = 0; step < 6; step += 1) {
      down.push(zoomedOut(down.at(-1) ?? VIEW));
    }
    expect(down.map(({ zoom }) => zoom)).toEqual([4, 3, 2, 1.5, 1.25, 1, 1]);
  });

  it('geht von einem Zwischenwert der Zwei-Finger-Geste zur nächsten Stufe', () => {
    expect(zoomedIn({ ...VIEW, zoom: 1.7 }).zoom).toBe(2);
    expect(zoomedOut({ ...VIEW, zoom: 1.7 }).zoom).toBe(1.5);
  });

  it.each([
    [0.2, 1],
    [1.7, 1.7],
    [9, 4],
    [Number.NaN, 1],
  ])('hält %d in den Grenzen', (wanted, zoom) => {
    expect(zoomTo(VIEW, wanted)).toEqual({ ...VIEW, zoom });
  });

  it('nennt den Zoom in ganzen Prozent', () => {
    expect(zoomText(1.25)).toBe('125 %');
    expect(zoomText(1.704)).toBe('170 %');
  });
});

it('dreht im Uhrzeigersinn, passt wieder in die Breite ein und behält die Seite (FR-014)', () => {
  const turns = [VIEW];
  for (let turn = 0; turn < 4; turn += 1) {
    turns.push(rotated(turns.at(-1) ?? VIEW));
  }

  expect(turns.map(({ rotation }) => rotation)).toEqual([90, 180, 270, 0, 90]);
  expect(turns[1]).toEqual({ page: 3, zoom: 1, rotation: 180, layout: 'SCROLL' });
});

it('behält beim Wechsel zwischen breit und schmal die Seite (FR-009)', () => {
  expect(withLayout(VIEW, 'SINGLE')).toEqual({ ...VIEW, layout: 'SINGLE' });
  expect(withLayout(VIEW, 'SCROLL')).toBe(VIEW);
});

describe('Ausschnitt', () => {
  it.each([
    [0, 100, 1],
    [50, 150, 1],
    [70, 170, 2],
    [220, 320, 3],
    // The gap between two pages.
    [101, 109, undefined],
  ])('von %d bis %d zeigt vor allem Seite %s', (top, bottom, page) => {
    expect(currentPage(BOXES, top, bottom)).toBe(page);
  });

  it('gibt bei gleichem Anteil der ersten Seite den Vorrang', () => {
    expect(currentPage(BOXES, 0, 320)).toBe(1);
  });

  it('verlangt die sichtbaren Seiten und ihre Nachbarn', () => {
    const many = Array.from({ length: 10 }, (_, index) => ({
      page: index + 1,
      top: index * 110,
      bottom: index * 110 + 100,
    }));

    expect(pagesToDraw(many, 0, 50)).toEqual({ visible: [1], neighbours: [2] });
    expect(pagesToDraw(many, 450, 600)).toEqual({ visible: [5, 6], neighbours: [4, 7] });
    expect(pagesToDraw(many, 1000, 1090)).toEqual({ visible: [10], neighbours: [9] });
    expect(pagesToDraw(many, 5000, 5100)).toEqual({ visible: [], neighbours: [] });
  });
});
