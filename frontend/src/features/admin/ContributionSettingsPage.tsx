/**
 * Page `/verwaltung/beitragseinzug` (009 FR-004 to FR-007; contracts/ui.md): creditor details,
 * start of the fiscal year, remittance text, premium rates with periods and the validity of the
 * file versions, with the change history.
 *
 * Saving needs a renewed login and sends the version read before. A changed creditor identifier or
 * IBAN blocks the file until another person confirms the check; the page shows that notice to
 * administrators who did not make the change. The browser checks nothing that the server would not
 * check again; the server decides and names the field.
 */
import { useEffect, useId, useRef, useState, type SyntheticEvent } from 'react';
import { useSession } from '../../app/SessionContext';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatDate, formatDateTime } from '../../shared/format/date';
import { Renewal, validRenewal, type RenewalProgress } from '../auth/Renewal';
import { CreditorNoticeBox } from '../contribution/ContributionPage';
import { AdminNav } from './AdminNav';
import {
  changeContributionSettings,
  getContributionHistory,
  getContributionSettings,
  reviewCreditorAsAdministrator,
  type ContributionHistoryEntry,
  type ContributionSettings,
} from './contributionSettingsApi';
import { adminProblemText, needsRenewal } from './problems';

/** Most premium rates (research R6). */
const MAX_RATES = 20;

/** The versions VERA can write, in the order shown. */
const FORMAT_CODES = ['pain.008.001.08', 'pain.008.001.02'] as const;

/** One premium rate in the form. */
interface RateDraft {
  /** Stable key of the row while editing. */
  readonly key: number;
  readonly perMille: string;
  readonly validFrom: string;
  readonly validUntil: string;
  readonly note: string;
}

/** Validity of one version in the form. */
interface FormatDraft {
  readonly validFrom: string;
  readonly validUntil: string;
}

/** All inputs. */
interface Draft {
  readonly creditorId: string;
  readonly creditorName: string;
  readonly iban: string;
  readonly bic: string;
  readonly fiscalYearStart: string;
  readonly remittance: string;
  readonly rates: readonly RateDraft[];
  readonly formats: Readonly<Record<string, FormatDraft>>;
}

/** Messages of this page that replace the general ones. */
const OVERRIDES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: 'Bitte die markierten Angaben prüfen.',
  STALE_VERSION:
    'Die Einstellungen wurden inzwischen geändert. Der aktuelle Stand wurde geladen; bitte die Änderung erneut eintragen.',
};

/** Names of the groups in the change history. */
const HISTORY_FIELDS: Readonly<Record<string, string>> = {
  CREDITOR: 'Gläubigerdaten',
  FISCAL_YEAR: 'Beginn des Wirtschaftsjahres',
  REMITTANCE: 'Verwendungszweck',
  PREMIUM_RATES: 'Prämiensätze',
  FORMAT_VERSIONS: 'Versionen der Datei',
};

/**
 * Describes a rejected input.
 *
 * @param field the path of the field, for example `creditor.iban` or `premiumRates[0].perMille`
 * @param code the error code of the server
 * @returns the German message
 */
export function contributionErrorText(field: string, code: string): string {
  const last = field.slice(field.lastIndexOf('.') + 1);
  switch (code) {
    case 'REQUIRED':
      return 'Bitte ausfüllen.';
    case 'TOO_LONG':
      return field === 'remittance'
        ? 'Mit eingesetztem Wirtschaftsjahr und Mandatsnummer höchstens 140 Zeichen.'
        : 'Zu lang.';
    case 'INVALID_CHARACTERS':
      return "Erlaubt sind nur Zeichen des SEPA-Zeichensatzes: Buchstaben ohne Umlaute, Ziffern, Leerzeichen und / - ? : ( ) . , ' +";
    case 'OUT_OF_RANGE':
      return last === 'perMille'
        ? 'Der Satz muss größer als 0 und kleiner als 100 ‰ sein.'
        : 'Bitte ein Datum zwischen 01.01.2000 und 31.12.2199 angeben.';
    case 'OVERLAP':
      return 'Dieser Zeitraum überschneidet sich mit einem anderen Prämiensatz. Bitte beim früheren ein Ende eintragen.';
    case 'BEFORE_START':
      return 'Das Ende darf nicht vor dem Beginn liegen.';
    case 'TOO_MANY':
      return `Höchstens ${String(MAX_RATES)} Prämiensätze.`;
    case 'INCOMPLETE':
      return 'Bitte für beide Versionen den Beginn der Gültigkeit angeben.';
    case 'INVALID':
      switch (last) {
        case 'id':
          return 'Keine gültige Gläubiger-Identifikationsnummer (z. B. DE98ZZZ09999999999).';
        case 'bic':
          return 'Keine gültige BIC (8 oder 11 Zeichen).';
        case 'fiscalYearStart':
          return 'Bitte Tag und Monat wie 01.01. angeben.';
        case 'perMille':
          return 'Bitte einen Satz wie 0,6 angeben: höchstens drei Nachkommastellen.';
        default:
          return 'Bitte ein gültiges Datum angeben.';
      }
    case 'INVALID_CHECKSUM':
    case 'INVALID_LENGTH':
    case 'INVALID_STRUCTURE':
    case 'COUNTRY_NOT_ALLOWED':
      return 'Keine gültige IBAN. Bitte Tippfehler prüfen.';
    default:
      return 'Bitte die Angabe prüfen.';
  }
}

/**
 * Converts the start of the fiscal year for the form.
 *
 * @param monthDay for example `01-01`
 * @returns for example `01.01.`
 */
function toDayMonth(monthDay: string): string {
  const [month = '', day = ''] = monthDay.split('-');
  return `${day}.${month}.`;
}

/**
 * Converts the input of the start of the fiscal year for the server.
 *
 * @param input for example `1.4.` or `01.04`
 * @returns for example `04-01`, or the input unchanged if it is not a day and month
 */
function toMonthDay(input: string): string {
  const match = /^\s*(\d{1,2})\.(\d{1,2})\.?\s*$/.exec(input);
  if (match === null) {
    return input.trim();
  }
  return `${(match[2] ?? '').padStart(2, '0')}-${(match[1] ?? '').padStart(2, '0')}`;
}

/**
 * The inputs of loaded settings.
 *
 * @param loaded the settings
 * @returns the draft
 */
function draftOf(loaded: ContributionSettings): Draft {
  let key = 0;
  const formats: Record<string, FormatDraft> = {};
  for (const format of loaded.formatVersions) {
    formats[format.code] = { validFrom: format.validFrom, validUntil: format.validUntil ?? '' };
  }
  return {
    creditorId: loaded.creditor?.id ?? '',
    creditorName: loaded.creditor?.name ?? '',
    iban: loaded.creditor?.iban ?? '',
    bic: loaded.creditor?.bic ?? '',
    fiscalYearStart: toDayMonth(loaded.fiscalYearStart),
    remittance: loaded.remittance,
    rates: loaded.premiumRates.map((rate) => ({
      key: key++,
      perMille: rate.perMille.replace('.', ','),
      validFrom: rate.validFrom,
      validUntil: rate.validUntil ?? '',
      note: rate.note ?? '',
    })),
    formats,
  };
}

/**
 * Turns an empty input into null.
 *
 * @param value the input
 * @returns the trimmed input, or null if empty
 */
function orNull(value: string): string | null {
  const trimmed = value.trim();
  return trimmed === '' ? null : trimmed;
}

/**
 * The page of the contribution settings.
 *
 * @returns the page
 */
export function ContributionSettingsPage(): React.JSX.Element {
  const { state, refresh } = useSession();
  const baseId = useId();
  const [renewal, setRenewal] = useState<RenewalProgress>('none');
  const [loaded, setLoaded] = useState<ContributionSettings | undefined>(undefined);
  const [draft, setDraft] = useState<Draft | undefined>(undefined);
  const [history, setHistory] = useState<readonly ContributionHistoryEntry[]>([]);
  const [errors, setErrors] = useState<Readonly<Record<string, string>>>({});
  const [message, setMessage] = useState<string | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [reloads, setReloads] = useState(0);
  const nextKey = useRef(1000);
  const until = validRenewal(state?.reauthenticatedUntil);
  const renewed = until !== undefined || renewal === 'complete';
  const lastChangedAt = loaded?.lastChangedAt ?? null;
  const notice = loaded?.creditorNotice ?? null;

  useEffect(() => {
    let active = true;
    getContributionSettings().then(
      (settings) => {
        if (active) {
          setLoaded(settings);
          setDraft(draftOf(settings));
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(adminProblemText(error));
        }
      },
    );
    getContributionHistory().then(
      (entries) => {
        if (active) {
          setHistory(entries);
        }
      },
      () => undefined,
    );
    return () => {
      active = false;
    };
  }, [reloads]);

  /**
   * Changes the draft.
   *
   * @param change the new values
   */
  function edit(change: Partial<Draft>): void {
    setDraft((current) => (current === undefined ? current : { ...current, ...change }));
  }

  /**
   * Changes one premium rate.
   *
   * @param key the row
   * @param change the new values
   */
  function editRate(key: number, change: Partial<RateDraft>): void {
    setDraft((current) =>
      current === undefined
        ? current
        : {
            ...current,
            rates: current.rates.map((rate) => (rate.key === key ? { ...rate, ...change } : rate)),
          },
    );
  }

  /**
   * Changes the validity of a version.
   *
   * @param code the version
   * @param change the new values
   */
  function editFormat(code: string, change: Partial<FormatDraft>): void {
    setDraft((current) => {
      if (current === undefined) {
        return current;
      }
      const before = current.formats[code] ?? { validFrom: '', validUntil: '' };
      return { ...current, formats: { ...current.formats, [code]: { ...before, ...change } } };
    });
  }

  /**
   * Handler of a text input of the draft.
   *
   * @param field the input
   * @returns the handler
   */
  function drafted(
    field: 'creditorId' | 'creditorName' | 'iban' | 'bic' | 'fiscalYearStart' | 'remittance',
  ): (value: string) => void {
    return (value) => {
      edit({ [field]: value });
    };
  }

  /**
   * Handler of an input of a premium rate.
   *
   * @param key the row
   * @param field the input
   * @returns the handler
   */
  function rated(
    key: number,
    field: 'perMille' | 'validFrom' | 'validUntil' | 'note',
  ): (value: string) => void {
    return (value) => {
      editRate(key, { [field]: value });
    };
  }

  /**
   * Handler of an input of the validity of a version.
   *
   * @param code the version
   * @param field the input
   * @returns the handler
   */
  function formatted(code: string, field: 'validFrom' | 'validUntil'): (value: string) => void {
    return (value) => {
      editFormat(code, { [field]: value });
    };
  }

  /** Adds a premium rate from 1 January of the next year. */
  function addRate(): void {
    nextKey.current += 1;
    const key = nextKey.current;
    const next = new Date().getFullYear() + 1;
    setDraft((current) =>
      current === undefined
        ? current
        : {
            ...current,
            rates: [
              ...current.rates,
              { key, perMille: '', validFrom: `${String(next)}-01-01`, validUntil: '', note: '' },
            ],
          },
    );
  }

  /**
   * Removes a premium rate.
   *
   * @param key the row
   */
  function removeRate(key: number): void {
    setDraft((current) =>
      current === undefined
        ? current
        : { ...current, rates: current.rates.filter((rate) => rate.key !== key) },
    );
    setErrors({});
  }

  /**
   * Shows the failure of a request; conflicts load the current state.
   *
   * @param error the error
   * @param sent the rows in the order sent, to place errors of rates
   */
  function failed(error: unknown, sent: readonly RateDraft[] = []): void {
    if (error instanceof SessionEndedError) {
      return;
    }
    if (needsRenewal(error)) {
      setRenewal('none');
      void refresh();
    }
    if (error instanceof ApiProblem) {
      const found: Record<string, string> = {};
      for (const fieldError of error.fieldErrors) {
        const rate = /^premiumRates\[(\d{1,2})\](.*)$/.exec(fieldError.field);
        const row = rate === null ? undefined : sent[Number(rate[1])];
        const field =
          rate !== null && row !== undefined
            ? `rate-${String(row.key)}${rate[2] ?? ''}`
            : fieldError.field;
        found[field] ??= contributionErrorText(fieldError.field, fieldError.code);
      }
      setErrors(found);
      if (error.code === 'STALE_VERSION') {
        setReloads((count) => count + 1);
      }
    }
    setMessage(adminProblemText(error, OVERRIDES));
  }

  /**
   * Saves the settings.
   *
   * @param event the submit event
   */
  async function save(event: SyntheticEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (loaded === undefined || draft === undefined) {
      return;
    }
    setMessage(undefined);
    setErrors({});
    setSaving(true);
    const sent = draft.rates;
    try {
      const saved = await changeContributionSettings({
        version: loaded.version,
        creditor: {
          id: draft.creditorId.trim(),
          name: draft.creditorName.trim(),
          iban: draft.iban.trim(),
          bic: orNull(draft.bic),
        },
        fiscalYearStart: toMonthDay(draft.fiscalYearStart),
        remittance: draft.remittance.trim(),
        premiumRates: sent.map((rate) => ({
          perMille: rate.perMille.trim().replace(',', '.'),
          validFrom: rate.validFrom,
          validUntil: orNull(rate.validUntil),
          note: orNull(rate.note),
        })),
        formatVersions: FORMAT_CODES.filter((code) => draft.formats[code] !== undefined).map(
          (code) => ({
            code,
            validFrom: draft.formats[code]?.validFrom ?? '',
            validUntil: orNull(draft.formats[code]?.validUntil ?? ''),
          }),
        ),
      });
      setLoaded(saved);
      setDraft(draftOf(saved));
      setMessage(
        saved.creditorNotice === null && saved.version !== loaded.version
          ? 'Die Einstellungen wurden gespeichert.'
          : 'Die Einstellungen wurden gespeichert. Geänderte Gläubigerdaten muss eine andere Person prüfen, bevor eine Datei erzeugt werden kann.',
      );
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error, sent);
    } finally {
      setSaving(false);
    }
  }

  /**
   * Confirms the check of changed creditor details.
   *
   * @param creditorVersion the version shown
   */
  async function confirm(creditorVersion: number): Promise<void> {
    setMessage(undefined);
    try {
      await reviewCreditorAsAdministrator(creditorVersion);
      setMessage('Danke. Die Prüfung der Gläubigerdaten ist bestätigt.');
      setReloads((count) => count + 1);
    } catch (error: unknown) {
      failed(error);
    }
  }

  /**
   * An input with its label and error.
   *
   * @param props the properties
   * @param props.name the key of the field and its errors
   * @param props.label the label
   * @param props.value the value
   * @param props.onChange called with the new value
   * @param props.type the input type
   * @param props.hint a hint below the input
   * @returns the input
   */
  function Field(props: {
    readonly name: string;
    readonly label: string;
    readonly value: string;
    readonly onChange: (value: string) => void;
    readonly type?: 'text' | 'date';
    readonly hint?: string;
  }): React.JSX.Element {
    const id = `${baseId}-${props.name}`;
    const error = errors[props.name];
    return (
      <p>
        <label htmlFor={id}>{props.label}</label>{' '}
        <input
          id={id}
          type={props.type ?? 'text'}
          value={props.value}
          aria-invalid={error === undefined ? undefined : true}
          aria-describedby={error === undefined ? undefined : `${id}-error`}
          onChange={(event) => {
            props.onChange(event.target.value);
          }}
        />
        {props.hint !== undefined && <span className="hint"> {props.hint}</span>}
        {error !== undefined && (
          <span id={`${id}-error`} className="field-error" role="alert">
            {' '}
            {error}
          </span>
        )}
      </p>
    );
  }

  return (
    <section>
      <AdminNav />
      <h1>Beitragseinzug</h1>
      <p>
        Diese Angaben braucht die SEPA-Lastschriftdatei für den Jahresbeitrag. Die Datei erzeugt,
        wer die Rolle Lastschrift hat (Seite „Beitragseinzug“). Die Rolle vergeben Sie unter „Konten
        und Rollen“.
      </p>
      {lastChangedAt !== null && (
        <p>
          Zuletzt geändert am {formatDateTime(lastChangedAt)} von {loaded?.lastChangedBy}.
        </p>
      )}
      {message !== undefined && <p role="status">{message}</p>}
      {notice !== null && (
        <CreditorNoticeBox
          notice={notice}
          onConfirm={(shown) => void confirm(shown.creditorVersion)}
        />
      )}
      <Renewal
        renewal={renewal}
        until={until}
        purpose="Vor dem Speichern der Einstellungen bitte erneut mit Passwort und Passkey anmelden."
        onPassword={() => {
          setRenewal('password');
        }}
        onComplete={async () => {
          setRenewal('complete');
          await refresh();
        }}
      />
      {draft !== undefined && (
        <form method="post" autoComplete="off" onSubmit={(event) => void save(event)}>
          <fieldset>
            <legend>Gläubiger (Ihr Verein)</legend>
            {Field({
              name: 'creditor.id',
              label: 'Gläubiger-Identifikationsnummer',
              value: draft.creditorId,
              onChange: drafted('creditorId'),
              hint: 'von der Deutschen Bundesbank, z. B. DE98ZZZ09999999999',
            })}
            {Field({
              name: 'creditor.name',
              label: 'Name',
              value: draft.creditorName,
              onChange: drafted('creditorName'),
            })}
            {Field({
              name: 'creditor.iban',
              label: 'IBAN des Vereinskontos',
              value: draft.iban,
              onChange: drafted('iban'),
            })}
            {Field({
              name: 'creditor.bic',
              label: 'BIC (freiwillig)',
              value: draft.bic,
              onChange: drafted('bic'),
            })}
            <p className="hint">
              Ändern sich Gläubiger-ID oder IBAN, muss eine andere Person die neuen Angaben prüfen,
              bevor eine Datei erzeugt werden kann.
            </p>
          </fieldset>
          <fieldset>
            <legend>Wirtschaftsjahr und Verwendungszweck</legend>
            {Field({
              name: 'fiscalYearStart',
              label: 'Beginn des Wirtschaftsjahres (Tag und Monat)',
              value: draft.fiscalYearStart,
              onChange: drafted('fiscalYearStart'),
              hint: 'z. B. 01.01. für das Kalenderjahr',
            })}
            {Field({
              name: 'remittance',
              label: 'Verwendungszweck',
              value: draft.remittance,
              onChange: drafted('remittance'),
              hint: 'Platzhalter: {Wirtschaftsjahr} und {Mandatsnummer}',
            })}
          </fieldset>
          <fieldset>
            <legend>Prämiensätze</legend>
            <p className="hint">
              Promille der auf volle 1.000 € aufgerundeten Gesamtsumme neu, z. B. 0,6. Es gilt der
              Satz, dessen Zeitraum den ersten Tag des Wirtschaftsjahres enthält. Ein Zeitraum ohne
              Ende gilt, bis ein Ende eingetragen wird.
            </p>
            {errors.premiumRates !== undefined && (
              <p className="field-error" role="alert">
                {errors.premiumRates}
              </p>
            )}
            {draft.rates.map((rate, index) => (
              <fieldset key={rate.key}>
                <legend>Prämiensatz {index + 1}</legend>
                {Field({
                  name: `rate-${String(rate.key)}.perMille`,
                  label: 'Satz in ‰',
                  value: rate.perMille,
                  onChange: rated(rate.key, 'perMille'),
                })}
                {Field({
                  name: `rate-${String(rate.key)}.validFrom`,
                  label: 'Gültig ab',
                  type: 'date',
                  value: rate.validFrom,
                  onChange: rated(rate.key, 'validFrom'),
                })}
                {Field({
                  name: `rate-${String(rate.key)}.validUntil`,
                  label: 'Gültig bis (leer = offen)',
                  type: 'date',
                  value: rate.validUntil,
                  onChange: rated(rate.key, 'validUntil'),
                })}
                {Field({
                  name: `rate-${String(rate.key)}.note`,
                  label: 'Vermerk (freiwillig)',
                  value: rate.note,
                  onChange: rated(rate.key, 'note'),
                  hint: 'z. B. Beschluss der Vorstandschaft vom …',
                })}
                <button
                  type="button"
                  onClick={() => {
                    removeRate(rate.key);
                  }}
                >
                  Prämiensatz {index + 1} entfernen
                </button>
              </fieldset>
            ))}
            <p>
              <button type="button" onClick={addRate} disabled={draft.rates.length >= MAX_RATES}>
                Prämiensatz hinzufügen
              </button>
            </p>
          </fieldset>
          <fieldset>
            <legend>Versionen der Datei</legend>
            <p className="hint">
              Banken nehmen eine Version nur in einem bestimmten Zeitraum an (DFÜ-Abkommen der
              Deutschen Kreditwirtschaft). Angeboten werden höchstens die zwei neuesten Versionen,
              die im Wirtschaftsjahr und heute gültig sind.
            </p>
            {errors.formatVersions !== undefined && (
              <p className="field-error" role="alert">
                {errors.formatVersions}
              </p>
            )}
            {FORMAT_CODES.map((code) => (
              <fieldset key={code}>
                <legend>{code}</legend>
                {Field({
                  name: `format-${code}.validFrom`,
                  label: 'Gültig ab',
                  type: 'date',
                  value: draft.formats[code]?.validFrom ?? '',
                  onChange: formatted(code, 'validFrom'),
                })}
                {Field({
                  name: `format-${code}.validUntil`,
                  label: 'Gültig bis (leer = offen)',
                  type: 'date',
                  value: draft.formats[code]?.validUntil ?? '',
                  onChange: formatted(code, 'validUntil'),
                })}
              </fieldset>
            ))}
          </fieldset>
          <button type="submit" disabled={!renewed || saving}>
            Einstellungen speichern
          </button>
        </form>
      )}
      <h2>Änderungsverlauf</h2>
      {history.length === 0 ? (
        <p>Noch keine Änderungen.</p>
      ) : (
        <ul>
          {history.map((entry) => (
            <li key={entry.occurredAt + entry.userName}>
              {formatDateTime(entry.occurredAt)}, {entry.userName}
              <ul>
                {entry.changes.map((change) => (
                  <li key={change.field}>
                    {HISTORY_FIELDS[change.field] ?? change.field}: {change.before ?? '–'} →{' '}
                    {change.after ?? '–'}
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ul>
      )}
      <p className="hint">
        Die Gültigkeit der Versionen steht im Rundschreiben Ihrer Bank; Stand bei Auslieferung:
        pain.008.001.08 ab {formatDate('2023-11-17')}, pain.008.001.02 bis{' '}
        {formatDate('2026-11-14')}.
      </p>
    </section>
  );
}
