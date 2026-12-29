/**
 * Tests of the page „Anlagen zum Antrag“ of the administration (041 US1, FR-010 to FR-015;
 * contracts/ui.md).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { openPreviewDocument } from '../../shared/preview/previewDocument';
import { hasUnsavedChanges, UnsavedChanges } from '../../shared/UnsavedChanges';
import { stubLayout, testDocument } from '../../test/preview';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { AnnexesPage } from './AnnexesPage';

vi.mock('../../shared/preview/previewDocument', async (original) => ({
  ...(await original<typeof import('../../shared/preview/previewDocument')>()),
  openPreviewDocument: vi.fn(),
}));

/** The address of the annexes. */
const ANNEXES = '/api/admin/annexes';

/** The privacy notice with two versions. */
const NOTICE = {
  kind: 'PRIVACY_NOTICE',
  current: { number: 2, publishedAt: '2026-12-28T10:00:00Z', text: '# Neu' },
  versions: [
    { number: 2, publishedAt: '2026-12-28T10:00:00Z' },
    { number: 1, publishedAt: '2026-12-01T09:00:00Z' },
  ],
};

/** The SEPA form without a text. */
const SEPA = { kind: 'SEPA_MANDATE', current: null, versions: [] };

/** The request that publishes the privacy notice. */
const PUBLISH = `POST ${ANNEXES}/PRIVACY_NOTICE/versions`;

/**
 * Renders the page with two annexes.
 *
 * @param answers further answers of the server
 * @param reauthenticatedUntil end of the renewed login, or null
 * @returns the recorded requests
 */
async function show(
  answers: Record<string, StubAnswer> = {},
  reauthenticatedUntil: string | null = '2099-01-01T00:00:00Z',
): Promise<StubRequest[]> {
  const requests = stubServer({
    'GET /api/auth/session': {
      status: 200,
      body: {
        step: 'AUTHENTICATED',
        username: 'admin.a',
        roles: ['ADMINISTRATOR'],
        reauthenticatedUntil,
      },
    },
    [`GET ${ANNEXES}`]: { status: 200, body: { annexes: [NOTICE, SEPA] } },
    ...answers,
  });
  await renderPage(
    <UnsavedChanges>
      <AnnexesPage />
    </UnsavedChanges>,
    'Anlagen zum Antrag',
  );
  return requests;
}

/**
 * Finds the section of an annex.
 *
 * @param name its name
 * @returns the section
 */
function section(name: string): Promise<HTMLElement> {
  return screen.findByRole('region', { name });
}

/**
 * Opens the form of the privacy notice and replaces the text.
 *
 * @param text the new text
 * @returns the field
 */
async function type(text: string): Promise<HTMLElement> {
  await userEvent.click(
    await screen.findByRole('button', { name: 'Datenschutzinformation: Bearbeiten' }),
  );
  const field = screen.getByLabelText('Text');
  await userEvent.clear(field);
  await userEvent.type(field, text);
  return field;
}

/**
 * Presses a button.
 *
 * @param name its name
 */
async function press(name: string): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name }));
}

/**
 * An answer that refuses the text.
 *
 * @param code the code of the field error
 * @returns the answer
 */
function invalid(code: string): StubAnswer {
  return {
    status: 422,
    body: { status: 422, code: 'VALIDATION_FAILED', errors: [{ field: 'text', code }] },
  };
}

describe('AnnexesPage (041 US1)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt je Anlage den Stand und nennt fehlende Texte (FR-010)', async () => {
    await show();

    expect(await section('Datenschutzinformation')).toHaveTextContent(
      'Fassung 2, gültig seit 28.12.2026',
    );
    expect(await section('SEPA-Lastschriftmandat')).toHaveTextContent(
      'Noch kein Text. Diese Anlage lässt sich nicht ausgeben.',
    );
    expect(screen.getByText(/keine Angaben zu einzelnen Personen/)).toBeVisible();
    expect(screen.queryByLabelText('Text')).toBeNull();
  });

  it('meldet, wenn die Anlagen nicht geladen werden konnten', async () => {
    await show({ [`GET ${ANNEXES}`]: { status: 500 } });

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });

  it('veröffentlicht eine neue Fassung mit der gelesenen Nummer (FR-011)', async () => {
    const next = { number: 3, publishedAt: '2026-12-29T08:00:00Z' };
    const requests = await show({
      [PUBLISH]: {
        status: 200,
        body: {
          ...NOTICE,
          current: { ...next, text: 'Ganz neu' },
          versions: [next, ...NOTICE.versions],
        },
      },
    });

    const field = await type('Ganz neu');
    expect(field).toHaveAccessibleDescription(/8 von 20\.000 Zeichen/);
    expect(hasUnsavedChanges()).toBe(true);
    await press('Veröffentlichen');

    expect(
      await screen.findByText('Fassung 3 ist veröffentlicht und gilt ab sofort.'),
    ).toBeVisible();
    expect(requests.find(({ call }) => call === PUBLISH)?.body).toEqual({
      version: 2,
      text: 'Ganz neu',
    });
    expect(await section('Datenschutzinformation')).toHaveTextContent('Fassung 3, gültig seit');
    expect(screen.queryByLabelText('Text')).toBeNull();
    expect(hasUnsavedChanges()).toBe(false);
    expect(
      screen.getByRole('button', { name: 'Datenschutzinformation: Bearbeiten' }),
    ).toHaveFocus();
  });

  it('sagt, wenn der Text gleich geblieben ist', async () => {
    await show({ [PUBLISH]: { status: 200, body: NOTICE } });

    await type('# Neu');
    await press('Veröffentlichen');

    expect(
      await screen.findByText('Der Text ist unverändert. Es gibt keine neue Fassung.'),
    ).toBeVisible();
  });

  it('öffnet nur ein Formular zugleich und beginnt ohne Text leer', async () => {
    await show();

    await userEvent.click(
      await screen.findByRole('button', { name: 'SEPA-Lastschriftmandat: Text eingeben' }),
    );

    expect(screen.getByLabelText('Text')).toHaveValue('');
    expect(screen.getByLabelText('Text')).toHaveFocus();
    expect(screen.getByLabelText('Text')).toHaveAccessibleDescription(/Bankverbindung/);
    expect(
      screen.getByRole('button', { name: 'Datenschutzinformation: Bearbeiten' }),
    ).toBeDisabled();
  });

  it('behält die Eingabe nach STALE_VERSION und veröffentlicht dann über der neuen Fassung', async () => {
    const answers: Record<string, StubAnswer> = {
      [PUBLISH]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } },
    };
    const requests = await show(answers);
    await type('Meins');
    const newer = { number: 3, publishedAt: '2026-12-29T08:00:00Z' };
    answers[`GET ${ANNEXES}`] = {
      status: 200,
      body: {
        annexes: [
          {
            ...NOTICE,
            current: { ...newer, text: 'Fremd' },
            versions: [newer, ...NOTICE.versions],
          },
          SEPA,
        ],
      },
    };
    vi.unstubAllGlobals();
    const later = stubServer({
      'GET /api/auth/session': {
        status: 200,
        body: {
          step: 'AUTHENTICATED',
          username: 'admin.a',
          roles: ['ADMINISTRATOR'],
          reauthenticatedUntil: '2099-01-01T00:00:00Z',
        },
      },
      ...answers,
    });
    await press('Veröffentlichen');

    expect(await screen.findByText(/inzwischen von jemand anderem geändert/)).toHaveClass(
      'failure',
    );
    expect(screen.getByLabelText('Text')).toHaveValue('Meins');
    await waitFor(async () => {
      expect(await section('Datenschutzinformation')).toHaveTextContent('Fassung 3, gültig seit');
    });
    await press('Veröffentlichen');
    await waitFor(() => {
      expect(later.filter(({ call }) => call === PUBLISH).map(({ body }) => body)).toEqual([
        { version: 2, text: 'Meins' },
        { version: 3, text: 'Meins' },
      ]);
    });
    expect(requests.some(({ call }) => call === PUBLISH)).toBe(false);
  });

  it.each([
    ['REQUIRED', 'Bitte einen Text eingeben.'],
    ['TOO_LONG', 'Der Text ist zu lang. Erlaubt sind 20.000 Zeichen.'],
    ['TOO_MANY_LINES', 'Der Text hat zu viele Zeilen. Erlaubt sind 1.000.'],
    [
      'INVALID_CHARACTERS',
      'Der Text enthält Zeichen, die sich nicht drucken lassen, zum Beispiel Emojis oder Tabulatoren.',
    ],
  ])('nennt Fehler am Feld: %s (FR-012)', async (code, text) => {
    await show({ [PUBLISH]: invalid(code) });
    const field = await type('x');

    await press('Veröffentlichen');

    expect(await screen.findByText(text)).toHaveClass('field-error');
    expect(field).toHaveAttribute('aria-invalid', 'true');
    expect(field).toHaveAccessibleDescription(new RegExp(`${text}$`));
  });

  it('nennt das Tageslimit', async () => {
    await show({ [PUBLISH]: { status: 429, body: { status: 429, code: 'USAGE_LIMIT_EXCEEDED' } } });
    await type('x');

    await press('Veröffentlichen');

    expect(await screen.findByText(/heute bereits 50-mal veröffentlicht/)).toHaveClass('failure');
  });

  it('verlangt vor dem Veröffentlichen die erneute Anmeldung, nicht für das Probedokument', async () => {
    await show({}, null);

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    await userEvent.click(
      screen.getByRole('button', { name: 'Datenschutzinformation: Bearbeiten' }),
    );
    expect(screen.getByRole('button', { name: 'Veröffentlichen' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Probedokument ansehen' })).toHaveAttribute(
      'aria-disabled',
      'false',
    );
  });

  it('zeigt das Probedokument mit dem eingegebenen Text, ohne zu speichern (FR-014)', async () => {
    stubLayout({ width: 500, wide: true });
    vi.mocked(openPreviewDocument).mockResolvedValue(testDocument(1));
    const requests = await show({
      [PUBLISH.replace('/versions', '/sample')]: { status: 200, body: {} },
    });
    await type('Probe');

    await press('Probedokument ansehen');

    expect(
      await screen.findByRole('dialog', { name: 'Probedokument (erfundene Daten)' }),
    ).toBeVisible();
    expect(requests.at(-1)).toMatchObject({
      call: `POST ${ANNEXES}/PRIVACY_NOTICE/sample`,
      body: { text: 'Probe' },
    });
    await press('Schließen');
    expect(screen.getByLabelText('Text')).toHaveValue('Probe');
    expect(hasUnsavedChanges()).toBe(true);
  });

  it('nennt Fehler des Probedokuments am Feld', async () => {
    await show({ [`POST ${ANNEXES}/PRIVACY_NOTICE/sample`]: invalid('INVALID_CHARACTERS') });
    const field = await type('x');

    await press('Probedokument ansehen');

    await waitFor(() => {
      expect(field).toHaveAttribute('aria-invalid', 'true');
    });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('fragt vor dem Verwerfen, ohne Änderung nicht', async () => {
    await show();
    await type('Anders');

    await press('Abbrechen');
    const question = screen.getByRole('alertdialog');
    await userEvent.click(within(question).getByRole('button', { name: /[Vv]erwerfen/ }));

    expect(screen.queryByLabelText('Text')).toBeNull();
    expect(hasUnsavedChanges()).toBe(false);
    await press('Datenschutzinformation: Bearbeiten');
    expect(screen.getByLabelText('Text')).toHaveValue('# Neu');
    await press('Abbrechen');
    expect(screen.queryByRole('alertdialog')).toBeNull();
    expect(screen.queryByLabelText('Text')).toBeNull();
  });

  it('zeigt den Text einer früheren Fassung (FR-011)', async () => {
    await show({
      [`GET ${ANNEXES}/PRIVACY_NOTICE/versions/1`]: {
        status: 200,
        body: { number: 1, publishedAt: '2026-12-01T09:00:00Z', text: 'Alter Text' },
      },
    });

    await userEvent.click(await screen.findByText('Fassungen'));
    await press('Ansehen, Datenschutzinformation, Fassung 1');

    const dialog = await screen.findByRole('dialog', {
      name: 'Datenschutzinformation, Fassung 1',
    });
    expect(dialog).toHaveTextContent('Alter Text');
    await userEvent.keyboard('{Escape}');
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('meldet, wenn eine Fassung nicht geladen werden kann', async () => {
    await show({ [`GET ${ANNEXES}/PRIVACY_NOTICE/versions/2`]: { status: 503 } });

    await userEvent.click(await screen.findByText('Fassungen'));
    await press('Ansehen, Datenschutzinformation, Fassung 2');

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
  });
});
