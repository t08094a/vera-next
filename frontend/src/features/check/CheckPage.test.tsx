/** Tests of the check page (047 US2 to US4, FR-007 to FR-014; contracts/ui.md). */
import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { officeSession } from '../../test/officeNotices';
import { holdAnswer, renderPage, stubServer, type StubAnswer } from '../../test/session';
import type { CheckedCertificate } from './checkApi';
import { hasPendingCheck, takePendingCheck, watchCheckLink } from './checkLink';
import { CheckPage } from './CheckPage';

/** An invented check code. */
const CODE = '10042.3.8D7B939A1BBE3AAEE08B822D64D4E576';

/** The request of a check. */
const CHECK = 'POST /api/office/checks';

/** The request of a check of an old code. */
const LEGACY_CHECK = 'POST /api/office/legacy-checks';

/** Receives the callbacks of the stubbed camera. */
const camera = vi.hoisted(() => ({
  scan: undefined as ((text: string) => void) | undefined,
  foreign: undefined as (() => void) | undefined,
  fail: undefined as ((text: string) => void) | undefined,
}));

vi.mock('./CameraScanner', () => ({
  /**
   * Stands in for the camera.
   *
   * @param props what the page is told
   * @param props.onScan a QR code of VERA was read
   * @param props.onForeign another QR code was read
   * @param props.onProblem there is no camera
   * @param props.onCancel the user stops
   * @returns only „Abbrechen“
   */
  CameraScanner: (props: {
    onScan: (text: string) => void;
    onForeign: () => void;
    onProblem: (text: string) => void;
    onCancel: () => void;
  }) => {
    camera.scan = props.onScan;
    camera.foreign = props.onForeign;
    camera.fail = props.onProblem;
    return (
      <button type="button" onClick={props.onCancel}>
        Abbrechen
      </button>
    );
  },
}));

/**
 * The answer for a genuine code.
 *
 * @param extra fields to change
 * @returns the answer
 */
function genuine(extra: Partial<CheckedCertificate> = {}): StubAnswer {
  const certificate: CheckedCertificate = {
    mandateNumber: 10042,
    versionNumber: 3,
    policyholderName: 'Erika Beispiel',
    totalSum: '417000.00',
    positionCount: 37,
    validFrom: '2026-12-01',
    closedAt: '2026-11-29T09:00:00Z',
    currentVersion: 3,
    liftedAt: null,
    contractEndsOn: null,
    ...extra,
  };
  return { status: 200, body: { result: 'GENUINE', certificate } };
}

/** The answer for every other code. */
const NOT_GENUINE: StubAnswer = {
  status: 200,
  body: { result: 'NOT_GENUINE', certificate: null },
};

/**
 * A refusal of the server.
 *
 * @param status the status
 * @param code the code
 * @returns the answer
 */
function problem(status: number, code: string): StubAnswer {
  return { status, body: { status, code, correlationId: 'c' } };
}

/**
 * Shows the page.
 *
 * @returns when the session is loaded
 */
function open(): Promise<void> {
  return renderPage(<CheckPage />, 'Versicherungsschein prüfen');
}

/**
 * The field for the hand scanner.
 *
 * @returns the field
 */
function field(): HTMLElement {
  return screen.getByRole('textbox', { name: 'Inhalt des QR-Codes' });
}

/**
 * The region with the result.
 *
 * @returns the region
 */
function result(): HTMLElement {
  return screen.getByRole('status');
}

afterEach(() => {
  vi.unstubAllGlobals();
  takePendingCheck();
  window.history.replaceState(null, '', '/');
});

describe('CheckPage', () => {
  it('prüft die Eingabe des Handscanners mit der Eingabetaste und ist bereit für die nächste', async () => {
    const requests = stubServer({ ...officeSession('OFFICE_CLERK'), [CHECK]: genuine() });
    await open();
    await waitFor(() => {
      expect(field()).toHaveFocus();
    });

    await userEvent.keyboard(`https://vera.example/pruefung#${CODE.toLowerCase()}{Enter}`);

    const box = await screen.findByRole('region', { name: 'Geprüfter Versicherungsschein' });
    expect(result()).toContainElement(box);
    expect(box).toHaveTextContent('Echt: VERA hat diesen Versicherungsschein ausgestellt.');
    expect(
      within(box)
        .getAllByRole('definition')
        .map((value) => value.textContent),
    ).toEqual([
      '10042',
      'Erika Beispiel',
      '417.000,00 €',
      '37',
      '3',
      '01.12.2026',
      '29.11.2026, 10:00',
    ]);
    expect(box).toHaveTextContent(
      'Bitte vergleichen Sie diese Angaben mit dem Ausdruck. Der QR-Code allein sagt nichts über den übrigen Text.',
    );
    expect(box.querySelector('.warning')).toBeNull();
    expect(requests.find(({ call }) => call === CHECK)?.body).toEqual({ code: CODE });
    expect(field()).toHaveValue('');
    expect(field()).toHaveFocus();
  });

  it.each([
    [{ currentVersion: 4 }, 'Dieser Ausdruck ist nicht mehr aktuell. Inzwischen gilt Version 4.'],
    [
      { currentVersion: 2, liftedAt: '2026-12-05T10:00:00Z' },
      'Diese Version ist am 05.12.2026 aufgehoben worden und gilt nicht mehr.',
    ],
    [
      { contractEndsOn: '2999-12-31' },
      'Das Mandat ist gekündigt. Der Vertrag endet am 31.12.2999.',
    ],
    [
      { contractEndsOn: '2020-12-31' },
      'Das Mandat ist gekündigt. Der Vertrag endete am 31.12.2020.',
    ],
  ])('nennt, was sich seit dem Ausdruck geändert hat: %o', async (extra, text) => {
    stubServer({ ...officeSession(), [CHECK]: genuine(extra) });
    await open();

    await userEvent.type(field(), `${CODE}{Enter}`);

    const warning = await screen.findByText(text);
    expect(warning).toHaveClass('warning');
    expect(result().querySelectorAll('.warning')).toHaveLength(1);
  });

  it('nennt bei einem falschen Code keinen Grund', async () => {
    stubServer({ ...officeSession(), [CHECK]: NOT_GENUINE });
    await open();

    await userEvent.type(field(), CODE);
    await userEvent.click(screen.getByRole('button', { name: 'Prüfen' }));

    expect(
      await screen.findByText(
        'Nicht bestätigt: Zu diesem QR-Code gibt es in VERA keinen passenden Versicherungsschein. Er kann gefälscht sein, oder das Mandat ist inzwischen gelöscht.',
      ),
    ).toHaveClass('failure');
  });

  it('überträgt fremde Inhalte nicht', async () => {
    const requests = stubServer(officeSession());
    await open();

    await userEvent.type(field(), 'https://example.org/{Enter}');

    expect(result()).toHaveTextContent('Das ist kein Prüfcode von VERA.');
    await userEvent.type(field(), '  {Enter}');
    expect(requests.filter(({ call }) => call.startsWith('POST'))).toEqual([]);
  });

  it.each([
    [
      429,
      'USAGE_LIMIT_EXCEEDED',
      'Zu viele Prüfungen. Bitte versuchen Sie es in 10 Minuten erneut.',
    ],
    [
      409,
      'CHECK_NOT_POSSIBLE',
      'Dieser Versicherungsschein lässt sich derzeit nicht prüfen. Bitte versuchen Sie es später erneut.',
    ],
    [500, 'INTERNAL_ERROR', 'Die Prüfung hat nicht geklappt. Bitte versuchen Sie es erneut.'],
  ])('erklärt eine Ablehnung: %i %s', async (status, code, text) => {
    stubServer({ ...officeSession(), [CHECK]: problem(status, code) });
    await open();

    await userEvent.type(field(), `${CODE}{Enter}`);

    expect(await screen.findByText(text)).toHaveClass('failure');
  });

  it('prüft einen geöffneten Link sofort und genau einmal', async () => {
    const requests = stubServer({ ...officeSession(), [CHECK]: genuine() });
    window.history.replaceState(null, '', `/pruefung#${CODE}`);
    watchCheckLink()();

    await open();

    await screen.findByRole('region', { name: 'Geprüfter Versicherungsschein' });
    expect(requests.filter(({ call }) => call === CHECK)).toHaveLength(1);
    expect(hasPendingCheck()).toBe(false);
  });

  it('zeigt nur das Ergebnis der neuesten Prüfung', async () => {
    stubServer({ ...officeSession(), [CHECK]: genuine() });
    const release = holdAnswer(CHECK);
    await open();
    await userEvent.type(field(), `${CODE}{Enter}`);
    expect(result()).toHaveTextContent('Wird geprüft …');

    await userEvent.type(field(), 'fremd{Enter}');
    release();
    await act(async () => {
      await Promise.resolve();
    });

    await waitFor(() => {
      expect(result()).toHaveTextContent('Das ist kein Prüfcode von VERA.');
    });
    expect(screen.queryByText(/Echt/)).toBeNull();
  });

  it('sagt anderen Konten nur, wer prüft, und verwirft die Prüfdaten', async () => {
    const requests = stubServer({
      'GET /api/auth/session': {
        status: 200,
        body: { step: 'AUTHENTICATED', username: 'vp.a', roles: ['TRUSTED_PERSON'] },
      },
    });
    window.history.replaceState(null, '', `/pruefung#${CODE}`);
    watchCheckLink()();

    await open();

    expect(screen.getByText('Prüfcodes prüft nur die Geschäftsstelle.')).toBeVisible();
    expect(screen.queryByRole('textbox')).toBeNull();
    expect(hasPendingCheck()).toBe(false);
    expect(requests.map(({ call }) => call)).not.toContain(CHECK);
  });

  it('scannt mit der Kamera, zeigt Probleme und lässt sich abbrechen', async () => {
    stubServer({ ...officeSession(), [CHECK]: NOT_GENUINE });
    await open();
    /**
     * The button that starts the camera.
     *
     * @returns the button
     */
    const start = (): HTMLElement => screen.getByRole('button', { name: 'Mit Kamera scannen' });

    await userEvent.click(start());
    act(() => {
      camera.foreign?.();
    });
    expect(result()).toHaveTextContent(/^Das ist kein Prüfcode von VERA/);
    expect(screen.getByRole('button', { name: 'Abbrechen' })).toBeVisible();
    act(() => {
      camera.scan?.(CODE);
    });
    expect(await screen.findByText(/^Nicht bestätigt/)).toBeVisible();

    await userEvent.click(start());
    expect(result()).toBeEmptyDOMElement();
    act(() => {
      camera.fail?.('Es ist keine Kamera verfügbar.');
    });
    expect(result()).toHaveTextContent('Es ist keine Kamera verfügbar.');

    await userEvent.click(start());
    expect(screen.queryByRole('button', { name: 'Mit Kamera scannen' })).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));
    expect(start()).toBeVisible();
  });
});

describe('LegacyCheckForm', () => {
  /**
   * Fills the form and sends it.
   *
   * @param totalSum the total
   * @param positions the number of positions
   * @param code the code
   */
  async function send(totalSum: string, positions: string, code: string): Promise<void> {
    for (const [name, value] of [
      ['Gesamtsumme in Euro', totalSum],
      ['Anzahl der Positionen', positions],
      ['Prüfcode', code],
    ] as const) {
      const input = screen.getByRole('textbox', { name });
      await userEvent.clear(input);
      if (value !== '') {
        await userEvent.type(input, value);
      }
    }
    await userEvent.click(screen.getByRole('button', { name: 'Alten Prüfcode prüfen' }));
  }

  it.each(['417.000', '417000', '417.000,00'])('prüft %s und nennt die Schwäche', async (sum) => {
    const requests = stubServer({
      ...officeSession(),
      [LEGACY_CHECK]: { status: 200, body: { result: 'GENUINE' } },
    });
    await open();

    await send(sum, '37', '829fe 84539 f5860 69d62');

    expect(await screen.findByText('Prüfcode passt (altes Verfahren).')).toHaveClass('success');
    expect(result()).toHaveTextContent('nicht Mandatsnummer, Name und Datum');
    expect(requests.find(({ call }) => call === LEGACY_CHECK)?.body).toEqual({
      totalSum: 417000,
      positionCount: 37,
      code: '829FE84539F586069D62',
    });
  });

  it.each([
    [
      { status: 200, body: { result: 'NOT_GENUINE' } },
      'Prüfcode passt nicht (altes Verfahren). Bitte prüfen Sie Ihre Eingaben.',
    ],
    [
      problem(409, 'LEGACY_CHECK_UNAVAILABLE'),
      'Prüfcodes aus dem Altsystem können hier nicht geprüft werden. Bitte wenden Sie sich an den Betreiber.',
    ],
  ])('zeigt die Ablehnung %#', async (answer, text) => {
    stubServer({ ...officeSession(), [LEGACY_CHECK]: answer });
    await open();

    await send('417000', '37', '829FE84539F586069D62');

    expect(await screen.findByText(text)).toHaveClass('failure');
  });

  it('nennt Fehler am Feld und fragt den Server nicht', async () => {
    const requests = stubServer(officeSession());
    await open();

    await send('417.000,50', '0', '829FE');
    for (const name of ['Gesamtsumme in Euro', 'Anzahl der Positionen', 'Prüfcode']) {
      expect(screen.getByRole('textbox', { name })).toHaveAttribute('aria-invalid', 'true');
    }
    await send('1000000000', '10001', '');

    expect(screen.getAllByRole('alert')).toHaveLength(3);
    expect(requests.filter(({ call }) => call.startsWith('POST'))).toEqual([]);
  });
});
