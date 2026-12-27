/**
 * Section „Import aus dem Altsystem“ of the page „Organisation“ (024 contracts/ui.md): switch with
 * renewed login; locked while the operator has configured no key.
 */
import { useEffect, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import {
  changeLegacyImportSetting,
  getLegacyImportSetting,
  type LegacyImportSetting,
} from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';

/** Messages of this section that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  KEY_MISSING:
    'Im Betrieb ist kein Schlüssel des Altsystems hinterlegt. Der Import lässt sich nicht einschalten.',
  STALE_VERSION: 'Der Schalter wurde inzwischen geändert. Der aktuelle Stand wurde geladen.',
};

/** Properties of the section. */
export interface LegacyImportSectionProps {
  /** Whether the administrator logged in again within the last minutes. */
  readonly renewed: boolean;
  /** Called when the server asks for a renewed login. */
  readonly onRenewalNeeded: () => void;
}

/**
 * The section.
 *
 * @param props the properties
 * @returns the section
 */
export function LegacyImportSection(props: LegacyImportSectionProps): React.JSX.Element {
  const { renewed, onRenewalNeeded } = props;
  const [loaded, setLoaded] = useState<LegacyImportSetting | undefined>(undefined);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    getLegacyImportSetting().then(
      (setting) => {
        if (active) {
          setLoaded(setting);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setFailure(adminProblemText(error));
        }
      },
    );
    return () => {
      active = false;
    };
  }, []);

  /**
   * Switches the import.
   *
   * @param enabled the new state
   */
  async function change(enabled: boolean): Promise<void> {
    if (loaded === undefined) {
      return;
    }
    setSaving(true);
    setMessage(undefined);
    setFailure(undefined);
    try {
      const stored = await changeLegacyImportSetting(enabled, loaded.version);
      setLoaded(stored);
      setMessage(
        stored.enabled
          ? 'Der Import aus dem Altsystem ist eingeschaltet.'
          : 'Der Import aus dem Altsystem ist ausgeschaltet.',
      );
    } catch (error: unknown) {
      if (error instanceof SessionEndedError) {
        return;
      }
      setFailure(adminProblemText(error, OVERRIDES));
      if (needsRenewal(error)) {
        onRenewalNeeded();
      } else {
        setLoaded(await getLegacyImportSetting());
      }
    } finally {
      setSaving(false);
    }
  }

  return (
    <section aria-labelledby="legacy-import-heading" className="box">
      <h2 id="legacy-import-heading">Import aus dem Altsystem</h2>
      <p>
        Vertrauenspersonen können ihre Mandate aus dem Altsystem VERA übernehmen, solange der Import
        eingeschaltet ist. Nach der Umstellung bitte wieder ausschalten.
      </p>
      {loaded === undefined && failure === undefined && <p aria-busy="true">Wird geladen …</p>}
      {loaded !== undefined && (
        <>
          {!loaded.keyConfigured && (
            <p role="note" className="notice">
              Im Betrieb ist kein Schlüssel hinterlegt.
            </p>
          )}
          <label>
            <input
              type="checkbox"
              checked={loaded.enabled}
              disabled={!renewed || saving || (!loaded.keyConfigured && !loaded.enabled)}
              onChange={(event) => {
                void change(event.target.checked);
              }}
            />
            Import aus dem Altsystem eingeschaltet
          </label>
          {!renewed && <p className="hint">Zum Ändern bitte zuerst erneut anmelden.</p>}
          {loaded.lastChangedAt !== undefined && (
            <p>
              Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von{' '}
              {loaded.lastChangedBy ?? 'unbekannt'}.
            </p>
          )}
        </>
      )}
      {message !== undefined && (
        <p role="status" className="success">
          {message}
        </p>
      )}
      {failure !== undefined && <p role="alert">{failure}</p>}
    </section>
  );
}
