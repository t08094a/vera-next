/**
 * Tests of the section „Versionen“, the page of a version and the locked form (spec 020 tasks.md
 * T018, T025; FR-003, FR-004, FR-008, FR-012; contracts/ui.md).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { createMemoryRouter, MemoryRouter, RouterProvider } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer } from '../../test/session';
import { MandateForm } from './MandateForm';
import { fromInput } from './mandateFormValues';
import { MandateVersionPage } from './MandateVersionPage';
import { VersionHistory } from './VersionHistory';
import type { VersionListEntry } from './versionsApi';

/** Base of the version paths. */
const BASE = `/api/mandates/${MANDATE_ID}`;

/** Version 1 of the tests. */
const FIRST: VersionListEntry = {
  number: 1,
  status: 'CLOSED',
  startedAt: '2026-01-02T09:00:00Z',
  closedAt: '2026-01-02T10:00:00Z',
  validFrom: '2026-01-01',
  kind: 'NEW',
  totalSumNew: '300.00',
  totalSumPrevious: '0.00',
  summary: {
    positions: [{ id: 'p-1', change: 'ADDED', title: 'Pos1', fields: [] }],
    groups: [],
    buildings: [],
    values: [],
    totals: { before: '0.00', after: '300.00' },
  },
};

describe('VersionHistory', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('listet die Versionen mit Art, „gültig ab“ und Historie je Element', async () => {
    stubServer({
      [`GET ${BASE}/versions`]: { status: 200, body: { items: [FIRST] } },
      [`GET ${BASE}/history`]: {
        status: 200,
        body: {
          items: [
            {
              kind: 'POSITION',
              id: 'p-1',
              name: 'Pos1',
              events: [
                { versionNumber: 1, closedAt: '2026-01-02T10:00:00Z', change: 'ADDED' },
                { versionNumber: 2, closedAt: '2026-03-04T10:00:00Z', change: 'REMOVED' },
              ],
            },
          ],
        },
      },
    });
    render(
      <MemoryRouter>
        <VersionHistory mandate={testMandate()} />
      </MemoryRouter>,
    );

    expect(await screen.findByText(/Version 1: Neuaufnahme, gültig ab 01.01.2026/)).toBeVisible();
    expect(screen.getByRole('link', { name: 'Version 1 ansehen' })).toHaveAttribute(
      'href',
      `/mandate/${MANDATE_ID}/version/1`,
    );
    // For screen readers each button names its version (032 contracts/ui.md).
    expect(
      screen.getByRole('button', { name: 'Versicherungsschein ansehen, Version 1' }),
    ).toBeVisible();
    expect(screen.getByRole('button', { name: 'Herunterladen (PDF), Version 1' })).toBeVisible();
    expect(
      screen.getByRole('cell', { name: 'hinzugekommen V1 (02.01.2026), entfernt V2 (04.03.2026)' }),
    ).toBeVisible();
  });

  it('meldet, wenn noch keine Version abgeschlossen ist', async () => {
    stubServer({
      [`GET ${BASE}/versions`]: { status: 200, body: { items: [] } },
      [`GET ${BASE}/history`]: { status: 200, body: { items: [] } },
    });
    render(
      <MemoryRouter>
        <VersionHistory mandate={testMandate()} />
      </MemoryRouter>,
    );
    expect(await screen.findByText('Noch keine Version abgeschlossen.')).toBeVisible();
  });
});

describe('MandateVersionPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt den Stand der Version mit den Stammdaten beim Abschluss, nur lesbar', async () => {
    const mandate = testMandate();
    stubServer({
      [`GET ${BASE}/versions/1`]: {
        status: 200,
        body: {
          mandateNumber: mandate.mandateNumber,
          version: FIRST,
          content: {
            ...mandate.content,
            address: { ...mandate.content.address, street: 'Alter Weg' },
          },
          positions: [],
          positionGroups: [],
          buildings: [],
        },
      },
    });
    render(
      <RouterProvider
        router={createMemoryRouter(
          [{ path: '/mandate/:id/version/:number', element: <MandateVersionPage /> }],
          { initialEntries: [`/mandate/${MANDATE_ID}/version/1`] },
        )}
      />,
    );

    expect(
      await screen.findByRole('heading', { name: 'Version 1 des Versicherungsscheins' }),
    ).toBeVisible();
    expect(screen.getByText(/Alter Weg 12a/)).toBeVisible();
    expect(screen.getByRole('note')).toHaveTextContent('Stand beim Abschluss');
    // Read only: the only buttons are those of the document.
    expect(screen.getAllByRole('button').map((button) => button.textContent)).toEqual([
      'Versicherungsschein ansehen',
      'Drucken …',
      'Dokument herunterladen (PDF)',
    ]);
  });
});

describe('MandateForm ohne offene Version', () => {
  it('lässt Felder des Versicherungsscheins und „gültig ab“ nur lesen, Stammdaten bleiben änderbar', () => {
    render(
      <MemoryRouter>
        <MandateForm
          initial={fromInput(testMandate().content)}
          stored={{ mandateNumber: 10042, policyholderName: 'Erika Mustermann' }}
          submitLabel="Speichern"
          serverErrors={[]}
          onSubmit={() => Promise.resolve()}
          locked={{ certificate: true, validFrom: true }}
        />
      </MemoryRouter>,
    );

    expect(screen.getByText(/Keine Version des Versicherungsscheins/)).toBeVisible();
    expect(screen.getByLabelText('Nachname')).toHaveAttribute('readonly');
    expect(screen.getByLabelText(/^Gültig ab/)).toHaveAttribute('readonly');
    expect(screen.getByLabelText('Optierend')).toBeDisabled();
    expect(screen.getByLabelText(/^Straße/)).not.toHaveAttribute('readonly');
  });

  it('deckelt die gesperrten Aufräumungskosten nicht bei gesenktem Höchstanteil', async () => {
    stubServer({
      'GET /api/organisation/sum-limits': {
        status: 200,
        body: {
          clearanceMaxPercent: '1',
          harvestClearanceMinPercent: '7.5',
          harvestClearanceMaxPercent: '30',
          versionValidFromMonths: 12,
        },
      },
    });
    const base = testMandate();
    const content = {
      ...base.content,
      insuredSums: {
        ...base.content.insuredSums,
        precautionaryCover: '1000.00',
        clearanceAndSalvageCosts: '500.00',
      },
    };
    render(
      <MemoryRouter>
        <MandateForm
          initial={fromInput(content)}
          stored={{ mandateNumber: 10042, policyholderName: 'Erika Mustermann' }}
          submitLabel="Speichern"
          serverErrors={[]}
          onSubmit={() => Promise.resolve()}
          locked={{ certificate: true, validFrom: true }}
        />
      </MemoryRouter>,
    );
    const field = screen.getByLabelText(/Aufräumungs/);
    await waitFor(() => {
      expect(vi.mocked(fetch)).toHaveBeenCalled();
    });
    fireEvent.blur(field);
    expect(field).toHaveValue('500,00');
  });
});
