/**
 * Tests of the texts of a hit (026 FR-009 to FR-011, SC-006; tasks.md T024).
 */
import { describe, expect, it } from 'vitest';
import { MANDATE_ID } from '../../test/mandates';
import { POSITION_ID, testHit } from '../../test/positionHits';
import { hitPath, mandateText, matchText, stateText } from './hitState';

describe('hitState', () => {
  it.each([
    ['CURRENT', undefined],
    ['DRAFT_ADDED', 'Entwurf – noch nicht abgeschlossen'],
    ['DRAFT_CHANGED', 'in der offenen Version geändert'],
    ['DRAFT_REMOVED', 'in der offenen Version entfernt'],
    ['VALID_FROM', 'gilt ab 01.02.2027'],
    ['ENDS_ON', 'entfällt ab 01.02.2027'],
    ['CHANGES_ON', 'ändert sich ab 01.02.2027'],
    ['NO_LONGER_INSURED', 'nicht mehr versichert, zuletzt in Version 3; seit 01.02.2027'],
    ['EARLIER_VERSION', 'frühere Fassung aus Version 3'],
  ] as const)('kennzeichnet %s', (state, text) => {
    expect(stateText(testHit({ state, stateVersion: 3, stateDate: '2027-02-01' }))).toBe(text);
  });

  it('nennt Kündigung, Ausschluss und Archiv wie die Mandatsliste', () => {
    expect(mandateText(testHit())).toBeUndefined();
    expect(
      mandateText(testHit({ terminationKind: 'ORDINARY', terminationEndsOn: '2026-12-31' })),
    ).toBe('gekündigt zum 31.12.2026');
    expect(
      mandateText(
        testHit({
          archived: true,
          terminationKind: 'NON_PAYMENT',
          terminationEndsOn: '2026-06-30',
        }),
      ),
    ).toBe('ausgeschlossen zum 30.06.2026');
    expect(mandateText(testHit({ archived: true }))).toBe('archiviert');
  });

  it('nennt die Fundstelle, bei der internen Bemerkung ohne Text', () => {
    expect(matchText({ field: 'vehicle.registrationPlate', text: 'NEA-AB 123' })).toBe(
      'Kennzeichen: NEA-AB 123',
    );
    expect(matchText({ field: 'internalNote', text: null })).toBe('gefunden in: Bemerkung intern');
  });

  it('verlinkt nur mit Kennungen und Versionsnummer', () => {
    expect(hitPath(testHit())).toBe(`/mandate/${MANDATE_ID}#position-${POSITION_ID}`);
    expect(hitPath(testHit({ versionNumber: 2 }))).toBe(
      `/mandate/${MANDATE_ID}/version/2#position-${POSITION_ID}`,
    );
  });
});
