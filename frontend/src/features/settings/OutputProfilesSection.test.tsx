/**
 * Tests of the section „Druck- und PDF-Profile“ of the settings (036 US3, US4; FR-001 to FR-005,
 * FR-032, FR-033; contracts/ui.md „Einstellungen“).
 */
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { hasUnsavedChanges, UnsavedChanges } from '../../shared/UnsavedChanges';
import { GIVEN_PROFILES, OWN_PROFILES } from '../../test/outputProfiles';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { OutputProfiles } from './outputProfilesApi';
import { OutputProfilesSection } from './OutputProfilesSection';

/** Path of the profiles. */
const PROFILES = '/api/trusted-person/output-profiles';

/** The input for the given profiles without any change. */
const GIVEN_INPUT = {
  version: 0,
  print: { favouriteId: 'complete', blankPages: [], own: [] },
  pdf: { favouriteId: 'certificate-and-contents', blankPages: [], own: [] },
};

/** The own profile as it is sent. */
const OWN = {
  id: 'own-1',
  name: 'Für das Büro',
  blankPages: true,
  parts: [
    { document: 'CERTIFICATE', copies: 2 },
    { document: 'CONTENTS', copies: 1 },
  ],
};

/**
 * Renders the section with loaded profiles.
 *
 * @param profiles the stored profiles
 * @param saved the answer to a change
 * @returns the recorded requests
 */
async function show(
  profiles: OutputProfiles,
  saved: StubAnswer = { status: 200, body: OWN_PROFILES },
): Promise<StubRequest[]> {
  const requests = stubServer({
    [`GET ${PROFILES}`]: { status: 200, body: profiles },
    [`PUT ${PROFILES}`]: saved,
  });
  render(
    <UnsavedChanges>
      <OutputProfilesSection />
    </UnsavedChanges>,
  );
  await screen.findByRole('heading', { name: 'Druckprofile' });
  return requests;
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
 * The last sent change.
 *
 * @param requests the recorded requests
 * @returns its body
 */
function sent(requests: readonly StubRequest[]): unknown {
  return requests.findLast(({ call }) => call.startsWith('PUT'))?.body;
}

/**
 * Finds the entry of a profile.
 *
 * @param name its name
 * @returns the entry
 */
function entry(name: string): HTMLElement {
  const found = screen.getByText(name, { selector: 'strong' }).closest('li');
  if (found === null) {
    throw new Error(`no entry ${name}`);
  }
  return found;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('Liste der Profile', () => {
  it('trennt Druck und PDF und nennt Zusammenstellung und Kennzeichen (FR-001, FR-005)', async () => {
    await show(OWN_PROFILES);

    expect(screen.getByRole('heading', { name: 'Druck- und PDF-Profile' })).toBeVisible();
    expect(screen.getByRole('heading', { name: 'PDF-Profile' })).toBeVisible();
    expect(entry('Gesamtausdruck')).toHaveTextContent('3× Versicherungsschein, 2× Inhalt');
    expect(within(entry('Gesamtausdruck')).getByText('vorgegeben')).toBeVisible();
    expect(within(entry('Für das Büro')).getByText('Favorit')).toBeVisible();
    expect(within(entry('Für das Büro')).queryByText('vorgegeben')).toBeNull();
    expect(entry('Für das Büro')).toHaveTextContent('mit Leerseiten für beidseitigen Druck');
    expect(within(entry('Versicherungsschein und Inhalt')).getByText('Standard')).toBeVisible();
  });

  it('bietet Löschen nur bei eigenen und „Als Favorit“ nicht beim Favoriten an (FR-003)', async () => {
    await show(OWN_PROFILES);

    expect(screen.queryByRole('button', { name: 'Löschen, Gesamtausdruck' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Als Favorit, Für das Büro' })).toBeNull();
    expect(screen.getByRole('button', { name: 'Löschen, Für das Büro' })).toBeVisible();
    expect(
      screen.queryByRole('button', { name: 'Als Standard, Versicherungsschein und Inhalt' }),
    ).toBeNull();
  });

  it('macht ein Profil zum Favoriten und schickt alles andere unverändert mit', async () => {
    const requests = await show(OWN_PROFILES, { status: 200, body: GIVEN_PROFILES });

    await press('Als Favorit, Einzeldruck');

    expect(await screen.findByText('Das Profil ist gespeichert.')).toBeVisible();
    expect(sent(requests)).toEqual({
      ...GIVEN_INPUT,
      version: 4,
      print: { favouriteId: 'single', blankPages: [], own: [OWN] },
    });
    expect(within(entry('Gesamtausdruck')).getByText('Favorit')).toBeVisible();
  });

  it('meldet, wenn die Profile nicht geladen werden können', async () => {
    stubServer({ [`GET ${PROFILES}`]: { status: 503 } });
    render(<OutputProfilesSection />);

    expect(await screen.findByText('Die Profile konnten nicht geladen werden.')).toHaveClass(
      'failure',
    );
  });

  it.each([
    [
      409,
      'STALE_VERSION',
      'Die Profile wurden inzwischen geändert. Bitte laden Sie die Seite neu.',
    ],
    [
      429,
      'USAGE_LIMIT_EXCEEDED',
      'Sie haben in dieser Stunde bereits 60-mal gespeichert. Bitte versuchen Sie es später erneut.',
    ],
    [500, 'INTERNAL', 'Das Profil konnte nicht gespeichert werden. Bitte erneut versuchen.'],
  ])('nennt den Grund einer Ablehnung: %i %s', async (status, code, text) => {
    await show(OWN_PROFILES, { status, body: { status, code } });

    await press('Als Favorit, Einzeldruck');

    expect(await screen.findByText(text)).toHaveClass('failure');
    expect(within(entry('Für das Büro')).getByText('Favorit')).toBeVisible();
  });
});

describe('Löschen', () => {
  it('nennt beim Favoriten den nächsten und schickt ihn mit (FR-004, FR-005)', async () => {
    const requests = await show(OWN_PROFILES, { status: 200, body: GIVEN_PROFILES });

    await press('Löschen, Für das Büro');
    const question = screen.getByRole('alertdialog', { name: 'Profil löschen' });
    expect(question).toHaveTextContent('Für das Büro');
    expect(question).toHaveTextContent('Danach ist „Gesamtausdruck“ der Favorit.');
    await press('Profil löschen');

    expect(await screen.findByText('Das Profil ist gelöscht.')).toBeVisible();
    expect(sent(requests)).toEqual({ ...GIVEN_INPUT, version: 4 });
    expect(screen.queryByRole('alertdialog')).toBeNull();
  });

  it('ändert beim Abbrechen nichts', async () => {
    const requests = await show(OWN_PROFILES);
    await press('Löschen, Für das Büro');

    await press('Abbrechen');

    expect(sent(requests)).toBeUndefined();
    expect(screen.getByRole('button', { name: 'Löschen, Für das Büro' })).toHaveFocus();
  });
});

describe('Formular', () => {
  it('legt ein Profil mit Abfolge und Leerseiten an (US3 Szenario 1)', async () => {
    const requests = await show(GIVEN_PROFILES);

    await press('Neues Druckprofil');
    const dialog = screen.getByRole('dialog', { name: 'Neues Druckprofil' });
    expect(dialog).toHaveTextContent('Bitte keine Namen von Mitgliedern eintragen.');
    await userEvent.type(within(dialog).getByLabelText('Name'), 'Für das Büro');
    await press('Dokument hinzufügen');
    await userEvent.selectOptions(within(dialog).getByLabelText('Dokument 2'), 'Inhalt');
    await userEvent.selectOptions(within(dialog).getByLabelText('Anzahl 2'), '2');
    await press('Nach oben, Dokument 2');
    await userEvent.click(within(dialog).getByLabelText('Leerseiten einfügen'));
    expect(hasUnsavedChanges()).toBe(true);
    await press('Speichern');

    expect(await screen.findByText('Das Profil ist gespeichert.')).toBeVisible();
    expect(sent(requests)).toEqual({
      ...GIVEN_INPUT,
      print: {
        ...GIVEN_INPUT.print,
        own: [
          {
            id: null,
            name: 'Für das Büro',
            blankPages: true,
            parts: [
              { document: 'CONTENTS', copies: 2 },
              { document: 'CERTIFICATE', copies: 1 },
            ],
          },
        ],
      },
    });
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(hasUnsavedChanges()).toBe(false);
    expect(entry('Für das Büro')).toBeVisible();
  });

  it('nimmt Anlagen in ein Profil auf und weist beim SEPA-Formular hin (041 FR-022, FR-023)', async () => {
    const requests = await show(OWN_PROFILES);

    await press('Bearbeiten, Für das Büro');
    const dialog = screen.getByRole('dialog');
    const second = within(dialog).getByLabelText('Dokument 2');
    expect(within(second).getAllByRole('option')).toHaveLength(7);
    await userEvent.selectOptions(second, 'Datenschutzinformation');
    expect(within(dialog).queryByText(/nur bei Einzugsermächtigung/)).toBeNull();
    await press('Dokument hinzufügen');
    await userEvent.selectOptions(
      within(dialog).getByLabelText('Dokument 3'),
      'SEPA-Lastschriftmandat',
    );
    expect(within(dialog).getByText(/nur bei Einzugsermächtigung/)).toBeVisible();
    await press('Speichern');

    await screen.findByText('Das Profil ist gespeichert.');
    expect(sent(requests)).toMatchObject({
      print: {
        own: [
          {
            parts: [
              { document: 'CERTIFICATE', copies: 2 },
              { document: 'PRIVACY_NOTICE', copies: 1 },
              { document: 'SEPA_MANDATE', copies: 1 },
            ],
          },
        ],
      },
    });
  });

  it('ändert ein eigenes Profil und entfernt einen Eintrag', async () => {
    const requests = await show(OWN_PROFILES);

    await press('Bearbeiten, Für das Büro');
    await press('Nach unten, Dokument 1');
    await press('Entfernen, Dokument 1');
    expect(screen.getByRole('button', { name: 'Dokument hinzufügen' })).toHaveFocus();
    await press('Speichern');

    await screen.findByText('Das Profil ist gespeichert.');
    expect(sent(requests)).toMatchObject({
      print: {
        favouriteId: 'own-1',
        own: [{ ...OWN, parts: [{ document: 'CERTIFICATE', copies: 2 }] }],
      },
    });
  });

  it('ändert bei vorgegebenen nur die Leerseiten (FR-003)', async () => {
    const requests = await show(GIVEN_PROFILES);

    await press('Bearbeiten, Gesamtausdruck');
    const dialog = screen.getByRole('dialog', { name: 'Gesamtausdruck' });
    expect(within(dialog).queryByLabelText('Name')).toBeNull();
    expect(within(dialog).queryByRole('combobox')).toBeNull();
    expect(dialog).toHaveTextContent('3× Versicherungsschein, 2× Inhalt');
    await userEvent.click(within(dialog).getByLabelText('Leerseiten einfügen'));
    await press('Speichern');

    await screen.findByText('Das Profil ist gespeichert.');
    expect(sent(requests)).toEqual({
      ...GIVEN_INPUT,
      print: { ...GIVEN_INPUT.print, blankPages: ['complete'] },
    });
  });

  it('übernimmt ein vorgegebenes als Vorlage für ein eigenes (FR-003)', async () => {
    const requests = await show(GIVEN_PROFILES);

    await press('Kopieren, Versicherungsschein und Inhalt');
    const dialog = screen.getByRole('dialog', { name: 'Neues PDF-Profil' });
    expect(within(dialog).getByLabelText('Name')).toHaveValue(
      'Versicherungsschein und Inhalt (Kopie)',
    );
    await press('Speichern');

    await screen.findByText('Das Profil ist gespeichert.');
    expect(sent(requests)).toMatchObject({
      pdf: {
        own: [
          {
            id: null,
            name: 'Versicherungsschein und Inhalt (Kopie)',
            parts: [
              { document: 'CERTIFICATE', copies: 1 },
              { document: 'CONTENTS', copies: 1 },
            ],
          },
        ],
      },
    });
  });

  it('zeigt Feldfehler am Feld und behält die Eingaben', async () => {
    await show(OWN_PROFILES, {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [
          { field: 'print.own[1].name', code: 'DUPLICATE' },
          { field: 'print.own[1].parts[0].copies', code: 'RANGE' },
          { field: 'print.own[1].parts', code: 'TOO_MANY' },
        ],
      },
    });
    await press('Neues Druckprofil');
    await userEvent.type(screen.getByLabelText('Name'), 'Für das Büro');

    await press('Speichern');

    expect(await screen.findByText('Bitte die markierten Angaben prüfen.')).toHaveClass('failure');
    const name = screen.getByLabelText('Name');
    expect(name).toHaveValue('Für das Büro');
    expect(name).toBeInvalid();
    expect(name).toHaveAccessibleDescription(/Diesen Namen hat schon ein anderes Profil\./);
    expect(screen.getByLabelText('Anzahl 1')).toHaveAccessibleDescription(
      'Bitte eine Anzahl von 1 bis 9 wählen.',
    );
    expect(screen.getByText('Höchstens 10 Einträge mit zusammen 20 Exemplaren.')).toBeVisible();
    expect(hasUnsavedChanges()).toBe(true);
  });

  it('nennt die Höchstzahl eigener Profile', async () => {
    await show(OWN_PROFILES, {
      status: 422,
      body: {
        status: 422,
        code: 'VALIDATION_FAILED',
        errors: [{ field: 'print.own', code: 'TOO_MANY' }],
      },
    });
    await press('Kopieren, Einzeldruck');

    await press('Speichern');

    expect(await screen.findByText('Höchstens 20 eigene Profile je Liste.')).toBeVisible();
  });

  it('fragt vor dem Verwerfen von Eingaben, ohne Eingaben nicht', async () => {
    const requests = await show(GIVEN_PROFILES);
    await press('Neues Druckprofil');
    await userEvent.keyboard('{Escape}');
    expect(screen.queryByRole('dialog')).toBeNull();

    await press('Neues Druckprofil');
    await userEvent.type(screen.getByLabelText('Name'), 'Neu');
    await userEvent.keyboard('{Escape}');
    await press('Zurück zum Formular');
    expect(screen.getByLabelText('Name')).toHaveValue('Neu');
    await press('Abbrechen');
    await press('Verwerfen');

    await waitFor(() => {
      expect(screen.queryByRole('dialog')).toBeNull();
    });
    expect(hasUnsavedChanges()).toBe(false);
    expect(sent(requests)).toBeUndefined();
  });
});
