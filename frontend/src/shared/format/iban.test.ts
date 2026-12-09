/**
 * Tests of the IBAN format (tasks.md T033, contracts/ui.md: Formulare).
 */
import { describe, expect, it } from 'vitest';
import { formatIban, formatIbanInput, normalizeIban } from './iban';

describe('normalizeIban', () => {
  it('entfernt Gruppierungsleerzeichen und schreibt groß', () => {
    expect(normalizeIban('de02 1203 0000 0000 2020 51')).toBe('DE02120300000000202051');
  });

  it('entfernt auch Tabulatoren und geschützte Leerzeichen', () => {
    expect(normalizeIban(' DE02\t1203 0000 0000 2020 51 ')).toBe('DE02120300000000202051');
  });

  it('ändert keine anderen Zeichen; die Prüfung macht der Server', () => {
    expect(normalizeIban('de02-1203')).toBe('DE02-1203');
  });
});

describe('formatIban', () => {
  it('gruppiert für die Anzeige in Vierergruppen', () => {
    expect(formatIban('DE02120300000000202051')).toBe('DE02 1203 0000 0000 2020 51');
  });

  it('gruppiert auch eingegebene Schreibweisen gleich', () => {
    expect(formatIban('de02 120300000000202051')).toBe('DE02 1203 0000 0000 2020 51');
  });
});

describe('formatIbanInput', () => {
  it('gruppiert beim Tippen am Ende, Cursor bleibt am Ende', () => {
    expect(formatIbanInput('DE891', 5)).toEqual({ value: 'DE89 1', caret: 6 });
  });

  it('behält den Cursor hinter demselben Zeichen beim Einfügen in der Mitte', () => {
    // "DE89 3704 0044" with "X" typed after "37": raw "DE89 37X04 0044", caret after X (7)
    expect(formatIbanInput('DE89 37X04 0044', 8)).toEqual({ value: 'DE89 37X0 4004 4', caret: 8 });
  });

  it('gruppiert eingefügte IBANs', () => {
    expect(formatIbanInput('de89370400440532013000', 22).value).toBe('DE89 3704 0044 0532 0130 00');
  });
});
