/**
 * Tests of the edit page (tasks.md T078; US4; FR-026, FR-070; contracts/ui.md: Formulare).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer, type StubAnswer } from '../../test/session';
import { MandateEditPage } from './MandateEditPage';

/** ID of the edited mandate. */
const ID = 'AAAAAAAAAAAAAAAAAAAAAA';

/** Path of the mandate. */
const PATH = `/api/mandates/${ID}`;

/**
 * A stored mandate.
 *
 * @param extra fields to change
 * @returns the answer
 */
function mandate(extra: Record<string, unknown> = {}): StubAnswer {
  return {
    status: 200,
    body: {
      id: ID,
      mandateNumber: 10042,
      status: 'ACTIVE',
      termination: null,
      deletableUntil: null,
      objectionPossibleUntil: null,
      documentsHandoverEditable: false,
      version: 2,
      totalSumNew: '100.00',
      totalSumPrevious: '0.00',
      content: {
        policyholder: { firstName: 'Erika', lastName: 'Mustermann', contact: null },
        address: { street: 'Musterweg', houseNumber: '12a', postalCode: '80331', city: 'München' },
        directDebit: true,
        bankAccount: { accountHolder: 'Erika Mustermann', iban: 'DE89370400440532013000' },
        validFrom: '2026-01-01',
        memberSince: null,
        documentsHandedOverOn: '2026-11-20',
        publicNote: null,
        internalNote: null,
        vatDeductible: null,
        insuredSums: {
          harvestValue: '0.00',
          deadStock: '0.00',
          deadStockCommercial: '0.00',
          deadStockSingleItems: '0.00',
          livestock: '0.00',
          householdContents: '0.00',
          precautionaryCover: '100.00',
          fireBrigadeCosts: '0.00',
          clearanceAndSalvageCosts: '0.00',
        },
      },
      ...extra,
    },
  };
}

/**
 * Renders the edit page.
 *
 * @returns the router
 */
function renderEdit(): ReturnType<typeof createMemoryRouter> {
  const router = createMemoryRouter(
    [
      { path: '/mandate/:id/bearbeiten', element: <MandateEditPage /> },
      { path: '/mandate/:id', element: <h1>Ansicht</h1> },
    ],
    { initialEntries: [`/mandate/${ID}/bearbeiten`] },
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

describe('MandateEditPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('füllt das Formular mit dem gespeicherten Stand und sendet die Version', async () => {
    const requests = stubServer({
      [`GET ${PATH}`]: mandate(),
      [`PUT ${PATH}`]: mandate({ version: 3 }),
    });
    const router = renderEdit();
    await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });
    expect(field('Vorsorgeversicherung')).toHaveValue('100,00');
    expect(field('IBAN')).toHaveValue('DE89 3704 0044 0532 0130 00');
    expect(screen.queryByLabelText(/^Unterlagen ausgehändigt am/)).toBeNull();

    fireEvent.change(field('Ort'), { target: { value: 'Augsburg' } });
    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

    await waitFor(() => {
      expect(router.state.location.pathname).toBe(`/mandate/${ID}`);
    });
    const sent = requests.find((r) => r.call === `PUT ${PATH}`)?.body as {
      version: number;
      content: { address: { city: string }; documentsHandedOverOn: string };
    };
    expect(sent.version).toBe(2);
    expect(sent.content.address.city).toBe('Augsburg');
    expect(sent.content.documentsHandedOverOn).toBe('2026-11-20');
  });

  it('weist bei zwischenzeitlicher Änderung darauf hin und bietet Neuladen; nichts wird automatisch gespeichert', async () => {
    const requests = stubServer({
      [`GET ${PATH}`]: mandate(),
      [`PUT ${PATH}`]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } },
    });
    renderEdit();
    await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });
    fireEvent.change(field('Ort'), { target: { value: 'Augsburg' } });

    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

    expect(await screen.findByText(/inzwischen geändert/)).toBeVisible();
    expect(field('Ort')).toHaveValue('Augsburg');
    expect(requests.filter((r) => r.call === `PUT ${PATH}`)).toHaveLength(1);

    stubServer({ [`GET ${PATH}`]: mandate({ version: 3, totalSumNew: '200.00' }) });
    await userEvent.click(screen.getByRole('button', { name: 'Aktuellen Stand laden' }));

    await waitFor(() => {
      expect(field('Ort')).toHaveValue('München');
    });
    expect(screen.queryByText(/inzwischen geändert/)).toBeNull();
  });

  it('weist beim Wechsel auf „Nein“ darauf hin, dass die Bankverbindung entfernt wird', async () => {
    stubServer({ [`GET ${PATH}`]: mandate() });
    renderEdit();
    await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });
    expect(screen.queryByText(/Bankverbindung wird beim Speichern/)).toBeNull();

    await userEvent.click(screen.getByRole('radio', { name: 'Nein' }));

    expect(screen.getByText(/gespeicherte Bankverbindung wird beim Speichern/)).toBeVisible();
  });

  it('bietet für archivierte Mandate kein Formular', async () => {
    stubServer({ [`GET ${PATH}`]: mandate({ status: 'ARCHIVED' }) });

    renderEdit();

    expect(await screen.findByRole('alert')).toHaveTextContent(/archiviert/);
    expect(screen.queryByRole('button', { name: 'Änderungen speichern' })).toBeNull();
  });

  it('zeigt Feldfehler am Feld und behält die Eingaben', async () => {
    stubServer({
      [`GET ${PATH}`]: mandate({
        documentsHandoverEditable: true,
        content: {
          ...(mandate().body as { content: Record<string, unknown> }).content,
          documentsHandedOverOn: null,
        },
      }),
      [`PUT ${PATH}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'documentsHandedOverOn', code: 'NOT_CHANGEABLE' }],
        },
      },
    });
    renderEdit();
    await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });
    fireEvent.change(field('Unterlagen ausgehändigt am'), { target: { value: '2026-11-25' } });

    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

    expect(await screen.findByText(/nicht mehr geändert oder entfernt/)).toBeVisible();
    expect(field('Unterlagen ausgehändigt am')).toHaveValue('2026-11-25');
  });

  /**
   * A stored mandate with other sums.
   *
   * @param sums the sums to change
   * @returns the answer
   */
  function withSums(sums: Record<string, string>): StubAnswer {
    const content = (mandate().body as { content: { insuredSums: Record<string, string> } })
      .content;
    return mandate({ content: { ...content, insuredSums: { ...content.insuredSums, ...sums } } });
  }

  it('zeigt die Summen 1 bis 4 des Mandats nur an und sendet sie unverändert (017 US2 Szenario 2)', async () => {
    const requests = stubServer({
      [`GET ${PATH}`]: withSums({ deadStock: '2500.00', householdContents: '800.00' }),
      [`PUT ${PATH}`]: mandate({ version: 3 }),
    });
    renderEdit();
    await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });

    expect(screen.getByRole('status', { name: '2a) Totes Inventar' })).toHaveTextContent(
      '2.500,00 €',
    );
    expect(screen.getByRole('status', { name: '4. Häusliches Inventar' })).toHaveTextContent(
      '800,00 €',
    );
    expect(screen.queryByRole('textbox', { name: /Totes Inventar$/ })).toBeNull();
    fireEvent.change(field('Feuerwehrkosten'), { target: { value: '5.000' } });
    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

    await waitFor(() => {
      expect(requests.some((r) => r.call === `PUT ${PATH}`)).toBe(true);
    });
    const sent = requests.find((r) => r.call === `PUT ${PATH}`)?.body as {
      content: { insuredSums: Record<string, string> };
    };
    expect(sent.content.insuredSums.deadStock).toBe('2500.00');
    expect(sent.content.insuredSums.householdContents).toBe('800.00');
    expect(sent.content.insuredSums.fireBrigadeCosts).toBe('5000.00');
  });

  it('kürzt nach gelöschten Positionen die Aufräumungskosten beim Öffnen, gespeichert erst mit „Speichern“ (017 FR-007)', async () => {
    // Positions are removed in an open version, where the single values can be changed (020).
    const removed = withSums({
      precautionaryCover: '0.00',
      fireBrigadeCosts: '5000.00',
      clearanceAndSalvageCosts: '1000.00',
    });
    const requests = stubServer({
      [`GET ${PATH}`]: {
        ...removed,
        body: {
          ...(removed.body as object),
          openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z' },
        },
      },
      'GET /api/organisation/sum-limits': { status: 200, body: { clearanceMaxPercent: '15' } },
    });
    renderEdit();
    await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });

    expect(screen.getByRole('status', { name: '1. Erntewerte' })).toHaveTextContent('0,00 €');
    await waitFor(() => {
      expect(field('Aufräumungs- und Rettungskosten')).toHaveValue('882,35');
    });
    expect(
      screen.getByText('Gedeckelt auf 15,0 % der Gesamtsumme: Höchstbetrag 882,35 € eingesetzt.'),
    ).toBeVisible();
    expect(requests.some((r) => r.call === `PUT ${PATH}`)).toBe(false);
  });

  it('zeigt COMPUTED_FROM_POSITIONS an der Anzeige der Summe', async () => {
    stubServer({
      [`GET ${PATH}`]: mandate(),
      [`PUT ${PATH}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'insuredSums.deadStock', code: 'COMPUTED_FROM_POSITIONS' }],
        },
      },
    });
    renderEdit();
    await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });

    await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

    const message = await screen.findByText(
      'Diese Summe ergibt sich aus den Positionen. Bitte die Seite neu laden.',
    );
    const shown = screen.getByRole('status', { name: '2a) Totes Inventar' });
    expect(shown.getAttribute('aria-describedby')).toContain(message.id);
    expect(screen.getByRole('alert')).toHaveTextContent('Es wurde nichts gespeichert.');
  });

  describe('Entwurf (025)', () => {
    /** A draft of this mandate in the list. */
    const SUMMARY = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'MANDATE_EDIT',
      mandateId: ID,
      objectId: null,
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
    };

    /**
     * The draft with its values.
     *
     * @param mandateChanged whether the mandate was saved after the draft
     * @returns the answer
     */
    function draft(mandateChanged: boolean): StubAnswer {
      return {
        status: 200,
        body: {
          ...SUMMARY,
          baseVersion: 1,
          mandateChanged,
          values: { city: 'Augsburg', phone: '0911 1234' },
        },
      };
    }

    it('bietet einen Entwurf vor dem Formular an und setzt ihn fort', async () => {
      stubServer({
        [`GET ${PATH}`]: mandate(),
        'GET /api/drafts': { status: 200, body: { drafts: [SUMMARY] } },
        [`GET /api/drafts/${SUMMARY.id}`]: draft(false),
      });
      renderEdit();

      const proceed = await screen.findByRole('button', { name: 'Entwurf fortsetzen' });
      expect(screen.queryByRole('button', { name: 'Änderungen speichern' })).toBeNull();
      await userEvent.click(proceed);

      expect(field('Ort')).toHaveValue('Augsburg');
      expect(field('Telefon')).toHaveValue('0911 1234');
      expect(field('Straße')).toHaveValue('Musterweg');
      expect(screen.queryByText(/^Gespeichert:/)).toBeNull();
    });

    it('markiert nach Änderung des Mandats abweichende Felder mit dem gespeicherten Wert', async () => {
      stubServer({
        [`GET ${PATH}`]: mandate(),
        'GET /api/drafts': { status: 200, body: { drafts: [SUMMARY] } },
        [`GET /api/drafts/${SUMMARY.id}`]: draft(true),
      });
      renderEdit();

      expect(await screen.findByText(/Abweichende Felder sind markiert/)).toBeVisible();
      await userEvent.click(screen.getByRole('button', { name: 'Entwurf fortsetzen' }));

      expect(screen.getByText('Gespeichert: München')).toBeVisible();
      expect(screen.getByText('Gespeichert: leer')).toBeVisible();
      expect(field('Ort')).toHaveAccessibleDescription(/Gespeichert: München/);

      fireEvent.change(field('Ort'), { target: { value: 'Augsburg-Nord' } });
      expect(screen.queryByText('Gespeichert: München')).toBeNull();
    });

    it('verwirft den Entwurf und zeigt den gespeicherten Stand', async () => {
      const requests = stubServer({
        [`GET ${PATH}`]: mandate(),
        'GET /api/drafts': { status: 200, body: { drafts: [SUMMARY] } },
        [`GET /api/drafts/${SUMMARY.id}`]: draft(false),
        [`DELETE /api/drafts/${SUMMARY.id}`]: { status: 204 },
      });
      renderEdit();

      await userEvent.click(await screen.findByRole('button', { name: 'Entwurf verwerfen' }));

      expect(await screen.findByRole('button', { name: 'Änderungen speichern' })).toBeVisible();
      expect(field('Ort')).toHaveValue('München');
      expect(requests.map((r) => r.call)).toContain(`DELETE /api/drafts/${SUMMARY.id}`);
    });

    it('sichert Eingaben als Entwurf und meldet das Speichern', async () => {
      const requests = stubServer({
        [`GET ${PATH}`]: mandate(),
        'GET /api/drafts': { status: 200, body: { drafts: [] } },
        'PUT /api/drafts': {
          status: 200,
          body: { id: SUMMARY.id, savedAt: '2026-12-23T13:05:00Z' },
        },
        [`PUT ${PATH}`]: mandate({ version: 3 }),
        [`POST /api/drafts/${SUMMARY.id}/saved`]: { status: 204 },
      });
      const router = renderEdit();
      await screen.findByRole('heading', { name: 'Mandat 10042 bearbeiten' });
      await waitFor(() => {
        expect(requests.map((r) => r.call)).toContain('GET /api/drafts');
      });

      fireEvent.change(field('Ort'), { target: { value: 'Augsburg' } });
      expect(await screen.findByText(/Entwurf gesichert um/, {}, { timeout: 4000 })).toBeVisible();
      const saved = requests.find((r) => r.call === 'PUT /api/drafts')?.body as {
        form: string;
        mandateId: string;
        baseVersion: number;
        values: Record<string, unknown>;
      };
      expect(saved.form).toBe('MANDATE_EDIT');
      expect(saved.mandateId).toBe(ID);
      expect(saved.baseVersion).toBe(2);
      expect(saved.values.city).toBe('Augsburg');
      expect(saved.values['sums.precautionaryCover']).toBe('100,00');

      await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

      await waitFor(() => {
        expect(router.state.location.pathname).toBe(`/mandate/${ID}`);
      });
      expect(requests.map((r) => r.call)).toContain(`POST /api/drafts/${SUMMARY.id}/saved`);
    });

    it('setzt einen über die Adresse genannten Entwurf fort und entfernt den Parameter', async () => {
      stubServer({
        [`GET ${PATH}`]: mandate(),
        [`GET /api/drafts/${SUMMARY.id}`]: draft(false),
      });
      const router = createMemoryRouter(
        [{ path: '/mandate/:id/bearbeiten', element: <MandateEditPage /> }],
        { initialEntries: [`/mandate/${ID}/bearbeiten?entwurf=${SUMMARY.id}`] },
      );
      render(<RouterProvider router={router} />);

      expect(await screen.findByRole('button', { name: 'Entwurf fortsetzen' })).toBeVisible();
      expect(router.state.location.search).toBe('');
    });
  });

  it('sichert nichts, solange nicht geprüft werden konnte, ob ein Entwurf vorliegt (025)', async () => {
    const requests = stubServer({
      [`GET ${PATH}`]: mandate(),
      'GET /api/drafts': { status: 503, body: { status: 503, code: 'X' } },
    });
    renderEdit();

    expect(
      await screen.findByText(/Ob es einen Entwurf gibt, konnte nicht geprüft werden/),
    ).toBeVisible();
    fireEvent.change(field('Ort'), { target: { value: 'Augsburg' } });
    await new Promise((resolve) => setTimeout(resolve, 2500));
    expect(requests.map((r) => r.call)).not.toContain('PUT /api/drafts');

    stubServer({
      [`GET ${PATH}`]: mandate(),
      'GET /api/drafts': { status: 200, body: { drafts: [] } },
    });
    await userEvent.click(screen.getByRole('button', { name: 'Erneut prüfen' }));
    await waitFor(() => {
      expect(screen.queryByText(/Ob es einen Entwurf gibt/)).toBeNull();
    });
  });

  it('greift bei veralteter Entwurfsadresse auf die Liste zurück (025)', async () => {
    const summary = {
      id: 'DDDDDDDDDDDDDDDDDDDDDD',
      form: 'MANDATE_EDIT',
      mandateId: ID,
      objectId: null,
      state: 'OPEN',
      savedAt: '2026-12-23T13:05:00Z',
    };
    stubServer({
      [`GET ${PATH}`]: mandate(),
      'GET /api/drafts/ZZZZZZZZZZZZZZZZZZZZZZ': { status: 404, body: { code: 'NOT_FOUND' } },
      'GET /api/drafts': { status: 200, body: { drafts: [summary] } },
      [`GET /api/drafts/${summary.id}`]: {
        status: 200,
        body: { ...summary, baseVersion: 2, mandateChanged: false, values: { city: 'Augsburg' } },
      },
    });
    const router = createMemoryRouter(
      [{ path: '/mandate/:id/bearbeiten', element: <MandateEditPage /> }],
      { initialEntries: [`/mandate/${ID}/bearbeiten?entwurf=ZZZZZZZZZZZZZZZZZZZZZZ`] },
    );
    render(<RouterProvider router={router} />);

    expect(await screen.findByRole('button', { name: 'Entwurf fortsetzen' })).toBeVisible();
  });
});
