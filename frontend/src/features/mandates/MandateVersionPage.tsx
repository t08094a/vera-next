/**
 * Page `/mandate/:id/version/:number`: the state of a closed version of the insurance certificate
 * with the master data at closing, read only (spec 020 FR-004, FR-012, FR-016).
 */
import { Fragment, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { ApiProblem, SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDateTime } from '../../shared/format/date';
import { formatIban } from '../../shared/format/iban';
import { MissingPosition, TargetMark } from '../search/MissingPosition';
import { PositionSearchForm } from '../search/PositionSearchForm';
import { positionElementId, useTargetPosition } from '../search/useTargetPosition';
import { SUM_FIELDS, type SumField } from './mandateFormValues';
import { sumLabel, valueBasis } from './sumGroups';
import { VersionSummaryView } from './VersionSummaryView';
import { DocumentDownload } from './DocumentDownload';
import { getVersion, KIND_NAMES, type VersionState } from './versionsApi';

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
 * The label of a sum named by a position.
 *
 * @param field the field name of the sum
 * @returns the label, or the name if unknown
 */
function sumName(field: string): string {
  return (SUM_FIELDS as readonly string[]).includes(field) ? sumLabel(field as SumField) : field;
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
      <p role="note">
        Abgeschlossene Version, nur lesbar: {KIND_NAMES[version.kind]}, gültig ab{' '}
        {formatDate(version.validFrom)}, abgeschlossen am {formatDateTime(version.closedAt)}. Die
        Stammdaten zeigen den Stand beim Abschluss.
      </p>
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
      <h2>Versicherungsnehmer</h2>
      <dl>
        <dt>Name</dt>
        <dd>{content.policyholder.name}</dd>
        <dt>Adresse</dt>
        <dd>
          {content.address.street} {content.address.houseNumber}, {content.address.postalCode}{' '}
          {content.address.city}
        </dd>
        <dt>Einzugsermächtigung</dt>
        <dd>{content.directDebit ? 'Ja' : 'Nein'}</dd>
        {account !== null && account !== undefined && (
          <>
            <dt>Bankverbindung</dt>
            <dd>
              {account.accountHolder}, {formatIban(account.iban)}
            </dd>
          </>
        )}
        <dt>Bemerkung (öffentlich)</dt>
        <dd className="preserve-lines">{optional(content.publicNote)}</dd>
      </dl>
      <h2>Versicherungssummen in Euro</h2>
      <dl>
        {SUM_FIELDS.map((field) => (
          <Fragment key={field}>
            <dt>{sumLabel(field)}</dt>
            <dd>
              {formatAmount(content.insuredSums[field])}
              {valueBasis(content.vatDeductible, field) !== undefined && (
                <span className="hint value-basis">
                  {' '}
                  {valueBasis(content.vatDeductible, field)}
                </span>
              )}
            </dd>
          </Fragment>
        ))}
        <dt>Gesamte Versicherungssumme</dt>
        <dd>{formatAmount(version.totalSumNew)}</dd>
      </dl>
      <h2>Positionen</h2>
      {state.positions.length === 0 ? (
        <p>Keine Positionen.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th scope="col">Summe</th>
              <th scope="col">Titel</th>
              <th scope="col">Anzahl</th>
              <th scope="col">Betrag in €</th>
            </tr>
          </thead>
          <tbody>
            {state.positions.map((position) => (
              <tr
                key={position.id}
                id={positionElementId(position.id)}
                tabIndex={-1}
                {...(position.id === target.id ? { className: 'target-position' } : {})}
              >
                <td>{sumName(position.insuredSum)}</td>
                <td>
                  {position.title}
                  {position.id === target.id && <TargetMark />}
                </td>
                <td>{position.quantity}</td>
                <td>{formatAmount(position.amount)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      <p>
        <DocumentDownload
          mandateId={id}
          number={version.number}
          label="Dokument herunterladen (PDF)"
        />
      </p>
      <h2>Zusammenfassung</h2>
      <VersionSummaryView summary={version.summary} />
      {back}
    </section>
  );
}
