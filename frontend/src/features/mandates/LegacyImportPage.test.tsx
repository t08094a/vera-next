/**
 * Tests of the page „Übernahme aus dem Altsystem“ (spec 024 tasks.md T016, T020, T022;
 * contracts/ui.md).
 */
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderPage, stubServer, type StubAnswer } from '../../test/session';
import {
  allowedActions,
  choiceProblems,
  decisionsOf,
  LegacyImportPage,
  NOT_AVAILABLE,
} from './LegacyImportPage';
import type { LegacyPreviewEntry } from './legacyImportApi';

/** The session of a logged in trusted person. */
const SESSION: StubAnswer = {
  status: 200,
  body: { step: 'AUTHENTICATED', username: 'vertrauensperson.a', roles: ['TRUSTED_PERSON'] },
};

const ON: StubAnswer = { status: 200, body: { enabled: true } };

/** IDs of the files: 64 hexadecimal digits. */
const ID_A = 'a'.repeat(64);
const ID_B = 'b'.repeat(64);
const ID_C = 'c'.repeat(64);
const ID_D = 'd'.repeat(64);

/**
 * A file of the preview.
 *
 * @param id the entry ID
 * @param changes fields that differ from an importable file
 * @returns the file
 */
function entry(id: string, changes: Partial<LegacyPreviewEntry>): LegacyPreviewEntry {
  return {
    entryId: id,
    entryName: `${id.slice(0, 1)}.vera`,
    status: 'IMPORTABLE',
    needsMandateNumber: false,
    needsValidFrom: false,
    mandateNumber: 90001,
    policyholderName: 'Hof Testmann',
    totalSumNew: '295400.00',
    lastPrintTotal: '295400.00',
    validFrom: '2026-07-08',
    positionCount: 14,
    notes: [],
    errors: [],
    ...changes,
  };
}

/** A preview with four kinds of files. */
const PREVIEW: StubAnswer = {
  status: 200,
  body: {
    entries: [
      entry(ID_A, {}),
      entry(ID_B, {
        status: 'REJECTED',
        mandateNumber: null,
        policyholderName: null,
        totalSumNew: null,
        lastPrintTotal: null,
        validFrom: null,
        positionCount: 0,
        errors: [{ code: 'FILE_UNREADABLE' }],
      }),
      entry(ID_C, {
        needsValidFrom: true,
        lastPrintTotal: null,
        validFrom: null,
        totalSumNew: '12000.00',
      }),
      entry(ID_D, {
        status: 'DUPLICATE_OWN_OPEN',
        lastPrintTotal: '10000.00',
        totalSumNew: '12000.00',
        notes: [
          { code: 'TOTAL_DIFFERS', detail: '10000.00 → 12000.00' },
          { code: 'FIRST_NAME_ONLY' },
        ],
      }),
    ],
    skipped: ['vera.pref'],
  },
};

/**
 * Chooses a file and shows the preview.
 *
 * @param name the name of the chosen file
 */
async function choosePackage(name = 'paket.zip'): Promise<void> {
  const file = new File([new Uint8Array([0x50, 0x4b, 3, 4])], name);
  await userEvent.upload(screen.getByLabelText('Datei (.zip oder .vera)'), file);
  await userEvent.click(screen.getByRole('button', { name: 'Vorschau anzeigen' }));
  await screen.findByRole('table', { name: 'Vorschau je Datei' });
}

describe('LegacyImportPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('meldet „derzeit nicht verfügbar“, solange der Import aus ist (FR-001)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/legacy-import/status': { status: 200, body: { enabled: false } },
    });
    await renderPage(<LegacyImportPage />, 'Übernahme aus dem Altsystem');

    expect(await screen.findByRole('status')).toHaveTextContent(NOT_AVAILABLE);
    expect(screen.queryByLabelText('Datei (.zip oder .vera)')).toBeNull();
  });

  it('nimmt .zip und .vera an und zeigt die Vorschau je Datei mit Hinweisen (FR-003)', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/legacy-import/status': ON,
      'POST /api/legacy-import/preview': PREVIEW,
    });
    await renderPage(<LegacyImportPage />, 'Übernahme aus dem Altsystem');
    expect(await screen.findByLabelText('Datei (.zip oder .vera)')).toHaveAttribute(
      'accept',
      '.zip,.vera',
    );

    await choosePackage();

    const sent = requests.find((r) => r.call === 'POST /api/legacy-import/preview');
    expect(sent?.body).toBeInstanceOf(FormData);
    expect((sent?.body as FormData).get('file')).toBeInstanceOf(File);
    expect(screen.getAllByRole('row')).toHaveLength(5);
    /**
     * The row of a file.
     *
     * @param name the name of the file
     * @returns the row
     */
    const row = (name: string): HTMLElement =>
      screen.getByRole('rowheader', { name }).closest('tr') ?? document.body;
    expect(within(row('a.vera')).getByText('Hof Testmann')).toBeVisible();
    expect(within(row('b.vera')).getByText(/Keine gültige VERA-Datei/)).toBeVisible();
    expect(within(row('d.vera')).getByText(/weicht vom letzten Ausdruck ab/)).toBeVisible();
    expect(
      within(row('d.vera')).getByText(/der Vorname wurde als Nachname übernommen/),
    ).toBeVisible();
    expect(screen.getByRole('status')).toHaveTextContent('vera.pref');
  });

  it('bietet „ersetzen“ nur für eigene offene Mandate und nie als Vorgabe (FR-010)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/legacy-import/status': ON,
      'POST /api/legacy-import/preview': PREVIEW,
    });
    await renderPage(<LegacyImportPage />, 'Übernahme aus dem Altsystem');
    await screen.findByLabelText('Datei (.zip oder .vera)');
    await choosePackage();

    const duplicate = screen.getByRole('group', { name: 'Auswahl für d.vera' });
    expect(within(duplicate).getByRole('radio', { name: 'ersetzen' })).not.toBeChecked();
    expect(within(duplicate).getByRole('radio', { name: 'überspringen' })).toBeChecked();
    const importable = screen.getByRole('group', { name: 'Auswahl für a.vera' });
    expect(within(importable).queryByRole('radio', { name: 'ersetzen' })).toBeNull();
    const rejected = screen.getByRole('group', { name: 'Auswahl für b.vera' });
    expect(within(rejected).getAllByRole('radio')).toHaveLength(1);
  });

  it('verlangt „gültig ab“ bei fehlendem Ausdruck und übernimmt dann (FR-003, FR-007)', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/legacy-import/status': ON,
      'POST /api/legacy-import/preview': PREVIEW,
      'POST /api/legacy-import': {
        status: 200,
        body: {
          results: [
            { entryId: ID_A, outcome: 'IMPORTED', mandateId: 'M'.repeat(22), errors: [] },
            { entryId: ID_B, outcome: 'SKIPPED', errors: [] },
            { entryId: ID_C, outcome: 'IMPORTED', mandateId: 'N'.repeat(22), errors: [] },
            { entryId: ID_D, outcome: 'SKIPPED', errors: [] },
          ],
        },
      },
    });
    await renderPage(<LegacyImportPage />, 'Übernahme aus dem Altsystem');
    await screen.findByLabelText('Datei (.zip oder .vera)');
    await choosePackage();

    await userEvent.click(screen.getByRole('button', { name: 'Ausgewählte übernehmen' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Bitte „gültig ab“ eingeben.');
    expect(requests.some((r) => r.call === 'POST /api/legacy-import')).toBe(false);

    const withoutPrint = screen.getByRole('group', { name: 'Auswahl für c.vera' });
    await userEvent.type(within(withoutPrint).getByLabelText('gültig ab (Pflicht)'), '2026-05-01');
    await userEvent.click(screen.getByRole('button', { name: 'Ausgewählte übernehmen' }));

    expect(await screen.findByRole('table', { name: 'Ergebnis je Datei' })).toBeVisible();
    expect(screen.getByRole('status')).toHaveTextContent(
      'Bitte prüfen Sie jedes Mandat und schließen Sie Version 1 ab.',
    );
    expect(screen.getAllByRole('link', { name: 'Mandat öffnen' })[0]).toHaveAttribute(
      'href',
      `/mandate/${'M'.repeat(22)}`,
    );
    const sent = requests.find((r) => r.call === 'POST /api/legacy-import')?.body as FormData;
    const decisions = JSON.parse(await (sent.get('decisions') as Blob).text()) as unknown;
    expect(decisions).toEqual([
      { entryId: ID_A, action: 'IMPORT' },
      { entryId: ID_B, action: 'SKIP' },
      { entryId: ID_C, action: 'IMPORT', validFrom: '2026-05-01' },
      { entryId: ID_D, action: 'SKIP' },
    ]);
  });

  it('zeigt eine Übernahme ohne ein einziges Mandat nicht als Erfolg (031 FR-009)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/legacy-import/status': ON,
      'POST /api/legacy-import/preview': {
        status: 200,
        body: { entries: [entry(ID_A, {})], skipped: [] },
      },
      'POST /api/legacy-import': {
        status: 200,
        body: { results: [{ entryId: ID_A, outcome: 'SKIPPED', errors: [] }] },
      },
    });
    await renderPage(<LegacyImportPage />, 'Übernahme aus dem Altsystem');
    await screen.findByLabelText('Datei (.zip oder .vera)');
    await choosePackage();

    await userEvent.click(screen.getByRole('button', { name: 'Ausgewählte übernehmen' }));

    const status = await screen.findByText(/^0 Mandate wurden übernommen/);
    expect(status).toHaveClass('notice');
    expect(status).not.toHaveClass('success');
  });

  it('nennt den Grund eines abgelehnten Pakets ohne Inhalte (FR-012)', async () => {
    stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/legacy-import/status': ON,
      'POST /api/legacy-import/preview': {
        status: 422,
        body: { status: 422, code: 'PACKAGE_REJECTED', reason: 'TOO_MANY_ENTRIES' },
      },
    });
    await renderPage(<LegacyImportPage />, 'Übernahme aus dem Altsystem');
    await screen.findByLabelText('Datei (.zip oder .vera)');
    const file = new File([new Uint8Array([1])], 'gross.zip');
    await userEvent.upload(screen.getByLabelText('Datei (.zip oder .vera)'), file);
    await userEvent.click(screen.getByRole('button', { name: 'Vorschau anzeigen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('mehr als 500 Einträge');
  });
});

describe('Mandatsnummer fehlt (FR-003, research R7)', () => {
  const without = entry(ID_A, { needsMandateNumber: true, mandateNumber: null });

  it('fragt nach einer zugewiesenen Nummer oder einer neuen', () => {
    const choice = { action: 'IMPORT' as const, validFrom: '', assignedNumber: '' };

    expect(choiceProblems([without], { [ID_A]: { ...choice, numberChoice: undefined } })).toEqual({
      [ID_A]: 'Bitte angeben, ob es eine zugewiesene Mandatsnummer gibt.',
    });
    expect(choiceProblems([without], { [ID_A]: { ...choice, numberChoice: 'new' } })).toEqual({});
    expect(decisionsOf([without], { [ID_A]: { ...choice, numberChoice: 'new' } })).toEqual([
      { entryId: ID_A, action: 'IMPORT', newNumber: true },
    ]);
  });

  it('verlangt eine geprüfte Nummer, bevor sie übernommen wird', () => {
    const choice = {
      action: 'IMPORT' as const,
      validFrom: '',
      numberChoice: 'assigned' as const,
      assignedNumber: '90050',
    };

    expect(choiceProblems([without], { [ID_A]: choice })[ID_A]).toContain('Vorschau aktualisieren');
    const checked = { ...without, mandateNumber: 90050 };
    expect(choiceProblems([checked], { [ID_A]: choice })).toEqual({});
    expect(decisionsOf([checked], { [ID_A]: choice })).toEqual([
      { entryId: ID_A, action: 'IMPORT', mandateNumber: 90050 },
    ]);
    expect(
      choiceProblems([without], { [ID_A]: { ...choice, assignedNumber: '123' } })[ID_A],
    ).toContain('fünfstellige');
  });

  it('sendet eingegebene Nummern mit „Vorschau aktualisieren“', async () => {
    const requests = stubServer({
      'GET /api/auth/session': SESSION,
      'GET /api/legacy-import/status': ON,
      'POST /api/legacy-import/preview': {
        status: 200,
        body: { entries: [without], skipped: [] },
      },
    });
    await renderPage(<LegacyImportPage />, 'Übernahme aus dem Altsystem');
    await screen.findByLabelText('Datei (.zip oder .vera)');
    await choosePackage('a.vera');

    const group = screen.getByRole('group', {
      name: 'Gibt es inzwischen eine zugewiesene Mandatsnummer?',
    });
    await userEvent.click(within(group).getByRole('radio', { name: 'Ja, Mandatsnummer:' }));
    await userEvent.type(within(group).getByLabelText('Zugewiesene Mandatsnummer'), '90050');
    await userEvent.click(screen.getByRole('button', { name: 'Vorschau aktualisieren' }));

    await vi.waitFor(() => {
      expect(requests.filter((r) => r.call === 'POST /api/legacy-import/preview')).toHaveLength(2);
    });
    const second = requests.filter((r) => r.call === 'POST /api/legacy-import/preview')[1];
    const assignments = (second?.body as FormData).get('assignments') as Blob;
    expect(JSON.parse(await assignments.text())).toEqual([{ entryId: ID_A, mandateNumber: 90050 }]);
  });

  it('erlaubt nur zulässige Aktionen je Status', () => {
    expect(allowedActions(entry(ID_A, {}))).toEqual(['IMPORT', 'SKIP']);
    expect(allowedActions(entry(ID_A, { status: 'DUPLICATE_OWN_OPEN' }))).toEqual([
      'REPLACE',
      'SKIP',
    ]);
    expect(allowedActions(entry(ID_A, { status: 'DUPLICATE_OWN_CLOSED' }))).toEqual(['SKIP']);
    expect(allowedActions(entry(ID_A, { status: 'NUMBER_TAKEN' }))).toEqual(['SKIP']);
  });
});
