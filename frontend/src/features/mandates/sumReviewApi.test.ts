/**
 * Tests of the texts and checks of the review of the insured sums (040 FR-002, FR-003, FR-007,
 * FR-016; contracts/ui.md).
 */
import { describe, expect, it } from 'vitest';
import { ApiProblem } from '../../shared/api/client';
import { checkNote, reasonTexts, refusedNote, sumReviewProblem } from './sumReviewApi';

describe('reasonTexts (040)', () => {
  it.each([
    [1, 'Letzte Überprüfung vor mindestens 1 Jahr'],
    [3, 'Letzte Überprüfung vor mindestens 3 Jahren'],
  ])('nennt die abgelaufene Frist von %i Jahren', (years, text) => {
    expect(reasonTexts({ overdueAfterYears: years, harvestValue: null })).toEqual([text]);
  });

  it.each([
    [25, 'gestiegen, der Erntewert wäre rund 25 % höher'],
    [-31, 'gefallen, der Erntewert wäre rund 31 % niedriger'],
  ])('nennt die Abweichung des Erntewerts von %i Prozent mit beiden Ständen', (percent, text) => {
    const harvestValue = {
      deviationPercent: percent,
      pricesBefore: '2023-11',
      pricesNow: '2026-12',
    };

    expect(reasonTexts({ overdueAfterYears: null, harvestValue })).toEqual([
      `Erntewert: Getreidepreise seit der letzten Überprüfung ${text} (Stand November 2023 und Dezember 2026)`,
    ]);
    expect(reasonTexts({ overdueAfterYears: 3, harvestValue })).toHaveLength(2);
  });

  it('nennt nichts ohne Grund', () => {
    expect(reasonTexts({ overdueAfterYears: null, harvestValue: null })).toEqual([]);
  });
});

describe('Vermerk (040 FR-007)', () => {
  it.each([
    ['', 'Bitte einen Vermerk eintragen.'],
    [' \n ', 'Bitte einen Vermerk eintragen.'],
    ['a'.repeat(501), 'Der Vermerk darf höchstens 500 Zeichen lang sein.'],
    ['ü'.repeat(500), undefined],
    ['😀'.repeat(500), undefined],
  ])('prüft vor dem Senden (%#)', (note, message) => {
    expect(checkNote(note)).toBe(message);
  });

  it.each([
    ['REQUIRED', 'Bitte einen Vermerk eintragen.'],
    ['LENGTH', 'Der Vermerk darf höchstens 500 Zeichen lang sein.'],
    ['INVALID_CHARACTERS', 'Der Vermerk enthält unzulässige Zeichen.'],
  ])('übersetzt die Ablehnung %s', (code, message) => {
    const error = new ApiProblem(422, 'VALIDATION_FAILED', undefined, [{ field: 'note', code }]);

    expect(refusedNote(error)).toBe(message);
  });

  it('kennt Fehler, die nicht den Vermerk betreffen', () => {
    const error = new ApiProblem(409, 'REVIEW_NOT_DUE', undefined, []);

    expect(refusedNote(error)).toBeUndefined();
    expect(refusedNote(new Error('network'))).toBeUndefined();
    expect(sumReviewProblem(error)).toBe(
      'Für dieses Mandat ist keine Überprüfung mehr fällig. Bitte die Seite neu laden.',
    );
  });
});
