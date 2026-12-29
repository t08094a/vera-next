/** Tests of the section „Zulassung als Versicherer“ (043 US3, FR-020 to FR-022; contracts/ui.md). */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import { LicenceSection } from './LicenceSection';

/** Path of the number. */
const PATH = '/api/admin/organisation/licence';

/** Before the first change. */
const NONE = { number: null, version: 0 };

/** A stored number. */
const STORED = {
  number: 'AB 12',
  version: 1,
  lastChangedAt: '2026-12-29T10:00:00Z',
  lastChangedBy: 'admin.a',
};

/**
 * Renders the section.
 *
 * @param loaded the stored number
 * @param answer the answer to a change
 * @param renewed whether the login is renewed
 * @returns requests, the callback for a renewed login and the field
 */
async function show(
  loaded: object,
  answer?: StubAnswer,
  renewed = true,
): Promise<{ requests: StubRequest[]; renewal: () => void; field: HTMLElement }> {
  const requests = stubServer({
    [`GET ${PATH}`]: { status: 200, body: loaded },
    ...(answer === undefined ? {} : { [`PUT ${PATH}`]: answer }),
  });
  const renewal = vi.fn();
  render(<LicenceSection renewed={renewed} onRenewalNeeded={renewal} />);
  return {
    requests,
    renewal,
    field: await screen.findByLabelText('Zulassungsnummer (freiwillig)'),
  };
}

/** Presses the button. */
async function save(): Promise<void> {
  await userEvent.click(screen.getByRole('button', { name: 'Zulassungsnummer speichern' }));
}

describe('LicenceSection (043 US3)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('speichert die Nummer und nennt die letzte Änderung (US3.2)', async () => {
    const { requests, field } = await show(NONE, { status: 200, body: STORED });
    expect(field).toHaveValue('');
    expect(field).not.toBeRequired();
    expect(screen.queryByText(/Zuletzt geändert/)).toBeNull();

    await userEvent.type(field, 'AB 12');
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Zulassungsnummer wurde gespeichert.',
    );
    expect(requests.at(-1)).toMatchObject({
      call: `PUT ${PATH}`,
      body: { number: 'AB 12', version: 0 },
    });
    expect(screen.getByText(/Zuletzt geändert am .* von admin\.a/)).toBeVisible();
  });

  it('entfernt die Nummer (US3.3)', async () => {
    const { requests, field } = await show(STORED, {
      status: 200,
      body: { ...STORED, number: null, version: 2 },
    });
    expect(field).toHaveValue('AB 12');
    await userEvent.clear(field);
    await save();

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Die Zulassungsnummer wurde entfernt.',
    );
    expect(requests.at(-1)?.body).toEqual({ number: null, version: 1 });
  });

  it('sperrt das Speichern ohne erneute Anmeldung', async () => {
    await show(NONE, undefined, false);

    expect(screen.getByRole('button', { name: 'Zulassungsnummer speichern' })).toBeDisabled();
    expect(screen.getByText('Zum Ändern bitte zuerst erneut anmelden.')).toBeVisible();
  });

  it.each([
    ['TOO_LONG', 'Höchstens 60 Zeichen.'],
    ['INVALID_CHARACTERS', 'Erlaubt sind Buchstaben, Ziffern, Leerzeichen und . - / ( ).'],
  ])('nennt Fehler am Feld: %s (FR-020)', async (code, text) => {
    const { field } = await show(NONE, {
      status: 422,
      body: { status: 422, code: 'VALIDATION_FAILED', errors: [{ field: 'number', code }] },
    });
    await userEvent.type(field, 'x');
    await save();

    await waitFor(() => {
      expect(field).toHaveAttribute('aria-invalid', 'true');
    });
    expect(field).toHaveAccessibleDescription(new RegExp(`${text.replace(/[.()]/g, '\\$&')}$`));
    expect(field).toHaveValue('x');
  });

  it('lädt nach STALE_VERSION den aktuellen Stand (US3.4)', async () => {
    const answers: Record<string, StubAnswer> = {
      [`GET ${PATH}`]: { status: 200, body: NONE },
      [`PUT ${PATH}`]: { status: 409, body: { status: 409, code: 'STALE_VERSION' } },
    };
    stubServer(answers);
    render(<LicenceSection renewed onRenewalNeeded={vi.fn()} />);
    const field = await screen.findByLabelText('Zulassungsnummer (freiwillig)');
    await userEvent.type(field, 'meine');
    vi.unstubAllGlobals();
    stubServer({ ...answers, [`GET ${PATH}`]: { status: 200, body: STORED } });
    await save();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Die Zulassungsnummer wurde inzwischen geändert. Der aktuelle Stand wurde geladen.',
    );
    await waitFor(() => {
      expect(screen.getByLabelText('Zulassungsnummer (freiwillig)')).toHaveValue('AB 12');
    });
  });

  it('meldet eine abgelaufene erneute Anmeldung und behält die Eingabe', async () => {
    const { renewal, field } = await show(NONE, {
      status: 403,
      body: { status: 403, code: 'REAUTHENTICATION_REQUIRED' },
    });
    await userEvent.type(field, '1');
    await save();

    expect(await screen.findByRole('alert')).toHaveTextContent('erneut an');
    expect(renewal).toHaveBeenCalled();
    expect(field).toHaveValue('1');
  });

  it('meldet, wenn die Nummer nicht geladen werden kann', async () => {
    stubServer({ [`GET ${PATH}`]: { status: 500 } });
    render(<LicenceSection renewed onRenewalNeeded={vi.fn()} />);

    expect(await screen.findByRole('alert')).toBeVisible();
    expect(screen.queryByRole('textbox')).toBeNull();
  });
});
