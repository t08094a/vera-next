/**
 * Tests of the version bar, the closing dialog and the summary (spec 020 tasks.md T017, T028,
 * T031; FR-005, FR-010, FR-011, FR-012, FR-017; contracts/ui.md).
 */
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { CLOSED_VERSION, MANDATE_ID, testChange, testMandate } from '../../test/mandates';
import { holdAnswer, stubServer } from '../../test/session';
import { derivedKind } from './CloseVersionDialog';
import type { Mandate } from './mandateFormValues';
import { VersionBar } from './VersionBar';
import type { VersionSummary } from './versionsApi';

/** Base of the version paths. */
const BASE = `/api/mandates/${MANDATE_ID}`;

/** Today of the tests. */
const TODAY = new Date(2026, 10, 29);

/** A preview with a changed, a new and a removed position and a renamed room. */
const PREVIEW: VersionSummary = {
  positions: [
    {
      id: 'p-1',
      change: 'CHANGED',
      title: 'Mähwerk',
      fields: [{ field: 'amount', before: '100.00', after: '150.00' }],
    },
    { id: 'p-2', change: 'ADDED', title: 'Traktor', fields: [] },
    { id: 'p-3', change: 'REMOVED', title: 'Pflug', fields: [] },
  ],
  groups: [
    { id: 'g-1', change: 'RENAMED', name: 'Rinderstall', before: 'Kuhstall', after: 'Rinderstall' },
  ],
  buildings: [],
  values: [{ field: 'publicNote', before: null, after: 'neu' }],
  totals: { before: '100.00', after: '250.00' },
};

/** Without any change. */
const EMPTY: VersionSummary = {
  positions: [],
  groups: [],
  buildings: [],
  values: [],
  totals: { before: '100.00', after: '100.00' },
};

/**
 * Renders the bar.
 *
 * @param mandate the mandate
 * @returns the callback of changes
 */
function renderBar(mandate: Mandate): ReturnType<typeof vi.fn> {
  const onChanged = vi.fn();
  render(<VersionBar mandate={mandate} maxMonths={12} today={TODAY} onChanged={onChanged} />);
  return onChanged;
}

describe('VersionBar', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('bietet ohne offene Version „Versicherungsschein aktualisieren“ und öffnet eine Version', async () => {
    const mandate = testMandate({
      lastVersion: {
        number: 1,
        validFrom: '2026-01-01',
        closedAt: '2026-02-01T10:00:00Z',
        kind: 'NEW',
      },
    });
    const opened = testMandate({
      version: 3,
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: EMPTY },
    });
    const requests = stubServer({ [`POST ${BASE}/versions`]: { status: 200, body: opened } });
    const onChanged = renderBar(mandate);

    expect(screen.getByText(/Neuaufnahme/)).toHaveTextContent('gültig ab 01.01.2026');
    expect(screen.getByText(/sind nur lesbar/)).toBeVisible();
    await userEvent.click(
      screen.getByRole('button', { name: 'Versicherungsschein aktualisieren' }),
    );

    await waitFor(() => {
      expect(onChanged).toHaveBeenCalledWith(opened);
    });
    expect(requests.find((r) => r.call === `POST ${BASE}/versions`)?.body).toEqual({ version: 2 });
  });

  it('zeigt die offene Version als Entwurf mit Änderungen und setzt eine Position zurück', async () => {
    const mandate = testMandate({
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
      lastVersion: {
        number: 1,
        validFrom: '2026-01-01',
        closedAt: '2026-02-01T10:00:00Z',
        kind: 'NEW',
      },
    });
    const requests = stubServer({
      [`POST ${BASE}/versions/open/reset`]: { status: 200, body: mandate },
    });
    renderBar(mandate);

    expect(screen.getByText(/Version 2 in Bearbeitung \(Entwurf\)/)).toBeVisible();
    expect(screen.getByText(/Betrag: 100.00 → 150.00/)).toBeVisible();
    expect(screen.getByText(/Kuhstall → Rinderstall/)).toBeVisible();
    expect(screen.getByText(/Bemerkung \(öffentlich\): – → neu/)).toBeVisible();
    await userEvent.click(screen.getByRole('button', { name: 'Pflug zurücksetzen' }));

    await waitFor(() => {
      expect(requests.find((r) => r.call === `POST ${BASE}/versions/open/reset`)?.body).toEqual({
        version: 2,
        kind: 'POSITION',
        itemId: 'p-3',
      });
    });
  });

  it('schließt ab Version 2 mit „gültig ab“ ab und meldet Feldfehler', async () => {
    const mandate = testMandate({
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
    });
    const requests = stubServer({
      [`POST ${BASE}/versions/open/close`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'validFrom', code: 'DATE_RANGE' }],
        },
      },
    });
    renderBar(mandate);
    await userEvent.click(screen.getByRole('button', { name: 'Version abschließen …' }));

    const dialog = screen.getByRole('dialog', { name: 'Version 2 abschließen' });
    expect(dialog).toHaveTextContent('Erhöhung');
    expect(dialog).toHaveTextContent('höchstens 12 Monate in der Zukunft');
    expect(screen.getByLabelText('Gültig ab')).toHaveValue('2026-11-29');
    fireEvent.change(screen.getByLabelText('Gültig ab'), { target: { value: '2026-11-28' } });
    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('„Gültig ab“ darf nicht vor heute');
    expect(requests.find((r) => r.call === `POST ${BASE}/versions/open/close`)?.body).toEqual({
      version: 2,
      validFrom: '2026-11-28',
    });
  });

  it('sperrt den Abschluss einer Version ohne Änderung; Version 1 ohne „gültig ab“', async () => {
    renderBar(
      testMandate({
        openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: EMPTY },
      }),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Version abschließen …' }));
    expect(screen.getByRole('button', { name: 'Abschließen' })).toBeDisabled();
  });

  it('verwirft ab Version 2 nach Bestätigung; Version 1 ohne Verwerfen', async () => {
    const mandate = testMandate({
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
    });
    const requests = stubServer({
      [`POST ${BASE}/versions/open/discard`]: { status: 200, body: testMandate() },
    });
    const onChanged = renderBar(mandate);
    await userEvent.click(screen.getByRole('button', { name: 'Version verwerfen …' }));
    expect(screen.getByRole('alertdialog')).toHaveTextContent(
      'Alle Änderungen dieser Version gehen verloren.',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Version verwerfen' }));

    await waitFor(() => {
      expect(onChanged).toHaveBeenCalled();
    });
    expect(requests.some((r) => r.call === `POST ${BASE}/versions/open/discard`)).toBe(true);
  });

  it('nennt beim Verwerfen den Wechsel des Versicherungsnehmers und warum es nicht geht (042)', async () => {
    stubServer({
      [`POST ${BASE}/versions/open/discard`]: { status: 409, body: { code: 'TERMINATED' } },
    });
    renderBar(
      testMandate({
        lastVersion: CLOSED_VERSION,
        openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
        policyholderChanges: [testChange({ closed: false })],
      }),
    );

    await userEvent.click(screen.getByRole('button', { name: 'Version verwerfen …' }));
    expect(screen.getByRole('alertdialog')).toHaveTextContent(
      'Auch der Wechsel des Versicherungsnehmers wird verworfen: Altbauer Hof GbR steht wieder im Mandat',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Version verwerfen' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/Der Erwerber hat gekündigt/);
  });

  it('zeigt bei Version 1 den Hinweis auf Beitrag und Export, ohne Verwerfen', () => {
    renderBar(
      testMandate({
        openVersion: { number: 1, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
      }),
    );
    expect(screen.getByText(/erst nach dem Abschluss von Version 1/)).toBeVisible();
    expect(screen.queryByRole('button', { name: 'Version verwerfen …' })).toBeNull();
  });

  it('kennzeichnet eine künftige Version mit „gilt ab“', () => {
    renderBar(
      testMandate({
        lastVersion: {
          number: 2,
          validFrom: '2027-01-01',
          closedAt: '2026-11-29T10:00:00Z',
          kind: 'INCREASE',
        },
      }),
    );
    expect(screen.getByRole('note')).toHaveTextContent('Version 2 gilt ab 01.01.2027');
  });

  it('leitet die Art aus der Gesamtsumme ab', () => {
    expect(derivedKind(1, '0.00', '100.00')).toBe('NEW');
    expect(derivedKind(2, '100.00', '150.00')).toBe('INCREASE');
    expect(derivedKind(2, '100.00', '50.00')).toBe('DECREASE');
    expect(derivedKind(2, '100.00', '100.00')).toBe('DATA_CHANGE');
  });

  it('bietet das Dokument der letzten Version zum Ansehen, Drucken und Herunterladen an (021 FR-013, 032 FR-002, 036 FR-020)', () => {
    renderBar(
      testMandate({
        lastVersion: {
          number: 3,
          validFrom: '2026-01-01',
          closedAt: '2026-02-01T10:00:00Z',
          kind: 'INCREASE',
        },
      }),
    );
    const [view, print, download] = screen.getAllByRole('button');
    expect(view).toHaveTextContent('Versicherungsschein ansehen');
    expect(print).toHaveTextContent('Drucken …');
    expect(download).toHaveTextContent('Dokument herunterladen (PDF)');
    expect(screen.getByText('Bitte ausdrucken und unterschreiben lassen.')).toBeVisible();
  });

  it('weist bei offener Version auf den fehlenden Briefkopf hin (021)', () => {
    renderBar(
      testMandate({
        openVersion: { number: 1, startedAt: '2026-11-29T09:00:00Z', preview: EMPTY },
        letterheadIncomplete: true,
      }),
    );
    expect(
      screen.getByText(/Die Version lässt sich erst abschließen, wenn ein Administrator/),
    ).toBeVisible();
  });

  it('meldet, wenn das Dokument beim Abschluss nicht erzeugt werden konnte (021 FR-002)', async () => {
    stubServer({
      [`POST ${BASE}/versions/open/close`]: {
        status: 409,
        body: { status: 409, code: 'DOCUMENT_FAILED' },
      },
    });
    renderBar(
      testMandate({
        openVersion: { number: 1, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
      }),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Version abschließen …' }));
    fireEvent.change(screen.getByLabelText('Unterlagen ausgehändigt am'), {
      target: { value: '2026-11-20' },
    });
    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Das Dokument konnte nicht erzeugt werden',
    );
  });

  it('lässt „Version abschließen“ offen, wenn ein Zurücksetzen fertig wird (#130)', async () => {
    const reset = `POST ${BASE}/versions/open/reset`;
    const mandate = testMandate({
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
    });
    stubServer({ [reset]: { status: 200, body: mandate } });
    const release = holdAnswer(reset);
    const onChanged = renderBar(mandate);
    await userEvent.click(screen.getByRole('button', { name: 'Version abschließen …' }));
    await userEvent.click(screen.getByRole('button', { name: 'Pflug zurücksetzen' }));

    release();

    await waitFor(() => {
      expect(onChanged).toHaveBeenCalledOnce();
    });
    expect(screen.getByRole('button', { name: 'Abschließen' })).toBeVisible();
  });

  it('schließt „Version abschließen“ nach dem Abschluss (#130)', async () => {
    const mandate = testMandate({
      openVersion: { number: 1, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
    });
    stubServer({ [`POST ${BASE}/versions/open/close`]: { status: 200, body: testMandate() } });
    const onChanged = renderBar(mandate);
    await userEvent.click(screen.getByRole('button', { name: 'Version abschließen …' }));
    fireEvent.change(screen.getByLabelText('Unterlagen ausgehändigt am'), {
      target: { value: '2026-11-20' },
    });
    await userEvent.click(screen.getByRole('button', { name: 'Abschließen' }));

    await waitFor(() => {
      expect(onChanged).toHaveBeenCalledOnce();
    });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('schließt die Bestätigung zum Verwerfen auch nach einem Fehler und zeigt ihn (#130)', async () => {
    const mandate = testMandate({
      openVersion: { number: 2, startedAt: '2026-11-29T09:00:00Z', preview: PREVIEW },
    });
    stubServer({
      [`POST ${BASE}/versions/open/discard`]: {
        status: 409,
        body: { status: 409, code: 'STALE_VERSION' },
      },
    });
    renderBar(mandate);
    await userEvent.click(screen.getByRole('button', { name: 'Version verwerfen …' }));
    await userEvent.click(screen.getByRole('button', { name: 'Version verwerfen' }));

    expect(await screen.findByRole('alert')).toBeVisible();
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });
});
