/**
 * Page `/pruefung`: the office checks a presented insurance certificate (047 US2 to US4, FR-006 to
 * FR-014; contracts/ui.md).
 *
 * A link, a hand scanner and the camera lead to the same check. Everyone else only reads that the
 * office checks; the server enforces the same. Results live only in the state of this page.
 */
import { useCallback, useEffect, useRef, useState, type SyntheticEvent } from 'react';
import { isOffice } from '../../app/Router';
import { useSession } from '../../app/SessionContext';
import { SessionEndedError } from '../../shared/api/client';
import { CameraScanner } from './CameraScanner';
import { checkCertificate, checkLegacyCertificate, checkProblem } from './checkApi';
import { findCheckCode } from './checkCode';
import { takePendingCheck, usePendingCheck } from './checkLink';
import { CheckResult, type CheckOutcome } from './CheckResult';
import { LegacyCheckForm } from './LegacyCheckForm';

/**
 * The page, for every logged in account.
 *
 * @returns the page
 */
export function CheckPage(): React.JSX.Element {
  const { state } = useSession();
  if (state === undefined) {
    return <></>;
  }
  return (
    <>
      <h1>Versicherungsschein prüfen</h1>
      {isOffice(state) ? <Checks /> : <OfficeOnly />}
    </>
  );
}

/**
 * What accounts without a role of the office read; a waiting check is dropped without a request.
 *
 * @returns the text
 */
function OfficeOnly(): React.JSX.Element {
  const waiting = usePendingCheck();
  useEffect(() => {
    if (waiting) {
      takePendingCheck();
    }
  }, [waiting]);
  return <p className="notice">Prüfcodes prüft nur die Geschäftsstelle.</p>;
}

/** The last result and the ways to a new one. */
interface Checking {
  readonly outcome: CheckOutcome | undefined;
  /** Shows a result without a request. */
  readonly show: (outcome: CheckOutcome | undefined) => void;
  /** Starts a check; its result replaces the last one. */
  readonly start: (check: () => Promise<CheckOutcome>) => void;
}

/**
 * Runs checks; only the result of the newest one is shown.
 *
 * @returns the last result and the ways to a new one
 */
function useChecking(): Checking {
  const [outcome, setOutcome] = useState<CheckOutcome | undefined>(undefined);
  const newest = useRef(0);

  const show = useCallback((next: CheckOutcome | undefined): void => {
    newest.current += 1;
    setOutcome(next);
  }, []);

  const start = useCallback(
    (check: () => Promise<CheckOutcome>): void => {
      show({ kind: 'RUNNING' });
      const own = newest.current;

      /**
       * Shows the result unless a newer check has started since.
       *
       * @param result the result
       */
      function finish(result: CheckOutcome): void {
        if (own === newest.current) {
          setOutcome(result);
        }
      }
      check().then(finish, (error: unknown) => {
        // The browser is already on its way to the login page.
        if (!(error instanceof SessionEndedError)) {
          finish({ kind: 'PROBLEM', text: checkProblem(error) });
        }
      });
    },
    [show],
  );
  return { outcome, show, start };
}

/**
 * The ways to check a certificate and the result.
 *
 * @returns the content of the page for the office
 */
function Checks(): React.JSX.Element {
  const { outcome, show, start } = useChecking();
  const [text, setText] = useState('');
  const [scanning, setScanning] = useState(false);
  const field = useRef<HTMLInputElement>(null);
  const waiting = usePendingCheck();
  const busy = outcome?.kind === 'RUNNING';

  /** Checks the content of a QR code, wherever it comes from. */
  const checkText = useCallback(
    (content: string): void => {
      const code = findCheckCode(content);
      if (code === undefined) {
        show({ kind: 'NO_CODE' });
        return;
      }
      start(async () => {
        const certificate = await checkCertificate(code);
        return certificate === null ? { kind: 'NOT_GENUINE' } : { kind: 'GENUINE', certificate };
      });
    },
    [show, start],
  );

  // An opened link is checked at once; taken only once, also if the effect runs twice.
  useEffect(() => {
    const content = waiting ? takePendingCheck() : undefined;
    if (content !== undefined) {
      checkText(content);
    }
  }, [waiting, checkText]);

  // Ready for the hand scanner as soon as the page is open.
  useEffect(() => {
    field.current?.focus();
  }, []);

  /**
   * Checks what was typed or scanned and is ready for the next certificate (FR-008).
   *
   * @param event the submit event
   */
  function submit(event: SyntheticEvent<HTMLFormElement>): void {
    event.preventDefault();
    if (text.trim() !== '') {
      checkText(text);
      setText('');
    }
    field.current?.focus();
  }

  return (
    <>
      <CheckResult outcome={outcome} />
      <section className="box" aria-labelledby="qr-heading">
        <h2 id="qr-heading">QR-Code</h2>
        <p id="qr-hint" className="hint">
          Scannen Sie den QR-Code oben rechts auf dem Ausdruck mit einem Handscanner oder mit der
          Kamera.
        </p>
        <form onSubmit={submit}>
          <div className="field">
            <label htmlFor="qr-text">Inhalt des QR-Codes</label>
            <input
              id="qr-text"
              ref={field}
              value={text}
              autoComplete="off"
              autoCapitalize="none"
              spellCheck={false}
              aria-describedby="qr-hint"
              onChange={(event) => {
                setText(event.target.value);
              }}
            />
          </div>
          <div className="actions">
            <button type="submit" className="primary">
              Prüfen
            </button>
            {!scanning && (
              <button
                type="button"
                onClick={() => {
                  show(undefined);
                  setScanning(true);
                }}
              >
                Mit Kamera scannen
              </button>
            )}
          </div>
        </form>
        {scanning && (
          <CameraScanner
            onScan={(content) => {
              setScanning(false);
              checkText(content);
            }}
            onForeign={() => {
              show({ kind: 'NO_CODE' });
            }}
            onProblem={(problem) => {
              setScanning(false);
              show({ kind: 'PROBLEM', text: problem });
            }}
            onCancel={() => {
              setScanning(false);
            }}
          />
        )}
      </section>
      <LegacyCheckForm
        busy={busy}
        onCheck={(certificate) => {
          start(async () => ({
            kind: 'LEGACY',
            genuine: await checkLegacyCertificate(certificate),
          }));
        }}
      />
    </>
  );
}
