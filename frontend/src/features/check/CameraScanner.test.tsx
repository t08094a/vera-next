/** Tests of the camera (047 US3, FR-011, FR-012; plan T-P8, T-P9; contracts/ui.md). */
import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { StrictMode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CameraScanner } from './CameraScanner';

/** What the stubbed decoder does. */
const decoder = vi.hoisted(() => ({
  /** Runs the loop once, as a new picture does. */
  frame: undefined as (() => void) | undefined,
  readFrame: vi.fn<() => Promise<string | undefined>>(),
  stop: vi.fn(),
  stopLoop: vi.fn(),
}));

vi.mock('qr/dom.js', () => ({
  QRCanvas: vi.fn(),
  QRCamera: class {
    readFrame = decoder.readFrame;
    stop = decoder.stop;
  },
  /**
   * Keeps the callback for the test.
   *
   * @param callback called for every picture
   * @returns a function that ends the loop
   */
  frameLoop: (callback: () => void) => {
    decoder.frame = callback;
    return decoder.stopLoop;
  },
}));

/** Switches the stubbed camera off. */
const stopTrack = vi.fn();

/** Asks for the stubbed camera. */
const getUserMedia = vi.fn<(constraints: MediaStreamConstraints) => Promise<MediaStream>>();

/**
 * The picture of the stubbed camera.
 *
 * @returns the picture
 */
function stream(): MediaStream {
  const track = { stop: stopTrack } as unknown as MediaStreamTrack;
  const picture = new EventTarget() as MediaStream;
  picture.getTracks = vi.fn(() => [track]);
  return picture;
}

/** Content of a QR code of VERA. */
const CONTENT = `https://vera.example.org/pruefung#10042.3.${'0A'.repeat(16)}`;

/** What the page is told. */
const told = { onScan: vi.fn(), onForeign: vi.fn(), onProblem: vi.fn(), onCancel: vi.fn() };

/**
 * Lets the browser have this camera.
 *
 * @param mediaDevices the cameras, or `undefined` as in a browser without
 */
function stubDevices(mediaDevices: { getUserMedia: typeof getUserMedia } | undefined): void {
  Object.defineProperty(navigator, 'mediaDevices', { value: mediaDevices, configurable: true });
}

/** Shows a new picture and waits until it is decoded. */
async function nextFrame(): Promise<void> {
  await waitFor(() => {
    expect(decoder.frame).toBeDefined();
  });
  await act(async () => {
    decoder.frame?.();
    await Promise.resolve();
  });
}

beforeEach(() => {
  vi.clearAllMocks();
  decoder.frame = undefined;
  decoder.readFrame.mockResolvedValue(undefined);
  getUserMedia.mockResolvedValue(stream());
  stubDevices({ getUserMedia });
});

afterEach(() => {
  Reflect.deleteProperty(navigator, 'mediaDevices');
});

describe('CameraScanner', () => {
  it('meldet den ersten QR-Code einmal und schaltet die Kamera vorher aus', async () => {
    render(<CameraScanner {...told} />);
    expect(screen.getByText('Halten Sie den QR-Code vor die Kamera.')).toBeVisible();
    await nextFrame();
    expect(told.onScan).not.toHaveBeenCalled();
    expect(getUserMedia).toHaveBeenCalledWith(
      expect.objectContaining({
        audio: false,
        video: expect.objectContaining({ facingMode: 'environment' }) as unknown,
      }),
    );

    told.onScan.mockImplementation(() => {
      expect(decoder.stop).toHaveBeenCalledOnce();
    });
    decoder.readFrame.mockResolvedValue(CONTENT);
    await nextFrame();
    await nextFrame();

    expect(told.onScan).toHaveBeenCalledExactlyOnceWith(CONTENT);
    expect(decoder.stopLoop).toHaveBeenCalledOnce();
  });

  it('meldet einen fremden QR-Code nur einmal und scannt weiter', async () => {
    render(<CameraScanner {...told} />);
    decoder.readFrame.mockResolvedValue('https://example.org/');
    await nextFrame();
    await nextFrame();
    expect(told.onForeign).toHaveBeenCalledExactlyOnceWith();
    decoder.readFrame.mockResolvedValue('WIFI:S:Hof;;');
    await nextFrame();

    expect(told.onForeign).toHaveBeenCalledTimes(2);
    expect(told.onScan).not.toHaveBeenCalled();
    expect(decoder.stop).not.toHaveBeenCalled();

    decoder.readFrame.mockResolvedValue(CONTENT);
    await nextFrame();
    expect(told.onScan).toHaveBeenCalledExactlyOnceWith(CONTENT);
  });

  it('liest nach einem unlesbaren Bild weiter, aber nie zwei zugleich', async () => {
    decoder.readFrame.mockRejectedValueOnce(new Error('unreadable'));
    render(<CameraScanner {...told} />);
    await nextFrame();
    decoder.readFrame.mockReturnValueOnce(new Promise(() => undefined));
    await nextFrame();
    await nextFrame();

    expect(decoder.readFrame).toHaveBeenCalledTimes(2);
    expect(told.onProblem).not.toHaveBeenCalled();
  });

  it('schaltet die Kamera beim Verlassen aus, auch wenn sie sich gerade erst öffnet', async () => {
    const shown = render(<CameraScanner {...told} />);
    await nextFrame();
    shown.unmount();
    expect(decoder.stop).toHaveBeenCalledOnce();

    let open: ((stream: MediaStream) => void) | undefined;
    getUserMedia.mockReturnValue(
      new Promise((resolve) => {
        open = resolve;
      }),
    );
    const early = render(<CameraScanner {...told} />);
    await waitFor(() => {
      expect(open).toBeDefined();
    });
    early.unmount();
    open?.(stream());
    await waitFor(() => {
      expect(stopTrack).toHaveBeenCalledOnce();
    });
    expect(told.onProblem).not.toHaveBeenCalled();
  });

  it('lässt nach doppeltem Start nur eine Kamera laufen', async () => {
    render(
      <StrictMode>
        <CameraScanner {...told} />
      </StrictMode>,
    );
    await nextFrame();

    await waitFor(() => {
      expect(stopTrack).toHaveBeenCalledOnce();
    });
    expect(getUserMedia).toHaveBeenCalledTimes(2);
  });

  it.each([
    [
      'NotAllowedError',
      'Der Zugriff auf die Kamera ist nicht erlaubt. Bitte erlauben Sie ihn im Browser oder nutzen Sie das Eingabefeld.',
    ],
    ['NotFoundError', 'Es ist keine Kamera verfügbar. Bitte nutzen Sie das Eingabefeld.'],
  ])('nennt den Grund ohne Kamera: %s', async (name, text) => {
    getUserMedia.mockRejectedValue(new DOMException('refused', name));

    render(<CameraScanner {...told} />);

    await waitFor(() => {
      expect(told.onProblem).toHaveBeenCalledExactlyOnceWith(text);
    });
  });

  it('kennt Browser ohne Kamerazugriff', async () => {
    stubDevices(undefined);

    render(<CameraScanner {...told} />);

    await waitFor(() => {
      expect(told.onProblem).toHaveBeenCalledExactlyOnceWith(
        'Es ist keine Kamera verfügbar. Bitte nutzen Sie das Eingabefeld.',
      );
    });
  });

  it('meldet „Abbrechen“', async () => {
    render(<CameraScanner {...told} />);

    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    expect(told.onCancel).toHaveBeenCalledOnce();
  });
});
