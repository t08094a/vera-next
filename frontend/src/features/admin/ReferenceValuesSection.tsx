/**
 * Section „Referenzwerte“ of the page „Prüfgrenzen“ (014 FR-016, FR-019, FR-021;
 * contracts/ui.md): when the reference values were adopted, the last attempt with its result, a
 * refusal with its reason, a highlight when the newest price issue is older than two months, and
 * the history of the price issues.
 */
import { useEffect, useState } from 'react';
import { SessionEndedError } from '../../shared/api/client';
import { germanDecimal, issueLabel, PRICE_ROWS } from '../mandates/reference';
import { adminProblemText } from './problems';
import {
  getAdminReferenceValues,
  type AdminReferenceValues,
  type ReferenceSourceStatus,
} from './referenceApi';
import { refused, ResultMessage, type Result } from '../../shared/ui/ResultMessage';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Results of an attempt in words. */
const OUTCOMES: Readonly<Record<string, string>> = {
  ADOPTED: 'übernommen',
  UNCHANGED: 'nichts Neues',
  REJECTED: 'abgelehnt',
  UNREACHABLE: 'Quelle nicht erreichbar',
  NOT_CONFIGURED: 'Abruf ausgeschaltet',
};

/** Reasons of a refusal in words. */
const REASONS: Readonly<Record<string, string>> = {
  PAGE_CHANGED: 'Aufbau der Seite oder Tabelle hat sich geändert',
  ROW_MISSING: 'eine erwartete Zeile fehlt',
  IMPLAUSIBLE: 'ein Wert ist unplausibel',
  TOO_LARGE: 'die Datei ist zu groß',
  NOT_PDF: 'die Datei ist nicht lesbar',
  OLDER_THAN_CURRENT: 'die Ausgabe ist älter als die übernommene',
};

/**
 * A time of the server as German date.
 *
 * @param iso the time
 * @returns for example `03.12.2026`
 */
function day(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/**
 * The last attempt and a refusal of a source.
 *
 * @param status the state, or undefined
 * @param what „Ausgabe“ or „Abruf“
 * @returns the lines
 */
function attempt(status: ReferenceSourceStatus | undefined, what: string): React.JSX.Element {
  if (status === undefined) {
    return <></>;
  }
  const rejection = status.lastRejection ?? undefined;
  return (
    <>
      {status.lastOutcome === 'NOT_CONFIGURED' ? (
        <p>Abruf ausgeschaltet.</p>
      ) : (
        status.lastAttemptAt !== null &&
        status.lastAttemptAt !== undefined && (
          <p>
            Letzter Versuch {day(status.lastAttemptAt)}, Ergebnis:{' '}
            {OUTCOMES[status.lastOutcome ?? ''] ?? 'unbekannt'}.
          </p>
        )
      )}
      {rejection !== undefined && (
        <p role="note" className="warning">
          {what} abgelehnt am {day(rejection.at)}: {REASONS[rejection.reason] ?? rejection.reason}.
        </p>
      )}
    </>
  );
}

/**
 * The section.
 *
 * @returns the section
 */
export function ReferenceValuesSection(): React.JSX.Element {
  const [values, setValues] = useState<AdminReferenceValues | undefined>(undefined);
  const [message, setMessage] = useState<Result | undefined>(undefined);

  useEffect(() => {
    let active = true;
    getAdminReferenceValues().then(
      (loaded) => {
        if (active) {
          setValues(loaded);
        }
      },
      (error: unknown) => {
        if (active && !(error instanceof SessionEndedError)) {
          setMessage(refused(adminProblemText(error)));
        }
      },
    );
    return () => {
      active = false;
    };
  }, []);

  const yields = values?.status.find((status) => status.source === 'YIELDS');
  const prices = values?.status.find((status) => status.source === 'PRICES');
  const years = values?.current.yields.map((item) => item.harvestYear) ?? [];
  const newest = values?.current.prices ?? undefined;
  return (
    <section aria-labelledby="reference-values" className="box">
      <h2 id="reference-values">Referenzwerte</h2>
      <p className="hint">
        VERA holt einmal im Monat die amtlichen Hektarerträge (Destatis) und die Preise des
        LfL-Preistelegramms. Sie erscheinen im Formular der Erntewerte nur als Orientierung.
      </p>
      <ResultMessage result={message} />
      {values !== undefined && (
        <>
          <h3>Referenzerträge</h3>
          <p>
            {years.length === 0
              ? 'Referenzerträge: noch keine übernommen.'
              : `Referenzerträge: Erntejahr ${String(Math.max(...years))}` +
                (yields?.lastAdoptedAt === null || yields?.lastAdoptedAt === undefined
                  ? '.'
                  : `, übernommen am ${day(yields.lastAdoptedAt)}.`)}
          </p>
          {attempt(yields, 'Abruf')}
          <h3>Referenzpreise</h3>
          <p>
            {newest === undefined
              ? 'Referenzpreise: noch keine Ausgabe übernommen.'
              : `Referenzpreise: LfL-Preistelegramm ${issueLabel(newest.issueMonth)}, ` +
                `übernommen am ${day(newest.adoptedAt)}.`}
          </p>
          {prices?.stale === true && (
            <p role="alert" className="warning">
              Seit mehr als zwei Monaten keine neue Ausgabe übernommen.
            </p>
          )}
          {attempt(prices, 'Ausgabe')}
          {values.priceHistory.length > 0 && (
            <TableScroll label="Tabelle der Referenzpreise">
              <table>
                <caption>Verlauf der Referenzpreise (€ je dt, netto)</caption>
                <thead>
                  <tr>
                    <th scope="col">Ausgabe</th>
                    <th scope="col" className="amount">
                      KW
                    </th>
                    {PRICE_ROWS.map((row) => (
                      <th key={row.code} scope="col" className="amount">
                        {row.label}
                      </th>
                    ))}
                    <th scope="col">übernommen am</th>
                  </tr>
                </thead>
                <tbody>
                  {values.priceHistory.map((issue) => (
                    <tr key={issue.issueMonth}>
                      <th scope="row">{issueLabel(issue.issueMonth)}</th>
                      <td className="amount">{issue.calendarWeek}</td>
                      {PRICE_ROWS.map((row) => {
                        const price = issue.prices[row.code];
                        return (
                          <td key={row.code} className="amount">
                            {price === undefined ? '–' : germanDecimal(price, 2)}
                          </td>
                        );
                      })}
                      <td>{day(issue.adoptedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </TableScroll>
          )}
          <p className="hint">
            Quellen: Statistisches Bundesamt (Destatis), GENESIS-Online 41241-0001, Datenlizenz
            by-2-0; LfL Bayern, LfL-Preistelegramm (Datenbasis: BBV-Marktberichtstelle, AMI,
            LfL-IBA, LfL-IQE).
          </p>
        </>
      )}
    </section>
  );
}
