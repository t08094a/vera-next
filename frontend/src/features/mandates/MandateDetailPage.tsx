/**
 * Page `/mandate/:id`: all fields of an own mandate (US3, FR-024, contracts/ui.md).
 *
 * Foreign, deleted and unknown mandates show the same message (FR-013). Archived mandates are
 * marked clearly and offer no editing (FR-028), only the correction of the handover (039 FR-009) and
 * the revocation of the direct debit authorisation (027 FR-024). Active mandates offer termination, exclusion and,
 * once terminated, the revocation of the termination (US5, FR-027, FR-064, FR-069).
 */
import { Fragment, useEffect, useId, useState, type ReactNode } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { ApiProblem, apiRequest, SessionEndedError } from '../../shared/api/client';
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import { checkIban, formatIban } from '../../shared/format/iban';
import { BankInfo } from '../../shared/banking/BankInfo';
import { SUM_FIELDS, type Mandate } from './mandateFormValues';
import {
  DEAD_STOCK_FIELDS,
  DEAD_STOCK_GROUP,
  deadStockSubtotal,
  isPositionSum,
  sumLabel,
  valueBasis,
  type ValueBasis,
} from './sumGroups';
import { StatusBadge } from '../../shared/ui/StatusBadge';
import { badgeState, statusText } from './mandateStatus';
import { clearanceWorkHint } from './harvest';
import { getSumLimits, type SumLimits } from './sumLimitsApi';
import { sumLimitHints } from './sumLimits';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { LockableLink, LockedArea, usePageLock } from '../../shared/ui/PageLock';
import { DeletionDialog } from './DeletionDialog';
import { ExclusionDialog } from './ExclusionDialog';
import { HandoverCorrectionDialog } from './HandoverCorrectionDialog';
import { ObjectionDialog } from './ObjectionDialog';
import { revokeDirectDebit, problemText } from './terminationApi';
import { TerminationDialog } from './TerminationDialog';
import { TerminationSection } from './TerminationSection';
import { PolicyholderChangeSection } from './PolicyholderChangeSection';
import { openChange, policyholderChangeable, terminatedByAcquirer } from './policyholderChangeApi';
import { RevocationDialog } from './RevocationDialog';
import type { Recorded } from './lettersApi';
import { Entry } from './DetailEntry';
import { RESTORE_PROBLEMS } from './restoreProblem';
import { DepreciationPlans } from './DepreciationPlan';
import { PositionsSection } from './PositionsSection';
import { getSingleItemRules, type SingleItemRules } from './singleItemRulesApi';
import { MissingPosition } from '../search/MissingPosition';
import { PositionSearchForm } from '../search/PositionSearchForm';
import { useTargetPosition } from '../search/useTargetPosition';
import { OfficeQuerySection } from './OfficeQuerySection';
import { SignedDocumentsSection } from './SignedDocumentsSection';
import { SumReviewHint } from './SumReviewHint';
import { VersionBar } from './VersionBar';
import { VersionHistory } from './VersionHistory';
import { policyholderName } from './policyholderName';
import { useRequestedDraft } from '../drafts/useRequestedDraft';
import './mandatePages.css';

/** Open dialog of the page. */
type Dialog =
  | 'termination'
  | 'exclusion'
  | 'revocation'
  | 'directDebit'
  | 'handover'
  | 'deletion'
  | 'objection'
  | undefined;

/** Result of loading a mandate, remembered with its ID. */
interface Loaded {
  readonly id: string;
  readonly mandate?: Mandate;
  readonly failure?: string;
}

/** Messages of failed loads. */
const LOAD_PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  NOT_FOUND: 'Dieses Mandat gibt es nicht oder es gehört nicht zu Ihren Mandaten.',
  USAGE_LIMIT_EXCEEDED:
    'Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.',
};

/**
 * Tells what can still be changed at an archived mandate (027 FR-024, 039 FR-009).
 *
 * @param directDebit whether the direct debit authorisation can be revoked
 * @param handover whether the handover can be corrected
 * @returns the sentence with a leading space, or an empty text if nothing can be changed
 */
function archivedExceptions(directDebit: boolean, handover: boolean): string {
  if (directDebit && handover) {
    return ' Nur die Einzugsermächtigung lässt sich noch widerrufen und das Datum der Aushändigung berichtigen.';
  }
  if (directDebit) {
    return ' Nur die Einzugsermächtigung lässt sich noch widerrufen.';
  }
  return handover ? ' Nur das Datum der Aushändigung lässt sich noch berichtigen.' : '';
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
 * Shows an optional date.
 *
 * @param iso the ISO date
 * @returns the German date, or „–“ if missing
 */
function optionalDate(iso: string | null | undefined): string {
  return iso === null || iso === undefined ? '–' : formatDate(iso);
}

/**
 * The detail page. Each mandate gets its own page state: a hit of the search leads directly from
 * one mandate to the next, and neither an open dialog nor a late answer may follow (026 FR-011).
 *
 * @returns the page
 */
export function MandateDetailPage(): React.JSX.Element {
  const { id = '' } = useParams();
  return <MandateDetails key={id} id={id} />;
}

/**
 * The page of one mandate.
 *
 * @param props the properties
 * @param props.id the ID of the mandate
 * @returns the page
 */
function MandateDetails({ id }: { readonly id: string }): React.JSX.Element {
  const requestedDraft = useRequestedDraft();
  const titleId = useId();
  const lock = usePageLock();
  const [loaded, setLoaded] = useState<Loaded | undefined>(undefined);
  const [dialog, setDialog] = useState<Dialog>(undefined);
  const navigate = useNavigate();
  const [actionProblem, setActionProblem] = useState<string | undefined>(undefined);
  const [limits, setLimits] = useState<SumLimits | undefined>(undefined);
  const [singleItemRules, setSingleItemRules] = useState<SingleItemRules | undefined>(undefined);
  const shown = loaded?.id === id ? loaded : undefined;
  const mandate = shown?.mandate;
  const target = useTargetPosition(
    mandate === undefined ? undefined : (mandate.positions ?? []).map((position) => position.id),
  );
  const failure = shown?.failure;

  useEffect(() => {
    let current = true;
    apiRequest<Mandate>('GET', `/api/mandates/${encodeURIComponent(id)}`).then(
      (found) => {
        if (current) {
          setLoaded({ id, mandate: found });
        }
      },
      (error: unknown) => {
        if (current && !(error instanceof SessionEndedError)) {
          setLoaded({
            id,
            failure:
              (error instanceof ApiProblem ? LOAD_PROBLEMS[error.code] : undefined) ??
              'Das Mandat konnte nicht geladen werden. Bitte später erneut versuchen.',
          });
        }
      },
    );
    return () => {
      current = false;
    };
  }, [id]);

  useEffect(() => {
    // The highest share of the clearance costs (013 FR-007) and the range of the clearance work in
    // sum 1 (014 FR-007) for the hints; without them the other hints still appear.
    let current = true;
    getSumLimits().then(
      (found) => {
        if (current) {
          setLimits(found);
        }
      },
      () => undefined,
    );
    // The rules for single items of today, for the position form (019 FR-002); without them the
    // server reports missing single item details.
    getSingleItemRules().then(
      (found) => {
        if (current) {
          setSingleItemRules(found);
        }
      },
      () => undefined,
    );
    return () => {
      current = false;
    };
  }, []);

  if (failure !== undefined) {
    return (
      <section>
        <h1>Mandat</h1>
        <p role="alert">{failure}</p>
        <Link to="/mandate">Zur Mandatsliste</Link>
      </section>
    );
  }
  if (mandate === undefined) {
    return (
      <section>
        <h1>Mandat</h1>
        <p aria-busy="true">Mandat wird geladen …</p>
      </section>
    );
  }

  const { content } = mandate;
  const current = mandate;
  const contact = content.policyholder.contact;
  // After the retention period the values without retention duty are gone (004 FR-003).
  const reduced = mandate.retentionReduced === true;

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
   * Shows the mandate after a change.
   *
   * @param changed the changed mandate
   * @param own the dialog of this page the change belongs to, if any
   */
  function changed(changed: Mandate, own?: Dialog): void {
    setLoaded({ id, mandate: changed });
    closeOwn(own);
    setActionProblem(undefined);
  }

  /**
   * Shows the mandate after a termination or revocation, also if only its letter failed (030
   * FR-012).
   *
   * @param recorded the mandate and what went wrong with the letter
   * @param own the dialog the change belongs to
   */
  function finished(recorded: Recorded, own: Dialog): void {
    changed(recorded.mandate, own);
    setActionProblem(recorded.problem);
  }

  /** Revokes the direct debit authorisation of an archived mandate after the confirmation. */
  async function endDirectDebit(): Promise<void> {
    try {
      changed(await revokeDirectDebit(current), 'directDebit');
    } catch (error: unknown) {
      closeOwn('directDebit');
      setActionProblem(problemText(error));
    }
  }

  const archived = mandate.status === 'ARCHIVED';
  // Possible at an archived mandate (027 FR-024) until data were deleted (004 FR-003).
  // After a termination by the acquirer only the previous policyholder pays; their authorisation
  // is revoked at the change (042 FR-014).
  const directDebitRevocable =
    archived && !reduced && content.directDebit && !terminatedByAcquirer(mandate);
  // A stored date can be corrected once version 1 is closed, also at an archived mandate (039).
  const handoverCorrectable =
    !reduced &&
    mandate.lastVersion !== undefined &&
    mandate.documentsHandedOverOn !== null &&
    mandate.documentsHandedOverOn !== undefined;
  const correctHandoverButton = handoverCorrectable && (
    <button
      type="button"
      onClick={() => {
        setDialog('handover');
      }}
    >
      Aushändigung berichtigen
    </button>
  );
  /**
   * How the amounts of a sum count, shown for an optierendes mandate only (spec 018 FR-005).
   *
   * @param field the field name of the sum
   * @returns `netto`, `brutto` or `undefined`
   */
  const basisOf = (field: string): ValueBasis | undefined =>
    valueBasis(content.vatDeductible, field);
  /**
   * The value of a sum on today, for sums 2c and 5 of a mandate with depreciation plans (019).
   *
   * @param field the field name of the sum
   * @returns the amount, or undefined
   */
  const todayValue = (field: string): string | undefined => {
    const today = mandate.depreciation?.today;
    if (today === undefined) {
      return undefined;
    }
    if (field === 'deadStockSingleItems') {
      return today.deadStockSingleItems;
    }
    return field === 'precautionaryCover' ? today.precautionaryCover : undefined;
  };
  const limitHints = {
    ...sumLimitHints(mandate.content.insuredSums, limits?.clearanceMaxPercent),
    harvestValue: clearanceWorkHint(mandate, limits),
  };
  // The ID goes with the state of the navigation, never with the address (049 FR-022).
  const handOverLink = (
    <LockableLink to="/mandate/uebergaben/neu" state={{ mandateId: mandate.id }}>
      Mandat übergeben
    </LockableLink>
  );
  const vat =
    content.vatDeductible === null || content.vatDeductible === undefined
      ? 'keine Angabe'
      : content.vatDeductible
        ? 'Ja'
        : 'Nein';

  return (
    // Beside a form the page is read only: the arrow keys scroll it while it has the focus (031 FR-020).
    <section {...(lock.open && !lock.covered ? { tabIndex: 0, 'aria-labelledby': titleId } : {})}>
      <LockedArea>
        <h1 id={titleId}>
          Mandat {mandate.mandateNumber} – {policyholderName(content.policyholder)}
        </h1>
        <p className={archived ? 'status archived' : 'status'}>
          Status:{' '}
          <strong>
            <StatusBadge state={badgeState(mandate.status, mandate.termination?.endsOn)}>
              {statusText(mandate.status, mandate.termination?.kind, mandate.termination?.endsOn)}
            </StatusBadge>
          </strong>
        </p>
        {archived && (
          <p role="note" className="archived-note notice">
            Dieses Mandat ist archiviert und kann nicht mehr geändert werden.
            {archivedExceptions(directDebitRevocable, handoverCorrectable)}
          </p>
        )}
        {actionProblem !== undefined && <p role="alert">{actionProblem}</p>}
        {target.missing && <MissingPosition />}
        <PositionSearchForm
          key={mandate.id}
          area={{
            kind: 'mandate',
            mandateId: mandate.id,
            draft: mandate.openVersion !== undefined,
            // The versions follow each other without gap from 1 (020 FR-001).
            hasEarlierVersions: (mandate.openVersion ?? mandate.lastVersion)?.number !== 1,
          }}
        />
        {!archived && (
          <div className="actions">
            <LockableLink to={`/mandate/${mandate.id}/bearbeiten`}>Bearbeiten</LockableLink>
            {policyholderChangeable(mandate) && (
              <LockableLink to={`/mandate/${mandate.id}/wechsel`}>
                {openChange(mandate) === undefined
                  ? 'Versicherungsnehmer wechseln'
                  : 'Wechsel ändern'}
              </LockableLink>
            )}
            {mandate.termination === null || mandate.termination === undefined ? (
              <button
                type="button"
                onClick={() => {
                  setDialog('termination');
                }}
              >
                Kündigen
              </button>
            ) : (
              <button
                type="button"
                onClick={() => {
                  setDialog('revocation');
                }}
              >
                Kündigung zurücknehmen
              </button>
            )}
            {!terminatedByAcquirer(mandate) && (
              <button
                type="button"
                onClick={() => {
                  setDialog('exclusion');
                }}
              >
                Ausschluss wegen Nichtzahlung
              </button>
            )}
            {mandate.deletableUntil !== null && mandate.deletableUntil !== undefined && (
              <button
                type="button"
                onClick={() => {
                  setDialog('deletion');
                }}
              >
                Als Fehlanlage löschen
              </button>
            )}
            {mandate.objectionPossibleUntil !== null &&
              mandate.objectionPossibleUntil !== undefined && (
                <button
                  type="button"
                  onClick={() => {
                    setDialog('objection');
                  }}
                >
                  Widerspruch erfassen
                </button>
              )}
            {correctHandoverButton}
            {handOverLink}
          </div>
        )}
        {archived && (
          <div className="actions">
            {directDebitRevocable && (
              <button
                type="button"
                onClick={() => {
                  setDialog('directDebit');
                }}
              >
                Einzugsermächtigung widerrufen
              </button>
            )}
            {correctHandoverButton}
            {handOverLink}
          </div>
        )}
        {dialog === 'directDebit' && (
          <ConfirmDialog
            title="Einzugsermächtigung widerrufen"
            mandateNumber={String(mandate.mandateNumber)}
            policyholder={policyholderName(content.policyholder)}
            consequences={[
              'Das Mandat wird auf Barzahler umgestellt. Es wird nicht mehr eingezogen, auch nicht rückwirkend für das vorige Jahr.',
              'Die Bankverbindung wird aus dem Mandat entfernt. Das lässt sich nicht rückgängig machen.',
            ]}
            confirmLabel="Einzugsermächtigung widerrufen"
            onConfirm={() => void endDirectDebit()}
            onCancel={() => {
              setDialog(undefined);
            }}
          />
        )}
        {dialog === 'deletion' && (
          <DeletionDialog
            mandate={mandate}
            onDone={() => {
              void navigate('/mandate', { state: { notice: 'Das Mandat wurde gelöscht.' } });
            }}
            onCancel={() => {
              setDialog(undefined);
            }}
            onProblem={(problem) => {
              closeOwn('deletion');
              setActionProblem(problem);
            }}
          />
        )}
        {dialog === 'objection' && (
          <ObjectionDialog
            mandate={mandate}
            onDone={() => {
              void navigate('/mandate', {
                state: { notice: 'Der Widerspruch wurde erfasst und das Mandat gelöscht.' },
              });
            }}
            onCancel={() => {
              setDialog(undefined);
            }}
          />
        )}
        {dialog === 'handover' && (
          <HandoverCorrectionDialog
            mandate={mandate}
            onDone={(corrected) => {
              changed(corrected, 'handover');
            }}
            onCancel={() => {
              setDialog(undefined);
            }}
          />
        )}
        {dialog === 'termination' && (
          <TerminationDialog
            mandate={mandate}
            onDone={(recorded) => {
              finished(recorded, 'termination');
            }}
            onCancel={() => {
              setDialog(undefined);
            }}
          />
        )}
        {dialog === 'exclusion' && (
          <ExclusionDialog
            mandate={mandate}
            onDone={(excluded) => {
              changed(excluded, 'exclusion');
            }}
            onCancel={() => {
              setDialog(undefined);
            }}
          />
        )}
        {dialog === 'revocation' && (
          <RevocationDialog
            mandate={mandate}
            onDone={(recorded) => {
              finished(recorded, 'revocation');
            }}
            onCancel={() => {
              setDialog(undefined);
            }}
          />
        )}
        {reduced && (
          <p className="notice">
            Kontaktdaten, Bemerkungen, ‚Mitglied seit‘ und die Aushändigung der Unterlagen wurden
            nach Ablauf der Aufbewahrungsfrist gelöscht.
          </p>
        )}
        {!reduced && <OfficeQuerySection mandateId={mandate.id} />}
        {!archived && !reduced && <SumReviewHint mandate={mandate} onChanged={changed} />}
        <VersionBar
          mandate={mandate}
          {...(limits === undefined
            ? {}
            : {
                maxMonths: limits.versionValidFromMonths,
                handoverDays: limits.documentsHandoverDays,
              })}
          onChanged={changed}
        />
        <Group title="Versicherungsnehmer">
          <Entry label="Name">{policyholderName(content.policyholder)}</Entry>
          {!reduced && (
            <>
              <Entry label="Telefon">{optional(contact?.phone)}</Entry>
              <Entry label="Mobiltelefon">{optional(contact?.mobile)}</Entry>
              <Entry label="E-Mail">{optional(contact?.email)}</Entry>
            </>
          )}
        </Group>
        <Group title="Adresse">
          <Entry label="Straße und Hausnummer">
            {content.address.street} {content.address.houseNumber}
          </Entry>
          <Entry label="Postleitzahl und Ort">
            {content.address.postalCode} {content.address.city}
          </Entry>
        </Group>
        <Group title="Einzugsermächtigung">
          <Entry label="Einzugsermächtigung">{content.directDebit ? 'Ja' : 'Nein'}</Entry>
          {content.bankAccount !== null && content.bankAccount !== undefined && (
            <>
              <Entry label="Kontoinhaber">{content.bankAccount.accountHolder}</Entry>
              <Entry label="IBAN">
                {formatIban(content.bankAccount.iban)}
                {!checkIban(content.bankAccount.iban).valid && (
                  <span className="hint">
                    {' '}
                    IBAN entspricht nicht den Regeln, bitte mit dem Mitglied klären. Das Mandat
                    lässt sich erst nach Korrektur der IBAN wieder speichern.
                  </span>
                )}
              </Entry>
              {mandate.bank !== undefined && mandate.bank !== null && (
                <Entry label="Bank">
                  <BankInfo lookup={{ kind: 'bank', bank: mandate.bank }} />
                </Entry>
              )}
            </>
          )}
        </Group>
        <Group title="Daten">
          <Entry label="Gültig ab">{formatDate(content.validFrom)}</Entry>
          {!reduced && (
            <>
              <Entry label="Mitglied seit">{optionalDate(content.memberSince)}</Entry>
              <Entry label="Unterlagen ausgehändigt am">
                {optionalDate(mandate.documentsHandedOverOn)}
              </Entry>
            </>
          )}
        </Group>
        <PolicyholderChangeSection mandate={mandate} onChanged={changed} />
        <TerminationSection mandate={mandate} onChanged={changed} />
        {/* „Optierend“ stays after the retention period: it says how the sums count (018 FR-009). */}
        <Group title={reduced ? 'Steuer' : 'Bemerkungen und Steuer'}>
          {!reduced && (
            <>
              <Entry label="Bemerkung (öffentlich)">{optional(content.publicNote)}</Entry>
              <Entry label="Bemerkung (intern)">{optional(content.internalNote)}</Entry>
            </>
          )}
          <Entry label="Optierend">{vat}</Entry>
        </Group>
        <Group title="Versicherungssummen in Euro" amounts>
          {SUM_FIELDS.map((field) => (
            <Fragment key={field}>
              {field === DEAD_STOCK_FIELDS[0] && (
                <Entry label={`${DEAD_STOCK_GROUP} (Zwischensumme 2a bis 2c)`}>
                  {formatAmount(deadStockSubtotal((part) => content.insuredSums[part]) ?? '0')}
                </Entry>
              )}
              <Entry label={sumLabel(field)}>
                {formatAmount(content.insuredSums[field])}
                {isPositionSum(field) && <span className="hint"> (aus Positionen)</span>}
                {todayValue(field) !== undefined && (
                  // The values on today follow from the depreciation plans (019 FR-013).
                  <span className="hint depreciation-today">
                    {' '}
                    heute: {formatAmount(todayValue(field) ?? '0')} €
                  </span>
                )}
                {basisOf(field) !== undefined && (
                  <span className="hint value-basis"> {basisOf(field)}</span>
                )}
                {limitHints[field] !== undefined && (
                  <span className="hint limit-hint" role="note">
                    {' '}
                    {limitHints[field]}
                  </span>
                )}
              </Entry>
            </Fragment>
          ))}
          <Entry label="Gesamte Versicherungssumme neu" total>
            {formatAmount(mandate.totalSumNew)}
          </Entry>
          <Entry label="Gesamte Versicherungssumme alt">
            {formatAmount(mandate.totalSumPrevious)}
          </Entry>
        </Group>
      </LockedArea>
      <PositionsSection
        mandate={mandate}
        // Positions, groups, rooms and buildings change only in an open version (020 FR-003).
        editable={!archived && mandate.openVersion !== undefined}
        reduced={reduced}
        onChanged={changed}
        singleItemRules={singleItemRules}
        requestedDraft={requestedDraft}
        targetPositionId={target.id}
        targetKey={target.key}
      />
      <LockedArea>
        <DepreciationPlans mandate={mandate} />
        <VersionHistory mandate={mandate} />
        <SignedDocumentsSection mandate={mandate} />
        <LockableLink to="/mandate">Zur Mandatsliste</LockableLink>
      </LockedArea>
    </section>
  );
}

/**
 * A titled group of entries.
 *
 * @param props title and entries
 * @param props.title the title
 * @param props.amounts whether the values are amounts and stand below each other
 * @param props.children the entries
 * @returns the group
 */
function Group(props: {
  readonly title: string;
  readonly amounts?: boolean;
  readonly children: ReactNode;
}): React.JSX.Element {
  return (
    <section aria-label={props.title} className="box">
      <h2>{props.title}</h2>
      <dl className={props.amounts === true ? 'entries sums' : 'entries'}>{props.children}</dl>
    </section>
  );
}
