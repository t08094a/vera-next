/**
 * Invented data of the collection of contributions (009, 027). The real answers depend on the day and
 * on settings of administrators, which other tests change.
 */
import type { components } from '../../src/shared/api/schema';

/** The data formats of the server. */
type Schemas = components['schemas'];

/** The fiscal year of the invented collection. */
export const YEAR: Schemas['FiscalYear'] = {
  start: '2026-01-01',
  end: '2026-12-31',
  label: '2026',
};

/** Premium rate of the invented collection. */
export const RATE: Schemas['PremiumRate'] = {
  validFrom: '2020-01-01',
  validUntil: null,
  perMille: '0.6',
  note: null,
};

/** Masked creditor of the invented collection. */
export const CREDITOR: Schemas['MaskedCreditor'] = {
  id: 'DE98ZZZ09999999999',
  name: 'Brandversicherung Musterdorf',
  iban: 'DE** **** **** **** **20 51',
  bic: null,
};

/** Fixed answer of `GET /api/contribution`. */
export const OVERVIEW: Schemas['ContributionOverview'] = {
  today: '2026-12-01',
  earliestReferenceDate: '2025-01-01',
  suggestedReferenceDate: '2025-12-31',
  earliestDueDate: '2026-12-03',
  latestDueDate: '2026-12-31',
  creditor: CREDITOR,
  remittanceExample: 'Beitrag 2026, Mandat 4711',
  creditorNotice: null,
  creditorChecked: true,
  fiscalYears: [
    {
      ...YEAR,
      premiumRate: RATE,
      reductionCutoff: '2026-02-28',
      formatVersions: ['pain.008.001.08'],
      runs: [],
    },
  ],
};
