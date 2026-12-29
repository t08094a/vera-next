/**
 * Tests of the mandate view (tasks.md T072; FR-024, FR-028; contracts/ui.md).
 */
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { PageLockProvider } from '../../shared/ui/PageLock';
import { usableOutsideForm } from '../../test/besideForm';
import { setScreenWidth } from '../../test/screenWidth';
import { testChange } from '../../test/mandates';
import { holdAnswer, stubServer, type StubAnswer } from '../../test/session';
import { PositionSearchProvider } from '../search/PositionSearchContext';
import { MandateDetailPage } from './MandateDetailPage';

/** ID of the shown mandate. */
const ID = 'AAAAAAAAAAAAAAAAAAAAAA';

/**
 * A mandate answer.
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
      pastTerminations: [],
      policyholderChanges: [],
      revocationUndo: null,
      lettersAddable: true,
      deletableUntil: null,
      objectionPossibleUntil: null,
      documentsHandedOverOn: '2026-11-20',
      version: 3,
      totalSumNew: '3400.00',
      totalSumPrevious: '1200.00',
      content: {
        policyholder: {
          company: 'Huber GbR',
          firstName: 'Erika',
          lastName: 'Mustermann',
          contact: { phone: null, mobile: null, email: 'erika@example.org' },
        },
        address: { street: 'Musterweg', houseNumber: '12a', postalCode: '80331', city: 'München' },
        directDebit: true,
        bankAccount: { accountHolder: 'Erika Mustermann', iban: 'DE89370400440532013000' },
        validFrom: '2026-01-01',
        memberSince: null,
        publicNote: 'erste Zeile\nzweite Zeile',
        internalNote: null,
        vatDeductible: true,
        insuredSums: {
          harvestValue: '1000.50',
          deadStock: '2000.00',
          deadStockCommercial: '0.00',
          deadStockSingleItems: '0.10',
          livestock: '0.20',
          householdContents: '300.00',
          precautionaryCover: '0.00',
          fireBrigadeCosts: '0.00',
          clearanceAndSalvageCosts: '99.20',
        },
      },
      ...extra,
    },
  };
}

/** Heading of the mandate (033 FR-012). */
const TITLE = 'Mandat 10042 – Huber GbR, Erika Mustermann';

/** A termination that counts. */
const TERMINATED = {
  number: 1,
  kind: 'ORDINARY',
  endsOn: '2026-12-31',
  receivedOn: '2026-03-01',
  letter: null,
} as const;

/** The closed version 1. */
const CLOSED = {
  number: 1,
  validFrom: '2026-01-01',
  closedAt: '2026-11-29T09:00:00Z',
  kind: 'NEW',
} as const;

/**
 * The content of a mandate without direct debit authorisation.
 *
 * @returns the content
 */
function withoutDirectDebit(): Record<string, unknown> {
  const { content } = mandate().body as { content: Record<string, unknown> };
  return { ...content, directDebit: false, bankAccount: null };
}

/**
 * Renders the view of {@link ID}.
 *
 * @param view the element at its address
 */
function renderView(view = <MandateDetailPage />): void {
  const router = createMemoryRouter([{ path: '/mandate/:id', element: view }], {
    initialEntries: [`/mandate/${ID}`],
  });
  render(
    <PageLockProvider>
      <RouterProvider router={router} />
    </PageLockProvider>,
  );
}

describe('MandateDetailPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt alle erfassten Felder in deutschem Format', async () => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate() });

    renderView();

    expect(await screen.findByRole('heading', { name: TITLE })).toBeVisible();
    expect(screen.getByText('erika@example.org')).toBeVisible();
    expect(screen.getByText('DE89 3704 0044 0532 0130 00')).toBeVisible();
    expect(screen.getByText('1.000,50')).toBeVisible();
    expect(screen.getByText('3.400,00')).toBeVisible();
    expect(screen.getByText('1.200,00')).toBeVisible();
    expect(screen.getByText('20.11.2026')).toBeVisible();
    expect(screen.getByText(/erste Zeile/)).toBeVisible();
    expect(screen.getByText('aktiv')).toBeVisible();
    expect(screen.getByRole('link', { name: 'Bearbeiten' })).toHaveAttribute(
      'href',
      `/mandate/${ID}/bearbeiten`,
    );
  });

  it.each([
    [{ company: null, firstName: 'Erika', lastName: 'Mustermann' }, 'Erika Mustermann'],
    [{ company: 'Huber GbR', firstName: null, lastName: null }, 'Huber GbR'],
  ])(
    'nennt Nummer und Name in der Überschrift, nicht in Adresse und Fenstertitel (033 US3): %o',
    async (names, shown) => {
      const { content } = mandate().body as { content: Record<string, unknown> };
      stubServer({
        [`GET /api/mandates/${ID}`]: mandate({
          content: { ...content, policyholder: { ...names, contact: null } },
        }),
      });

      renderView();

      expect(
        await screen.findByRole('heading', { level: 1, name: `Mandat 10042 – ${shown}` }),
      ).toBeVisible();
      expect(document.title).not.toContain(shown);
      expect(window.location.href).not.toContain(encodeURI(shown));
    },
  );

  it('zeigt die Suche nach jeder Änderung der Seite nur einmal (046)', async () => {
    const mistakes = vi.spyOn(console, 'error').mockImplementation(() => undefined);
    stubServer({ [`GET /api/mandates/${ID}`]: mandate() });
    renderView(
      <PositionSearchProvider enabled>
        <MandateDetailPage />
      </PositionSearchProvider>,
    );
    await userEvent.click(await screen.findByRole('button', { name: 'Kündigen' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Abbrechen' }));

    expect(screen.getAllByLabelText(/Positionen .*suchen$/)).toHaveLength(1);
    expect(mistakes).not.toHaveBeenCalled();
    mistakes.mockRestore();
  });

  it('zeigt die Summen in der Gliederung 1 bis 7 mit Zwischensumme von Gruppe 2 (012)', async () => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate() });

    renderView();

    const sums = await screen.findByRole('region', { name: 'Versicherungssummen in Euro' });
    const labels = within(sums)
      .getAllByRole('term')
      .map((term) => term.textContent);
    expect(labels.slice(0, 10)).toEqual([
      '1. Erntewerte',
      '2. Totes Inventar (Zwischensumme 2a bis 2c)',
      '2a) Totes Inventar',
      '2b) Totes Inventar Gewerbebetrieb',
      '2c) Totes Inventar Einzelstücke',
      '3. Lebendes Inventar',
      '4. Häusliches Inventar',
      '5. Vorsorgeversicherung (Einzelwert)',
      '6. Feuerwehrkosten (Einzelwert)',
      '7. Aufräumungs- und Rettungskosten (Einzelwert)',
    ]);
    expect(within(sums).getByText('2.000,10')).toBeVisible();
  });

  it('kennzeichnet die Summen 1 bis 4 immer als „aus Positionen“, auch bei 0,00 € (017)', async () => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate() });

    renderView();

    const sums = await screen.findByRole('region', { name: 'Versicherungssummen in Euro' });
    expect(within(sums).getAllByText('(aus Positionen)')).toHaveLength(6);
  });

  describe('Wertansatz netto/brutto (018)', () => {
    /**
     * The shown value of a sum.
     *
     * @param sums the region of the sums
     * @param label the label of the sum
     * @returns the value
     */
    function valueOf(sums: HTMLElement, label: string): HTMLElement {
      const term = within(sums).getByText(label, { selector: 'dt' });
      const value = term.parentElement?.querySelector('dd');
      if (!(value instanceof HTMLElement)) {
        throw new Error(`no value for ${label}`);
      }
      return value;
    }

    /**
     * The mandate with another value of „optierend“.
     *
     * @param vatDeductible the value
     * @param extra other fields to change
     * @returns the answer
     */
    function withVat(
      vatDeductible: boolean | null,
      extra: Record<string, unknown> = {},
    ): StubAnswer {
      const content = (mandate().body as { content: Record<string, unknown> }).content;
      return mandate({ ...extra, content: { ...content, vatDeductible } });
    }

    it('zeigt bei optierend „netto“ an 1 bis 3 und 5 bis 7, „brutto“ an 4; Beschriftungen bleiben', async () => {
      stubServer({ [`GET /api/mandates/${ID}`]: withVat(true) });
      renderView();
      const sums = await screen.findByRole('region', { name: 'Versicherungssummen in Euro' });

      for (const label of [
        '1. Erntewerte',
        '2a) Totes Inventar',
        '3. Lebendes Inventar',
        '5. Vorsorgeversicherung (Einzelwert)',
        '7. Aufräumungs- und Rettungskosten (Einzelwert)',
      ]) {
        expect(valueOf(sums, label)).toContainElement(
          within(valueOf(sums, label)).getByText('netto'),
        );
      }
      expect(within(valueOf(sums, '4. Häusliches Inventar')).getByText('brutto')).toBeVisible();
    });

    it('zeigt bei nicht optierenden Mandaten keinen Zusatz', async () => {
      for (const vat of [false, null]) {
        stubServer({ [`GET /api/mandates/${ID}`]: withVat(vat) });
        const { unmount } = render(
          <RouterProvider
            router={createMemoryRouter([{ path: '/mandate/:id', element: <MandateDetailPage /> }], {
              initialEntries: [`/mandate/${ID}`],
            })}
          />,
        );
        const sums = await screen.findByRole('region', { name: 'Versicherungssummen in Euro' });
        expect(within(sums).queryByText(/^(netto|brutto)$/)).toBeNull();
        unmount();
        vi.unstubAllGlobals();
      }
    });

    it('kennzeichnet auch archivierte optierende Mandate', async () => {
      stubServer({ [`GET /api/mandates/${ID}`]: withVat(true, { status: 'ARCHIVED' }) });
      renderView();
      const sums = await screen.findByRole('region', { name: 'Versicherungssummen in Euro' });
      expect(within(valueOf(sums, '4. Häusliches Inventar')).getByText('brutto')).toBeVisible();
    });

    it('zeigt „Optierend“ und die Kennzeichnung auch nach Ablauf der Frist (FR-009)', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: withVat(true, {
          status: 'ARCHIVED',
          retentionReduced: true,
        }),
      });
      renderView();
      const sums = await screen.findByRole('region', { name: 'Versicherungssummen in Euro' });

      expect(within(valueOf(sums, '1. Erntewerte')).getByText('netto')).toBeVisible();
      expect(within(valueOf(sums, '4. Häusliches Inventar')).getByText('brutto')).toBeVisible();
      const tax = screen.getByRole('region', { name: 'Steuer' });
      expect(within(tax).getByText('Optierend')).toBeVisible();
      expect(within(tax).getByText('Ja')).toBeVisible();
      expect(within(tax).queryByText(/Bemerkung/)).toBeNull();
    });
  });

  it('weist auf eine gespeicherte IBAN hin, die die Länderregeln verletzt (007 R8)', async () => {
    const stored = mandate();
    const body = stored.body as { content: { bankAccount: { iban: string } } };
    body.content.bankAccount.iban = 'GB82WEST1234569876543';
    stubServer({ [`GET /api/mandates/${ID}`]: stored });

    renderView();

    expect(await screen.findByText(/IBAN entspricht nicht den Regeln/)).toBeVisible();
  });

  it('zeigt keinen Hinweis bei gültiger IBAN', async () => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate() });

    renderView();

    expect(await screen.findByText('DE89 3704 0044 0532 0130 00')).toBeVisible();
    expect(screen.queryByText(/IBAN entspricht nicht den Regeln/)).toBeNull();
  });

  it('zeigt die Bank aus der Antwort neben der IBAN (007 US2)', async () => {
    const stored = mandate();
    (stored.body as { bank: unknown }).bank = {
      name: 'Commerzbank Köln',
      place: 'Köln',
      bic: 'COBADEFFXXX',
    };
    stubServer({ [`GET /api/mandates/${ID}`]: stored });

    renderView();

    expect(await screen.findByText(/Commerzbank Köln, Köln · COBADEFFXXX/)).toBeVisible();
    expect(screen.getByText('Bank')).toBeVisible();
  });

  it('zeigt keine Bank ohne Angabe in der Antwort', async () => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate() });

    renderView();

    expect(await screen.findByText('DE89 3704 0044 0532 0130 00')).toBeVisible();
    expect(screen.queryByText(/Quelle: Deutsche Bundesbank/)).toBeNull();
  });

  it('zeigt „gekündigt zum …“ und bietet weiter Bearbeiten', async () => {
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({
        termination: TERMINATED,
      }),
    });

    renderView();

    expect(await screen.findByText('gekündigt zum 31.12.2026')).toBeVisible();
    expect(screen.getByRole('link', { name: 'Bearbeiten' })).toBeVisible();
  });

  it('bietet Kündigen und Ausschluss; nach Kündigung die Rücknahme mit Bestätigung', async () => {
    const terminated = mandate({
      termination: TERMINATED,
    });
    const requests = stubServer({
      [`GET /api/mandates/${ID}`]: terminated,
      [`POST /api/mandates/${ID}/termination/revocation`]: mandate({ version: 4 }),
    });

    renderView();

    expect(
      await screen.findByRole('button', { name: 'Ausschluss wegen Nichtzahlung' }),
    ).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Kündigen' })).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Kündigung zurücknehmen' }));
    fireEvent.change(screen.getByLabelText('Eingang der Rücknahme'), {
      target: { value: '2026-04-02' },
    });
    await userEvent.click(
      within(screen.getByRole('dialog')).getByRole('button', { name: 'Kündigung zurücknehmen' }),
    );

    expect(await screen.findByText('aktiv')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Kündigen' })).toBeVisible();
    expect(
      requests.find((r) => r.call === `POST /api/mandates/${ID}/termination/revocation`)?.body,
    ).toEqual({ version: 3, receivedOn: '2026-04-02' });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('zeigt die erfasste Rücknahme auch, wenn nur ihr Schreiben scheitert (030 FR-012)', async () => {
    const letter = `/api/mandates/${ID}/terminations/1/letters/revocation?version=4`;
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({ termination: TERMINATED }),
      [`POST /api/mandates/${ID}/termination/revocation`]: mandate({
        version: 4,
        pastTerminations: [{ ...TERMINATED, end: 'REVOKED', revokedOn: '2026-04-02' }],
      }),
      [`PUT ${letter}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'letter', code: 'PASSWORD' }],
        },
      },
    });
    renderView();
    await userEvent.click(await screen.findByRole('button', { name: 'Kündigung zurücknehmen' }));
    fireEvent.change(screen.getByLabelText('Eingang der Rücknahme'), {
      target: { value: '2026-04-02' },
    });
    await userEvent.upload(
      screen.getByLabelText('Rücknahmeschreiben (freiwillig)'),
      new File(['%PDF-1.7'], 'scan.pdf', { type: 'application/pdf' }),
    );
    expect(await screen.findByText('Gewählt: scan.pdf')).toBeVisible();
    await userEvent.click(
      within(screen.getByRole('dialog')).getByRole('button', { name: 'Kündigung zurücknehmen' }),
    );

    // Found by its text: the versions are not stubbed here and may show their own alert by then.
    expect(
      await screen.findByText(
        'Die Rücknahme ist erfasst. Nur das Schreiben fehlt noch: Das PDF ist mit einem Passwort geschützt. Bitte ohne Schutz speichern oder neu scannen. Es lässt sich nachreichen.',
      ),
    ).toHaveAttribute('role', 'alert');
    expect(screen.getByText('aktiv')).toBeVisible();
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getByText('02.04.2026')).toBeVisible();
  });

  it('kennzeichnet archivierte Mandate deutlich und bietet kein Bearbeiten', async () => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate({ status: 'ARCHIVED' }) });

    renderView();

    // Notes of the check limits (013) are notes too; the archived note is the first.
    expect((await screen.findAllByRole('note'))[0]).toHaveTextContent(
      /archiviert und kann nicht mehr/,
    );
    expect(screen.getByText('archiviert')).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Bearbeiten' })).toBeNull();
  });

  it('widerruft bei archivierten Mandaten die Einzugsermächtigung nach Bestätigung (027)', async () => {
    const content = (mandate().body as { content: Record<string, unknown> }).content;
    const requests = stubServer({
      [`GET /api/mandates/${ID}`]: mandate({ status: 'ARCHIVED' }),
      [`POST /api/mandates/${ID}/direct-debit/revocation`]: mandate({
        status: 'ARCHIVED',
        version: 4,
        content: { ...content, directDebit: false, bankAccount: null },
      }),
    });

    renderView();

    expect((await screen.findAllByRole('note'))[0]).toHaveTextContent(
      'Nur die Einzugsermächtigung lässt sich noch widerrufen.',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Einzugsermächtigung widerrufen' }));
    const dialog = screen.getByRole('alertdialog');
    expect(dialog).toHaveTextContent(/Barzahler/);
    expect(requests.some((r) => r.call.startsWith('POST'))).toBe(false);
    await userEvent.click(
      within(dialog).getByRole('button', { name: 'Einzugsermächtigung widerrufen' }),
    );

    await waitFor(() => {
      expect(screen.queryByRole('button', { name: 'Einzugsermächtigung widerrufen' })).toBeNull();
    });
    expect(requests.find((r) => r.call.startsWith('POST'))?.body).toEqual({
      version: 3,
      confirmed: true,
    });
    expect(screen.getAllByRole('note')[0]).not.toHaveTextContent('Nur die Einzugsermächtigung');
  });

  it.each([
    ['aktiv', { status: 'ACTIVE' }],
    ['nach Ablauf der Frist', { status: 'ARCHIVED', retentionReduced: true }],
  ])('bietet den Widerruf der Einzugsermächtigung nicht an: %s (027)', async (_, change) => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate(change) });

    renderView();

    expect(await screen.findByRole('heading', { name: TITLE })).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Einzugsermächtigung widerrufen' })).toBeNull();
  });

  it.each([
    ['aktiv', { status: 'ACTIVE' }, undefined],
    ['gekündigt', { status: 'ACTIVE', termination: TERMINATED }, undefined],
    [
      'archiviert',
      { status: 'ARCHIVED' },
      'Nur die Einzugsermächtigung lässt sich noch widerrufen und das Datum der Aushändigung berichtigen.',
    ],
    [
      'archiviert ohne Einzugsermächtigung',
      { status: 'ARCHIVED', content: withoutDirectDebit() },
      'Nur das Datum der Aushändigung lässt sich noch berichtigen.',
    ],
  ])('berichtigt das Datum der Aushändigung: %s (039)', async (_, change, note) => {
    const closed = { ...change, lastVersion: CLOSED };
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate(closed),
      [`GET /api/mandates/${ID}/handover/correction?versionNumber=1`]: {
        status: 200,
        body: {
          earliest: '2026-11-09',
          latest: '2026-11-29',
          today: '2026-11-29',
          objectionPeriodDays: 20,
        },
      },
      [`POST /api/mandates/${ID}/handover/correction`]: mandate({
        ...closed,
        version: 4,
        documentsHandedOverOn: '2026-11-21',
      }),
    });
    renderView();
    await userEvent.click(await screen.findByRole('button', { name: 'Aushändigung berichtigen' }));
    if (note !== undefined) {
      expect(screen.getAllByRole('note', { hidden: true })[0]).toHaveTextContent(note);
    }

    fireEvent.change(await screen.findByLabelText('Unterlagen ausgehändigt am'), {
      target: { value: '2026-11-21' },
    });
    fireEvent.change(screen.getByLabelText('Begründung'), { target: { value: 'Tippfehler' } });
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
    await userEvent.click(screen.getByRole('button', { name: 'Datum berichtigen' }));

    expect(await screen.findByText('21.11.2026')).toBeVisible();
    expect(screen.queryByText('20.11.2026')).toBeNull();
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it.each([
    ['laufendes', {}, true],
    ['archiviertes', { status: 'ARCHIVED' }, false],
  ])('erinnert nur ein %s Mandat an die Überprüfung der Summen (040)', async (_, change, due) => {
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({ ...change, lastVersion: CLOSED }),
      [`GET /api/mandates/${ID}/review`]: {
        status: 200,
        body: {
          due: true,
          lastReviewedOn: '2023-12-01',
          deferredOn: null,
          openVersion: null,
          reasons: { overdueAfterYears: 3, harvestValue: null },
          yearsAfterReview: 1,
        },
      },
    });
    renderView();

    if (due) {
      expect(
        await screen.findByRole('region', { name: 'Versicherungssummen überprüfen' }),
      ).toBeVisible();
    } else {
      expect(await screen.findByRole('heading', { level: 1, name: /Mandat 10042/ })).toBeVisible();
      expect(screen.queryByRole('region', { name: 'Versicherungssummen überprüfen' })).toBeNull();
    }
  });

  it('ändert beim Abbrechen der Berichtigung nichts (039)', async () => {
    const requests = stubServer({
      [`GET /api/mandates/${ID}`]: mandate({ lastVersion: CLOSED }),
      [`GET /api/mandates/${ID}/handover/correction?versionNumber=1`]: { status: 409, body: {} },
    });
    renderView();
    await userEvent.click(await screen.findByRole('button', { name: 'Aushändigung berichtigen' }));

    await userEvent.click(await screen.findByRole('button', { name: 'Schließen' }));

    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getByText('20.11.2026')).toBeVisible();
    expect(requests.some((r) => r.call.startsWith('POST'))).toBe(false);
  });

  it.each([
    ['ohne Datum, etwa übernommen', { lastVersion: CLOSED, documentsHandedOverOn: null }],
    ['Version 1 offen', {}],
    ['nach Ablauf der Frist', { lastVersion: CLOSED, status: 'ARCHIVED', retentionReduced: true }],
  ])('bietet keine Berichtigung der Aushändigung an: %s (039)', async (_, change) => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate(change) });

    renderView();

    expect(await screen.findByRole('heading', { name: TITLE })).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Aushändigung berichtigen' })).toBeNull();
    expect(screen.queryByText(/Datum der Aushändigung lässt sich/)).toBeNull();
  });

  it.each([
    ['mit Version 1', { lastVersion: CLOSED }, 'Versicherungsnehmer wechseln'],
    [
      'mit offenem Wechsel',
      { lastVersion: CLOSED, policyholderChanges: [testChange({ closed: false })] },
      'Wechsel ändern',
    ],
  ])('führt zum Wechsel des Versicherungsnehmers: %s (042)', async (_, change, name) => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate(change) });

    renderView();

    expect(await screen.findByRole('link', { name })).toHaveAttribute(
      'href',
      `/mandate/${ID}/wechsel`,
    );
  });

  it.each([
    ['Version 1 offen', {}],
    ['archiviert', { lastVersion: CLOSED, status: 'ARCHIVED' }],
    [
      'durch den Erwerber gekündigt',
      { lastVersion: CLOSED, termination: { ...TERMINATED, kind: 'ACQUIRER_YEAR_END' } },
    ],
  ])('bietet keinen Wechsel an: %s (042)', async (_, change) => {
    stubServer({ [`GET /api/mandates/${ID}`]: mandate(change) });

    renderView();

    expect(await screen.findByRole('heading', { name: TITLE })).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Versicherungsnehmer wechseln' })).toBeNull();
  });

  it.each([
    ['laufend', {}],
    ['archiviert', { lastVersion: CLOSED, status: 'ARCHIVED' }],
  ])(
    'führt zur Übergabe, ohne das Mandat in die Adresse zu schreiben: %s (049)',
    async (_, change) => {
      stubServer({ [`GET /api/mandates/${ID}`]: mandate(change) });
      const router = createMemoryRouter(
        [
          { path: '/mandate/:id', element: <MandateDetailPage /> },
          { path: '/mandate/uebergaben/neu', element: <h1>Formular</h1> },
        ],
        { initialEntries: [`/mandate/${ID}`] },
      );
      render(
        <PageLockProvider>
          <RouterProvider router={router} />
        </PageLockProvider>,
      );

      await userEvent.click(await screen.findByRole('link', { name: 'Mandat übergeben' }));

      expect(router.state.location).toMatchObject({
        pathname: '/mandate/uebergaben/neu',
        search: '',
        hash: '',
        state: { mandateId: ID },
      });
    },
  );

  it('bietet nach einer Kündigung des Erwerbers keinen Ausschluss an (042 FR-016)', async () => {
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({
        lastVersion: CLOSED,
        termination: { ...TERMINATED, kind: 'ACQUIRER_YEAR_END' },
        policyholderChanges: [testChange()],
      }),
    });

    renderView();

    expect(await screen.findByRole('button', { name: 'Kündigung zurücknehmen' })).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Ausschluss wegen Nichtzahlung' })).toBeNull();
  });

  it('nennt nach Ablauf der Frist gelöschte Angaben und zeigt diese Felder nicht', async () => {
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({
        status: 'ARCHIVED',
        retentionReduced: true,
        documentsHandedOverOn: null,
        termination: { number: 1, kind: 'ORDINARY', endsOn: '2020-12-31', receivedOn: null },
        content: {
          ...(mandate().body as { content: Record<string, unknown> }).content,
          policyholder: { firstName: 'Erika', lastName: 'Mustermann', contact: null },
          memberSince: null,
          publicNote: null,
          internalNote: null,
          vatDeductible: null,
        },
      }),
    });

    renderView();

    expect(
      await screen.findByText(
        /Kontaktdaten, Bemerkungen, ‚Mitglied seit‘ und die Aushändigung der Unterlagen wurden nach Ablauf der Aufbewahrungsfrist gelöscht\./,
      ),
    ).toBeVisible();
    expect(
      within(screen.getByRole('region', { name: 'Versicherungsnehmer' })).getByText(
        'Erika Mustermann',
      ),
    ).toBeVisible();
    expect(screen.getByText('Gültig ab')).toBeVisible();
    for (const label of [
      'Telefon',
      'Mobiltelefon',
      'E-Mail',
      'Mitglied seit',
      'Unterlagen ausgehändigt am',
      'Bemerkung (öffentlich)',
      'Bemerkung (intern)',
    ]) {
      expect(screen.queryByText(label)).toBeNull();
    }
  });

  it('zeigt ohne Löschung alle Felder ohne Hinweis', async () => {
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({ status: 'ARCHIVED', retentionReduced: false }),
    });

    renderView();

    expect(await screen.findByText('Telefon')).toBeVisible();
    expect(screen.queryByText(/nach Ablauf der Aufbewahrungsfrist gelöscht/)).toBeNull();
  });

  it('zeigt „ausgeschlossen zum …“', async () => {
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({
        status: 'ARCHIVED',
        termination: { number: 1, kind: 'NON_PAYMENT', endsOn: '2026-03-15', receivedOn: null },
      }),
    });

    renderView();

    expect(await screen.findByText('ausgeschlossen zum 15.03.2026')).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Bearbeiten' })).toBeNull();
  });

  it('zeigt fremde und unbekannte Mandate gleich als nicht vorhanden', async () => {
    stubServer({
      [`GET /api/mandates/${ID}`]: { status: 404, body: { status: 404, code: 'NOT_FOUND' } },
    });

    renderView();

    expect(await screen.findByRole('alert')).toHaveTextContent(/gibt es nicht/);
    expect(screen.getByRole('link', { name: 'Zur Mandatsliste' })).toBeVisible();
  });

  it('meldet gesperrte Mandate während einer Wiederherstellung', async () => {
    stubServer({
      [`GET /api/mandates/${ID}`]: {
        status: 503,
        body: { status: 503, code: 'RESTORE_IN_PROGRESS' },
      },
    });

    renderView();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Mandate sind wegen Wartungsarbeiten vorübergehend nicht verfügbar. Bitte versuchen Sie es später erneut.',
    );
  });

  describe('Prüfgrenzen (013 FR-007)', () => {
    /**
     * A mandate with the given single values and 850,000 € in the other sums.
     *
     * @param status the status
     * @param precaution Vorsorge
     * @param fire Feuerwehrkosten
     * @param clearance Aufräumungs- und Rettungskosten
     * @returns the answer
     */
    function withSingleValues(
      status: string,
      precaution: string,
      fire: string,
      clearance: string,
    ): StubAnswer {
      const answer = mandate({ status });
      const body = answer.body as { content: { insuredSums: Record<string, string> } };
      body.content.insuredSums = {
        harvestValue: '850000.00',
        deadStock: '0.00',
        deadStockCommercial: '0.00',
        deadStockSingleItems: '0.00',
        livestock: '0.00',
        householdContents: '0.00',
        precautionaryCover: precaution,
        fireBrigadeCosts: fire,
        clearanceAndSalvageCosts: clearance,
      };
      return answer;
    }

    it('zeigt die Hinweise bei den Einzelwerten', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: withSingleValues('ACTIVE', '300000.00', '0.00', '10000.00'),
        'GET /api/organisation/sum-limits': { status: 200, body: { clearanceMaxPercent: '15' } },
      });

      renderView();

      expect(await screen.findByText(/Über 20 %: Die Vorsorge beträgt 25,9 %/)).toBeVisible();
      expect(screen.getByText(/In der Regel mindestens 5.000 €/)).toBeVisible();
      expect(
        await screen.findByText(/zwischen 7,5 % und 15,0 % \(Höchstanteil\); aktuell 0,9 %/),
      ).toBeVisible();
    });

    it('nennt Aufräumungskosten über dem Höchstbetrag, auch bei archivierten Mandaten', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: withSingleValues('ARCHIVED', '0.00', '5000.00', '200000.00'),
        'GET /api/organisation/sum-limits': { status: 200, body: { clearanceMaxPercent: '15' } },
      });

      renderView();

      expect(
        await screen.findByText(
          /Über dem Höchstbetrag von 150.882,35 € \(15,0 %\); beim nächsten Bearbeiten/,
        ),
      ).toBeVisible();
    });

    it('zeigt keine Hinweise innerhalb der Grenzen', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: withSingleValues(
          'ACTIVE',
          '150000.00',
          '10000.00',
          '90000.00',
        ),
        'GET /api/organisation/sum-limits': { status: 200, body: { clearanceMaxPercent: '15' } },
      });

      renderView();

      expect(await screen.findByRole('heading', { name: TITLE })).toBeVisible();
      expect(document.querySelector('.limit-hint')).toBeNull();
    });
  });

  describe('Erntewerte (014 FR-007, FR-008)', () => {
    /**
     * A harvest value position.
     *
     * @param id the ID
     * @param cropType the crop type
     * @param value the value
     * @returns the position
     */
    function harvestPosition(id: string, cropType: string, value: string): unknown {
      return {
        id: id.repeat(22),
        kind: 'HARVEST',
        insuredSum: 'harvestValue',
        title: cropType,
        amount: value,
        quantity: '1',
        value,
        sortOrder: null,
        description: null,
        internalNote: null,
        publicNote: null,
        hasPhoto: false,
        vehicle: null,
        machine: null,
        measure: null,
        harvest: {
          cropType,
          area: null,
          yieldPerHectare: null,
          yieldUnit: null,
          quantity: null,
          price: null,
          unroundedAmount: null,
        },
      };
    }

    /**
     * A mandate with sum 1 = 100,000 € made of Vorräte and Aufräumarbeiten.
     *
     * @param clearance the clearance work
     * @returns the answer
     */
    function withHarvest(clearance: string): StubAnswer {
      const answer = mandate({ status: 'ACTIVE' });
      const body = answer.body as {
        content: { insuredSums: Record<string, string> };
        positions: unknown[];
      };
      body.content.insuredSums.harvestValue = '100000.00';
      body.positions = [
        harvestPosition('a', 'OLD_HARVEST_STOCKS', (100000 - Number(clearance)).toFixed(2)),
        harvestPosition('b', 'CLEARANCE_WORK', clearance),
      ];
      return answer;
    }

    /**
     * The answer of the check limits.
     *
     * @param low the lower bound
     * @param high the upper bound
     * @returns the answer
     */
    function limits(low: string, high: string): StubAnswer {
      return {
        status: 200,
        body: {
          clearanceMaxPercent: '15',
          harvestClearanceMinPercent: low,
          harvestClearanceMaxPercent: high,
        },
      };
    }

    it('weist bei 5 % auf die Spanne hin und zeigt die darunter-Zeilen', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: withHarvest('5000.00'),
        'GET /api/organisation/sum-limits': limits('7.5', '30'),
      });

      renderView();

      expect(
        await screen.findByText(
          /Aufräumarbeiten in der Regel zwischen 7,5 % und 30 %; aktuell 5,0 % der Erntewerte\./,
        ),
      ).toBeVisible();
      expect(screen.getByText('darunter Vorräte aus alter Ernte: 95.000,00 €')).toBeVisible();
      expect(screen.getByText('darunter Aufräumarbeiten: 5.000,00 €')).toBeVisible();
    });

    it('nimmt die eingestellte Spanne', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: withHarvest('35000.00'),
        'GET /api/organisation/sum-limits': limits('10', '25'),
      });

      renderView();

      expect(await screen.findByText(/zwischen 10 % und 25 %; aktuell 35,0 %/)).toBeVisible();
    });

    it('gibt bei 10 % keinen Hinweis', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: withHarvest('10000.00'),
        'GET /api/organisation/sum-limits': limits('7.5', '30'),
      });

      renderView();

      expect(await screen.findByText('darunter Aufräumarbeiten: 10.000,00 €')).toBeVisible();
      expect(screen.queryByText(/Aufräumarbeiten in der Regel/)).toBeNull();
    });
  });

  describe('Abschreibung der Einzelstücke (019 US2)', () => {
    /** A plan with one row from 2022. */
    const DEPRECIATION = {
      today: {
        date: '2026-11-29',
        deadStockSingleItems: '126000.00',
        precautionaryCover: '16000.00',
      },
      plans: [
        {
          positionId: 'i'.repeat(22),
          firstDepreciationOn: '2022-01-01',
          rules: {
            valueLimit: '50000.00',
            outsideSharePercent: '50',
            depreciationPercent: '10',
            floor: '50000.00',
          },
          rows: [
            {
              from: '2022-01-01',
              amount: '14000.00',
              capped: false,
              insuredSum: '126000.00',
              precautionaryTotal: '14000.00',
            },
          ],
        },
      ],
    };

    /**
     * The value of a sum.
     *
     * @param label the label of the sum
     * @returns the value
     */
    async function valueOf(label: string): Promise<HTMLElement> {
      const sums = await screen.findByRole('region', { name: 'Versicherungssummen in Euro' });
      const value = within(sums)
        .getByText(label, { selector: 'dt' })
        .parentElement?.querySelector('dd');
      if (!(value instanceof HTMLElement)) {
        throw new Error(`no value for ${label}`);
      }
      return value;
    }

    it('zeigt „heute“ an 2c und 5 und den Abschnitt mit dem Plan', async () => {
      stubServer({ [`GET /api/mandates/${ID}`]: mandate({ depreciation: DEPRECIATION }) });
      renderView();

      expect(await valueOf('2c) Totes Inventar Einzelstücke')).toHaveTextContent(
        'heute: 126.000,00 €',
      );
      expect(await valueOf('5. Vorsorgeversicherung (Einzelwert)')).toHaveTextContent(
        'heute: 16.000,00 €',
      );
      expect(screen.getByRole('region', { name: 'Abschreibung der Einzelstücke' })).toBeVisible();
    });

    it('zeigt ohne Plan weder „heute“ noch den Abschnitt', async () => {
      stubServer({ [`GET /api/mandates/${ID}`]: mandate() });
      renderView();

      expect(await valueOf('5. Vorsorgeversicherung (Einzelwert)')).not.toHaveTextContent('heute');
      expect(screen.queryByRole('region', { name: 'Abschreibung der Einzelstücke' })).toBeNull();
    });

    it('zeigt den Plan auch bei archivierten Mandaten', async () => {
      stubServer({
        [`GET /api/mandates/${ID}`]: mandate({ status: 'ARCHIVED', depreciation: DEPRECIATION }),
      });
      renderView();

      expect(
        await screen.findByRole('region', { name: 'Abschreibung der Einzelstücke' }),
      ).toBeVisible();
    });
  });

  it('lässt „Kündigen“ offen, wenn eine Änderung der Version fertig wird (#130)', async () => {
    const reset = `POST /api/mandates/${ID}/versions/open/reset`;
    const preview = {
      positions: [{ id: 'p-1', change: 'REMOVED', title: 'Pflug', fields: [] }],
      groups: [],
      buildings: [],
      values: [],
      totals: { before: '100.00', after: '50.00' },
    };
    const openVersion = { number: 2, startedAt: '2026-11-29T09:00:00Z', preview };
    stubServer({
      [`GET /api/mandates/${ID}`]: mandate({ openVersion }),
      [reset]: mandate({ openVersion, version: 4, totalSumNew: '9900.00' }),
    });
    const release = holdAnswer(reset);
    renderView();
    await userEvent.click(await screen.findByRole('button', { name: 'Pflug zurücksetzen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Kündigen' }));
    expect(screen.getByRole('dialog')).toBeVisible();

    release();

    expect(await screen.findByText('9.900,00')).toBeVisible();
    expect(screen.getByRole('dialog')).toBeVisible();
  });

  describe('Formular neben dem Mandat (031 FR-020)', () => {
    /** Changes of a version. */
    const SUMMARY = {
      positions: [{ id: 'p-1', change: 'ADDED', title: 'Pflug', fields: [] }],
      groups: [],
      buildings: [],
      values: [],
      totals: { before: '0.00', after: '50.00' },
    };

    /** A mandate with everything that can be triggered on its page. */
    const FULL = mandate({
      termination: { ...TERMINATED, letter: null },
      deletableUntil: '2026-12-31',
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: SUMMARY },
      positions: [
        {
          id: 'PPPPPPPPPPPPPPPPPPPPPP',
          kind: 'GENERAL',
          insuredSum: 'livestock',
          title: 'Stute',
          amount: '10.00',
          quantity: '1',
          value: '10.00',
          hasPhoto: true,
        },
      ],
    });

    /** Shows the mandate with its versions and opens the form for a position. */
    async function openForm(): Promise<void> {
      const path = `/api/mandates/${ID}`;
      const version = {
        number: 1,
        kind: 'FIRST',
        validFrom: '2026-01-01',
        closedAt: '2026-01-02T10:00:00Z',
        totalSumNew: '50.00',
        summary: SUMMARY,
      };
      const event = { versionNumber: 1, closedAt: '2026-01-02T10:00:00Z', change: 'ADDED' };
      stubServer({
        [`GET ${path}`]: FULL,
        [`GET ${path}/versions`]: { status: 200, body: { items: [version] } },
        [`GET ${path}/history`]: {
          status: 200,
          body: { items: [{ kind: 'POSITION', id: 'p-1', name: 'Pflug', events: [event] }] },
        },
      });
      renderView();
      await screen.findByRole('link', { name: 'Version 1 ansehen' });
      await userEvent.click(screen.getByRole('button', { name: 'Position hinzufügen' }));
    }

    it('sperrt alles im Mandat, nur der Lesebereich ist erreichbar', async () => {
      await openForm();

      const area = screen.getByRole('region', { name: TITLE });
      expect(area.tabIndex).toBe(0);
      expect(area).toContainElement(screen.getByRole('dialog'));
      const table = screen.getByRole('region', { name: 'Tabelle der Historie' });
      expect(usableOutsideForm()).toEqual([area.textContent, table.getAttribute('aria-label')]);
      expect(screen.getByRole('button', { name: 'Foto ansehen: Stute' })).toBeDisabled();
      expect(screen.getByText('erika@example.org')).toBeVisible();
    });

    it('lässt nichts hinter einem Formular erreichen, das die ganze Fläche füllt', async () => {
      await openForm();
      act(() => {
        setScreenWidth(40);
      });

      expect(usableOutsideForm()).toEqual([]);
      expect(screen.queryByRole('region', { name: TITLE })).toBeNull();
    });

    it('gibt nach „Abbrechen“ alles wieder frei', async () => {
      await openForm();
      await userEvent.click(
        within(screen.getByRole('dialog')).getByRole('button', { name: 'Abbrechen' }),
      );

      expect(screen.getByRole('button', { name: 'Position hinzufügen' })).toHaveFocus();
      expect(document.querySelector(':disabled, [aria-disabled]')).toBeNull();
      expect(screen.queryByRole('region', { name: TITLE })).toBeNull();
      expect(screen.getByRole('button', { name: 'Foto ansehen: Stute' })).toBeEnabled();
    });
  });

  describe('eigener Dialog nach dem Schritt (#130)', () => {
    /** Path of the termination. */
    const TERMINATION = `/api/mandates/${ID}/termination`;

    it.each([
      {
        open: 'Kündigen',
        date: 'Eingang der Kündigung',
        steps: ['Kündigung erfassen'],
        after: {
          termination: TERMINATED,
        },
        shown: /gekündigt zum 31\.12\.2026/,
      },
      {
        open: 'Ausschluss wegen Nichtzahlung',
        date: 'wirksam zum (laut Bescheid)',
        steps: ['Weiter', 'Endgültig ausschließen'],
        after: { status: 'ARCHIVED' },
        shown: /Dieses Mandat ist archiviert/,
      },
    ])('schließt „$open“ nach Erfolg', async ({ open, date, steps, after, shown }) => {
      stubServer({
        [`GET /api/mandates/${ID}`]: mandate(),
        [`POST ${TERMINATION}/preview`]: {
          status: 200,
          body: { endsOn: '2026-12-31', archivesImmediately: false },
        },
        [`POST ${TERMINATION}`]: mandate({ version: 4, ...after }),
      });
      renderView();
      await userEvent.click(await screen.findByRole('button', { name: open }));
      fireEvent.change(screen.getByLabelText(date), { target: { value: '2026-03-01' } });
      for (const step of steps) {
        const button = await screen.findByRole('button', { name: step });
        await waitFor(() => {
          expect(button).toBeEnabled();
        });
        await userEvent.click(button);
      }

      expect(await screen.findByText(shown)).toBeVisible();
      expect(screen.queryByRole('dialog')).toBeNull();
      expect(screen.queryByRole('alertdialog')).toBeNull();
    });

    it.each([
      {
        open: 'Einzugsermächtigung widerrufen',
        confirm: 'Einzugsermächtigung widerrufen',
        call: `POST /api/mandates/${ID}/direct-debit/revocation`,
        code: 'NO_DIRECT_DEBIT',
        problem: 'Für dieses Mandat gibt es keine Einzugsermächtigung mehr.',
        before: { status: 'ARCHIVED' },
      },
      {
        open: 'Als Fehlanlage löschen',
        confirm: 'Endgültig löschen',
        call: `POST /api/mandates/${ID}/deletion`,
        code: 'DELETION_PERIOD_EXPIRED',
        problem: 'Die Frist für die Löschung als Fehlanlage ist abgelaufen.',
        before: { deletableUntil: '2026-12-19T09:00:00Z' },
      },
    ])('schließt „$open“ auch nach einem Fehler und zeigt ihn', async (step) => {
      stubServer({
        [`GET /api/mandates/${ID}`]: mandate(step.before),
        [step.call]: { status: 409, body: { status: 409, code: step.code } },
      });
      renderView();
      await userEvent.click(await screen.findByRole('button', { name: step.open }));
      await userEvent.click(
        within(screen.getByRole('alertdialog')).getByRole('button', { name: step.confirm }),
      );

      expect(await screen.findByText(step.problem)).toBeVisible();
      expect(screen.queryByRole('alertdialog')).toBeNull();
    });
  });
});
