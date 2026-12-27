/**
 * Section „Versionen“ of the mandate page (spec 020 US3, US5, contracts/ui.md): the closed versions
 * with kind, valid-from date, closing and total, the summary to open, a link to the state of each
 * version, and the history of every position, group, room and building.
 */
import { useEffect, useState } from 'react';
import { formatAmount } from '../../shared/format/amount';
import { formatDate, formatDateTime } from '../../shared/format/date';
import type { Mandate } from './mandateFormValues';
import { VersionSummaryView } from './VersionSummaryView';
import { DocumentDownload } from './DocumentDownload';
import {
  getHistory,
  KIND_NAMES,
  listVersions,
  type VersionHistory as History,
  type VersionListEntry,
} from './versionsApi';
import { TableScroll } from '../../shared/ui/TableScroll';
import { LockableLink, LockableSummary } from '../../shared/ui/PageLock';
import './mandatePages.css';

/** Properties of the section. */
export interface VersionHistoryProps {
  /** The mandate; the section loads again when its version changes. */
  readonly mandate: Mandate;
}

/** Loaded state, remembered with the version of the mandate. */
interface Loaded {
  readonly key: string;
  readonly versions?: readonly VersionListEntry[];
  readonly history?: History;
  readonly failed?: boolean;
}

/** German names of the events. */
const EVENTS: Readonly<Record<string, string>> = {
  ADDED: 'hinzugekommen',
  CHANGED: 'geändert',
  RENAMED: 'umbenannt',
  REMOVED: 'entfernt',
};

/** German names of the kinds of elements. */
const ELEMENTS: Readonly<Record<string, string>> = {
  POSITION: 'Position',
  GROUP: 'Gruppe/Raum',
  BUILDING: 'Gebäude',
};

/**
 * The calendar day of a time in Europe/Berlin.
 *
 * @param iso the time of the server
 * @returns the day as `TT.MM.JJJJ`
 */
function berlinDate(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/**
 * The section.
 *
 * @param props the properties
 * @returns the section
 */
export function VersionHistory(props: VersionHistoryProps): React.JSX.Element {
  const { mandate } = props;
  const key = `${mandate.id}:${String(mandate.version)}`;
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);

  useEffect(() => {
    let current = true;
    Promise.all([listVersions(mandate), getHistory(mandate)]).then(
      ([versions, history]) => {
        if (current) {
          setLoaded({ key, versions, history });
        }
      },
      () => {
        if (current) {
          setLoaded({ key, failed: true });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [key, mandate]);

  const shown = loaded?.key === key ? loaded : undefined;
  return (
    <section aria-label="Versionen" className="box">
      <h2>Versionen</h2>
      {shown === undefined && <p aria-busy="true">Versionen werden geladen …</p>}
      {shown?.failed === true && <p role="alert">Die Versionen konnten nicht geladen werden.</p>}
      {shown?.versions?.length === 0 && <p>Noch keine Version abgeschlossen.</p>}
      {shown?.versions !== undefined && shown.versions.length > 0 && (
        <ol className="versions">
          {shown.versions.map((version) => (
            <li key={version.number}>
              <details>
                <LockableSummary>
                  Version {version.number}: {KIND_NAMES[version.kind]}, gültig ab{' '}
                  {formatDate(version.validFrom)}, abgeschlossen am{' '}
                  {formatDateTime(version.closedAt)}, Gesamtsumme{' '}
                  {formatAmount(version.totalSumNew)} €
                </LockableSummary>
                <VersionSummaryView summary={version.summary} />
              </details>
              <LockableLink to={`/mandate/${mandate.id}/version/${String(version.number)}`}>
                Version {version.number} ansehen
              </LockableLink>{' '}
              <DocumentDownload
                mandateId={mandate.id}
                mandateNumber={mandate.mandateNumber}
                number={version.number}
                label="Herunterladen (PDF)"
                nameVersion
              />
            </li>
          ))}
        </ol>
      )}
      {shown?.history !== undefined && shown.history.items.length > 0 && (
        <>
          <h3>Historie</h3>
          <TableScroll label="Tabelle der Historie">
            <table>
              <thead>
                <tr>
                  <th scope="col">Art</th>
                  <th scope="col">Bezeichnung</th>
                  <th scope="col">Verlauf</th>
                </tr>
              </thead>
              <tbody>
                {shown.history.items.map((item) => (
                  <tr key={`${item.kind}:${item.id}`}>
                    <td>{ELEMENTS[item.kind]}</td>
                    <td>{item.name}</td>
                    <td>
                      {item.events
                        .map(
                          (event) =>
                            `${EVENTS[event.change] ?? event.change} V${String(event.versionNumber)} (${berlinDate(event.closedAt)})`,
                        )
                        .join(', ')}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        </>
      )}
    </section>
  );
}
