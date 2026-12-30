/** Result of a check of a certificate (047 FR-009, FR-010, FR-014; contracts/ui.md). */
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDateTime, formatDay } from '../../shared/format/date';
import { Entry } from '../mandates/DetailEntry';
import type { CheckedCertificate } from './checkApi';

/** What a check led to. */
export type CheckOutcome =
  /** The request runs. */
  | { readonly kind: 'RUNNING' }
  /** VERA issued the certificate. */
  | { readonly kind: 'GENUINE'; readonly certificate: CheckedCertificate }
  /** It did not, or the mandate is gone; the reason is unknown. */
  | { readonly kind: 'NOT_GENUINE' }
  /** The scanned text has no check code. */
  | { readonly kind: 'NO_CODE' }
  /** Result for a code of the old system. */
  | { readonly kind: 'LEGACY'; readonly genuine: boolean }
  /** The check failed. */
  | { readonly kind: 'PROBLEM'; readonly text: string };

/**
 * The result, announced to screen readers. The region stays on the page, so a new result is read.
 *
 * @param props the properties
 * @param props.outcome the result, or `undefined` before a check
 * @returns the region
 */
export function CheckResult({
  outcome,
}: {
  readonly outcome: CheckOutcome | undefined;
}): React.JSX.Element {
  return <div role="status">{outcome !== undefined && <Outcome outcome={outcome} />}</div>;
}

/**
 * The text of a result.
 *
 * @param props the properties
 * @param props.outcome the result
 * @returns the text
 */
function Outcome({ outcome }: { readonly outcome: CheckOutcome }): React.JSX.Element {
  switch (outcome.kind) {
    case 'RUNNING':
      return <p>Wird geprüft …</p>;
    case 'GENUINE':
      return <Genuine certificate={outcome.certificate} />;
    case 'NOT_GENUINE':
      return (
        <p className="failure">
          Nicht bestätigt: Zu diesem QR-Code gibt es in VERA keinen passenden Versicherungsschein.
          Er kann gefälscht sein, oder das Mandat ist inzwischen gelöscht.
        </p>
      );
    case 'NO_CODE':
      return (
        <p className="failure">
          Das ist kein Prüfcode von VERA. Bitte scannen Sie den QR-Code oben rechts auf dem
          Versicherungsschein.
        </p>
      );
    case 'LEGACY':
      return outcome.genuine ? (
        <>
          <p className="success">Prüfcode passt (altes Verfahren).</p>
          <p className="warning">
            Er bestätigt nur Gesamtsumme und Anzahl der Positionen, nicht Mandatsnummer, Name und
            Datum. Er ist leichter zu fälschen als der QR-Code.
          </p>
        </>
      ) : (
        <p className="failure">
          Prüfcode passt nicht (altes Verfahren). Bitte prüfen Sie Ihre Eingaben.
        </p>
      );
    case 'PROBLEM':
      return <p className="failure">{outcome.text}</p>;
  }
}

/**
 * The main data of a genuine certificate, to be compared with the print.
 *
 * @param props the properties
 * @param props.certificate the main data
 * @returns the data and what has changed since
 */
function Genuine({ certificate }: { readonly certificate: CheckedCertificate }): React.JSX.Element {
  return (
    <section className="box" aria-label="Geprüfter Versicherungsschein">
      <p className="success">Echt: VERA hat diesen Versicherungsschein ausgestellt.</p>
      {changes(certificate).map((change) => (
        <p key={change} className="warning">
          {change}
        </p>
      ))}
      <dl className="entries">
        <Entry label="Mandatsnummer">{certificate.mandateNumber}</Entry>
        <Entry label="Versicherungsnehmer">{certificate.policyholderName}</Entry>
        <Entry label="Gesamtsumme">{formatAmount(certificate.totalSum)} €</Entry>
        <Entry label="Anzahl der Positionen">{certificate.positionCount}</Entry>
        <Entry label="Version">{certificate.versionNumber}</Entry>
        <Entry label="Gültig ab">{formatDate(certificate.validFrom)}</Entry>
        <Entry label="Abgeschlossen am">{formatDateTime(certificate.closedAt)}</Entry>
      </dl>
      <p>
        Bitte vergleichen Sie diese Angaben mit dem Ausdruck. Der QR-Code allein sagt nichts über
        den übrigen Text.
      </p>
    </section>
  );
}

/**
 * Why a genuine print may no longer apply.
 *
 * @param certificate the main data
 * @returns the sentences, most important first
 */
function changes(certificate: CheckedCertificate): readonly string[] {
  const { versionNumber, currentVersion, liftedAt, contractEndsOn } = certificate;
  const sentences: string[] = [];
  if (liftedAt !== null) {
    sentences.push(
      `Diese Version ist am ${formatDay(liftedAt)} aufgehoben worden und gilt nicht mehr.`,
    );
  } else if (currentVersion !== null && currentVersion !== versionNumber) {
    sentences.push(
      `Dieser Ausdruck ist nicht mehr aktuell. Inzwischen gilt Version ${String(currentVersion)}.`,
    );
  }
  if (contractEndsOn !== null) {
    const verb = contractEndsOn < today() ? 'endete' : 'endet';
    sentences.push(
      `Das Mandat ist gekündigt. Der Vertrag ${verb} am ${formatDate(contractEndsOn)}.`,
    );
  }
  return sentences;
}

/**
 * Today in Germany.
 *
 * @returns the ISO date
 */
function today(): string {
  // Swedish writes dates as the API does.
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date());
}
