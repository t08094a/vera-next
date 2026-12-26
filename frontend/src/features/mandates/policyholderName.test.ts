/**
 * Tests of the shown name of the policyholder (028 FR-023); same cases as `PolicyholderTest`.
 */
import { describe, expect, it } from 'vitest';
import { policyholderName } from './policyholderName';

describe('policyholderName', () => {
  it.each([
    [{ firstName: 'Hans', lastName: 'Huber' }, 'Hans Huber'],
    [{ company: null, firstName: null, lastName: 'Hof Testmann' }, 'Hof Testmann'],
    [{ company: 'Huber GbR' }, 'Huber GbR'],
    [{ company: 'Huber GbR', firstName: 'Hans', lastName: 'Huber' }, 'Huber GbR, Hans Huber'],
    [{ company: 'Huber GbR', firstName: null, lastName: 'Huber' }, 'Huber GbR, Huber'],
    [{ company: '', firstName: '', lastName: 'Huber' }, 'Huber'],
  ])('zeigt %j als „%s“', (policyholder, shown) => {
    expect(policyholderName(policyholder)).toBe(shown);
  });
});
