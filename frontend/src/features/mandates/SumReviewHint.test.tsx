/**
 * Tests of the hint at a mandate whose insured sums are to be reviewed, with its dialog (040 US2,
 * US3, FR-005 to FR-008; contracts/ui.md).
 */
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MANDATE_ID, testMandate } from '../../test/mandates';
import { stubServer, type StubAnswer, type StubRequest } from '../../test/session';
import type { Mandate } from './mandateFormValues';
import { SumReviewHint } from './SumReviewHint';
import type { SumReview } from './sumReviewApi';

/** The address of the review. */
const REVIEW = `/api/mandates/${MANDATE_ID}/review`;

/** The last closed version of the mandate. */
const CLOSED = {
  number: 2,
  kind: 'INCREASE',
  validFrom: '2023-01-01',
  closedAt: '2023-12-01T10:00:00Z',
} as const;

/** A review that is due because of the period. */
const DUE: SumReview = {
  due: true,
  lastReviewedOn: '2023-12-01',
  deferredOn: null,
  openVersion: null,
  reasons: { overdueAfterYears: 3, harvestValue: null },
  yearsAfterReview: 1,
};

/** The state after the confirmation. */
const DEFERRED: SumReview = {
  due: false,
  lastReviewedOn: '2026-12-28',
  deferredOn: '2026-12-28',
  openVersion: null,
  reasons: { overdueAfterYears: null, harvestValue: null },
  yearsAfterReview: 1,
};

/**
 * Shows the hint like the mandate page, which keeps the changed mandate.
 *
 * @returns the hint and the version of the mandate
 */
function Page(): React.JSX.Element {
  const [mandate, setMandate] = useState<Mandate>(testMandate({ lastVersion: CLOSED }));
  return (
    <>
      <SumReviewHint mandate={mandate} onChanged={setMandate} />
      <output>Stand {mandate.version}</output>
    </>
  );
}

/**
 * Shows the hint with answers of the server that can change.
 *
 * @param review the state of the review
 * @param more further answers
 * @returns the answers and the recorded requests
 */
function show(
  review: SumReview,
  more: Readonly<Record<string, StubAnswer>> = {},
): { readonly answers: Record<string, StubAnswer>; readonly requests: StubRequest[] } {
  const answers: Record<string, StubAnswer> = {
    [`GET ${REVIEW}`]: { status: 200, body: review },
    ...more,
  };
  const requests = stubServer(answers);
  render(<Page />);
  return { answers, requests };
}

/**
 * Opens the dialog and presses its button for the confirmation.
 *
 * @param note the note, if one is entered
 */
async function confirm(note?: string): Promise<void> {
  await userEvent.click(await screen.findByRole('button', { name: 'Überprüft, keine Änderung' }));
  if (note !== undefined) {
    await userEvent.type(screen.getByLabelText('Vermerk'), note);
  }
  await userEvent.click(screen.getByRole('button', { name: 'Überprüfung bestätigen' }));
}

describe('SumReviewHint (040 US2)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('nennt letzte Überprüfung, Gründe und Quelle der Preise', async () => {
    show({
      ...DUE,
      reasons: {
        overdueAfterYears: 3,
        harvestValue: { deviationPercent: 25, pricesBefore: '2023-11', pricesNow: '2026-12' },
      },
    });

    expect(
      await screen.findByRole('region', { name: 'Versicherungssummen überprüfen' }),
    ).toHaveTextContent('Zuletzt überprüft am 01.12.2023.');
    expect(screen.getAllByRole('listitem')).toHaveLength(2);
    expect(screen.getByText(/LfL-Preistelegramm/)).toBeVisible();
  });

  it('verweist bei offener Version auf ihren Abschluss, ohne Schaltflächen', async () => {
    show({ ...DUE, openVersion: 3 });

    expect(await screen.findByText(/Version 3 ist in Bearbeitung/)).toHaveTextContent(
      'Mit ihrem Abschluss ist die Überprüfung erledigt.',
    );
    expect(screen.queryByRole('button')).toBeNull();
    expect(screen.queryByText(/LfL-Preistelegramm/)).toBeNull();
  });

  it('zeigt nichts, wenn keine Überprüfung fällig ist', async () => {
    const { requests } = show({ ...DEFERRED, deferredOn: null });

    await waitFor(() => {
      expect(requests).toHaveLength(1);
    });
    expect(screen.queryByText(/Versicherungssummen/)).toBeNull();
  });

  it('meldet, wenn der Stand nicht geladen werden konnte', async () => {
    show(DUE, { [`GET ${REVIEW}`]: { status: 500 } });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Ob die Versicherungssummen zu überprüfen sind, konnte nicht geladen werden.',
    );
  });

  it('legt eine neue Version an und lädt den Hinweis neu', async () => {
    const { answers } = show(DUE, {
      [`POST /api/mandates/${MANDATE_ID}/versions`]: {
        status: 200,
        body: testMandate({
          version: 3,
          lastVersion: CLOSED,
          openVersion: { number: 3, startedAt: '2026-12-28T10:00:00Z' },
        }),
      },
    });
    const button = await screen.findByRole('button', { name: 'Neue Version anlegen' });
    answers[`GET ${REVIEW}`] = { status: 200, body: { ...DUE, openVersion: 3 } };

    await userEvent.click(button);

    expect(await screen.findByText(/Version 3 ist in Bearbeitung/)).toBeVisible();
    expect(screen.getByText('Stand 3')).toBeVisible();
  });

  it('meldet, wenn die neue Version nicht angelegt werden konnte', async () => {
    show(DUE, { [`POST /api/mandates/${MANDATE_ID}/versions`]: { status: 500 } });

    await userEvent.click(await screen.findByRole('button', { name: 'Neue Version anlegen' }));

    expect(await screen.findByRole('alert')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Neue Version anlegen' })).toBeEnabled();
  });
});

describe('SumReviewDialog (040 US3)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('hält die Überprüfung mit Vermerk und Version fest', async () => {
    const { answers, requests } = show(DUE, {
      [`POST ${REVIEW}`]: {
        status: 200,
        body: testMandate({ version: 3, lastVersion: CLOSED }),
      },
    });
    await screen.findByRole('button', { name: 'Überprüft, keine Änderung' });
    answers[`GET ${REVIEW}`] = { status: 200, body: DEFERRED };

    await confirm('Mit dem Mitglied besprochen');

    expect(await screen.findByText('Die Überprüfung ist festgehalten.')).toBeVisible();
    expect(
      await screen.findByText(
        'Versicherungssummen zuletzt überprüft am 28.12.2026, keine Änderung.',
      ),
    ).toBeVisible();
    expect(screen.queryByRole('region')).toBeNull();
    expect(requests.find((r) => r.call === `POST ${REVIEW}`)?.body).toEqual({
      version: 2,
      confirmed: true,
      note: 'Mit dem Mitglied besprochen',
    });
  });

  it('nennt Mandat, Versicherungsnehmer und Folgen und ändert beim Abbrechen nichts', async () => {
    const { requests } = show(DUE);

    await userEvent.click(await screen.findByRole('button', { name: 'Überprüft, keine Änderung' }));

    const dialog = screen.getByRole('dialog');
    expect(dialog).toHaveTextContent(/Mandat 10042.*Mustermann/);
    expect(dialog).toHaveTextContent('Die Versicherungssummen bleiben unverändert.');
    expect(dialog).toHaveTextContent('Der Hinweis erscheint nach 1 Jahr wieder');
    expect(screen.getByLabelText('Vermerk')).toHaveValue('');
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(requests.some((r) => r.call.startsWith('POST'))).toBe(false);
  });

  it('verlangt einen Vermerk, ohne etwas zu senden', async () => {
    const { requests } = show(DUE);

    await confirm();

    expect(screen.getByText('Bitte einen Vermerk eintragen.')).toBeVisible();
    expect(screen.getByLabelText('Vermerk')).toHaveFocus();
    expect(screen.getByLabelText('Vermerk')).toHaveAttribute('aria-invalid', 'true');
    expect(requests.some((r) => r.call.startsWith('POST'))).toBe(false);
  });

  it('zeigt eine Ablehnung am Feld und behält den Vermerk', async () => {
    show(DUE, {
      [`POST ${REVIEW}`]: {
        status: 422,
        body: {
          status: 422,
          code: 'VALIDATION_FAILED',
          errors: [{ field: 'note', code: 'INVALID_CHARACTERS' }],
        },
      },
    });

    await confirm('besprochen');

    expect(await screen.findByText('Der Vermerk enthält unzulässige Zeichen.')).toBeVisible();
    expect(screen.getByLabelText('Vermerk')).toHaveValue('besprochen');
  });

  it.each([
    ['VERSION_OPEN', /Inzwischen ist eine Version in Bearbeitung/],
    ['REVIEW_NOT_DUE', /keine Überprüfung mehr fällig/],
  ])('erklärt den Konflikt %s', async (code, message) => {
    show(DUE, { [`POST ${REVIEW}`]: { status: 409, body: { status: 409, code } } });

    await confirm('besprochen');

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(screen.getByRole('button', { name: 'Überprüfung bestätigen' })).toBeEnabled();
  });
});
