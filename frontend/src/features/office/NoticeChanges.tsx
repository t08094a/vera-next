/**
 * What a notice reports: the changes of the version, its certificate and the termination that applies
 * today (046 FR-010, FR-011; contracts/ui.md: „Meldung“).
 */
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { TableScroll } from '../../shared/ui/TableScroll';
import { Entry } from '../mandates/DetailEntry';
import { documentFileName, documentProblemText } from '../mandates/documentFile';
import { TERMINATION_KINDS } from '../mandates/mandateStatus';
import { sumLabel } from '../mandates/sumGroups';
import { berlinDate } from '../mandates/versionsApi';
import { downloadCertificate, type OfficeNoticeDetails } from './officeApi';

/** The reported version. */
type ReportedVersion = NonNullable<OfficeNoticeDetails['version']>;

/**
 * An amount that may be missing in the version before.
 *
 * @param value the amount, or null
 * @returns the text
 */
function amount(value: string | null): string {
  return value === null ? '–' : `${formatAmount(value)} €`;
}

/**
 * The changes, without single positions (046 FR-010).
 *
 * @param props the properties
 * @param props.version the reported version
 * @returns the section
 */
export function VersionChanges(props: { readonly version: ReportedVersion }): React.JSX.Element {
  const { version } = props;
  const { added, changed, removed } = version.positions;
  return (
    <section>
      <h2>Änderungen</h2>
      {version.liftedAt !== null && (
        <p className="notice">
          Diese Version ist am {berlinDate(version.liftedAt)} aufgehoben worden und gilt nicht mehr.
        </p>
      )}
      <dl className="entries">
        <Entry label="Version">
          {version.number}, gültig ab {formatDate(version.validFrom)}
        </Entry>
        {version.totalSumBefore !== null && (
          <Entry label="Gesamtsumme vorher">{amount(version.totalSumBefore)}</Entry>
        )}
        <Entry label={version.totalSumBefore === null ? 'Gesamtsumme' : 'Gesamtsumme nachher'}>
          {amount(version.totalSumAfter)}
        </Entry>
        <Entry label="Positionen">
          {added} neu, {changed} geändert, {removed} entfernt
        </Entry>
        {version.policyholderChanged && (
          <Entry label="Versicherungsnehmer">Wechsel des Versicherungsnehmers</Entry>
        )}
      </dl>
      {version.sums.length === 0 ? (
        <p>Die Versicherungssummen sind unverändert.</p>
      ) : (
        <SumTable sums={version.sums} first={version.totalSumBefore === null} />
      )}
    </section>
  );
}

/**
 * The changed sums.
 *
 * @param props the properties
 * @param props.sums the sums
 * @param props.first whether there is no version before
 * @returns the table in its scroll area
 */
function SumTable(props: {
  readonly sums: ReportedVersion['sums'];
  readonly first: boolean;
}): React.JSX.Element {
  return (
    <TableScroll label="Tabelle der geänderten Versicherungssummen">
      <table className="mandate-list">
        <thead>
          <tr>
            <th scope="col">Versicherungssumme</th>
            {!props.first && (
              <th scope="col" className="amount">
                Vorher
              </th>
            )}
            <th scope="col" className="amount">
              {props.first ? 'Betrag' : 'Nachher'}
            </th>
          </tr>
        </thead>
        <tbody>
          {props.sums.map((sum) => (
            <tr key={sum.field}>
              <th scope="row">{sumLabel(sum.field)}</th>
              {!props.first && <td className="amount">{amount(sum.before)}</td>}
              <td className="amount">{amount(sum.after)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}

/**
 * The termination that applies today, or that none does.
 *
 * @param props the properties
 * @param props.termination the termination, or null
 * @returns the section
 */
export function TerminationState(props: {
  readonly termination: OfficeNoticeDetails['termination'];
}): React.JSX.Element {
  const { termination } = props;
  return (
    <section>
      <h2>Kündigung</h2>
      {termination === null ? (
        <p>Es gilt keine Kündigung.</p>
      ) : (
        <dl className="entries">
          <Entry label="Art">{TERMINATION_KINDS[termination.kind]}</Entry>
          {termination.receivedOn !== null && (
            <Entry label="Eingegangen am">{formatDate(termination.receivedOn)}</Entry>
          )}
          <Entry label="Vertragsende">{formatDate(termination.endsOn)}</Entry>
        </dl>
      )}
    </section>
  );
}

/**
 * Opens the certificate of the reported version in the preview, which also prints and saves it.
 *
 * @param props the properties
 * @param props.noticeId the notice
 * @param props.mandateNumber the mandate number
 * @param props.version number of the version
 * @returns the section
 */
export function Certificate(props: {
  readonly noticeId: string;
  readonly mandateNumber: number;
  readonly version: number;
}): React.JSX.Element {
  const { noticeId, mandateNumber, version } = props;
  const preview = useDocumentPreview();

  /**
   * Fetches the certificate; every call stands in the log as a reading access.
   *
   * @returns the certificate with the name for saving
   */
  async function load(): Promise<PreviewFile> {
    const { blob, fileName } = await downloadCertificate(noticeId);
    return { blob, fileName: fileName ?? documentFileName(mandateNumber, version) };
  }

  /** Shows the certificate above the page. */
  function view(): void {
    preview.open({
      title: 'Versicherungsschein',
      details: [`Mandat ${String(mandateNumber)}`, `Version ${String(version)}`],
      origin: 'VERA',
      load,
      describeProblem: documentProblemText,
    });
  }

  return (
    <section>
      <h2>Versicherungsschein</h2>
      <button type="button" onClick={view}>
        Versicherungsschein ansehen
      </button>
      {preview.dialog}
    </section>
  );
}
