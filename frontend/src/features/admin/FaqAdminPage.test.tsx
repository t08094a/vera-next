/**
 * Tests of the page „Häufige Fragen“ of the administration (038 US2, FR-005 to FR-011;
 * contracts/ui.md; plan T-F7).
 */
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { hasUnsavedChanges, UnsavedChanges } from '../../shared/UnsavedChanges';
import { renderPage, stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { FaqAdminPage } from './FaqAdminPage';

/** The address of the questions. */
const FAQ = '/api/admin/organisation/faq';

/** Two entries of the server. */
const TWO = [
  { topic: 'Beitrag', question: 'Wann wird abgebucht?', answer: 'Im Herbst.' },
  { topic: 'Schaden', question: 'Wen rufe ich an?', answer: 'Die Geschäftsstelle.' },
];

/**
 * Renders the page with two entries.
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
    [`GET ${FAQ}`]: { status: 200, body: { entries: TWO, version: 0 } },
    ...answers,
  });
  await renderPage(
    <UnsavedChanges>
      <FaqAdminPage />
    </UnsavedChanges>,
    'Häufige Fragen',
  );
  return requests;
}

/**
 * The texts of the folded entries.
 *
 * @returns the texts in their order
 */
function titles(): (string | null)[] {
  return [...document.querySelectorAll('summary')].map((summary) => summary.textContent);
}

/**
 * Unfolds an entry.
 *
 * @param title the text of the folded entry
 * @returns the element of the entry
 */
async function unfold(title: string): Promise<HTMLElement> {
  const summary = await screen.findByText(title);
  await userEvent.click(summary);
  const details = summary.closest('details');
  if (details === null) {
    throw new Error(`„${title}“ is not in a details element`);
  }
  return details;
}

/** Presses the button for saving. */
async function save(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Fragen speichern' }));
}

/**
 * An answer that refuses the change.
 *
 * @param errors the field errors
 * @returns the answers of the server
 */
function invalid(...errors: { field: string; code: string }[]): Record<string, StubAnswer> {
  return {
    [`PUT ${FAQ}`]: { status: 422, body: { status: 422, code: 'VALIDATION_FAILED', errors } },
  };
}

describe('FaqAdminPage (038 US2)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('zeigt die Einträge zugeklappt und weist auf die Leser und die mitgelieferten Fragen hin', async () => {
    await show();

    await screen.findByText('1. Beitrag: Wann wird abgebucht?');
    expect(titles()).toEqual(['1. Beitrag: Wann wird abgebucht?', '2. Schaden: Wen rufe ich an?']);
    expect(document.querySelectorAll('details[open]')).toHaveLength(0);
    expect(screen.getByText(/keine Namen und keine Angaben aus Mandaten/)).toBeVisible();
    expect(screen.getByText(/Es gelten die mitgelieferten Fragen/)).toBeVisible();
  });

  it('meldet, wenn die Fragen nicht geladen werden konnten', async () => {
    await show({ [`GET ${FAQ}`]: { status: 500 } });

    expect(
      await screen.findByText('Die Aktion war nicht möglich. Bitte erneut versuchen.'),
    ).toHaveClass('failure');
    expect(screen.queryByRole('button', { name: 'Fragen speichern' })).toBeNull();
  });

  it('verlangt vor dem Speichern die erneute Anmeldung', async () => {
    await show({}, null);

    expect(await screen.findByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
    expect(await screen.findByRole('button', { name: 'Fragen speichern' })).toBeDisabled();
  });

  it('ändert, ergänzt, verschiebt und entfernt Einträge und speichert mit Version', async () => {
    const saved = [
      { topic: 'Neu', question: 'Neue?', answer: 'Eins\n\nZwei' },
      { topic: 'Schaden', question: 'Wen?', answer: 'Die Geschäftsstelle.' },
    ];
    const requests = await show({
      [`PUT ${FAQ}`]: {
        status: 200,
        body: {
          entries: saved,
          version: 1,
          lastChangedAt: '2030-01-02T10:00:00Z',
          lastChangedBy: 'admin.a',
        },
      },
    });
    await unfold('1. Beitrag: Wann wird abgebucht?');
    await userEvent.click(screen.getByRole('button', { name: 'Frage 1 entfernen' }));
    expect(screen.getByRole('button', { name: 'Frage hinzufügen' })).toHaveFocus();

    const second = await unfold('1. Schaden: Wen rufe ich an?');
    await userEvent.clear(within(second).getByLabelText('Frage'));
    await userEvent.type(within(second).getByLabelText('Frage'), 'Wen?');

    await userEvent.click(screen.getByRole('button', { name: 'Frage hinzufügen' }));
    expect(titles()).toEqual(['1. Schaden: Wen?', '2. Neue Frage']);
    const added = screen.getByText('2. Neue Frage').closest('details') as HTMLElement;
    expect(added).toHaveAttribute('open');
    expect(within(added).getByLabelText('Thema')).toHaveFocus();
    await userEvent.type(within(added).getByLabelText('Thema'), 'Neu');
    await userEvent.type(within(added).getByLabelText('Frage'), 'Neue?');
    await userEvent.type(within(added).getByLabelText('Antwort'), 'Eins{Enter}{Enter}Zwei');

    await userEvent.click(screen.getByRole('button', { name: 'Frage 2 nach oben' }));
    expect(titles()).toEqual(['1. Neu: Neue?', '2. Schaden: Wen?']);
    expect(screen.getByText('1. Neu: Neue?')).toHaveFocus();
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die häufigen Fragen wurden gespeichert. Vertrauenspersonen sehen sie ab sofort.',
    );
    expect(requests.find((r) => r.call === `PUT ${FAQ}`)?.body).toEqual({
      version: 0,
      entries: saved,
    });
    expect(screen.getByText(/Zuletzt geändert am/)).toHaveTextContent('von admin.a');
    expect(hasUnsavedChanges()).toBe(false);
  });

  it('sperrt das Verschieben am Rand und verschiebt nach unten', async () => {
    await show();
    await unfold('1. Beitrag: Wann wird abgebucht?');
    await unfold('2. Schaden: Wen rufe ich an?');

    expect(screen.getByRole('button', { name: 'Frage 1 nach oben' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Frage 2 nach unten' })).toBeDisabled();
    await userEvent.click(screen.getByRole('button', { name: 'Frage 1 nach unten' }));

    expect(titles()).toEqual(['1. Schaden: Wen rufe ich an?', '2. Beitrag: Wann wird abgebucht?']);
  });

  it('merkt sich Verschieben und Entfernen als nicht gespeicherte Änderung', async () => {
    await show();
    await unfold('1. Beitrag: Wann wird abgebucht?');
    expect(hasUnsavedChanges()).toBe(false);

    await userEvent.click(screen.getByRole('button', { name: 'Frage 1 nach unten' }));

    await waitFor(() => {
      expect(hasUnsavedChanges()).toBe(true);
    });
  });

  it('öffnet Einträge mit Fehler und zeigt den Fehler am Feld', async () => {
    await show(
      invalid(
        { field: 'entries[1].answer', code: 'INVALID_CHARACTERS' },
        { field: 'entries', code: 'TOTAL_TOO_LONG' },
      ),
    );
    await screen.findByText('1. Beitrag: Wann wird abgebucht?');
    await save();

    expect(await screen.findByText(/Der Text enthält unsichtbare Zeichen/)).toBeVisible();
    const faulty = screen.getByText('2. Schaden: Wen rufe ich an?').closest('details');
    expect(faulty).toHaveAttribute('open');
    expect(within(faulty as HTMLElement).getByLabelText('Antwort')).toHaveAttribute(
      'aria-invalid',
      'true',
    );
    expect(document.querySelectorAll('details[open]')).toHaveLength(1);
    expect(
      screen.getByText('Alle Texte zusammen dürfen höchstens 20.000 Zeichen haben.'),
    ).toBeVisible();
    expect(screen.getByRole('status')).toHaveTextContent('Bitte die markierten Angaben prüfen.');
  });

  it('lädt nach einem Versionskonflikt den aktuellen Stand', async () => {
    const requests = await show({
      [`PUT ${FAQ}`]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } },
    });
    await screen.findByText('1. Beitrag: Wann wird abgebucht?');
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent(
      /Die Fragen wurden inzwischen geändert/,
    );
    expect(requests.filter((r) => r.call === `GET ${FAQ}`)).toHaveLength(2);
  });

  it('erlaubt höchstens 50 Einträge', async () => {
    await show({
      [`GET ${FAQ}`]: {
        status: 200,
        body: {
          entries: Array.from({ length: 50 }, (_, i) => ({
            topic: 'Thema',
            question: `Frage ${String(i)}`,
            answer: 'Antwort',
          })),
          version: 3,
        },
      },
    });

    expect(await screen.findByRole('button', { name: 'Frage hinzufügen' })).toBeDisabled();
  });

  it('sagt, wenn alle Fragen entfernt sind', async () => {
    await show({ [`GET ${FAQ}`]: { status: 200, body: { entries: [], version: 2 } } });

    expect(await screen.findByText('Es sind keine Fragen eingetragen.')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Fragen speichern' })).toBeEnabled();
  });
});
