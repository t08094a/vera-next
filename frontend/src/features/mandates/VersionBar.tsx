/**
 * The version of the insurance certificate on the mandate page (spec 020 FR-012, contracts/ui.md):
 * the open version as draft with closing, discarding and the changes so far with „Zurücksetzen“,
 * or the last closed version with „Versicherungsschein aktualisieren“; a terminated mandate set to
 * 0,00 € says so instead (045 FR-006, FR-007).
 */
import { useState } from 'react';
import { formatDate, formatDateTime } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { CloseVersionDialog, isoDay } from './CloseVersionDialog';
import type { Mandate } from './mandateFormValues';
import { VersionSummaryView } from './VersionSummaryView';
import { DocumentDownload } from './DocumentDownload';
import {
  discardVersion,
  KIND_NAMES,
  openVersion,
  resetVersionItem,
  versionProblemText,
  type ResetKind,
} from './versionsApi';
import { openChange } from './policyholderChangeApi';
import { policyholderName } from './policyholderName';
import { LockableSummary } from '../../shared/ui/PageLock';

/** Properties of the bar. */
export interface VersionBarProps {
  /** The mandate. */
  readonly mandate: Mandate;
  /** Months the valid-from date may lie in the future (FR-019), if loaded. */
  readonly maxMonths?: number;
  /** Most days between the handover of the documents and the closing of version 1, if loaded. */
  readonly handoverDays?: number;
  /** Today; the current day if missing. */
  readonly today?: Date;
  /**
   * Called with the mandate after a step.
   *
   * @param mandate the mandate
   */
  readonly onChanged: (mandate: Mandate) => void;
}

/** Open dialog. */
type Dialog = 'close' | 'discard' | undefined;

/**
 * The bar.
 *
 * @param props the properties
 * @returns the bar
 */
export function VersionBar(props: VersionBarProps): React.JSX.Element {
  const { mandate, maxMonths, handoverDays, onChanged } = props;
  const [dialog, setDialog] = useState<Dialog>(undefined);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const archived = mandate.status === 'ARCHIVED';
  const open = mandate.openVersion;
  const last = mandate.lastVersion;
  const zero = mandate.zeroVersion;
  const change = openChange(mandate);
  const today = isoDay(props.today ?? new Date());

  /**
   * Closes a dialog if it is still the open one: a change that finishes later must not close a
   * dialog opened in the meantime (#130).
   *
   * @param own the dialog the change belongs to; undefined if it has none
   */
  function closeOwn(own: Dialog): void {
    setDialog((open) => (open === own ? undefined : open));
  }

  /**
   * Runs a step and shows the mandate after it.
   *
   * @param step the request
   * @param own the dialog that confirmed the step, if any
   */
  async function run(step: () => Promise<Mandate>, own?: Dialog): Promise<void> {
    setBusy(true);
    setProblem(undefined);
    try {
      onChanged(await step());
      closeOwn(own);
    } catch (error: unknown) {
      closeOwn(own);
      setProblem(versionProblemText(error));
    } finally {
      setBusy(false);
    }
  }

  /**
   * Resets an element.
   *
   * @param kind the kind
   * @param itemId the ID
   */
  function reset(kind: ResetKind, itemId: string): void {
    void run(() => resetVersionItem(mandate, kind, itemId));
  }

  return (
    <section aria-label="Version des Versicherungsscheins" className="version-bar box">
      <h2>Versicherungsschein</h2>
      {open !== undefined ? (
        <p className="status draft">
          <strong>
            Version {open.number} in Bearbeitung (Entwurf)
            {archived ? ', nicht abgeschlossen' : ''}
          </strong>{' '}
          seit {formatDateTime(open.startedAt)}
        </p>
      ) : (
        last !== undefined && (
          <p className="status">
            <strong>Version {last.number}</strong> ({KIND_NAMES[last.kind]}), gültig ab{' '}
            {formatDate(last.validFrom)}, abgeschlossen am {formatDateTime(last.closedAt)}
          </p>
        )
      )}
      {last !== undefined && open === undefined && (
        <div className="document-actions">
          <DocumentDownload
            mandateId={mandate.id}
            mandateNumber={mandate.mandateNumber}
            number={last.number}
            label="Dokument herunterladen (PDF)"
          />{' '}
          <span className="hint">Bitte ausdrucken und unterschreiben lassen.</span>
        </div>
      )}
      {open !== undefined && mandate.letterheadIncomplete === true && !archived && (
        <p role="note" className="notice">
          Der Briefkopf des Versicherungsscheins ist noch nicht vollständig gepflegt. Die Version
          lässt sich erst abschließen, wenn ein Administrator ihn unter „Organisation“ gepflegt hat.
        </p>
      )}
      {open !== undefined && last !== undefined && (
        <p className="hint">
          Wirksam ist Version {last.number}, gültig ab {formatDate(last.validFrom)}.
        </p>
      )}
      {zero !== undefined && (
        <p role="note" className="notice">
          <strong>
            Auf 0,00 € gesetzt. Ab dem {formatDate(zero.validFrom)} besteht kein Versicherungsschutz
            mehr.
          </strong>
        </p>
      )}
      {last !== undefined && last.validFrom > today && (
        <p role="note" className="notice">
          Version {last.number} gilt ab {formatDate(last.validFrom)}; bis dahin gilt die vorige
          Version.
        </p>
      )}
      {open?.number === 1 && !archived && (
        <p role="note" className="notice">
          Das Mandat zählt erst nach dem Abschluss von Version 1 für Beitrag und Export.
        </p>
      )}
      {zero !== undefined && !archived && (
        <p className="hint">
          Änderungen sind erst nach einer Rücknahme der Kündigung möglich. Stammdaten lassen sich
          weiter bearbeiten.
        </p>
      )}
      {open === undefined && zero === undefined && !archived && (
        <p className="hint">
          Positionen, Gruppen, Räume, Gebäude, Name, öffentliche Bemerkung, die Einzelwerte 5 bis 7,
          „Optierend“ und „gewerblich“ sind nur lesbar. Zum Ändern zuerst „Versicherungsschein
          aktualisieren“.
        </p>
      )}
      {problem !== undefined && <p role="alert">{problem}</p>}
      {!archived && zero === undefined && (
        <div className="actions">
          {open === undefined ? (
            <button
              type="button"
              className="primary"
              disabled={busy}
              onClick={() => void run(() => openVersion(mandate))}
            >
              Versicherungsschein aktualisieren
            </button>
          ) : (
            <>
              <button
                type="button"
                className="primary"
                disabled={busy}
                onClick={() => {
                  setDialog('close');
                }}
              >
                Version abschließen …
              </button>
              {open.number > 1 && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => {
                    setDialog('discard');
                  }}
                >
                  Version verwerfen …
                </button>
              )}
            </>
          )}
        </div>
      )}
      {open?.preview !== undefined && (
        <details open={!archived}>
          <LockableSummary>Änderungen dieser Version</LockableSummary>
          <VersionSummaryView
            summary={open.preview}
            busy={busy}
            {...(archived ? {} : { onReset: reset })}
          />
        </details>
      )}
      {dialog === 'close' && (
        <CloseVersionDialog
          mandate={mandate}
          {...(maxMonths === undefined ? {} : { maxMonths })}
          {...(handoverDays === undefined ? {} : { handoverDays })}
          {...(props.today === undefined ? {} : { today: props.today })}
          onDone={(closed) => {
            closeOwn('close');
            onChanged(closed);
          }}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
      {dialog === 'discard' && open !== undefined && (
        <ConfirmDialog
          title={`Version ${String(open.number)} verwerfen`}
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          consequences={[
            'Alle Änderungen dieser Version gehen verloren.',
            ...(change === undefined
              ? []
              : [
                  `Auch der Wechsel des Versicherungsnehmers wird verworfen: ${change.previousPolicyholder} steht wieder im Mandat, mit Adresse und Einzugsermächtigung.`,
                ]),
            'Der Versicherungsschein kehrt zum Stand der letzten abgeschlossenen Version zurück; Stammdaten bleiben.',
          ]}
          confirmLabel="Version verwerfen"
          onConfirm={() => void run(() => discardVersion(mandate), 'discard')}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
    </section>
  );
}
