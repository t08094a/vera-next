/**
 * Normalization and words of a term, the same rules as `SearchTextTest` of the server (026 FR-003 to
 * FR-005; 029 FR-002, FR-003, tasks.md T003).
 */
import { describe, expect, it } from 'vitest';
import { compact, normalize, words } from './searchText';

describe('normalize', () => {
  it.each([
    ['TRAKTOR', 'traktor'],
    ['Mähdrescher', 'maehdrescher'],
    ['MÄHDRESCHER', 'Maehdrescher'],
    ['Güllefass', 'GUELLEFASS'],
    ['Öltank', 'oeltank'],
    ['Straße', 'STRASSE'],
    ['Citroën', 'citroen'],
    ['Café', 'cafe'],
    ['Ｆｅｎｄｔ', 'fendt'],
    ['Ma\u0308hwerk', 'maehwerk'],
  ])('%s gilt wie %s', (one, other) => {
    expect(normalize(one)).toBe(normalize(other));
  });
});

describe('compact', () => {
  it('entfernt Leerzeichen, Bindestrich, Punkt und Schrägstrich', () => {
    expect(compact(normalize('NEA-AB 12.3/4'))).toBe('neaab1234');
    expect(compact(normalize('NEA\u2013AB\u00a01'))).toBe('neaab1');
  });
});

describe('words', () => {
  it('teilt an Leerraum und lässt Teile ohne Buchstaben und Ziffern weg', () => {
    expect(words('  NEA - AB  123 ').map((word) => word.text)).toEqual(['nea', 'ab', '123']);
    expect(words(' - / . ')).toEqual([]);
  });

  it.each(['f*t', 'f%t', 'f.*t', 'f(t', 'f\\t', 'f[a-z]t', 'f?t', '$f'])(
    'Sonderzeichen sind gewöhnliche Zeichen: „%s“',
    (term) => {
      expect(words(term).map((word) => word.text)).toEqual([term]);
      expect('fendt'.includes(words(term)[0]?.text ?? '')).toBe(false);
    },
  );

  it('teilt wie der Server nicht am Zeilentrenner U+2028', () => {
    expect(words('a\u2028b')).toHaveLength(1);
  });

  it('zählt nur Dezimalziffern als Ziffern', () => {
    expect(words('〇〇')).toEqual([]);
    expect(words('٣٤')).toHaveLength(1);
  });
});
