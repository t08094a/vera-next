/**
 * Page `/mandate/:id/version/:number`: the state of a closed version of the insurance certificate
 * with the master data at closing, read only (spec 020 FR-004, FR-012, FR-016). Its positions can be
 * filtered (spec 029).
 */
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDateTime } from '../../shared/format/date';
import { formatIban } from '../../shared/format/iban';
import { MissingPosition } from '../search/MissingPosition';
import { PositionSearchForm } from '../search/PositionSearchForm';
import { useTargetPosition } from '../search/useTargetPosition';
import { SUM_FIELDS } from './mandateFormValues';
import { sumLabel, valueBasis } from './sumGroups';
import { VersionPositions } from './VersionPositions';
import { VersionSummaryView } from './VersionSummaryView';
import { Entry } from './DetailEntry';
import { DocumentDownload } from './DocumentDownload';
import { getVersion, KIND_NAMES, liftedText, type VersionState } from './versionsApi';
import { policyholderName } from './policyholderName';

/** Result of loading, remembered with its key. */
interface Loaded {
  readonly key: string;
  readonly state?: VersionState;
  readonly failure?: string;
}

/**
 * Shows an optional value.
 *
 * @param value the value
 * @returns the value, or „–“ if missing
 */
function optional(value: string | null | undefined): string {
  return value === null || value === undefined || value === '' ? '–' : value;
}

/**
 * The page.
 *
 * @returns the page
 */
export function MandateVersionPage(): React.JSX.Element {
  const { id = '', number = '' } = useParams();
  const key = `${id}:${number}`;
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);

  useEffect(() => {
    let current = true;
    const parsed = Number(number);
    // An invalid number is answered by the server as not found.
    getVersion(id, Number.isInteger(parsed) && parsed >= 1 ? parsed : 0).then(
      (state) => {
        if (current) {
          setLoaded({ key, state });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setLoaded({
            key,
            failure:
              error instanceof ApiProblem && error.code === 'NOT_FOUND'
                ? 'Diese Version gibt es nicht oder das Mandat gehört nicht zu Ihren Mandaten.'
                : 'Die Version konnte nicht geladen werden. Bitte später erneut versuchen.',
          });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [id, number, key]);

  const shown = loaded?.key === key ? loaded : undefined;
  const target = useTargetPosition(shown?.state?.positions.map((position) => position.id));
  const back = <Link to={`/mandate/${id}`}>Zum Mandat</Link>;
  if (shown?.failure !== undefined) {
    return (
      <section>
        <h1>Version des Versicherungsscheins</h1>
        <p role="alert">{shown.failure}</p>
        {back}
      </section>
    );
  }
  const state = shown?.state;
  if (state === undefined) {
    return (
      <section>
        <h1>Version des Versicherungsscheins</h1>
        <p aria-busy="true">Version wird geladen …</p>
      </section>
    );
  }
  const { version, content } = state;
  const account = content.bankAccount;
  return (
    <section>
      <h1>Version {version.number} des Versicherungsscheins</h1>
      <p role="note" className="notice">
        Abgeschlossene Version, nur lesbar: {KIND_NAMES[version.kind]}, gültig ab{' '}
        {formatDate(version.validFrom)}, abgeschlossen am {formatDateTime(version.closedAt)}. Die
        Stammdaten zeigen den Stand beim Abschluss.
      </p>
      {version.status === 'LIFTED' && (
        <p role="note" className="notice">
          <strong>Diese Version gilt nicht mehr</strong>: {liftedText(version)}.
        </p>
      )}
      {target.missing && <MissingPosition />}
      <PositionSearchForm
        key={key}
        area={{
          kind: 'mandate',
          mandateId: id,
          versionNumber: version.number,
          draft: false,
          hasEarlierVersions: version.number > 1,
        }}
      />
      <div className="box">
        <h2>Versicherungsnehmer</h2>
        <dl className="entries">
          <Entry label="Name">{policyholderName(content.policyholder)}</Entry>
          <Entry label="Adresse">
            {content.address.street} {content.address.houseNumber}, {content.address.postalCode}{' '}
            {content.address.city}
          </Entry>
          <Entry label="Einzugsermächtigung">{content.directDebit ? 'Ja' : 'Nein'}</Entry>
          {account !== null && account !== undefined && (
            <Entry label="Bankverbindung">
              {account.accountHolder}, {formatIban(account.iban)}
            </Entry>
          )}
          <Entry label="Bemerkung (öffentlich)">{optional(content.publicNote)}</Entry>
        </dl>
      </div>
      <div className="box">
        <h2>Versicherungssummen in Euro</h2>
        <dl className="entries sums">
          {SUM_FIELDS.map((field) => (
            <Entry key={field} label={sumLabel(field)}>
              {formatAmount(content.insuredSums[field])}
              {valueBasis(content.vatDeductible, field) !== undefined && (
                <span className="hint value-basis">
                  {' '}
                  {valueBasis(content.vatDeductible, field)}
                </span>
              )}
            </Entry>
          ))}
          <Entry label="Gesamte Versicherungssumme" total>
            {formatAmount(version.totalSumNew)}
          </Entry>
        </dl>
      </div>
      <h2>Positionen</h2>
      <VersionPositions key={`positions:${key}`} state={state} target={target} />
      <div className="document-actions">
        <DocumentDownload
          mandateId={id}
          mandateNumber={state.mandateNumber}
          number={version.number}
          label="Dokument herunterladen (PDF)"
        />
      </div>
      <div className="box">
        <h2>Zusammenfassung</h2>
        <VersionSummaryView summary={version.summary} />
      </div>
      {back}
    </section>
  );
}
