/**
 * Tests of the draft values of the forms (025 research R3): same fields as the allowlist of the
 * server, round trip without loss, differences.
 */
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { EMPTY_VALUES } from '../mandates/mandateFormValues';
import {
  DRAFT_FIELDS,
  DRAFT_FIELDS_COMPLETE,
  draftDifferences,
  fromDraftValues,
  savedText,
  toDraftValues,
} from './draftFields';

/** The allowlist of the server. */
const SERVER = JSON.parse(
  readFileSync(
    resolve(process.cwd(), '../backend/src/main/resources/mandate/draft-fields.json'),
    'utf8',
  ),
) as {
  forms: Record<string, string>;
  fieldSets: Record<string, Record<string, { type: string; max?: number }>>;
};

describe('draftFields', () => {
  it('nennt dieselben Felder wie die Positivliste des Servers', () => {
    expect(DRAFT_FIELDS_COMPLETE).toEqual([true, true, true]);
    expect(Object.keys(SERVER.forms).sort()).toEqual(Object.keys(DRAFT_FIELDS).sort());
    for (const [form, fields] of Object.entries(DRAFT_FIELDS)) {
      const set = SERVER.forms[form] ?? '';
      expect(Object.keys(SERVER.fieldSets[set] ?? {}).sort(), form).toEqual([...fields].sort());
    }
  });

  it('macht die Werte des Mandatsformulars flach und vollständig', () => {
    const flat = toDraftValues(EMPTY_VALUES);
    expect(Object.keys(flat).sort()).toEqual([...DRAFT_FIELDS.MANDATE_EDIT].sort());
    expect(flat['sums.livestock']).toBe(EMPTY_VALUES.sums.livestock);
    expect(flat.directDebit).toBe(true);
  });

  it('übernimmt Entwurfswerte ohne Verlust und nur passende Felder', () => {
    const values = {
      ...EMPTY_VALUES,
      lastName: 'Erika',
      iban: 'DE12 34',
      directDebit: false,
      sums: { ...EMPTY_VALUES.sums, livestock: '12,' },
    };
    const draft = toDraftValues(values);

    expect(fromDraftValues(EMPTY_VALUES, draft)).toEqual(values);
    const injected = fromDraftValues(EMPTY_VALUES, {
      lastName: true,
      unknown: 'x',
      'sums.unknown': 'y',
      'iban.x': 'z',
    });
    expect(injected).toEqual(EMPTY_VALUES);
  });

  it('findet abweichende Felder und zeigt gespeicherte Werte', () => {
    const differences = draftDifferences(
      { lastName: 'A', phone: '1', directDebit: true },
      { lastName: 'A', phone: '2', directDebit: false },
    );
    expect([...differences].sort()).toEqual(['directDebit', 'phone']);
    expect(savedText({ directDebit: true }, 'directDebit')).toBe('Ja');
    expect(savedText({ phone: '' }, 'phone')).toBe('');
    expect(savedText({}, 'phone')).toBe('');
  });
});
