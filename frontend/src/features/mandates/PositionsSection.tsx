/**
 * Positions of a mandate on its detail page (spec 010 US1 to US4, contracts/ui.md).
 *
 * Positions are grouped by their insured sum in the grouping 1 to 7 of spec 012, with the
 * subtotal of group 2, and ordered as the server sends them (sort order, then title). Each shows amount × quantity, notes, vehicle details and a thumbnail of its photo.
 * Under a sum with groups (rooms, stables, free groups of spec 015) the positions stand under
 * their group with its subtotal, followed by the positions without group.
 * Archived mandates show the positions without any change actions (FR-028 of 001).
 */
import { Fragment, useState } from 'react';
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { SUM_FIELDS, type Mandate, type SumField } from './mandateFormValues';
import {
  DEAD_STOCK_FIELDS,
  DEAD_STOCK_GROUP,
  deadStockSubtotal,
  isDeadStock,
  sumLabel,
} from './sumGroups';
import { MAX_PHOTO_BYTES, PHOTO_TYPES, shrinkPhoto } from './photoResize';
import { calculationText, cropType, vatHint } from './harvest';
import { PositionForm } from './PositionForm';
import { PositionGroupForm } from './PositionGroupForm';
import {
  deleteGroup,
  groupHeading,
  groupProblemText,
  groupWord,
  partsOf,
  ungroupedLabel,
  type PositionGroup,
} from './positionGroups';
import {
  deletePhoto,
  deletePosition,
  KIND_LABELS,
  photoUrl,
  positionProblemText,
  uploadPhoto,
  formatMeasure,
  MACHINE_TYPES,
  VEHICLE_TYPES,
  type Position,
} from './positionsApi';

/** Properties of the section. */
export interface PositionsSectionProps {
  /** The mandate with its positions. */
  readonly mandate: Mandate;
  /** Whether changes are possible. */
  readonly editable: boolean;
  /** Whether values without retention duty were deleted (004 FR-003). */
  readonly reduced: boolean;
  /**
   * Called with the mandate after a change.
   *
   * @param mandate the changed mandate
   */
  readonly onChanged: (mandate: Mandate) => void;
}

/** Open dialog of the section. */
type Dialog =
  | { readonly kind: 'form'; readonly position?: Position }
  | { readonly kind: 'delete'; readonly position: Position }
  | { readonly kind: 'deletePhoto'; readonly position: Position }
  | { readonly kind: 'group'; readonly group?: PositionGroup }
  | { readonly kind: 'deleteGroup'; readonly group: PositionGroup }
  | undefined;

/**
 * The label of a machine type.
 *
 * @param value the constant
 * @returns the label, or undefined
 */
function machineTypeLabel(value: string | null | undefined): string | undefined {
  return MACHINE_TYPES.find((type) => type.value === value)?.label;
}

/**
 * The label of a vehicle type.
 *
 * @param value the constant
 * @returns the label, or undefined
 */
function vehicleTypeLabel(value: string | null | undefined): string | undefined {
  return VEHICLE_TYPES.find((type) => type.value === value)?.label;
}

/**
 * The positions section.
 *
 * @param props the properties
 * @returns the section
 */
export function PositionsSection(props: PositionsSectionProps): React.JSX.Element {
  const { mandate, editable, reduced, onChanged } = props;
  const [dialog, setDialog] = useState<Dialog>(undefined);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [busy, setBusy] = useState<string | undefined>(undefined);
  const positions = mandate.positions ?? [];
  const groups = mandate.positionGroups ?? [];

  /**
   * Whether a sum is listed: it has positions or groups.
   *
   * @param field the sum
   * @returns true if listed
   */
  function listed(field: string): boolean {
    return (
      positions.some((position) => position.insuredSum === field) ||
      groups.some((group) => group.insuredSum === field)
    );
  }

  /**
   * Shows the mandate after a change.
   *
   * @param changed the changed mandate
   */
  function done(changed: Mandate): void {
    setDialog(undefined);
    setProblem(undefined);
    onChanged(changed);
  }

  /**
   * Runs a change and shows its problem.
   *
   * @param positionId the position
   * @param change the change
   */
  async function run(positionId: string, change: () => Promise<Mandate>): Promise<void> {
    setBusy(positionId);
    try {
      done(await change());
    } catch (error: unknown) {
      setDialog(undefined);
      setProblem(groupProblemText(error) ?? positionProblemText(error));
    } finally {
      setBusy(undefined);
    }
  }

  /**
   * Uploads a chosen photo.
   *
   * @param position the position
   * @param file the chosen file
   */
  function choosePhoto(position: Position, file: File): void {
    if (!(PHOTO_TYPES as readonly string[]).includes(file.type)) {
      setProblem('Bitte ein Foto im Format JPEG oder PNG wählen.');
      return;
    }
    setBusy(position.id);
    void shrinkPhoto(file).then((image) => {
      if (image.size > MAX_PHOTO_BYTES) {
        setBusy(undefined);
        setProblem('Das Foto ist größer als 10 MB.');
        return;
      }
      void run(position.id, () => uploadPhoto(mandate, position.id, image));
    });
  }

  /**
   * The list of positions with their actions.
   *
   * @param list the positions
   * @returns the list
   */
  function positionList(list: readonly Position[]): React.JSX.Element {
    return (
      <ul className="positions">
        {list.map((position) => (
          <li key={position.id} className="position">
            <PositionView mandate={mandate} position={position} reduced={reduced} />
            {editable && (
              <div className="actions">
                <button
                  type="button"
                  disabled={busy === position.id}
                  onClick={() => {
                    setDialog({ kind: 'form', position });
                  }}
                >
                  Ändern
                </button>
                <label>
                  {position.hasPhoto ? 'Foto ersetzen' : 'Foto hinzufügen'}
                  <input
                    type="file"
                    accept="image/jpeg,image/png"
                    disabled={busy === position.id}
                    onChange={(event) => {
                      const file = event.target.files?.[0];
                      event.target.value = '';
                      if (file !== undefined) {
                        choosePhoto(position, file);
                      }
                    }}
                  />
                </label>
                {position.hasPhoto && (
                  <button
                    type="button"
                    disabled={busy === position.id}
                    onClick={() => {
                      setDialog({ kind: 'deletePhoto', position });
                    }}
                  >
                    Foto entfernen
                  </button>
                )}
                <button
                  type="button"
                  disabled={busy === position.id}
                  onClick={() => {
                    setDialog({ kind: 'delete', position });
                  }}
                >
                  Löschen
                </button>
              </div>
            )}
            {busy === position.id && <p aria-busy="true">Wird gespeichert …</p>}
          </li>
        ))}
      </ul>
    );
  }

  /**
   * The actions of a group; the name is part of their accessible names.
   *
   * @param field the sum
   * @param group the group
   * @returns the actions
   */
  function groupActions(field: SumField, group: PositionGroup): React.JSX.Element {
    const word = groupWord(field);
    return (
      <div className="actions">
        <button
          type="button"
          disabled={busy === group.id}
          aria-label={`${word} „${group.name}“ bearbeiten`}
          onClick={() => {
            setDialog({ kind: 'group', group });
          }}
        >
          Bearbeiten
        </button>
        <button
          type="button"
          disabled={busy === group.id}
          aria-label={`${word} „${group.name}“ löschen`}
          onClick={() => {
            setDialog({ kind: 'deleteGroup', group });
          }}
        >
          Löschen
        </button>
        {busy === group.id && <p aria-busy="true">Wird gespeichert …</p>}
      </div>
    );
  }

  return (
    <section aria-label="Positionen">
      <h2>Positionen</h2>
      <p className="hint">
        Hat eine Versicherungssumme Positionen, ergibt sie sich aus Betrag × Anzahl aller ihrer
        Positionen.
      </p>
      {problem !== undefined && <p role="alert">{problem}</p>}
      {editable && (
        <div className="actions">
          <button
            type="button"
            onClick={() => {
              setDialog({ kind: 'form' });
            }}
          >
            Position hinzufügen
          </button>
          <button
            type="button"
            onClick={() => {
              setDialog({ kind: 'group' });
            }}
          >
            Raum oder Gruppe hinzufügen
          </button>
        </div>
      )}
      {positions.length === 0 && <p>Keine Positionen erfasst.</p>}
      {SUM_FIELDS.map((field) => {
        if (!listed(field)) {
          return null;
        }
        const group = positions.filter((position) => position.insuredSum === field);
        const parts = partsOf(mandate, field);
        const firstOfDeadStock =
          isDeadStock(field) && DEAD_STOCK_FIELDS.find((part) => listed(part)) === field;
        return (
          <Fragment key={field}>
            {firstOfDeadStock && (
              <p className="group-subtotal">
                {DEAD_STOCK_GROUP}: Zwischensumme 2a bis 2c{' '}
                {formatAmount(
                  deadStockSubtotal((part) => mandate.content.insuredSums[part]) ?? '0',
                )}{' '}
                €
              </p>
            )}
            <section aria-label={sumLabel(field)} className="position-group">
              <h3>
                {sumLabel(field)}: {formatAmount(mandate.content.insuredSums[field])} €
              </h3>
              {field === 'harvestValue' &&
                harvestPartLines(group).map((line) => (
                  <p key={line} className="group-subtotal">
                    {line}
                  </p>
                ))}
              {parts.length === 0
                ? positionList(group)
                : parts.map((part) => {
                    const heading =
                      part.group === undefined ? ungroupedLabel(field) : groupHeading(part.group);
                    return (
                      <section
                        key={part.group?.id ?? 'ungrouped'}
                        aria-label={heading}
                        className="position-subgroup"
                      >
                        <h4>
                          {heading}: Zwischensumme {formatAmount(part.subtotal ?? '0')} €
                        </h4>
                        {editable && part.group !== undefined && groupActions(field, part.group)}
                        {part.positions.length === 0 ? (
                          <p>Keine Positionen zugeordnet.</p>
                        ) : (
                          positionList(part.positions)
                        )}
                      </section>
                    );
                  })}
            </section>
          </Fragment>
        );
      })}
      {dialog?.kind === 'form' && (
        <PositionForm
          mandate={mandate}
          position={dialog.position}
          onDone={done}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
      {dialog?.kind === 'delete' && (
        <ConfirmDialog
          title="Position löschen"
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={mandate.content.policyholder.name}
          subject={dialog.position.title}
          consequences={[
            'Die Position und ihr Foto werden gelöscht.',
            'Die Versicherungssumme wird neu berechnet.',
          ]}
          confirmLabel="Position löschen"
          onConfirm={() =>
            void run(dialog.position.id, () => deletePosition(mandate, dialog.position.id))
          }
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
      {dialog?.kind === 'group' && (
        <PositionGroupForm
          mandate={mandate}
          group={dialog.group}
          onDone={done}
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
      {dialog?.kind === 'deleteGroup' && (
        <ConfirmDialog
          title={`${groupWord(dialog.group.insuredSum as SumField)} löschen`}
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={mandate.content.policyholder.name}
          subject={dialog.group.name}
          consequences={deleteGroupConsequences(dialog.group, positions)}
          confirmLabel={`${groupWord(dialog.group.insuredSum as SumField)} löschen`}
          onConfirm={() =>
            void run(dialog.group.id, () => deleteGroup(mandate, dialog.group.id, true))
          }
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
      {dialog?.kind === 'deletePhoto' && (
        <ConfirmDialog
          title="Foto entfernen"
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={mandate.content.policyholder.name}
          subject={dialog.position.title}
          consequences={['Das Foto der Position wird gelöscht.']}
          confirmLabel="Foto entfernen"
          onConfirm={() =>
            void run(dialog.position.id, () => deletePhoto(mandate, dialog.position.id))
          }
          onCancel={() => {
            setDialog(undefined);
          }}
        />
      )}
    </section>
  );
}

/**
 * The consequences of deleting a group (FR-006): its positions stay without group.
 *
 * @param group the group
 * @param positions all positions of the mandate
 * @returns the sentences
 */
export function deleteGroupConsequences(
  group: PositionGroup,
  positions: readonly Position[],
): string[] {
  const count = positions.filter((position) => position.groupId === group.id).length;
  const room = group.insuredSum === 'householdContents';
  const subject = room ? 'Der Raum' : 'Die Gruppe';
  if (count === 0) {
    return [`${subject} wird gelöscht. ${room ? 'Er' : 'Sie'} enthält keine Positionen.`];
  }
  const what = count === 1 ? '1 Position' : `${String(count)} Positionen`;
  const verb = count === 1 ? 'Sie bleibt' : 'Sie bleiben';
  const stand = count === 1 ? 'steht' : 'stehen';
  return [
    `${subject} enthält ${what}. ${verb} erhalten und ${stand} danach ${room ? 'ohne Raum' : 'ohne Gruppe'}.`,
    'Die Versicherungssumme ändert sich nicht.',
  ];
}

/**
 * One position.
 *
 * @param props mandate, position and whether reduced
 * @param props.mandate the mandate
 * @param props.position the position
 * @param props.reduced whether values without retention duty were deleted
 * @returns the position
 */
function PositionView(props: {
  readonly mandate: Mandate;
  readonly position: Position;
  readonly reduced: boolean;
}): React.JSX.Element {
  const { mandate, position, reduced } = props;
  const vehicle = position.vehicle;
  const machine = position.machine;
  const measure = position.measure;
  const harvest = position.harvest;
  const serialNumber = machine?.serialNumber;
  const repeatedSerial =
    serialNumber !== null &&
    serialNumber !== undefined &&
    (mandate.positions ?? []).filter((other) => other.machine?.serialNumber === serialNumber)
      .length > 1;
  return (
    <article aria-label={position.title}>
      <h4>
        {position.title}
        {position.kind !== 'GENERAL' && (
          <span className="badge"> {KIND_LABELS[position.kind]}</span>
        )}
      </h4>
      {position.hasPhoto && (
        <a href={photoUrl(mandate, position.id, false)} target="_blank" rel="noopener noreferrer">
          <img
            src={photoUrl(mandate, position.id, true)}
            alt={`Foto: ${position.title}`}
            className="position-photo"
            loading="lazy"
          />
        </a>
      )}
      <dl>
        <div className="entry">
          <dt>Betrag</dt>
          <dd>
            {position.quantity === '1'
              ? `${formatAmount(position.amount)} €`
              : `${position.quantity} × ${formatAmount(position.amount)} € = ${formatAmount(position.value)} €`}
          </dd>
        </div>
        {harvest !== null && harvest !== undefined && (
          <>
            <Line label="Fruchtart" value={cropType(harvest.cropType).label} />
            <Line label="Rechnung" value={calculationText(harvest)} />
            {harvest.unroundedAmount !== null && harvest.unroundedAmount !== undefined && (
              <Line label="Hinweis" value={vatHint(harvest.unroundedAmount)} />
            )}
          </>
        )}
        {vehicle !== null && vehicle !== undefined && (
          <>
            {vehicle.registrationPlate !== null && vehicle.registrationPlate !== undefined && (
              <Line label="Kennzeichen" value={vehicle.registrationPlate} />
            )}
            {vehicle.vin !== null && vehicle.vin !== undefined && (
              <Line label="FIN" value={vehicle.vin} />
            )}
            <Line
              label="Fahrzeug"
              value={[vehicle.manufacturer, vehicle.model, vehicleTypeLabel(vehicle.vehicleType)]
                .filter((part) => part !== null && part !== undefined && part !== '')
                .join(', ')}
            />
            {vehicle.firstRegistration !== null && vehicle.firstRegistration !== undefined && (
              <Line label="Erstzulassung" value={formatDate(vehicle.firstRegistration)} />
            )}
          </>
        )}
        {machine !== null && machine !== undefined && (
          <>
            <Line
              label="Maschine"
              value={[machine.manufacturer, machine.model, machineTypeLabel(machine.machineType)]
                .filter((part) => part !== null && part !== undefined && part !== '')
                .join(', ')}
            />
            <Line label="Seriennummer" value={serialNumber} />
            {repeatedSerial && (
              <Line label="Hinweis" value="Diese Seriennummer kommt im Mandat mehrfach vor." />
            )}
            <Line label="Baujahr" value={machine.yearOfManufacture} />
            <Line label="Ausführung" value={machine.variant} />
          </>
        )}
        {measure !== null && measure !== undefined && (
          <Line label="Menge" value={formatMeasure(measure)} />
        )}
        {!reduced && (
          <>
            <Line label="Beschreibung" value={position.description} />
            <Line label="Bemerkung extern" value={position.publicNote} />
            <Line label="Bemerkung intern" value={position.internalNote} />
          </>
        )}
      </dl>
    </article>
  );
}

/**
 * One entry, left out if empty.
 *
 * @param props label and value
 * @param props.label the label
 * @param props.value the value
 * @returns the entry, or nothing
 */
function Line(props: {
  readonly label: string;
  readonly value: string | null | undefined;
}): React.JSX.Element | null {
  if (props.value === null || props.value === undefined || props.value === '') {
    return null;
  }
  return (
    <div className="entry">
      <dt>{props.label}</dt>
      <dd className="preserve-lines">{props.value}</dd>
    </div>
  );
}

/** Crop types listed as „darunter“ under sum 1, with their texts (014 FR-008). */
const HARVEST_PARTS = [
  ['OLD_HARVEST_STOCKS', 'darunter Vorräte aus alter Ernte'],
  ['CLEARANCE_WORK', 'darunter Aufräumarbeiten'],
] as const;

/**
 * The „darunter“ lines of sum 1: Vorräte and Aufräumarbeiten, once there are such positions
 * (014 FR-008).
 *
 * @param group the positions of sum 1
 * @returns the lines
 */
export function harvestPartLines(group: readonly Position[]): string[] {
  const lines: string[] = [];
  for (const [code, text] of HARVEST_PARTS) {
    const parts = group.filter((position) => position.harvest?.cropType === code);
    if (parts.length > 0) {
      const cents = parts.reduce((sum, position) => sum + toCents(position.value), 0n);
      lines.push(`${text}: ${formatAmount(fromCents(cents))} €`);
    }
  }
  return lines;
}

/**
 * Cents of an amount in API format.
 *
 * @param value the amount
 * @returns cents
 */
function toCents(value: string): bigint {
  const [integer = '0', decimals = ''] = value.split('.');
  return BigInt(integer) * 100n + BigInt(decimals.padEnd(2, '0').slice(0, 2));
}

/**
 * An amount in API format.
 *
 * @param cents the cents
 * @returns the amount
 */
function fromCents(cents: bigint): string {
  return `${(cents / 100n).toString()}.${(cents % 100n).toString().padStart(2, '0')}`;
}
