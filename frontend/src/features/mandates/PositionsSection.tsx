/**
 * Positions of a mandate on its detail page (spec 010 US1 to US4, contracts/ui.md).
 *
 * Positions are grouped by their insured sum in the grouping 1 to 7 of spec 012, with the
 * subtotal of group 2, and ordered as the server sends them (sort order, then title). Each shows
 * amount × quantity, notes, vehicle details and a thumbnail of its photo, which opens the large one.
 * Under a sum with groups (rooms, stables, free groups of spec 015) the positions stand under
 * their group with its subtotal, followed by the positions without group.
 * Archived mandates show the positions without any change actions (FR-028 of 001).
 * A filter hides positions and headings that do not match, on screen only (spec 029); sums, print
 * and questions before deleting always cover all positions.
 */
import { Fragment, useEffect, useId, useState } from 'react';
import { getDraft } from '../drafts/draftsApi';
import type { RequestedDraft } from '../drafts/useFormDraft';
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import { useDocumentPreview } from '../../shared/preview/useDocumentPreview';
import { ConfirmDialog } from '../../shared/ui/ConfirmDialog';
import { isWindowOpen } from '../../shared/ui/Modal';
import { LockedArea } from '../../shared/ui/PageLock';
import { SUM_FIELDS, type Mandate, type SumField } from './mandateFormValues';
import {
  DEAD_STOCK_FIELDS,
  DEAD_STOCK_GROUP,
  deadStockSubtotal,
  isDeadStock,
  sumLabel,
  valueBasis,
  type ValueBasis,
} from './sumGroups';
import { MAX_PHOTO_BYTES, PHOTO_TYPES, shrinkPhoto } from './photoResize';
import { calculationText, cropType, vatHint } from './harvest';
import { PositionForm } from './PositionForm';
import { BuildingForm } from './BuildingForm';
import { deleteBuilding, deleteBuildingConsequences, type Building } from './buildings';
import { afterStep, layoutOf, type DragItem } from './householdOrder';
import { PositionGroupForm } from './PositionGroupForm';
import { useHouseholdDrag } from './useHouseholdDrag';
import {
  deleteGroup,
  groupHeading,
  groupProblemText,
  groupWord,
  conflictingRoomIds,
  householdSections,
  isStandardKind,
  partsOf,
  type BuildingSection,
  type GroupPart,
  reorderHousehold,
  ungroupedLabel,
  type PositionGroup,
} from './positionGroups';
import {
  deletePhoto,
  deletePosition,
  KIND_LABELS,
  positionProblemText,
  uploadPhoto,
  formatMeasure,
  loadPhoto,
  MACHINE_TYPES,
  photoProblemText,
  thumbnailUrl,
  VEHICLE_TYPES,
  type Position,
} from './positionsApi';
import { TargetMark } from '../search/MissingPosition';
import { PositionFilterField } from '../search/PositionFilterField';
import { usePositionFilter } from '../search/usePositionFilter';
import { positionElementId } from '../search/useTargetPosition';
import { belongsToSingleItems } from './singleItem';
import type { SingleItemRules } from './singleItemRulesApi';
import { policyholderName } from './policyholderName';
import './mandatePages.css';

/** The busy marker while a new order is saved. */
const ORDER_BUSY = 'household-order';

/** The sum with buildings and standard groups (016). */
const HOUSEHOLD_SUM: SumField = 'householdContents';

/** Properties of the section. */
export interface PositionsSectionProps {
  /** The mandate with its positions. */
  readonly mandate: Mandate;
  /** Whether changes are possible. */
  readonly editable: boolean;
  /** Whether values without retention duty were deleted (004 FR-003). */
  readonly reduced: boolean;
  /** The rules for single items valid today, for the position form (019); optional. */
  readonly singleItemRules?: SingleItemRules | undefined;
  /**
   * Called with the mandate after a change.
   *
   * @param mandate the changed mandate
   */
  readonly onChanged: (mandate: Mandate) => void;
  /** A draft named in the address of the page; its dialog opens (025 research R8). */
  readonly requestedDraft?: RequestedDraft | undefined;
  /** The position that a hit of the search opened, if any (026 FR-011). */
  readonly targetPositionId?: string | undefined;
  /** Changes with every jump to a position, so a filter never hides it (029 FR-013). */
  readonly targetKey?: string | undefined;
}

/** Open dialog of the section. */
type Dialog =
  | { readonly kind: 'form'; readonly position?: Position }
  | { readonly kind: 'delete'; readonly position: Position }
  | { readonly kind: 'deletePhoto'; readonly position: Position }
  | { readonly kind: 'group'; readonly group?: PositionGroup }
  | { readonly kind: 'deleteGroup'; readonly group: PositionGroup }
  | { readonly kind: 'building'; readonly building?: Building }
  | { readonly kind: 'deleteBuilding'; readonly building: Building }
  | undefined;

/** An object saved in a dialog. */
interface Saved {
  /** What it is. */
  readonly kind: 'position' | 'group' | 'building';
  /** Its ID. */
  readonly id: string;
  /**
   * The filter when the saved state was first shown, not when saving started; the notice ends with the
   * next input (029 research R6).
   */
  readonly filterText?: string;
}

/** The notice about a saved object that the filter hides (029 FR-012, contracts/ui.md). */
const HIDDEN_NOTICES: Readonly<Record<Saved['kind'], string>> = {
  position: 'Gespeichert. Die Position ist wegen des Filters ausgeblendet.',
  group: 'Gespeichert. Der Raum oder die Gruppe ist wegen des Filters ausgeblendet.',
  building: 'Gespeichert. Das Gebäude ist wegen des Filters ausgeblendet.',
};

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
  const { mandate, editable, reduced, onChanged, singleItemRules } = props;
  const preview = useDocumentPreview();
  const [dialog, setDialog] = useState<Dialog>(undefined);
  const [draftRequest, setDraftRequest] = useState<RequestedDraft | undefined>(undefined);
  const requested = props.requestedDraft;

  useEffect(() => {
    if (requested === undefined || !editable) {
      return undefined;
    }
    let active = true;
    getDraft(requested.id).then(
      (draft) => {
        if (!active) {
          return;
        }
        const opened = draft.mandateId === mandate.id ? dialogOf(draft, mandate) : undefined;
        // Below a question the form would lock its buttons; the draft stays in „Meine Entwürfe“.
        if (opened === undefined || isWindowOpen()) {
          requested.handled();
          return;
        }
        setDraftRequest(requested);
        setDialog(opened);
      },
      () => {
        requested.handled();
      },
    );
    return () => {
      active = false;
    };
    // Opens once per named draft.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [requested?.id, editable]);
  const [problem, setProblem] = useState<string | undefined>(undefined);
  const [busy, setBusy] = useState<string | undefined>(undefined);
  const positions = mandate.positions ?? [];
  const groups = mandate.positionGroups ?? [];
  /**
   * How the amounts of a sum count, shown for an optierendes mandate only (spec 018 FR-005).
   *
   * @param field the field name of the sum
   * @returns `netto`, `brutto` or `undefined`
   */
  const basisOf = (field: string): ValueBasis | undefined =>
    valueBasis(mandate.content.vatDeductible, field);
  const layout = layoutOf(mandate);
  const conflicts = conflictingRoomIds(mandate);
  const filter = usePositionFilter(mandate, { id: props.targetPositionId, key: props.targetKey });
  const [saved, setSaved] = useState<Saved | undefined>(undefined);
  if (saved !== undefined && saved.filterText === undefined) {
    setSaved({ ...saved, filterText: filter.text });
  } else if (saved !== undefined && saved.filterText !== filter.text) {
    // The notice ends for good, also if the same term is typed again (029 research R6).
    setSaved(undefined);
  }
  const orderNoteId = useId();
  const movable = layout.length > 1 || layout.some((building) => building.roomIds.length > 0);
  // Hidden neighbours would make the new place a guess (029 FR-014).
  const drag = useHouseholdDrag(
    layout,
    editable && busy === undefined && !filter.active,
    (next) => {
      void run(ORDER_BUSY, () => reorderHousehold(mandate, next));
    },
  );

  /**
   * The classes of an element that is hidden on screen if the filter leaves none of its positions.
   *
   * @param classes its own classes
   * @param own its positions
   * @returns the classes
   */
  function filtered(classes: string, own: readonly Position[]): string {
    return filter.active && !own.some((position) => filter.shows(position.id))
      ? `${classes} filtered-out`
      : classes;
  }

  /**
   * The notice about the last saved object while the filter hides it.
   *
   * @returns the text, or undefined
   */
  function hiddenNotice(): string | undefined {
    // A change elsewhere on the page, such as discarding the version, can remove the object again.
    if (!filter.active || saved === undefined || !exists(mandate, saved)) {
      return undefined;
    }
    const own = positionsOf(mandate, saved);
    return own.some((position) => filter.shows(position.id))
      ? undefined
      : HIDDEN_NOTICES[saved.kind];
  }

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
   * „Nach oben“ and „Nach unten“ of a room or building, and the handle to drag it (016 FR-006a,
   * FR-006b; contracts/ui.md „Reihenfolge von Gebäuden und Räumen“).
   *
   * @param item the room or building
   * @param label its accessible name, e.g. „Raum „Küche““
   * @returns the actions
   */
  function orderActions(item: DragItem, label: string): React.JSX.Element {
    const up = afterStep(layout, item, -1);
    const down = afterStep(layout, item, 1);
    return (
      <div className="actions">
        {/* Only the icon is draggable, so the text of the section stays selectable. Keyboard and
            screen reader users move with „Nach oben“ and „Nach unten“ (016 research R13). */}
        {!filter.active && (
          <span
            ref={drag.iconRef(item)}
            className="drag-handle"
            title="Zum Verschieben ziehen"
            aria-hidden="true"
          >
            ⠿
          </span>
        )}
        <button
          type="button"
          disabled={busy !== undefined || filter.active || up === undefined}
          aria-describedby={filter.active ? orderNoteId : undefined}
          aria-label={`${label} nach oben`}
          onClick={() => {
            if (up !== undefined) {
              void run(ORDER_BUSY, () => reorderHousehold(mandate, up));
            }
          }}
        >
          Nach oben
        </button>
        <button
          type="button"
          disabled={busy !== undefined || filter.active || down === undefined}
          aria-describedby={filter.active ? orderNoteId : undefined}
          aria-label={`${label} nach unten`}
          onClick={() => {
            if (down !== undefined) {
              void run(ORDER_BUSY, () => reorderHousehold(mandate, down));
            }
          }}
        >
          Nach unten
        </button>
      </div>
    );
  }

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
   * @param own the dialog the change belongs to, if any
   */
  function done(changed: Mandate, own?: Dialog): void {
    closeOwn(own);
    setDraftRequest(undefined);
    setProblem(undefined);
    const object = savedObject(own, mandate, changed);
    setSaved(object);
    onChanged(changed);
  }

  /**
   * Runs a change and shows its problem.
   *
   * @param positionId the position
   * @param change the change
   * @param own the dialog that confirmed the change, if any
   */
  async function run(
    positionId: string,
    change: () => Promise<Mandate>,
    own?: Dialog,
  ): Promise<void> {
    setBusy(positionId);
    try {
      done(await change(), own);
    } catch (error: unknown) {
      closeOwn(own);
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
   * Whether a single item outside 2c meets a condition and so belongs to 2c (019 FR-018).
   *
   * @param position the position
   * @returns whether the hint appears
   */
  function belongsTo2c(position: Position): boolean {
    const item = position.singleItem;
    return (
      item !== null &&
      item !== undefined &&
      belongsToSingleItems(
        position.insuredSum as SumField,
        item.mostlyUsedOutside,
        item.contractingCommunity,
        mandate.content.commercialOperation === true,
      )
    );
  }

  /**
   * Shows the large photo above the page (032 US4). VERA has written its file anew, so it is not one
   * from someone else.
   *
   * @param position the position with the photo
   */
  function viewPhoto(position: Position): void {
    preview.open({
      title: 'Foto',
      details: [`Mandat ${String(mandate.mandateNumber)}`, position.title],
      description: `Foto: ${position.title}`,
      origin: 'VERA',
      /** @inheritdoc */
      load: () => loadPhoto(mandate, position.id),
      describeProblem: photoProblemText,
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
          <li
            key={position.id}
            id={positionElementId(position.id)}
            tabIndex={-1}
            className={filtered(
              position.id === props.targetPositionId ? 'position target-position' : 'position',
              [position],
            )}
          >
            {position.id === props.targetPositionId && <TargetMark />}
            <PositionView
              mandate={mandate}
              position={position}
              reduced={reduced}
              /** Shows the photo of this position. */
              onViewPhoto={() => {
                viewPhoto(position);
              }}
            />
            {belongsTo2c(position) && (
              <p className="notice">
                Dieser Gegenstand gehört nach 2c (Totes Inventar Einzelstücke) und wird dort
                abgeschrieben.
              </p>
            )}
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
                {/* A new photo deletes the old one at once (031 FR-012). */}
                <label className={position.hasPhoto ? 'file-button danger' : 'file-button'}>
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

  /**
   * One group with its positions and subtotal; under 4 rooms are draggable and the standard groups
   * take rooms dropped after the last room (016 FR-006b).
   *
   * @param field the sum
   * @param part the group with its positions
   * @param Heading the heading element: h4 directly under the sum, h5 inside a building
   * @returns the section
   */
  function partSection(field: SumField, part: GroupPart, Heading: 'h4' | 'h5'): React.JSX.Element {
    const heading = part.group === undefined ? ungroupedLabel(field) : groupHeading(part.group);
    // Under 4 empty rooms and standard groups are not printed (016 FR-010).
    const hiddenInPrint = field === HOUSEHOLD_SUM && part.positions.length === 0;
    const group = part.group;
    const room = field === HOUSEHOLD_SUM && group !== undefined && !isStandardKind(group.kind);
    const buildingId = group?.buildingId ?? undefined;
    let ref: ReturnType<typeof drag.itemRef> | undefined;
    if (editable && room) {
      ref = drag.itemRef({ type: 'room', id: group.id });
    } else if (editable && field === HOUSEHOLD_SUM && buildingId !== undefined) {
      ref = drag.endRef(buildingId);
    }
    return (
      <section
        key={part.group?.id ?? 'ungrouped'}
        ref={ref}
        aria-label={heading}
        className={filtered(
          hiddenInPrint ? 'position-subgroup print-hidden' : 'position-subgroup',
          part.positions,
        )}
      >
        <Heading>
          {heading}: Zwischensumme {formatAmount(part.subtotal ?? '0')} €
        </Heading>
        {room && conflicts.has(group.id) && (
          <p role="status" className="name-conflict warning">
            Namenskonflikt: In diesem Gebäude gibt es mehrere Räume „{group.name}“. Bitte den Raum
            umbenennen.
          </p>
        )}
        {editable &&
          group !== undefined &&
          !isStandardKind(group.kind) &&
          groupActions(field, group)}
        {editable && room && orderActions({ type: 'room', id: group.id }, `Raum „${group.name}“`)}
        {part.positions.length === 0 ? (
          <p>Keine Positionen zugeordnet.</p>
        ) : (
          positionList(part.positions)
        )}
      </section>
    );
  }

  /**
   * A building under 4 with subtotal, its rooms and standard groups, shown only with several
   * buildings (016 FR-010); draggable, with „Nach oben“/„Nach unten“, „Bearbeiten“ and „Löschen“.
   *
   * @param section the building with its parts
   * @returns the section
   */
  function buildingSection(section: BuildingSection): React.JSX.Element {
    const { building } = section;
    const empty = section.parts.every((part) => part.positions.length === 0);
    return (
      <section
        key={building.id}
        ref={editable ? drag.itemRef({ type: 'building', id: building.id }) : undefined}
        aria-label={building.name}
        className={filtered(
          empty ? 'position-building print-hidden' : 'position-building',
          section.parts.flatMap((part) => part.positions),
        )}
      >
        <h4>
          {building.name}: Zwischensumme {formatAmount(section.subtotal ?? '0')} €
        </h4>
        {editable && buildingActions(section)}
        {section.parts.map((part) => partSection(HOUSEHOLD_SUM, part, 'h5'))}
      </section>
    );
  }

  /**
   * Order, „Bearbeiten“ and „Löschen“ of a building (contracts/ui.md).
   *
   * @param section the building with its parts
   * @returns the actions
   */
  function buildingActions(section: BuildingSection): React.JSX.Element {
    const { building } = section;
    const label = `Gebäude „${building.name}“`;
    return (
      <>
        {orderActions({ type: 'building', id: building.id }, label)}
        <div className="actions">
          <button
            type="button"
            disabled={busy !== undefined}
            aria-label={`${label} bearbeiten`}
            onClick={() => {
              setDialog({ kind: 'building', building });
            }}
          >
            Bearbeiten
          </button>
          <button
            type="button"
            disabled={busy !== undefined}
            aria-label={`${label} löschen`}
            onClick={() => {
              setDialog({ kind: 'deleteBuilding', building });
            }}
          >
            Löschen
          </button>
        </div>
      </>
    );
  }

  /**
   * The confirmation to delete a building with the number of its rooms and positions (016 FR-009).
   *
   * @param building the building
   * @returns the dialog
   */
  function deleteBuildingDialog(building: Building): React.JSX.Element {
    const section = householdSections(mandate).find((entry) => entry.building.id === building.id);
    const rooms = (section?.parts ?? []).filter(
      (part) => part.group !== undefined && !isStandardKind(part.group.kind),
    ).length;
    const count = (section?.parts ?? []).reduce((sum, part) => sum + part.positions.length, 0);
    return (
      <ConfirmDialog
        title="Gebäude löschen"
        mandateNumber={String(mandate.mandateNumber)}
        policyholder={policyholderName(mandate.content.policyholder)}
        subject={building.name}
        consequences={deleteBuildingConsequences(building.name, rooms, count)}
        confirmLabel="Gebäude löschen"
        onConfirm={() =>
          void run(building.id, () => deleteBuilding(mandate, building.id, count > 0), dialog)
        }
        onCancel={() => {
          setDialog(undefined);
        }}
      />
    );
  }

  return (
    <section aria-label="Positionen" className="positions-section">
      <LockedArea>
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
            <button
              type="button"
              onClick={() => {
                setDialog({ kind: 'building' });
              }}
            >
              Gebäude hinzufügen
            </button>
          </div>
        )}
        {positions.length === 0 ? (
          <p>Keine Positionen erfasst.</p>
        ) : (
          <PositionFilterField filter={filter} sumsNote notice={hiddenNotice()} />
        )}
        {filter.active && editable && movable && (
          <p id={orderNoteId} role="note" className="hint filter-only">
            Räume und Gebäude lassen sich nur ohne Filter verschieben.
          </p>
        )}
        {SUM_FIELDS.map((field) => {
          if (!listed(field)) {
            return null;
          }
          const group = positions.filter((position) => position.insuredSum === field);
          const parts = partsOf(mandate, field);
          const sections = field === HOUSEHOLD_SUM ? householdSections(mandate) : [];
          const firstOfDeadStock =
            isDeadStock(field) && DEAD_STOCK_FIELDS.find((part) => listed(part)) === field;
          return (
            <Fragment key={field}>
              {firstOfDeadStock && (
                <p
                  className={filtered(
                    'group-subtotal',
                    positions.filter((position) => isDeadStock(position.insuredSum)),
                  )}
                >
                  {DEAD_STOCK_GROUP}: Zwischensumme 2a bis 2c{' '}
                  {formatAmount(
                    deadStockSubtotal((part) => mandate.content.insuredSums[part]) ?? '0',
                  )}{' '}
                  €
                </p>
              )}
              <section aria-label={sumLabel(field)} className={filtered('position-group', group)}>
                <h3>
                  {sumLabel(field)}: {formatAmount(mandate.content.insuredSums[field])} €
                  {basisOf(field) !== undefined && (
                    <span className="hint value-basis"> {basisOf(field)}</span>
                  )}
                </h3>
                {field === 'harvestValue' &&
                  harvestPartLines(group).map((line) => (
                    <p key={line} className="group-subtotal">
                      {line}
                    </p>
                  ))}
                {parts.length === 0
                  ? positionList(group)
                  : field === HOUSEHOLD_SUM && sections.length > 1
                    ? sections.map((section) => buildingSection(section))
                    : parts.map((part) => partSection(field, part, 'h4'))}
              </section>
            </Fragment>
          );
        })}
      </LockedArea>
      {dialog?.kind === 'form' && (
        <PositionForm
          mandate={mandate}
          position={dialog.position}
          singleItemRules={singleItemRules}
          requestedDraft={draftRequest}
          onDone={(changed) => {
            done(changed, dialog);
          }}
          onCancel={() => {
            setDialog(undefined);
            setDraftRequest(undefined);
          }}
        />
      )}
      {dialog?.kind === 'delete' && (
        <ConfirmDialog
          title="Position löschen"
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          subject={dialog.position.title}
          consequences={[
            'Die Position und ihr Foto werden gelöscht.',
            'Die Versicherungssumme wird neu berechnet.',
          ]}
          confirmLabel="Position löschen"
          onConfirm={() =>
            void run(dialog.position.id, () => deletePosition(mandate, dialog.position.id), dialog)
          }
          onCancel={() => {
            setDialog(undefined);
            setDraftRequest(undefined);
          }}
        />
      )}
      {dialog?.kind === 'group' && (
        <PositionGroupForm
          mandate={mandate}
          group={dialog.group}
          requestedDraft={draftRequest}
          onDone={(changed) => {
            done(changed, dialog);
          }}
          onCancel={() => {
            setDialog(undefined);
            setDraftRequest(undefined);
          }}
        />
      )}
      {dialog?.kind === 'building' && (
        <BuildingForm
          mandate={mandate}
          building={dialog.building}
          requestedDraft={draftRequest}
          onDone={(changed) => {
            done(changed, dialog);
          }}
          onCancel={() => {
            setDialog(undefined);
            setDraftRequest(undefined);
          }}
        />
      )}
      {dialog?.kind === 'deleteBuilding' && deleteBuildingDialog(dialog.building)}
      {dialog?.kind === 'deleteGroup' && (
        <ConfirmDialog
          title={`${groupWord(dialog.group.insuredSum as SumField)} löschen`}
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          subject={dialog.group.name}
          consequences={deleteGroupConsequences(dialog.group, positions)}
          confirmLabel={`${groupWord(dialog.group.insuredSum as SumField)} löschen`}
          onConfirm={() =>
            void run(dialog.group.id, () => deleteGroup(mandate, dialog.group.id, true), dialog)
          }
          onCancel={() => {
            setDialog(undefined);
            setDraftRequest(undefined);
          }}
        />
      )}
      {preview.dialog}
      {dialog?.kind === 'deletePhoto' && (
        <ConfirmDialog
          title="Foto entfernen"
          mandateNumber={String(mandate.mandateNumber)}
          policyholder={policyholderName(mandate.content.policyholder)}
          subject={dialog.position.title}
          consequences={['Das Foto der Position wird gelöscht.']}
          confirmLabel="Foto entfernen"
          onConfirm={() =>
            void run(dialog.position.id, () => deletePhoto(mandate, dialog.position.id), dialog)
          }
          onCancel={() => {
            setDialog(undefined);
            setDraftRequest(undefined);
          }}
        />
      )}
    </section>
  );
}

/**
 * The object that a dialog saved: the changed one, or the one that was not there before.
 *
 * @param own the dialog, if any
 * @param before the mandate before the change
 * @param after the mandate after the change
 * @returns the object, or undefined if nothing was saved in a dialog, for example after deleting
 */
function savedObject(
  own: Dialog,
  before: Mandate,
  after: Mandate,
): Pick<Saved, 'kind' | 'id'> | undefined {
  /**
   * The ID that is new in a list.
   *
   * @param old the list before
   * @param now the list after
   * @returns the ID, if any
   */
  function added(
    old: readonly { readonly id: string }[] | undefined,
    now: readonly { readonly id: string }[] | undefined,
  ): string | undefined {
    const known = new Set(old?.map((entry) => entry.id));
    return now?.find((entry) => !known.has(entry.id))?.id;
  }
  let kind: Saved['kind'];
  let id: string | undefined;
  switch (own?.kind) {
    case 'form':
      kind = 'position';
      id = own.position?.id ?? added(before.positions, after.positions);
      break;
    case 'group':
      kind = 'group';
      id = own.group?.id ?? added(before.positionGroups, after.positionGroups);
      break;
    case 'building':
      kind = 'building';
      id = own.building?.id ?? added(before.buildings, after.buildings);
      break;
    default:
      return undefined;
  }
  return id === undefined ? undefined : { kind, id };
}

/**
 * Whether the mandate still has a saved object.
 *
 * @param mandate the mandate
 * @param object the object
 * @returns true if it does
 */
function exists(mandate: Mandate, object: Saved): boolean {
  const lists = {
    position: mandate.positions,
    group: mandate.positionGroups,
    building: mandate.buildings,
  };
  return lists[object.kind]?.some((entry) => entry.id === object.id) === true;
}

/**
 * The positions that make an object visible: itself, or those in the group or building.
 *
 * @param mandate the mandate
 * @param object the object
 * @returns the positions
 */
function positionsOf(mandate: Mandate, object: Saved): readonly Position[] {
  switch (object.kind) {
    case 'position':
      return (mandate.positions ?? []).filter((position) => position.id === object.id);
    case 'group':
      return SUM_FIELDS.flatMap((field) => partsOf(mandate, field))
        .filter((part) => part.group?.id === object.id)
        .flatMap((part) => part.positions);
    case 'building':
      return householdSections(mandate)
        .filter((section) => section.building.id === object.id)
        .flatMap((section) => section.parts.flatMap((part) => part.positions));
  }
}

/**
 * The consequences of deleting a group (FR-007): its positions are deleted too.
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
  const own = room ? 'seine' : 'ihre';
  const what = count === 1 ? `${own} Position` : `${own} ${String(count)} Positionen`;
  return [
    `${subject} und ${what} werden gelöscht, auch die Fotos.`,
    'Die Versicherungssumme wird neu berechnet.',
  ];
}

/**
 * One position.
 *
 * @param props mandate, position, whether reduced and what the photo does
 * @param props.mandate the mandate
 * @param props.position the position
 * @param props.reduced whether values without retention duty were deleted
 * @param props.onViewPhoto shows the large photo
 * @returns the position
 */
function PositionView(props: {
  readonly mandate: Mandate;
  readonly position: Position;
  readonly reduced: boolean;
  readonly onViewPhoto: () => void;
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
      {position.importReview === true && (
        <p className="review warning">Aus dem Altsystem übernommen – bitte prüfen</p>
      )}
      {position.hasPhoto && (
        <button type="button" className="link position-photo" onClick={props.onViewPhoto}>
          <img
            src={thumbnailUrl(mandate, position.id)}
            alt={`Foto ansehen: ${position.title}`}
            loading="lazy"
          />
        </button>
      )}
      <dl>
        <div className="entry amount">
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
            <Line label="Beschreibung" value={position.description} long />
            <Line label="Bemerkung extern" value={position.publicNote} long />
            <Line label="Bemerkung intern" value={position.internalNote} long />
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
 * @param props.long whether the value may be a longer text and gets lines of its own
 * @returns the entry, or nothing
 */
function Line(props: {
  readonly label: string;
  readonly value: string | null | undefined;
  readonly long?: boolean;
}): React.JSX.Element | null {
  if (props.value === null || props.value === undefined || props.value === '') {
    return null;
  }
  return (
    <div className={props.long === true ? 'entry long' : 'entry'}>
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

/**
 * The dialog of a named draft: the form of its position, group or building, or of a new one; none
 * if its object no longer exists.
 *
 * @param draft the draft
 * @param draft.form its form
 * @param draft.objectId its object, if any
 * @param mandate the mandate
 * @returns the dialog, or undefined
 */
function dialogOf(
  draft: { readonly form: string; readonly objectId?: string | null },
  mandate: Mandate,
): Dialog {
  const objectId = draft.objectId ?? undefined;
  /**
   * Finds the object of the draft.
   *
   * @param items the objects of its kind
   * @returns the object, null if it no longer exists, undefined for a new one
   */
  function find<T extends { readonly id: string }>(
    items: readonly T[] | undefined,
  ): T | null | undefined {
    return objectId === undefined
      ? undefined
      : ((items ?? []).find((i) => i.id === objectId) ?? null);
  }
  switch (draft.form) {
    case 'POSITION': {
      const position = find(mandate.positions);
      return position === null ? undefined : { kind: 'form', ...(position ? { position } : {}) };
    }
    case 'POSITION_GROUP': {
      const group = find(mandate.positionGroups);
      return group === null ? undefined : { kind: 'group', ...(group ? { group } : {}) };
    }
    case 'BUILDING': {
      const building = find(mandate.buildings);
      return building === null
        ? undefined
        : { kind: 'building', ...(building ? { building } : {}) };
    }
    default:
      return undefined;
  }
}
