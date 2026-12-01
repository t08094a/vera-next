/**
 * Tests of the IBAN format (tasks.md T033, contracts/ui.md: Formulare).
 */
import { describe, expect, it } from 'vitest';
import { formatIban, normalizeIban } from './iban';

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
