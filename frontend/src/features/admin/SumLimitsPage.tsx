/**
 * Page "Prüfgrenzen" of the administration (013 US3, FR-010, FR-011; contracts/ui.md).
 *
 * Shows the fixed limits of the single values and lets administrators change the highest share
 * of the clearance and salvage costs. Saving needs a renewed login; the server keeps a version and
 * the history on the page "Organisation".
 */
import { useEffect, useId, useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { AdminNav } from './AdminNav';
import { changeSumLimits, getAdminSumLimits, type AdminSumLimits } from './organisationApi';
import { adminProblemText, needsRenewal } from './problems';

/** Messages of this page that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte den Höchstanteil prüfen.',
  STALE_VERSION:
    'Der Höchstanteil wurde inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** Messages of the field errors of the share. */
const FIELD_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte einen Prozentwert eingeben.',
  INVALID_FORMAT:
    'Bitte eine Zahl mit höchstens einer Nachkommastelle eingeben, zum Beispiel 15 oder 12,5.',
  OUT_OF_RANGE: 'Der Höchstanteil muss zwischen 1 und 50 % liegen.',
};

/**
 * The page of the check limits.
 *
 * @returns the page
 */
export function SumLimitsPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const id = useId();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [loaded, setLoaded] = useState<AdminSumLimits | undefined>(undefined);
  const [percent, setPercent] = useState('');
  const [fieldError, setFieldError] = useState<string | undefined>(undefined);
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';

  useEffect(() => {
    let active = true;
    getAdminSumLimits().then(
      (limits) => {
        if (active) {
          setLoaded(limits);
          setPercent(limits.clearanceMaxPercent.replace('.', ','));
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(adminProblemText(error));
        }
      },
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Shows the failure of a request; conflicts load the current state.
   *
   * @param error the error
   */
  function failed(error: unknown): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (needsRenewal(error)) {
      setRenewal('none');
      void refresh();
    }
    if (error instanceof ApiProblem) {
      const problem = error.fieldErrors.find((e) => e.field === 'clearanceMaxPercent');
      setFieldError(problem === undefined ? undefined : FIELD_MESSAGES[problem.code]);
      if (error.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
    setMessage(adminProblemText(error, OVERRIDES));
  }

  /**
   * Saves the share.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined) {
      return;
    }
    setMessage(undefined);
    setFieldError(undefined);
    setSaving(true);
    try {
      const saved = await changeSumLimits({
        version: loaded.version,
        clearanceMaxPercent: percent.trim().replace(',', '.'),
      });
      setLoaded(saved);
      setPercent(saved.clearanceMaxPercent.replace('.', ','));
      setMessage(
        'Der Höchstanteil wurde gespeichert. Er gilt ab sofort für alle Mandate beim Anlegen und Bearbeiten.',
      );
    } catch (error: unknown) {
      failed(error);
    } finally {
      setSaving(false);
    }
  }

  const described = [`${id}-hint`, fieldError === undefined ? undefined : `${id}-error`]
    .filter((part) => part !== undefined)
    .join(' ');
  return (
    <section>
      <AdminNav />
      <h1>Prüfgrenzen</h1>
      <p>
        VERA weist bei den Einzelwerten auf ungewöhnliche Beträge hin. Diese Grenzen sind fest: Die
        Vorsorgeversicherung beträgt in der Regel höchstens 20 % der Gesamtsumme, die
        Feuerwehrkosten mindestens 5.000 € und die Aufräumungs- und Rettungskosten mindestens 7,5 %.
      </p>
      <p>
        Die Aufräumungs- und Rettungskosten sind gedeckelt: Liegt eine Eingabe über dem Höchstanteil
        der Gesamtsumme, setzt VERA den Höchstbetrag ein. Den Höchstanteil legen Sie hier fest.
      </p>
      {loaded?.lastChangedAt !== undefined && (
        <p>
          Zuletzt geändert am {formatDateTime(loaded.lastChangedAt)} von {loaded.lastChangedBy}.
          Frühere Stände stehen im Änderungsverlauf der Seite{' '}
          <Link to="/verwaltung/organisation">Organisation</Link>.
        </p>
      )}
      {loaded !== undefined && loaded.lastChangedAt === undefined && (
        <p className="hint">Es gilt die Vorgabe von 15 %. Sie wurde noch nicht geändert.</p>
      )}
      {message !== undefined && <p role="status">{message}</p>}
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Speichern des Höchstanteils bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {loaded !== undefined && (
        <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
          <div className="field">
            <label htmlFor={id}>Höchstanteil Aufräumungs- und Rettungskosten (%) *</label>
            <input
              id={id}
              name="clearanceMaxPercent"
              inputMode="decimal"
              autoComplete="off"
              aria-required
              aria-invalid={fieldError !== undefined}
              aria-describedby={described}
              value={percent}
              onChange={(event) => {
                setPercent(event.target.value);
              }}
            />
            <p id={`${id}-hint`} className="hint">
              1 bis 50, eine Nachkommastelle
            </p>
            {fieldError !== undefined && (
              <p id={`${id}-error`} className="field-error">
                {fieldError}
              </p>
            )}
          </div>
          <button type="submit" disabled={!renewed || saving}>
            Höchstanteil speichern
          </button>
        </form>
      )}
    </section>
  );
}
