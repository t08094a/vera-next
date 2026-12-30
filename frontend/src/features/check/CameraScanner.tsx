/**
 * Reads a QR code with the camera (047 US3, FR-011; research R6).
 *
 * Pictures stay in this component: they are decoded in the browser, never sent and never stored.
 * The camera runs only while the component is shown. The decoder is loaded on first use.
 */
import { useEffect, useRef, type RefObject } from 'react';
import { findCheckCode } from './checkCode';

/** What the user reads if the camera cannot be used (contracts/ui.md). */
const DENIED =
  'Der Zugriff auf die Kamera ist nicht erlaubt. Bitte erlauben Sie ihn im Browser oder nutzen Sie das Eingabefeld.';
const NO_CAMERA = 'Es ist keine Kamera verfügbar. Bitte nutzen Sie das Eingabefeld.';

/** Preferred width of the picture: enough for the small code of a whole page. */
const PICTURE_WIDTH = 1920;

/** Who is told what happened. */
interface Receiver {
  /** Called once with the content of the first QR code that has a check code. */
  readonly onScan: (text: string) => void;
  /** Called for another QR code, not again while the same one stays in the picture (US3). */
  readonly onForeign: () => void;
  /** Called once if the camera cannot be used. */
  readonly onProblem: (text: string) => void;
}

/**
 * Opens the camera and reads until the first check code or until it is stopped.
 *
 * @param video shows the picture
 * @param receiver told about the code or the problem; read when it happens
 * @returns a function that switches the camera off
 */
function scan(video: HTMLVideoElement, receiver: RefObject<Receiver>): () => void {
  let stop: (() => void) | undefined;
  let stopped = false;

  /** Switches the camera off; also one that is only just opening. */
  function end(): void {
    stopped = true;
    stop?.();
  }

  /** Opens the camera and starts reading. */
  async function start(): Promise<void> {
    const { frameLoop, QRCamera, QRCanvas } = await import('qr/dom.js');
    const stream = await openCamera();
    if (stopped) {
      stopTracks(stream);
      return;
    }
    const camera = new QRCamera(video, stream);
    const canvas = new QRCanvas({}, { cropToSquare: false, async: true });
    let reading = false;
    let foreign: string | undefined;
    const stopLoop = frameLoop(() => {
      if (reading) {
        return;
      }
      reading = true;
      camera.readFrame(canvas, true).then(
        (result) => {
          reading = false;
          if (stopped || typeof result !== 'string' || result === foreign) {
            return;
          }
          if (findCheckCode(result) === undefined) {
            foreign = result;
            receiver.current.onForeign();
            return;
          }
          end();
          receiver.current.onScan(result);
        },
        () => {
          // A frame that cannot be read; the next one follows.
          reading = false;
        },
      );
    });
    /** Ends reading, then the picture. */
    stop = (): void => {
      stopLoop();
      camera.stop();
      video.srcObject = null;
    };
  }

  start().catch((error: unknown) => {
    if (!stopped) {
      end();
      const denied = error instanceof DOMException && error.name === 'NotAllowedError';
      receiver.current.onProblem(denied ? DENIED : NO_CAMERA);
    }
  });
  return end;
}

/**
 * Asks for the camera at the back, if there is one.
 *
 * @returns the picture of the camera
 * @throws {DOMException} if it is refused or missing
 */
function openCamera(): Promise<MediaStream> {
  // Missing in old browsers and without HTTPS, although the type says otherwise.
  const devices = navigator.mediaDevices as MediaDevices | undefined;
  if (devices === undefined) {
    return Promise.reject(new DOMException('No camera', 'NotFoundError'));
  }
  return devices.getUserMedia({
    audio: false,
    video: { facingMode: 'environment', width: { ideal: PICTURE_WIDTH } },
  });
}

/**
 * Switches a camera off.
 *
 * @param stream its picture
 */
function stopTracks(stream: MediaStream): void {
  for (const track of stream.getTracks()) {
    track.stop();
  }
}

/**
 * The picture of the camera with „Abbrechen“.
 *
 * @param props the properties
 * @param props.onScan called once with the content of the first check code; the camera is off then
 * @param props.onForeign called for a QR code without check code; the camera goes on
 * @param props.onProblem called once if the camera cannot be used
 * @param props.onCancel called by „Abbrechen“
 * @returns the picture
 */
export function CameraScanner({
  onScan,
  onForeign,
  onProblem,
  onCancel,
}: Receiver & { readonly onCancel: () => void }): React.JSX.Element {
  const video = useRef<HTMLVideoElement>(null);
  const receiver = useRef<Receiver>({ onScan, onForeign, onProblem });

  useEffect(() => {
    receiver.current = { onScan, onForeign, onProblem };
  }, [onScan, onForeign, onProblem]);

  useEffect(() => {
    if (video.current === null) {
      return undefined;
    }
    return scan(video.current, receiver);
  }, []);

  return (
    <div className="camera">
      <p>Halten Sie den QR-Code vor die Kamera.</p>
      <video ref={video} muted autoPlay playsInline aria-label="Bild der Kamera" />
      <div className="actions">
        <button type="button" onClick={onCancel}>
          Abbrechen
        </button>
      </div>
    </div>
  );
}
