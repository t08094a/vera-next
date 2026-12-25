/**
 * The labels that the server searches are the ones the application shows (026 FR-002, research R3).
 */
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { CROP_TYPES } from '../mandates/harvest';
import { MACHINE_TYPES, VEHICLE_TYPES } from '../mandates/positionsApi';

/** The labels of the server. */
const SERVER = JSON.parse(
  readFileSync(
    resolve(process.cwd(), '../backend/src/main/resources/mandate/type-labels.json'),
    'utf8',
  ),
) as Record<string, Record<string, string>>;

describe('Bezeichnungen der Arten', () => {
  it('stimmen bei Fahrzeugen, Maschinen und Fruchtarten mit dem Server überein', () => {
    expect(SERVER).toEqual({
      vehicleType: Object.fromEntries(VEHICLE_TYPES.map(({ value, label }) => [value, label])),
      machineType: Object.fromEntries(MACHINE_TYPES.map(({ value, label }) => [value, label])),
      cropType: Object.fromEntries(CROP_TYPES.map(({ code, label }) => [code, label])),
    });
  });
});
