/**
 * Tests of the form (tasks.md T061; contracts/ui.md: Formulare; FR-016, FR-021, FR-022, FR-032,
 * FR-070; 007 FR-004, FR-005): the creation without insured sums (033 US1) and the insured sums of a
 * stored mandate.
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, MemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { testMandate } from '../../test/mandates';
import { stubServer, type StubAnswer } from '../../test/session';
import { resetBankDirectory } from '../../shared/banking/useBankDirectory';
import { MandateCreatePage } from './MandateCreatePage';
import { MandateForm } from './MandateForm';
import { fromInput, SUM_LABELS, type MandateInput } from './mandateFormValues';
import { POSITION_SUM_FIELDS, SINGLE_VALUE_FIELDS, sumLabel } from './sumGroups';

/** Answer of a successful creation. */
const CREATED: StubAnswer = { status: 201, body: { id: 'AAAAAAAAAAAAAAAAAAAAAA' } };

/**
 * Renders the creation page with a router.
 *
 * @returns the router
 */
function renderPage(): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(
    [
      { path: '/mandate/neu', element: <MandateCreatePage /> },
      { path: '/mandate/:id', element: <h1>Mandat</h1> },
    ],
    { initialEntries: ['/mandate/neu'] },
  );
  render(<RouterProvider router={router} />);
  return router;
}

/**
 * Finds a field by its label without the required marker.
 *
 * @param label the label
 * @returns the field
 */
function field(label: string): HTMLElement {
  return screen.getByLabelText(
    new RegExp(`^(\\d[a-c]?[.)] )?${label}( \\(Einzelwert\\))?( \\*)?$`),
  );
}

/**
 * Types a value into a field.
 *
 * @param label the label
 * @param value the value
 */
function fill(label: string, value: string): void {
  fireEvent.change(field(label), { target: { value } });
}

/** Fills every required field validly. */
function fillRequired(): void {
  fill('Vorname', 'Erika');
  fill('Nachname', 'Mustermann');
  fill('Straße', 'Musterweg');
  fill('Hausnummer', '12a');
  fill('Postleitzahl', '80331');
  fill('Ort', 'München');
  fill('Kontoinhaber', 'Erika Mustermann');
  fill('IBAN', 'de89 3704 0044 0532 0130 00');
  fill('Gültig ab', '2026-01-01');
}

/**
 * Shows the form of a stored mandate whose nine sums are 0,00 €.
 *
 * @returns the callback that saves
 */
function renderStored(): ReturnType<typeof vi.fn<(input: MandateInput) => Promise<void>>> {
  const onSubmit = vi.fn<(input: MandateInput) => Promise<void>>(() => Promise.resolve());
  const { content } = testMandate();
  const insuredSums = Object.fromEntries(
    Object.keys(content.insuredSums).map((sum) => [sum, '0.00']),
  ) as MandateInput['insuredSums'];
  render(
    <MemoryRouter>
      <MandateForm
        initial={fromInput({ ...content, insuredSums })}
        stored={{ mandateNumber: 10042, policyholderName: 'Erika Mustermann' }}
        submitLabel="Änderungen speichern"
        serverErrors={[]}
        onSubmit={onSubmit}
      />
    </MemoryRouter>,
  );
  return onSubmit;
}

/** Saves the form of a stored mandate. */
async function save(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));
}

/**
 * Body of the last creation request.
 *
 * @param requests the recorded requests
 * @returns the body
 */
function lastCreation(requests: readonly { call: string; body: unknown }[]): {
  creationRequestId: string;
  content: Record<string, unknown> & {
    bankAccount: { iban: string } | null;
  };
} {
  const creations = requests.filter((r) => r.call === 'POST /api/mandates');
  return creations[creations.length - 1]?.body as ReturnType<typeof lastCreation>;
}

describe('MandateCreatePage', () => {
  it('kennzeichnet auch ein Textfeld mit Fehler als fehlerhaft (031 FR-009)', async () => {
    stubServer({
      'POST /api/mandates': {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'internalNote', code: 'INVALID' }],
        },
      },
    });
    renderPage();
    fillRequired();
    expect(field('Bemerkung \\(intern\\)')).toBeValid();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(field('Bemerkung \\(intern\\)')).toBeInvalid();
    });
    expect(field('Bemerkung \\(öffentlich\\)')).toBeValid();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    resetBankDirectory();
  });

  it('kennzeichnet Pflichtfelder', () => {
    stubServer({});
    renderPage();

    for (const label of ['Straße', 'Hausnummer', 'Postleitzahl', 'Ort', 'Gültig ab']) {
      expect(screen.getByLabelText(`${label} *`)).toBeInTheDocument();
    }
    expect(screen.getByLabelText('Telefon')).toBeInTheDocument();
    const policyholder = screen.getByRole('group', { name: 'Versicherungsnehmer' });
    expect(policyholder).toHaveAccessibleDescription('Firma oder Nachname ist Pflicht.');
    for (const label of ['Firma', 'Vorname', 'Nachname']) {
      expect(screen.getByLabelText(label)).toHaveAttribute('maxlength', '200');
    }
  });

  it('fordert keine Speicherung zur Vervollständigung an', () => {
    stubServer({});
    const { container } = render(
      <RouterProvider
        router={createMemoryRouter([{ path: '/', element: <MandateCreatePage /> }])}
      />,
    );

    expect(container.querySelector('form')).toHaveAttribute('autocomplete', 'off');
    const controls = container.querySelectorAll('input:not([type=radio]), textarea, select');
    expect(controls.length).toBeGreaterThan(15);
    for (const control of controls) {
      expect(control).toHaveAttribute('autocomplete', 'off');
    }
  });

  it('stellt Einzugsermächtigung auf Ja mit Bankfeldern, bei Nein ohne', async () => {
    stubServer({});
    renderPage();

    expect(screen.getByRole('radio', { name: 'Ja' })).toBeChecked();
    expect(field('IBAN')).toBeVisible();

    await userEvent.click(screen.getByRole('radio', { name: 'Nein' }));

    expect(screen.queryByLabelText(/^IBAN/)).toBeNull();
    expect(screen.queryByLabelText(/^Kontoinhaber/)).toBeNull();
  });

  it('sendet IBAN und leere Felder im Format der API', async () => {
    const requests = stubServer({ 'POST /api/mandates': CREATED });
    renderPage();
    fillRequired();
    await userEvent.selectOptions(field('Optierend'), 'Ja');

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(lastCreation(requests)).toBeDefined();
    });
    const { content } = lastCreation(requests);
    expect(content.bankAccount?.iban).toBe('DE89370400440532013000');
    expect(content.memberSince).toBeNull();
    expect(content.vatDeductible).toBe(true);
    expect((content.policyholder as { contact: unknown }).contact).toBeNull();
  });

  it('zeigt und sendet weder Versicherungssummen noch die Aushändigung (033 US1, US2)', async () => {
    const requests = stubServer({ 'POST /api/mandates': CREATED });
    renderPage();
    fillRequired();

    expect(screen.queryByRole('group', { name: /Versicherungssummen/ })).toBeNull();
    for (const sum of [...POSITION_SUM_FIELDS, ...SINGLE_VALUE_FIELDS]) {
      expect(screen.queryByLabelText(new RegExp(SUM_LABELS[sum]))).toBeNull();
    }
    expect(screen.queryByText(/Unterlagen ausgehändigt am/)).toBeNull();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(lastCreation(requests)).toBeDefined();
    });
    expect(lastCreation(requests).content).not.toHaveProperty('insuredSums');
    expect(lastCreation(requests).content).not.toHaveProperty('documentsHandedOverOn');
    // Without sums there is nothing to check against the limits.
    expect(requests.map((r) => r.call)).not.toContain('GET /api/organisation/sum-limits');
  });

  it('übergeht Summen und Aushändigung aus einem alten Entwurf (033 Edge Cases)', async () => {
    const draft = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'MANDATE_CREATE',
      mandateId: null,
      objectId: null,
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
    };
    const requests = stubServer({
      'POST /api/mandates': CREATED,
      'GET /api/drafts': { status: 200, body: { drafts: [draft] } },
      [`GET /api/drafts/${draft.id}`]: {
        status: 200,
        body: {
          ...draft,
          baseVersion: null,
          mandateChanged: false,
          values: {
            city: 'Augsburg',
            documentsHandedOverOn: '2026-11-20',
            'sums.precautionaryCover': '12a',
          },
        },
      },
      [`POST /api/drafts/${draft.id}/saved`]: { status: 204 },
    });
    renderPage();
    await userEvent.click(await screen.findByRole('button', { name: 'Entwurf fortsetzen' }));
    expect(field('Ort')).toHaveValue('Augsburg');
    expect(screen.queryByDisplayValue('12a')).toBeNull();
    expect(screen.queryByDisplayValue('2026-11-20')).toBeNull();
    fillRequired();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(lastCreation(requests)).toBeDefined();
    });
    expect(lastCreation(requests).content).not.toHaveProperty('insuredSums');
    expect(lastCreation(requests).content).not.toHaveProperty('documentsHandedOverOn');
  });

  it('sendet ohne Einzugsermächtigung keine Bankverbindung', async () => {
    const requests = stubServer({ 'POST /api/mandates': CREATED });
    renderPage();
    fillRequired();
    await userEvent.click(screen.getByRole('radio', { name: 'Nein' }));

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(lastCreation(requests)).toBeDefined();
    });
    expect(lastCreation(requests).content.bankAccount).toBeNull();
    expect(lastCreation(requests).content.directDebit).toBe(false);
  });

  it('zeigt Feldfehler des Servers am Feld; Eingaben bleiben', async () => {
    stubServer({
      'POST /api/mandates': {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'bankAccount.iban', code: 'INVALID_CHECKSUM' }],
        },
      },
    });
    renderPage();
    fillRequired();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    const message = await screen.findByText(/Die Prüfziffer der IBAN stimmt nicht/);
    const iban = field('IBAN');
    expect(iban.getAttribute('aria-describedby')).toContain(message.id);
    expect(iban).toHaveAttribute('aria-invalid', 'true');
    expect(iban).toHaveValue('DE89 3704 0044 0532 0130 00');
    expect(field('Vorname')).toHaveValue('Erika');
    expect(field('Nachname')).toHaveValue('Mustermann');
    expect(screen.getByRole('alert')).toHaveTextContent('Es wurde nichts gespeichert.');
  });

  it('sendet Firma, Vor- und Nachname einzeln, leere als null (028 FR-022)', async () => {
    const requests = stubServer({ 'POST /api/mandates': CREATED });
    renderPage();
    fillRequired();
    fill('Firma', 'Huber GbR');
    fill('Vorname', ' ');

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(lastCreation(requests).content.policyholder).toMatchObject({
        company: 'Huber GbR',
        firstName: null,
        lastName: 'Mustermann',
      });
    });
  });

  it('zeigt ohne Firma und Nachnamen den Fehler an beiden Feldern (028)', async () => {
    stubServer({
      'POST /api/mandates': {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [
            { field: 'policyholder.company', code: 'REQUIRED' },
            { field: 'policyholder.lastName', code: 'REQUIRED' },
          ],
        },
      },
    });
    renderPage();
    fillRequired();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    expect(await screen.findAllByText('Bitte Firma oder Nachname angeben.')).toHaveLength(2);
    expect(field('Firma')).toHaveAttribute('aria-invalid', 'true');
    expect(field('Vorname')).toHaveAttribute('aria-invalid', 'false');
    expect(field('Nachname')).toHaveAttribute('aria-invalid', 'true');
  });

  it('sperrt die Schaltfläche während des Sendens', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(() => new Promise(() => undefined)),
    );
    renderPage();
    fillRequired();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    expect(screen.getByRole('button', { name: 'Mandat anlegen' })).toBeDisabled();
  });

  it('verwendet je geöffnetem Formular eine eigene creationRequestId', async () => {
    const requests = stubServer({
      'POST /api/mandates': { status: 429, body: { status: 429, code: 'USAGE_LIMIT_EXCEEDED' } },
    });
    const first = renderPage();
    fillRequired();
    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));
    await screen.findByText(/bereits 10 Mandate angelegt/);
    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));
    await waitFor(() => {
      expect(requests.filter((r) => r.call === 'POST /api/mandates')).toHaveLength(2);
    });
    const [a, b] = requests.filter((r) => r.call === 'POST /api/mandates');
    first.dispose();
    document.body.replaceChildren();

    renderPage();
    fillRequired();
    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));
    await waitFor(() => {
      expect(requests.filter((r) => r.call === 'POST /api/mandates')).toHaveLength(3);
    });

    const ids = requests
      .filter((r) => r.call === 'POST /api/mandates')
      .map((r) => (r.body as { creationRequestId: string }).creationRequestId);
    expect((a?.body as { creationRequestId: string }).creationRequestId).toBe(
      (b?.body as { creationRequestId: string }).creationRequestId,
    );
    expect(ids[2]).not.toBe(ids[0]);
    expect(ids[0]).toMatch(/^[0-9a-f-]{36}$/);
  });

  it('öffnet nach dem Speichern das neue Mandat', async () => {
    stubServer({ 'POST /api/mandates': CREATED });
    const router = renderPage();
    fillRequired();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/mandate/AAAAAAAAAAAAAAAAAAAAAA');
    });
  });

  it('bindet den Entwurf nach dem Anlegen an das neue Mandat (025 FR-003)', async () => {
    const requests = stubServer({
      'POST /api/mandates': CREATED,
      'GET /api/drafts': { status: 200, body: { drafts: [] } },
      'PUT /api/drafts': {
        status: 200,
        body: { id: 'DDDDDDDDDDDDDDDDDDDDDD', savedAt: '2026-12-23T13:05:00Z' },
      },
      'POST /api/drafts/DDDDDDDDDDDDDDDDDDDDDD/saved': { status: 204 },
    });
    const router = renderPage();
    await waitFor(() => {
      expect(requests.map((r) => r.call)).toContain('GET /api/drafts');
    });
    fillRequired();
    expect(await screen.findByText(/Entwurf gesichert um/, {}, { timeout: 4000 })).toBeVisible();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/mandate/AAAAAAAAAAAAAAAAAAAAAA');
    });
    expect(
      requests.find((r) => r.call === 'POST /api/drafts/DDDDDDDDDDDDDDDDDDDDDD/saved')?.body,
    ).toEqual({ mandateId: 'AAAAAAAAAAAAAAAAAAAAAA', objectId: null });
  });

  it('verweist bei abweichendem Inhalt auf das bereits gespeicherte Mandat', async () => {
    stubServer({
      'POST /api/mandates': {
        status: 409,
        body: { status: 409, code: 'ALREADY_CREATED', mandateId: 'BBBBBBBBBBBBBBBBBBBBBB' },
      },
    });
    renderPage();
    fillRequired();

    await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

    expect(
      await screen.findByRole('link', { name: 'Gespeichertes Mandat öffnen' }),
    ).toHaveAttribute('href', '/mandate/BBBBBBBBBBBBBBBBBBBBBB');
  });

  describe('IBAN (007 US1)', () => {
    it('gruppiert beim Tippen und meldet „gültig“', () => {
      renderPage();

      fill('IBAN', 'de89370400440532013000');

      expect(field('IBAN')).toHaveValue('DE89 3704 0044 0532 0130 00');
      expect(screen.getByText('IBAN gültig')).toBeVisible();
    });

    it('zeigt keinen Fehler während des Tippens, aber beim Verlassen mit Land und Längen', () => {
      renderPage();

      fill('IBAN', 'DE89 3704 0044 0532 0130 0');
      expect(screen.queryByText(/eingegeben sind/)).toBeNull();
      fireEvent.blur(field('IBAN'));

      const message = screen.getByText(
        'IBANs aus Deutschland haben 22 Zeichen, eingegeben sind 21.',
      );
      expect(field('IBAN').getAttribute('aria-describedby')).toContain(message.id);
      expect(field('IBAN')).toHaveValue('DE89 3704 0044 0532 0130 0');
    });

    it('macht keinen Korrekturvorschlag bei falscher Prüfziffer', () => {
      renderPage();

      fill('IBAN', 'DE89 3704 0044 0532 0130 01');
      fireEvent.blur(field('IBAN'));

      expect(screen.getByText(/Die Prüfziffer der IBAN stimmt nicht/)).toBeVisible();
      expect(
        screen.queryByText(/meinten Sie|Vorschlag/i, { ignore: 'button, script, style' }),
      ).toBeNull();
      expect(field('IBAN')).toHaveValue('DE89 3704 0044 0532 0130 01');
    });

    it('weist IBANs außerhalb des SEPA-Raums ab und sendet nichts', async () => {
      const requests = stubServer({ 'POST /api/mandates': CREATED });
      renderPage();
      fillRequired();
      fill('IBAN', 'BR18 0036 0305 0000 1000 9795 493C 1');

      await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

      expect(
        screen.getByText('Für eine Lastschrift sind nur IBANs aus dem SEPA-Raum zulässig.'),
      ).toBeVisible();
      expect(requests.filter((r) => r.call === 'POST /api/mandates')).toHaveLength(0);
    });

    it('lässt ausländische IBANs aus dem SEPA-Raum zu', () => {
      renderPage();

      fill('IBAN', 'AT61 1904 3002 3457 3201');
      fireEvent.blur(field('IBAN'));

      expect(screen.getByText('IBAN gültig')).toBeVisible();
    });
  });

  describe('Bank (007 US2)', () => {
    const DIRECTORY: StubAnswer = {
      status: 200,
      body: {
        validFrom: '2026-12-07',
        validUntil: '2027-03-07',
        banks: { '37040044': { name: 'Commerzbank Köln', place: 'Köln', bic: 'COBADEFFXXX' } },
      },
    };

    it('zeigt Bank, Ort und BIC zur deutschen IBAN, ohne die IBAN zu senden', async () => {
      const requests = stubServer({ 'GET /api/bank-directory': DIRECTORY });
      renderPage();

      fill('IBAN', 'DE89 3704 0044 0532 0130 00');

      expect(await screen.findByText(/Commerzbank Köln, Köln · COBADEFFXXX/)).toBeVisible();
      // The page also looks for an open draft of a new mandate (025 FR-003), without the IBAN.
      expect(requests.map((r) => r.call).filter((call) => call !== 'GET /api/drafts')).toEqual([
        'GET /api/bank-directory',
      ]);
      expect(JSON.stringify(requests)).not.toContain('37040044');
    });

    it('weist auf unbekannte Bankleitzahl hin', async () => {
      stubServer({ 'GET /api/bank-directory': DIRECTORY });
      renderPage();

      fill('IBAN', 'DE97 9900 0000 0123 4567 89');

      expect(
        await screen.findByText('Bank unbekannt, bitte IBAN mit dem Mitglied abgleichen'),
      ).toBeVisible();
    });

    it('speichert auch, wenn das Verzeichnis nicht geladen werden kann', async () => {
      const requests = stubServer({
        'GET /api/bank-directory': { status: 500, body: {} },
        'POST /api/mandates': CREATED,
      });
      renderPage();
      fillRequired();

      await userEvent.click(screen.getByRole('button', { name: 'Mandat anlegen' }));

      await waitFor(() => {
        expect(requests.filter((r) => r.call === 'POST /api/mandates')).toHaveLength(1);
      });
      expect(screen.queryByText(/Quelle: Deutsche Bundesbank/)).toBeNull();
    });
  });

  describe('Versicherungsbetrieb gewerblich (019 FR-003)', () => {
    it('bietet Ja/Nein mit Nein vorausgewählt und sendet die Angabe', async () => {
      const requests = stubServer({ 'POST /api/mandates': CREATED });
      renderPage();

      const choice = screen.getByLabelText('Versicherungsbetrieb ist gewerblich');
      expect(choice).toHaveValue('false');
      fillRequired();
      await userEvent.selectOptions(choice, 'true');
      await userEvent.click(screen.getByRole('button', { name: /Mandat anlegen|Speichern/ }));

      await waitFor(() => {
        expect(lastCreation(requests).content.commercialOperation).toBe(true);
      });
    });

    it('sendet ohne Auswahl „Nein“', async () => {
      const requests = stubServer({ 'POST /api/mandates': CREATED });
      renderPage();
      fillRequired();
      await userEvent.click(screen.getByRole('button', { name: /Mandat anlegen|Speichern/ }));

      await waitFor(() => {
        expect(lastCreation(requests).content.commercialOperation).toBe(false);
      });
    });
  });
});

describe('MandateForm eines gespeicherten Mandats: Versicherungssummen', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt die Summen 1 bis 4 nur an, mit 0,00 €; nur 5 bis 7 sind Eingabefelder (017 US2)', () => {
    stubServer({});
    renderStored();

    for (const sum of POSITION_SUM_FIELDS) {
      expect(screen.queryByRole('textbox', { name: new RegExp(SUM_LABELS[sum]) })).toBeNull();
      const shown = screen.getByRole('status', { name: sumLabel(sum) });
      expect(shown).toHaveTextContent('0,00 €');
      expect(shown.getAttribute('aria-describedby')).toBeTruthy();
    }
    expect(screen.getAllByText('aus Positionen berechnet')).toHaveLength(
      POSITION_SUM_FIELDS.length,
    );
    for (const sum of SINGLE_VALUE_FIELDS) {
      expect(screen.getByRole('textbox', { name: new RegExp(SUM_LABELS[sum]) })).toBeVisible();
    }
    // 033 FR-004: no note that the single values have no positions.
    expect(screen.queryByText(/keine Positionen/)).toBeNull();
    expect(
      screen.getByText(
        /Die Summen 1 bis 4 ergeben sich aus Betrag × Anzahl ihrer Positionen und werden auf der Mandatsseite über die Positionen geändert\./,
      ),
    ).toBeVisible();
  });

  it('weist bei „Ja“ für alle Bereiche außer 4 auf Nettowerte hin, sonst nicht (018 FR-004)', async () => {
    stubServer({});
    renderStored();
    const NOTICE =
      'Optierend: Alle Beträge außer Häuslichem Inventar netto (ohne Umsatzsteuer) eingeben, auch die Positionen auf der Mandatsseite. Häusliches Inventar immer brutto.';
    expect(screen.queryByText(NOTICE)).toBeNull();

    await userEvent.selectOptions(field('Optierend'), 'Ja');
    expect(screen.getByText(NOTICE)).toBeVisible();
    expect(screen.queryByText(/Die Einzelwerte 5 bis 7 ohne Umsatzsteuer/)).toBeNull();

    await userEvent.selectOptions(field('Optierend'), 'Nein');
    expect(screen.queryByText(NOTICE)).toBeNull();
    await userEvent.selectOptions(field('Optierend'), 'keine Angabe');
    expect(screen.queryByText(NOTICE)).toBeNull();
  });

  it('sendet Beträge im Format der API', async () => {
    stubServer({});
    const onSubmit = renderStored();
    fill('Vorsorgeversicherung', '1.234,5');

    await save();

    const input = onSubmit.mock.calls[0]?.[0];
    expect(input?.insuredSums.precautionaryCover).toBe('1234.50');
    for (const sum of POSITION_SUM_FIELDS) {
      expect(input?.insuredSums[sum]).toBe('0.00');
    }
  });

  it('weist mehrdeutige Beträge vor dem Senden ab', async () => {
    stubServer({});
    const onSubmit = renderStored();
    fill('Feuerwehrkosten', '1.23');

    await save();

    expect(await screen.findByText(/Der Betrag ist mehrdeutig/)).toBeVisible();
    expect(field('Feuerwehrkosten')).toHaveAttribute('aria-invalid', 'true');
    expect(onSubmit).not.toHaveBeenCalled();
  });

  describe('Prüfgrenzen (013)', () => {
    const LIMITS: StubAnswer = { status: 200, body: { clearanceMaxPercent: '15' } };

    /**
     * Fills the single values; the sums 1 to 4 are 0,00 € without positions.
     *
     * @param precaution Vorsorge
     * @param fire Feuerwehrkosten
     * @param clearance Aufräumungs- und Rettungskosten
     */
    function fillSums(precaution: string, fire: string, clearance: string): void {
      fill('Vorsorgeversicherung', precaution);
      fill('Feuerwehrkosten', fire);
      fill('Aufräumungs- und Rettungskosten', clearance);
    }

    it('zeigt Hinweise sofort bei der Eingabe; Speichern bleibt möglich (US1)', async () => {
      const requests = stubServer({
        'GET /api/organisation/sum-limits': LIMITS,
      });
      const onSubmit = renderStored();
      await waitFor(() => {
        expect(requests.map((r) => r.call)).toContain('GET /api/organisation/sum-limits');
      });

      // 0 + 300,000 + 0 + 10,000 = 310,000: precaution 96.8 %, clearance 3.2 %
      fillSums('300.000', '0', '10.000');

      expect(screen.getByText(/Über 20 %: Die Vorsorge beträgt 96,8 %/)).toBeVisible();
      expect(screen.getByText('In der Regel mindestens 5.000 €.')).toBeVisible();
      expect(
        screen.getByText(/zwischen 7,5 % und 15,0 % \(Höchstanteil\); aktuell 3,2 %/),
      ).toBeVisible();

      await save();
      expect(onSubmit).toHaveBeenCalledOnce();
    });

    it('setzt beim Verlassen des Feldes den Höchstbetrag mit Hinweis (US1 Szenario 4)', async () => {
      const requests = stubServer({
        'GET /api/organisation/sum-limits': LIMITS,
      });
      const onSubmit = renderStored();
      await waitFor(() => {
        expect(requests.map((r) => r.call)).toContain('GET /api/organisation/sum-limits');
      });
      fillSums('845.000', '5.000', '200.000');
      expect(screen.getByText(/Über dem Höchstbetrag von 150.000,00 € \(15,0 %\)/)).toBeVisible();

      fireEvent.blur(field('Aufräumungs- und Rettungskosten'));

      expect(field('Aufräumungs- und Rettungskosten')).toHaveValue('150.000,00');
      expect(
        screen.getByText(
          'Gedeckelt auf 15,0 % der Gesamtsumme: Höchstbetrag 150.000,00 € eingesetzt.',
        ),
      ).toBeVisible();

      // Lower other sums: the highest amount follows when a field is left.
      fill('Vorsorgeversicherung', '595.000');
      fireEvent.blur(field('Vorsorgeversicherung'));
      expect(field('Aufräumungs- und Rettungskosten')).toHaveValue('105.882,35');

      await save();
      expect(onSubmit.mock.calls[0]?.[0].insuredSums.clearanceAndSalvageCosts).toBe('105882.35');
    });

    it('deckelt vor dem Absenden, auch ohne Verlassen des Feldes', async () => {
      const requests = stubServer({
        'GET /api/organisation/sum-limits': LIMITS,
      });
      const onSubmit = renderStored();
      await waitFor(() => {
        expect(requests.map((r) => r.call)).toContain('GET /api/organisation/sum-limits');
      });
      fillSums('845.000', '5.000', '999.999');

      await save();

      expect(onSubmit.mock.calls[0]?.[0].insuredSums.clearanceAndSalvageCosts).toBe('150000.00');
    });

    it('rechnet ohne Positionen mit 0,00 € für die Summen 1 bis 4 (017 US2 Szenario 3)', async () => {
      const requests = stubServer({ 'GET /api/organisation/sum-limits': LIMITS });
      renderStored();
      await waitFor(() => {
        expect(requests.map((r) => r.call)).toContain('GET /api/organisation/sum-limits');
      });
      // only 5 and 6 count: 5,000 × 15 ÷ 85 = 882.35
      fillSums('0', '5.000', '1.000');
      fireEvent.blur(field('Aufräumungs- und Rettungskosten'));

      expect(field('Aufräumungs- und Rettungskosten')).toHaveValue('882,35');
      expect(
        screen.getByText('Gedeckelt auf 15,0 % der Gesamtsumme: Höchstbetrag 882,35 € eingesetzt.'),
      ).toBeVisible();
    });

    it('nennt einen nicht geladenen Höchstanteil und deckelt nicht', async () => {
      stubServer({ 'GET /api/organisation/sum-limits': { status: 500, body: { status: 500 } } });
      renderStored();

      expect(
        await screen.findByText(/Höchstanteil der Aufräumungskosten nicht geladen/),
      ).toBeVisible();
      fillSums('0', '5.000', '999.999');
      fireEvent.blur(field('Aufräumungs- und Rettungskosten'));
      expect(field('Aufräumungs- und Rettungskosten')).toHaveValue('999.999');
    });

    it('schlägt die Vorsorge vor und übernimmt sie nur ins Feld (US2)', async () => {
      stubServer({ 'GET /api/organisation/sum-limits': LIMITS });
      const onSubmit = renderStored();
      const button = screen.getByRole('button', { name: 'Vorsorge vorschlagen' });
      expect(button).toBeDisabled();

      // others 850,100 €: total 1,001,000 €, precaution 150,900 €
      fill('Feuerwehrkosten', '850.000');
      fill('Aufräumungs- und Rettungskosten', '100');
      await userEvent.click(screen.getByRole('button', { name: 'Vorsorge vorschlagen' }));

      expect(
        screen.getByText(/Vorschlag: 150.900,00 € \(Gesamtsumme 1.001.000,00 €\)/),
      ).toBeVisible();
      await userEvent.click(screen.getByRole('button', { name: 'Übernehmen' }));

      expect(field('Vorsorgeversicherung')).toHaveValue('150.900,00');
      expect(onSubmit).not.toHaveBeenCalled();
    });
  });
});
