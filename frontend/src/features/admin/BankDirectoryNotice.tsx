/**
 * Notice to the administrators about conspicuous changes of the bank sort code directory (007
 * contracts/ui.md, FR-017, risk R-20).
 */
import { useEffect, useState } from 'react';
import { formatDate, formatDateTime } from '../../shared/format/date';
import {
  confirmBankDirectoryNotices,
  getBankDirectoryNotices,
  type BankDirectoryChange,
  type BankDirectoryNotice as Notice,
} from './bankDirectoryNoticeApi';

/** Text of each reason of a refusal (contracts/ui.md). */
const REASONS: Readonly<Record<NonNullable<Notice['reason']>, string>> = {
  PAGE_CHANGED: 'die Download-Seite der Bundesbank hat sich verändert',
  TOO_LARGE: 'die Datei ist zu groß',
  INVALID_FILE: 'die Datei verletzt die Feldregeln',
  TOO_FEW_BANKS: 'die Datei enthält zu wenige Banken',
  TOO_MANY_REMOVED: 'zu viele Bankleitzahlen sind weggefallen',
  UNUSUAL_VALIDITY_START: 'die Gültigkeit beginnt an einem ungewöhnlichen Tag',
  UNUSUAL_VALIDITY_LENGTH: 'die Gültigkeit ist ungewöhnlich lang oder kurz',
  OLDER_THAN_IN_USE: 'die Bundesbank bietet eine ältere Fassung an als die in Gebrauch',
};

/** Name of each changed field. */
const FIELDS: Readonly<Record<BankDirectoryChange['field'], string>> = {
  NAME: 'Bankname',
  PLACE: 'Ort',
  BIC: 'BIC',
};

/**
 * Shows the open notices with a button to confirm them; shows nothing without notices or when
 * they cannot be loaded.
 *
 * @returns the notice, or nothing
 */
export function BankDirectoryNotice(): React.JSX.Element | null {
  const [notices, setNotices] = useState<Notice[]>([]);
  const [message, setMessage] = useState<string | undefined>(undefined);

  useEffect(() => {
    let active = true;
    getBankDirectoryNotices().then(
      (loaded) => {
        if (active) {
          setNotices(loaded);
        }
      },
      () => {
        // The notice is a hint only; without an answer the administration works as before.
      },
    );
    return () => {
      active = false;
    };
  }, []);

  /** Confirms every notice shown. */
  async function confirm(): Promise<void> {
    const newest = notices[0];
    if (newest === undefined) {
      return;
    }
    try {
      await confirmBankDirectoryNotices(newest.id);
      setNotices([]);
      setMessage(
        'Danke. Der Hinweis wird bis zur nächsten auffälligen Änderung nicht mehr angezeigt.',
      );
    } catch {
      setMessage('Die Bestätigung hat nicht geklappt. Bitte versuchen Sie es erneut.');
    }
  }

  if (notices.length === 0) {
    return message === undefined ? null : (
      <p role="status" className="success">
        {message}
      </p>
    );
  }
  return (
    <section role="note" aria-labelledby="bank-directory-notice" className="notice">
      <h2 id="bank-directory-notice">Hinweis zum Bankleitzahlenverzeichnis der Bundesbank</h2>
      {notices.map((notice) => (
        <NoticeText key={notice.id} notice={notice} />
      ))}
      <p>
        Erscheint Ihnen eine Änderung falsch oder häufen sich Ablehnungen, informieren Sie den
        Betrieb. Er kann den Abruf abschalten.
      </p>
      <button type="button" onClick={() => void confirm()}>
        Zur Kenntnis genommen
      </button>
      {message !== undefined && <p role="alert">{message}</p>}
    </section>
  );
}

/**
 * Text of one notice.
 *
 * @param props the properties
 * @param props.notice the notice
 * @returns the text
 */
function NoticeText({ notice }: { readonly notice: Notice }): React.JSX.Element {
  if (notice.kind === 'REJECTED') {
    return (
      <p>
        Am {formatDateTime(notice.createdAt)} hat VERA eine neue Fassung abgelehnt:{' '}
        {notice.reason === null ? 'unbekannter Grund' : REASONS[notice.reason]}. Die bisherige
        Fassung bleibt in Gebrauch.
        {notice.occurrences > 1 &&
          ` Seitdem ${String(notice.occurrences)}-mal, zuletzt am ${formatDateTime(notice.lastOccurredAt)}.`}
      </p>
    );
  }
  const count = notice.changedCount ?? notice.changes.length;
  const more = count - notice.changes.length;
  return (
    <>
      <p>
        Am {formatDateTime(notice.createdAt)} hat VERA eine neue Fassung
        {notice.validFrom !== null && ` (gültig ab ${formatDate(notice.validFrom)})`} übernommen,
        die Angaben bekannter Banken ändert ({count} {count === 1 ? 'Änderung' : 'Änderungen'}).
      </p>
      <ul>
        {notice.changes.map((change) => (
          <li key={`${change.bankCode}-${change.field}`}>
            {change.bankCode}: {FIELDS[change.field]} {change.before || '(leer)'} →{' '}
            {change.after || '(leer)'}
          </li>
        ))}
        {more > 0 && <li>und {more} weitere</li>}
      </ul>
    </>
  );
}
