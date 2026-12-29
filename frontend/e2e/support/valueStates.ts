/**
 * Invented answers of the server for the pages „Umsatzsteuersätze“, „Prüfgrenzen“, „Einzelstücke“,
 * „Aushändigung der Unterlagen“, „Beitragseinzug“ (administration and collection), „Einstellungen“, „Zugang verwalten“ and
 * „Export“ (031 tasks.md T066). They show every state of these pages without changing anything.
 */

/** A check value of an invented file. */
const CHECK_VALUE = 'a'.repeat(64);

/** Invented creditor details as the pages show them. */
const CREDITOR = {
  id: 'DE98ZZZ09999999999',
  name: 'Brandversicherung Musterdorf-Obermusterhausen',
  iban: '•••• •••• •••• •••• ••20 51',
  bic: null,
};

/** Changed creditor details that a second person has to check. */
const CREDITOR_NOTICE = {
  creditorVersion: 3,
  changedAt: '2041-01-10T08:00:00Z',
  changedBy: 'admin.muster',
  before: { ...CREDITOR, iban: '•••• •••• •••• •••• ••99 99' },
  after: CREDITOR,
};

/** A premium rate without an end. */
const PREMIUM_RATE = { perMille: '0.6', validFrom: '2026-01-01', validUntil: null, note: null };

/** An issue of the reference prices. */
const PRICES = {
  issueMonth: '2040-09',
  calendarWeek: 39,
  editedOn: '2040-10-01',
  adoptedAt: '2040-10-03T05:15:00Z',
  prices: {
    WHEAT_BREAD: '18.40',
    MALTING_BARLEY: '21.00',
    FEED_BARLEY: '15.60',
    GRAIN_MAIZE: '17.90',
    RAPESEED: '46.20',
    SOYBEANS: '139.00',
  },
};

/** A file for the bank created before. */
const RUN = {
  createdAt: '2041-01-02T09:00:00Z',
  createdBy: 'kasse.muster',
  formatVersion: 'pain.008.001.08',
  dueDate: '2041-01-15',
  debitCount: 1234,
  debitSum: '120060.60',
  listCount: 1,
  perMille: '0.6',
  sha256: CHECK_VALUE,
  repeatConfirmed: false,
  referenceDate: '2040-12-31',
  reductionCutoff: '2040-02-29',
  raisedCount: 1,
  archivedCount: 1,
};

/** What an export of the list says besides its state. */
const EXPORT = {
  kind: 'TAX_AUDIT',
  scope: { type: 'ALL' },
  requestedAt: '2041-01-15T09:00:00Z',
};

/** The choice of the page „Beitragseinzug“ with open and missing details. */
const CONTRIBUTION = {
  today: '2041-01-15',
  earliestReferenceDate: '2040-01-01',
  suggestedReferenceDate: '2040-12-31',
  earliestDueDate: '2041-01-19',
  latestDueDate: '2041-02-14',
  creditor: CREDITOR,
  remittanceExample: 'Beitrag 2041 Mandat 12345',
  creditorNotice: CREDITOR_NOTICE,
  creditorChecked: false,
  fiscalYears: [
    {
      start: '2041-01-01',
      end: '2041-12-31',
      label: '2041',
      premiumRate: PREMIUM_RATE,
      reductionCutoff: '2041-02-28',
      formatVersions: ['pain.008.001.08', 'pain.008.001.02'],
      runs: [RUN],
    },
    {
      start: '2040-01-01',
      end: '2040-12-31',
      label: '2040',
      premiumRate: null,
      reductionCutoff: null,
      formatVersions: [],
      runs: [],
    },
  ],
};

/** The choice after the check of the creditor details. */
export const CHECKED_CONTRIBUTION = {
  ...CONTRIBUTION,
  creditorNotice: null,
  creditorChecked: true,
};

/** A preview with a file created before, a higher sum and a mandate without direct debit. */
export const CONTRIBUTION_PREVIEW = {
  fiscalYear: { start: '2041-01-01', end: '2041-12-31', label: '2041' },
  referenceDate: '2041-01-15',
  reductionCutoff: '2041-02-28',
  premiumRate: PREMIUM_RATE,
  formatVersion: 'pain.008.001.08',
  dueDate: '2041-01-19',
  creditor: CREDITOR,
  debitCount: 1234,
  debitSum: '120060.60',
  listCount: 1,
  listSum: '60.00',
  archivedCount: 1,
  changedNames: 1,
  list: [
    {
      mandateNumber: 12346,
      policyholder: 'Erika Mustermann-Beispielhausen',
      street: 'Hauptstraße',
      houseNumber: '1',
      postalCode: '91000',
      city: 'Musterdorf',
      totalInsuredSum: '99500.00',
      contributionBasis: '1099500.00',
      contribution: '660.00',
      reason: 'NO_DIRECT_DEBIT',
    },
  ],
  raised: [
    {
      mandateNumber: 12346,
      policyholder: 'Erika Mustermann-Beispielhausen',
      totalInsuredSum: '99500.00',
      contributionBasis: '1099500.00',
      contribution: '660.00',
      payment: 'CASH',
    },
  ],
  previousRuns: [RUN],
};

/** Answers to the addresses below `/api`. */
export const VALUE_STATES: Readonly<Record<string, unknown>> = {
  'admin/organisation/vat-rates': {
    kinds: [
      {
        label: 'Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)',
        note: null,
        preselected: true,
        periods: [
          { rate: '16', validFrom: '2020-07-01', validUntil: '2020-12-31' },
          { rate: '19', validFrom: '2021-01-01' },
        ],
      },
      {
        label: 'Ermäßigter Steuersatz (§ 12 Abs. 2 UStG)',
        note: 'Nur für Gegenstände nach Anlage 2 UStG.',
        preselected: false,
        periods: [{ rate: '7', validFrom: '2021-01-01' }],
      },
    ],
    version: 1,
    lastChangedAt: '2041-01-10T08:00:00Z',
    lastChangedBy: 'admin.muster',
  },
  'admin/organisation/sum-limits': {
    clearanceMaxPercent: '15',
    harvestClearanceMinPercent: '7.5',
    harvestClearanceMaxPercent: '30',
    versionValidFromMonths: 12,
    tractorValueLimit: '50000.00',
    maxPositions: 5000,
    firstMandateNumber: 30000,
    version: 0,
  },
  'admin/reference-values': {
    current: {
      yields: [{ culture: 'GRAIN', harvestYear: 2040, yieldPerHectare: '69.9' }],
      prices: PRICES,
    },
    status: [
      {
        source: 'YIELDS',
        lastOutcome: 'ADOPTED',
        lastAttemptAt: '2041-01-03T05:15:00Z',
        lastAdoptedAt: '2041-01-03T05:15:00Z',
        lastRejection: null,
        stale: false,
      },
      {
        source: 'PRICES',
        lastOutcome: 'REJECTED',
        lastAttemptAt: '2041-01-03T05:15:00Z',
        lastAdoptedAt: '2040-10-03T05:15:00Z',
        lastRejection: { at: '2041-01-03T05:15:00Z', reason: 'ROW_MISSING', detail: null },
        stale: true,
      },
    ],
    priceHistory: [PRICES, { ...PRICES, issueMonth: '2040-08', calendarWeek: 35 }],
  },
  'admin/organisation/single-item-rules': {
    periods: [
      {
        validFrom: '1900-01-01',
        validUntil: '2040-12-31',
        valueLimit: '50000.00',
        outsideSharePercent: '50',
        depreciationPercent: '10',
        floor: '50000.00',
      },
      {
        validFrom: '2041-01-01',
        valueLimit: '60000.00',
        outsideSharePercent: '50',
        depreciationPercent: '10',
        floor: '50000.00',
      },
    ],
    version: 1,
    lastChangedAt: '2041-01-10T08:00:00Z',
    lastChangedBy: 'admin.muster',
  },
  'admin/organisation/handover-rules': {
    periods: [
      { validFrom: '1900-01-01', days: 20 },
      { validFrom: '2041-01-01', days: 30 },
    ],
    version: 1,
    lastChangedAt: '2041-01-10T08:00:00Z',
    lastChangedBy: 'admin.muster',
  },
  'admin/organisation/review-rules': {
    periods: [
      { validFrom: '1900-01-01', years: 5, yearsAfterReview: 1, harvestDeviationPercent: 20 },
      { validFrom: '2041-01-01', years: 2, yearsAfterReview: 2, harvestDeviationPercent: 15 },
    ],
    version: 1,
    lastChangedAt: '2041-01-10T08:00:00Z',
    lastChangedBy: 'admin.muster',
  },
  'admin/organisation/licence': {
    number: 'ERFUNDENE-ZULASSUNGSNUMMER-MIT-SECHZIG-ZEICHEN-0123456789-01',
    version: 1,
    lastChangedAt: '2041-01-10T08:00:00Z',
    lastChangedBy: 'admin.muster',
  },
  'admin/annexes': {
    annexes: [
      {
        kind: 'PRODUCT_INFORMATION',
        current: {
          number: 2,
          publishedAt: '2041-01-10T08:00:00Z',
          text: '# Umfang der Inhaltsversicherungsbedingungen\nEin erfundener Text.\n- Ein Punkt',
        },
        versions: [
          { number: 2, publishedAt: '2041-01-10T08:00:00Z' },
          { number: 1, publishedAt: '2040-01-10T08:00:00Z' },
        ],
      },
      ...['CONSULTATION_RECORD', 'RECEIPT', 'PRIVACY_NOTICE', 'SEPA_MANDATE'].map((kind) => ({
        kind,
        current: null,
        versions: [],
      })),
    ],
  },
  'admin/organisation/faq': {
    entries: [
      {
        topic: 'Umsatzsteuer',
        question: 'Was heißt „optierend“ bei einer Betriebsgemeinschaft mit Umsatzsteueroption?',
        answer: 'Das Mitglied darf die Vorsteuer abziehen.\n\nFragen Sie das Mitglied.',
      },
      { topic: 'Umsatzsteuer', question: 'Netto oder brutto?', answer: 'Das hängt davon ab.' },
      { topic: 'Sitzung', question: 'Wann endet meine Sitzung?', answer: 'Nach einer Weile.' },
    ],
    version: 1,
    lastChangedAt: '2041-01-10T08:00:00Z',
    lastChangedBy: 'admin.muster',
  },
  'admin/contribution/settings': {
    creditor: { ...CREDITOR, iban: 'DE02120300000000202051' },
    fiscalYearStart: '01-01',
    remittance: 'Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}',
    premiumRates: [PREMIUM_RATE],
    formatVersions: [
      { code: 'pain.008.001.08', validFrom: '2023-11-17', validUntil: null },
      { code: 'pain.008.001.02', validFrom: '2014-02-01', validUntil: '2026-11-14' },
    ],
    reductionCutoffs: [
      { month: 2, day: null, validFrom: '2000-01-01', validUntil: null, note: null },
      { month: 3, day: 31, validFrom: '2042-01-01', validUntil: null, note: 'Beschluss' },
    ],
    version: 3,
    lastChangedAt: '2041-01-10T08:00:00Z',
    lastChangedBy: 'admin.muster',
    creditorNotice: CREDITOR_NOTICE,
  },
  'admin/contribution/history': [
    {
      occurredAt: '2041-01-10T08:00:00Z',
      userName: 'admin.muster',
      changes: [
        { field: 'PREMIUM_RATES', before: null, after: '0,6 ‰ ab 01.01.2026' },
        { field: 'REDUCTION_CUTOFFS', before: 'letzter Februartag', after: '31.03. ab 01.01.2042' },
      ],
    },
  ],
  drafts: { drafts: [] },
  'drafts/count': { count: 0, newMandates: 0, open: 0 },
  'trusted-person/details': {
    name: null,
    phone: '09123 4567',
    mobile: null,
    email: 'erika.mustermann@example.org',
    address: null,
    bankAccount: { accountHolder: 'Erika Mustermann', iban: 'DE02120300000000202051' },
    complete: false,
    version: 3,
    updatedAt: '2041-01-10T08:00:00Z',
  },
  'trusted-person/details/history*': {
    entries: [
      {
        occurredAt: '2041-01-10T08:00:00Z',
        changes: [
          { field: 'phone', old: null, new: '09123 4567' },
          { field: 'email', old: null, new: 'erika.mustermann-beispielhausen@example.org' },
        ],
      },
    ],
    more: true,
  },
  'trusted-person/output-profiles': {
    version: 4,
    print: {
      favouriteId: 'own',
      profiles: [
        {
          id: 'complete',
          name: 'Gesamtausdruck',
          predefined: true,
          blankPages: false,
          parts: [
            { document: 'CERTIFICATE', copies: 3 },
            { document: 'CONTENTS', copies: 2 },
          ],
        },
        {
          id: 'own',
          name: 'Für-die-Geschäftsstelle-Musterdorf-Obermusterhausen',
          predefined: false,
          blankPages: true,
          parts: [
            { document: 'CERTIFICATE', copies: 1 },
            { document: 'CONTENTS', copies: 9 },
          ],
        },
      ],
    },
    pdf: {
      favouriteId: 'certificate-and-contents',
      profiles: [
        {
          id: 'certificate-and-contents',
          name: 'Versicherungsschein und Inhalt',
          predefined: true,
          blankPages: false,
          parts: [
            { document: 'CERTIFICATE', copies: 1 },
            { document: 'CONTENTS', copies: 1 },
          ],
        },
      ],
    },
  },
  'account/passkeys': [
    {
      credentialId: 'erster',
      label: 'Laptop',
      createdAt: '2041-01-01T09:00:00Z',
      lastUsedAt: '2041-01-14T09:00:00Z',
    },
    {
      credentialId: 'zweiter',
      label: 'Sicherheitsschlüssel-im-Tresor-der-Geschäftsstelle-Musterdorf',
      createdAt: '2041-01-01T09:00:00Z',
      lastUsedAt: null,
    },
  ],
  'account/sessions': [
    {
      sessionRef: 'eigene',
      createdAt: '2041-01-15T08:00:00Z',
      lastAccessAt: '2041-01-15T09:00:00Z',
      current: true,
    },
    {
      sessionRef: 'andere',
      createdAt: '2041-01-14T08:00:00Z',
      lastAccessAt: '2041-01-14T09:00:00Z',
      userAgent: 'Mozilla/5.0 (X11; Linux x86_64; rv:151.0) Gecko/20100101 Firefox/151.0',
      current: false,
    },
  ],
  'account/access-history': {
    lastResetAt: '2041-01-01T09:00:00Z',
    lastLock: { lockedAt: '2040-12-01T09:00:00Z', unlockedAt: '2040-12-02T09:00:00Z' },
  },
  exports: [
    { ...EXPORT, id: 'laeuft', status: 'RUNNING' },
    {
      ...EXPORT,
      id: 'bereit',
      kind: 'FULL',
      status: 'READY',
      expiresAt: '2041-01-16T09:00:00Z',
      counts: { mandates: 1234, history: 0, insuredSumTotal: '1000.00' },
      sha256: CHECK_VALUE,
    },
    {
      ...EXPORT,
      id: 'fehler',
      status: 'FAILED',
      scope: { type: 'PERIOD', from: '2040-01-01', to: '2040-12-31' },
    },
    {
      ...EXPORT,
      id: 'abgelaufen',
      status: 'EXPIRED',
      scope: { type: 'TRUSTED_PERSON', username: 'vp-abcdefgh' },
    },
  ],
  'exports/options': { fullExportEnabled: true },
  'exports/trusted-persons': [{ accountId: 'person', username: 'vp-abcdefgh' }],
  contribution: CONTRIBUTION,
};
