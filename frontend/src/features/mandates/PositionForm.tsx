/**
 * Dialog to add or change a position (spec 010 US1, US2, FR-001 to FR-012; spec 011).
 *
 * A position belongs to one insured sum. Kfz positions also take the vehicle details; plate or VIN
 * is required. Machine positions take the machine details; the manufacturer is required. General
 * and machine positions may have a measure with unit. A change of the kind that removes details
 * happens only after an explicit confirmation (010 FR-012, 011 FR-030). Under „1. Erntewerte“
 * new positions are harvest values: the crop type decides the inputs, and the browser shows the
 * amount the server will calculate (014 FR-001 to FR-011, contracts/ui.md). The server checks
 * everything again and answers with the mandate. If the chosen sum has groups (rooms, stables,
 * free groups of spec 015), the position may be put into one; changing the sum clears it. In the
 * dead stock a position above the value limit of the settings is a single item: the form asks for
 * its conditions and details, in 2c also for the first depreciation (019 FR-001 to FR-007,
 * FR-018). A new position may come from a template of the catalog, which fills in the form; the
 * position remembers it (037). A position without template may be proposed for all trusted persons
 * (048).
 */
import { useEffect, useId, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { ApiProblem } from '../../shared/api/client';
import { formatAmount, parseAmount } from '../../shared/format/amount';
import { SidePanel } from '../../shared/ui/SidePanel';
import {
  CROP_TYPES,
  harvestAmount,
  harvestValue,
  vatHint,
  YIELD_UNITS,
  yieldUnitLabel,
  type CropType,
  type CropTypeInfo,
  type HarvestYieldUnit,
} from './harvest';
import { DraftDifference } from '../drafts/DraftDifference';
import { DraftOffer } from '../drafts/DraftOffer';
import { DraftStatus } from '../drafts/DraftStatus';
import { addedId, useDialogDraft } from '../drafts/useDialogDraft';
import type { RequestedDraft } from '../drafts/useFormDraft';
import { Field } from './MandateForm';
import {
  groupsOf,
  groupWord,
  householdDefaultGroupId,
  householdSections,
  ungroupedLabel,
} from './positionGroups';
import { PositionOrigin, PositionTemplatePicker } from './PositionTemplatePicker';
import { fillFromTemplate, groupHint, type PositionTemplate } from './positionTemplates';
import { priceHint, yieldHint } from './reference';
import { getReferenceValues, type ReferenceValues } from './referenceApi';
import {
  belongsToSingleItems,
  defaultFirstDepreciation,
  germanPercent,
  isSingleItem,
  SINGLE_ITEMS,
  versionStart,
} from './singleItem';
import type { SingleItemRules } from './singleItemRulesApi';
import { SUM_FIELDS, type Mandate, type SumField } from './mandateFormValues';
import {
  DEAD_STOCK_FIELDS,
  DEAD_STOCK_GROUP,
  isDeadStock,
  isSingleValue,
  sumLabel,
  valueBasis,
  type ValueBasis,
} from './sumGroups';
import {
  createPosition,
  FIELD_MESSAGES,
  KIND_LABELS,
  MACHINE_TYPES,
  MEASURE_UNITS,
  parseMeasure,
  positionProblemText,
  updatePosition,
  VEHICLE_TYPES,
  type Position,
  type PositionInput,
  type HarvestInput,
  type MachineInput,
  type MeasureInput,
  type PositionKind,
  type SingleItemInput,
  type VehicleInput,
} from './positionsApi';
import { policyholderName } from './policyholderName';
import { ProposalField } from './ProposalField';
import { usePositionTemplates } from './usePositionTemplates';
import { usePositionTemplateState } from './usePositionTemplateState';

/** Properties of the dialog. */
export interface PositionFormProps {
  /** The mandate with its current version. */
  readonly mandate: Mandate;
  /** The position to change; missing for a new position. */
  readonly position?: Position | undefined;
  /**
   * Called with the mandate after saving.
   *
   * @param mandate the changed mandate
   */
  readonly onDone: (mandate: Mandate) => void;
  /** Called on cancel; nothing has been changed. */
  readonly onCancel: () => void;
  /** A draft named in the address of the page, to offer (025 research R8). */
  readonly requestedDraft?: RequestedDraft | undefined;
  /**
   * The rules for single items valid today (019); without them the form asks for no single item
   * details and the server reports missing ones.
   */
  readonly singleItemRules?: SingleItemRules | undefined;
}

/** PositionFormValues of the form as typed. */
export interface PositionFormValues {
  kind: PositionKind;
  insuredSum: SumField;
  groupId: string;
  /** ID of the template a new position is made from; empty without one (037 FR-009). */
  templateId: string;
  /** Whether to propose the position for all trusted persons (048 FR-001). */
  proposeTemplate: 'yes' | 'no';
  title: string;
  amount: string;
  quantity: string;
  sortOrder: string;
  description: string;
  internalNote: string;
  publicNote: string;
  registrationPlate: string;
  manufacturer: string;
  model: string;
  vehicleType: string;
  firstRegistration: string;
  vin: string;
  machineManufacturer: string;
  machineModel: string;
  serialNumber: string;
  yearOfManufacture: string;
  variant: string;
  machineType: string;
  measureValue: string;
  measureUnit: string;
  cropType: string;
  area: string;
  yieldPerHectare: string;
  yieldUnit: string;
  harvestQuantity: string;
  price: string;
  itemOutside: 'yes' | 'no';
  itemCommunity: 'yes' | 'no';
  itemFirst: string;
  itemAcquired: string;
  itemPrice: string;
  itemModel: string;
  itemYear: string;
  itemPlate: string;
  itemSerial: string;
}

/** The sum of the harvest values (014 FR-001). */
const HARVEST_SUM: SumField = 'harvestValue';

/** Kinds the user can choose; harvest values follow from the sum. */
const CHOOSABLE_KINDS: readonly PositionKind[] = ['GENERAL', 'VEHICLE', 'MACHINE'];

/** Messages of amount errors of the client. */
const AMOUNT_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte einen Betrag eingeben, auch 0.',
  INVALID: 'Kein gültiger Betrag. Beispiel: 1.234,50',
  AMBIGUOUS: 'Der Betrag ist mehrdeutig. Bitte im Format 1.234,50 eingeben.',
};

/**
 * The values of a stored position, or of a new one.
 *
 * @param position the position, if any
 * @param validFrom „gültig ab“ of the mandate, for the default of the first depreciation
 * @returns the values
 */
function initialValues(position: Position | undefined, validFrom: string): PositionFormValues {
  const item = position?.singleItem;
  const vehicle = position?.vehicle;
  const machine = position?.machine;
  const measure = position?.measure;
  return {
    kind: position?.kind ?? 'GENERAL',
    insuredSum: (position?.insuredSum as SumField | undefined) ?? 'deadStock',
    groupId: position?.groupId ?? '',
    templateId: '',
    proposeTemplate: 'no',
    title: position?.title ?? '',
    amount: position === undefined ? '' : formatAmount(position.amount),
    quantity: position?.quantity ?? '1',
    sortOrder: position?.sortOrder ?? '',
    description: position?.description ?? '',
    internalNote: position?.internalNote ?? '',
    publicNote: position?.publicNote ?? '',
    registrationPlate: vehicle?.registrationPlate ?? '',
    manufacturer: vehicle?.manufacturer ?? '',
    model: vehicle?.model ?? '',
    vehicleType: vehicle?.vehicleType ?? '',
    firstRegistration: vehicle?.firstRegistration ?? '',
    vin: vehicle?.vin ?? '',
    machineManufacturer: machine?.manufacturer ?? '',
    machineModel: machine?.model ?? '',
    serialNumber: machine?.serialNumber ?? '',
    yearOfManufacture: machine?.yearOfManufacture ?? '',
    variant: machine?.variant ?? '',
    machineType: machine?.machineType ?? '',
    measureValue:
      measure?.value === null || measure?.value === undefined
        ? ''
        : measure.value.replace('.', ','),
    measureUnit: measure?.unit ?? '',
    cropType: position?.harvest?.cropType ?? '',
    area: germanNumber(position?.harvest?.area),
    yieldPerHectare: germanNumber(position?.harvest?.yieldPerHectare),
    yieldUnit: position?.harvest?.yieldUnit ?? '',
    harvestQuantity: germanNumber(position?.harvest?.quantity),
    price: storedPrice(position),
    itemOutside: item?.mostlyUsedOutside === true ? 'yes' : 'no',
    itemCommunity: item?.contractingCommunity === true ? 'yes' : 'no',
    itemFirst: item?.firstDepreciationOn ?? defaultFirstDepreciation(validFrom),
    itemAcquired: item?.acquiredOn ?? '',
    itemPrice: item?.price === null || item?.price === undefined ? '' : formatAmount(item.price),
    itemModel: item?.model ?? '',
    itemYear: item?.yearOfManufacture ?? '',
    itemPlate: item?.registrationPlate ?? '',
    itemSerial: item?.serialNumber ?? '',
  };
}

/**
 * The stored price of a harvest value as the user types it.
 *
 * @param position the position, if any
 * @returns for example `"18,40"`
 */
function storedPrice(position: Position | undefined): string {
  const price = position?.harvest?.price;
  return price === null || price === undefined ? '' : formatAmount(price);
}

/**
 * A stored number of a harvest value as the user types it.
 *
 * @param value in API format, if any
 * @returns for example `"12,5"`
 */
function germanNumber(value: string | null | undefined): string {
  return value === null || value === undefined ? '' : value.replace('.', ',');
}

/** The checked numbers of a harvest value in API format, with the errors of the client. */
interface HarvestCheck {
  readonly crop: CropTypeInfo | undefined;
  readonly values: Readonly<
    Record<'area' | 'yieldPerHectare' | 'harvestQuantity' | 'price', string>
  >;
  readonly errors: Readonly<Record<string, string>>;
  /** The factors of the calculation, if all are readable. */
  readonly factors: readonly string[] | undefined;
}

/** The number inputs of a harvest value with their server field paths. */
const HARVEST_NUMBERS = [
  ['area', 'harvest.area'],
  ['yieldPerHectare', 'harvest.yieldPerHectare'],
  ['harvestQuantity', 'harvest.quantity'],
  ['price', 'harvest.price'],
] as const;

/**
 * Checks the inputs of a harvest value in the browser (014 FR-002 to FR-004).
 *
 * @param values the typed values
 * @returns the numbers in API format, the errors and the factors
 */
function checkHarvest(values: PositionFormValues): HarvestCheck {
  const crop = CROP_TYPES.find((type) => type.code === values.cropType);
  const errors: Record<string, string> = {};
  const parsed: Record<string, string> = {};
  if (crop === undefined) {
    errors['harvest.cropType'] = FIELD_MESSAGES.REQUIRED ?? '';
    return {
      crop,
      values: { area: '', yieldPerHectare: '', harvestQuantity: '', price: '' },
      errors,
      factors: undefined,
    };
  }
  const needed: Record<string, boolean> = {
    area: crop.inputs === 'area',
    yieldPerHectare: crop.inputs === 'area',
    harvestQuantity: crop.inputs === 'quantity',
    price: crop.inputs !== 'amount',
  };
  for (const [key, field] of HARVEST_NUMBERS) {
    if (!needed[key]) {
      continue;
    }
    const result = parseAmount(values[key]);
    if (result.ok) {
      parsed[key] = result.value;
    } else {
      errors[field] =
        result.error === 'REQUIRED' ? (FIELD_MESSAGES.REQUIRED ?? '') : NUMBER_MESSAGE;
    }
  }
  if (crop.code === 'SPECIAL_CROP' && values.yieldUnit === '') {
    errors['harvest.yieldUnit'] = FIELD_MESSAGES.REQUIRED ?? '';
  }
  const wanted =
    crop.inputs === 'area'
      ? [parsed.area, parsed.yieldPerHectare, parsed.price]
      : [parsed.harvestQuantity, parsed.price];
  const readable = wanted.filter((factor): factor is string => factor !== undefined);
  const factors =
    crop.inputs !== 'amount' && readable.length === wanted.length ? readable : undefined;
  return {
    crop,
    values: {
      area: parsed.area ?? '',
      yieldPerHectare: parsed.yieldPerHectare ?? '',
      harvestQuantity: parsed.harvestQuantity ?? '',
      price: parsed.price ?? '',
    },
    errors,
    factors,
  };
}

/** Message of an unreadable number of a harvest value. */
const NUMBER_MESSAGE = 'Keine gültige Zahl. Beispiel: 12,5 oder 1.500';

/**
 * Whether a change of the kind removes details the new kind does not have (010 FR-012, 011
 * FR-030).
 *
 * @param stored the stored position, if any
 * @param kind the chosen kind
 * @returns the details that would be removed, or undefined
 */
function removedDetails(stored: Position | undefined, kind: PositionKind): string | undefined {
  if (stored === undefined || stored.kind === kind) {
    return undefined;
  }
  const removed: string[] = [];
  if (stored.kind === 'VEHICLE') {
    removed.push('Fahrzeugangaben (Kennzeichen, Hersteller, Erstzulassung …)');
  }
  if (stored.kind === 'MACHINE') {
    removed.push('Maschinenangaben (Fabrikat, Typ, Seriennummer …)');
  }
  if (stored.kind === 'HARVEST') {
    removed.push('Erntewert-Angaben (Fruchtart, Fläche, Ertrag, Preis …)');
  }
  if (
    (kind === 'VEHICLE' || kind === 'HARVEST') &&
    stored.measure !== null &&
    stored.measure !== undefined
  ) {
    removed.push('Menge');
  }
  return removed.length === 0 ? undefined : removed.join(' und ');
}

/**
 * An optional text: empty means missing.
 *
 * @param text the text
 * @returns the trimmed text, or null
 */
function optionalText(text: string): string | null {
  const trimmed = text.trim();
  return trimmed === '' ? null : trimmed;
}

/**
 * The input for the server.
 *
 * @param values the typed values
 * @param amount the amount in API format
 * @param harvest the checked harvest inputs
 * @param singleItem the single item details, or null
 * @param template the chosen template of a new position, if any
 * @returns the input; without the template, which only a new position may name (037 FR-009)
 */
function toInput(
  values: PositionFormValues,
  amount: string,
  harvest: HarvestCheck,
  singleItem: SingleItemInput | null,
  template: PositionTemplate | undefined,
): PositionInput {
  const vehicle: VehicleInput | null =
    values.kind === 'VEHICLE'
      ? {
          registrationPlate: optionalText(values.registrationPlate),
          manufacturer: optionalText(values.manufacturer),
          model: optionalText(values.model),
          vehicleType: (optionalText(values.vehicleType) as VehicleInput['vehicleType']) ?? null,
          firstRegistration: optionalText(values.firstRegistration),
          vin: optionalText(values.vin),
        }
      : null;
  const machine: MachineInput | null =
    values.kind === 'MACHINE'
      ? {
          manufacturer: optionalText(values.machineManufacturer),
          model: optionalText(values.machineModel),
          serialNumber: optionalText(values.serialNumber),
          yearOfManufacture: optionalText(values.yearOfManufacture),
          variant: optionalText(values.variant),
          machineType: (optionalText(values.machineType) as MachineInput['machineType']) ?? null,
        }
      : null;
  const measureValue = parseMeasure(values.measureValue);
  // A unit that only the template preset is no measure yet.
  const unitOnlyPreset = measureValue === null && values.measureUnit === template?.measureUnit;
  const measureUnit = unitOnlyPreset
    ? null
    : (optionalText(values.measureUnit) as MeasureInput['unit']);
  const measure: MeasureInput | null =
    values.kind === 'VEHICLE' ||
    values.kind === 'HARVEST' ||
    (measureValue === null && measureUnit === null)
      ? null
      : { value: measureValue, unit: measureUnit ?? null };
  return {
    kind: values.kind,
    insuredSum: values.insuredSum,
    groupId: optionalText(values.groupId),
    title: values.title.trim(),
    amount,
    quantity: optionalText(values.quantity) ?? '1',
    sortOrder: optionalText(values.sortOrder),
    description: optionalText(values.description),
    internalNote: optionalText(values.internalNote),
    publicNote: optionalText(values.publicNote),
    vehicle,
    machine,
    measure,
    harvest: values.kind === 'HARVEST' ? harvestInput(values, harvest) : null,
    singleItem,
    ...(values.proposeTemplate === 'yes' ? { proposeTemplate: true } : {}),
  };
}

/**
 * The single item details for the server (019 FR-002, FR-004, FR-007): the first depreciation only
 * in 2c, model, year, plate and number only for kind „Allgemein“.
 *
 * @param values the typed values
 * @param price the price in API format, or null
 * @returns the input
 */
function singleItemInput(values: PositionFormValues, price: string | null): SingleItemInput {
  const general = values.kind === 'GENERAL';
  return {
    mostlyUsedOutside: values.itemOutside === 'yes',
    contractingCommunity: values.itemCommunity === 'yes',
    firstDepreciationOn: values.insuredSum === SINGLE_ITEMS ? optionalText(values.itemFirst) : null,
    acquiredOn: optionalText(values.itemAcquired),
    price,
    model: general ? optionalText(values.itemModel) : null,
    yearOfManufacture: general ? optionalText(values.itemYear) : null,
    registrationPlate: general ? optionalText(values.itemPlate) : null,
    serialNumber: general ? optionalText(values.itemSerial) : null,
  };
}

/** Message when the server requires single item details the form did not ask for (019). */
const MISSING_SINGLE_ITEM =
  'Für diesen Betrag sind Angaben zum Einzelstück nötig. Die Regeln dafür konnten nicht geladen werden; bitte die Seite neu laden.';

/** Message when the server does not know the chosen template (037). */
const UNKNOWN_TEMPLATE =
  'Diese Vorlage gibt es nicht mehr. Bitte eine andere wählen oder ohne Vorlage speichern.';

/** Messages of server errors at single item details that differ from the general ones. */
const SINGLE_ITEM_MESSAGES: Readonly<Record<string, string>> = {
  NOT_ALLOWED: 'Diese Angabe gehört nicht zu diesem Einzelstück.',
  DATE_RANGE: 'Das Datum liegt außerhalb des erlaubten Bereichs.',
};

/**
 * An amount of the rules in whole euro, for example `50.000 €`.
 *
 * @param amount the amount in API format
 * @returns the text
 */
function wholeEuro(amount: string): string {
  return `${formatAmount(amount).replace(/,00$/, '')} €`;
}

/**
 * The harvest inputs for the server; inputs the crop type does not have are left out.
 *
 * @param values the typed values
 * @param harvest the checked numbers
 * @returns the input
 */
function harvestInput(values: PositionFormValues, harvest: HarvestCheck): HarvestInput {
  const crop = harvest.crop;
  const byArea = crop?.inputs === 'area';
  /**
   * A checked number, if the crop type has it.
   *
   * @param key the input
   * @param wanted whether the crop type has it
   * @returns the number, or null
   */
  const value = (key: keyof HarvestCheck['values'], wanted: boolean): string | null =>
    wanted && harvest.values[key] !== '' ? harvest.values[key] : null;
  return {
    cropType: values.cropType as CropType,
    area: value('area', byArea),
    yieldPerHectare: value('yieldPerHectare', byArea),
    yieldUnit:
      crop?.code === 'SPECIAL_CROP' && values.yieldUnit !== ''
        ? (values.yieldUnit as HarvestYieldUnit)
        : null,
    quantity: value('harvestQuantity', crop?.inputs === 'quantity'),
    price: value('price', crop !== undefined && crop.inputs !== 'amount'),
  };
}

/** The notice above the amount of an optierendes mandate, by value basis (spec 018 FR-003). */
const BASIS_NOTICES: Readonly<Record<ValueBasis, string>> = {
  netto: 'Optierendes Mandat: Betrag netto (ohne Umsatzsteuer) eingeben.',
  brutto:
    'Häusliches Inventar: Betrag immer brutto (mit Umsatzsteuer) eingeben, auch bei optierenden Mandaten.',
};

/**
 * The position dialog.
 *
 * @param props the properties
 * @returns the dialog
 */
export function PositionForm(props: PositionFormProps): React.JSX.Element {
  const { mandate, position, onDone, onCancel, singleItemRules } = props;
  const fieldId = useId();
  const basisId = useId();
  const [saved] = useState<PositionFormValues>(() =>
    initialValues(position, versionStart(mandate)),
  );
  const [values, setValues] = useState<PositionFormValues>(saved);
  const draft = useDialogDraft(
    {
      form: 'POSITION',
      mandateId: mandate.id,
      ...(position === undefined ? {} : { objectId: position.id }),
    },
    saved,
    mandate.version,
    values,
    setValues,
    props.requestedDraft,
  );

  /**
   * The saved value of a choice that differs from a continued draft, as shown in the form
   * (025 FR-008).
   *
   * @param key the field
   * @param label the label of a value, if known
   * @returns the text, or undefined if the field does not differ
   */
  function savedChoice(
    key: keyof PositionFormValues,
    label: (value: string) => string | undefined,
  ): string | undefined {
    const value = draft.hints[key];
    if (value === undefined) {
      return undefined;
    }
    return label(value) ?? value;
  }
  const [errors, setErrors] = useState<Readonly<Record<string, string>>>({});
  const [failure, setFailure] = useState<string | undefined>(undefined);
  const [sending, setSending] = useState(false);
  const [confirmRemoval, setConfirmRemoval] = useState(false);
  const [references, setReferences] = useState<ReferenceValues | undefined>(undefined);
  const titleField = useRef<HTMLInputElement>(null);
  const origin = position?.templateId ?? undefined;
  const state = usePositionTemplateState(
    mandate.id,
    origin === undefined ? position?.id : undefined,
  );
  // An assigned position names its template like one made from it (048 FR-019).
  const shownOrigin = origin ?? state?.templateId;
  const catalog = usePositionTemplates(position === undefined || shownOrigin !== undefined);
  // Only the ID is a value of the form, so a continued draft keeps the template (037, 025).
  const template =
    catalog === 'failed' ? undefined : catalog?.find((entry) => entry.id === values.templateId);
  const removesDetails = removedDetails(position, values.kind);
  const vatDeductible = mandate.content.vatDeductible === true;
  // The stored value counts: positions are entered on the stored mandate (018 research R2).
  const basis = valueBasis(mandate.content.vatDeductible, values.insuredSum);
  const basisNote = basis === undefined ? undefined : basisId;
  const harvest = checkHarvest(values);
  const isHarvest = values.kind === 'HARVEST';
  const calculated = isHarvest && harvest.crop !== undefined && harvest.crop.inputs !== 'amount';
  const factors = calculated ? harvest.factors : undefined;
  const unrounded = factors === undefined ? undefined : harvestValue(factors);
  const shownAmount = factors === undefined ? undefined : harvestAmount(factors, vatDeductible);
  const typedAmount = parseAmount(values.amount);
  // Stored details stay in the dead stock, also below the value limit, so that a change of the
  // rules or of the amount does not delete them (019 FR-011).
  const keepsItem =
    !isHarvest &&
    position?.singleItem !== null &&
    position?.singleItem !== undefined &&
    isDeadStock(values.insuredSum);
  const singleItem =
    keepsItem ||
    (!isHarvest &&
      isSingleItem(
        singleItemRules,
        values.insuredSum,
        values.kind,
        typedAmount.ok ? typedAmount.value : undefined,
      ));
  const inSingleItems = values.insuredSum === SINGLE_ITEMS;
  const belongsTo2c =
    singleItem &&
    belongsToSingleItems(
      values.insuredSum,
      values.itemOutside === 'yes',
      values.itemCommunity === 'yes',
      mandate.content.commercialOperation === true,
    );

  useEffect(() => {
    if (!isHarvest || references !== undefined) {
      return undefined;
    }
    let active = true;
    getReferenceValues().then(
      (loaded) => {
        if (active) {
          setReferences(loaded);
        }
      },
      () => {
        // Reference values are only orientation; without them the form shows none (FR-015).
      },
    );
    return () => {
      active = false;
    };
  }, [isHarvest, references]);

  /**
   * Changes one value.
   *
   * @param key the value
   * @param value the new text
   */
  function set<K extends keyof PositionFormValues>(key: K, value: PositionFormValues[K]): void {
    setValues((current) => ({ ...current, [key]: value }));
  }

  /**
   * Changes the sum: under „1. Erntewerte“ new positions are harvest values, elsewhere they are
   * not (014 FR-001). A stored position of another kind under sum 1 keeps its kind.
   *
   * @param field the chosen sum
   */
  function setSum(field: SumField): void {
    setValues((current) => {
      const legacy =
        position?.insuredSum === HARVEST_SUM &&
        position.kind !== 'HARVEST' &&
        field === HARVEST_SUM;
      let kind = current.kind;
      if (field === HARVEST_SUM && !legacy) {
        kind = 'HARVEST';
      } else if (field !== HARVEST_SUM && kind === 'HARVEST') {
        kind = 'GENERAL';
      } else if (legacy) {
        kind = position.kind;
      }
      const groupId = field === current.insuredSum ? current.groupId : '';
      return { ...current, insuredSum: field, kind, groupId };
    });
  }

  /**
   * Changes the crop type; the title follows it unless the user changed it (014 FR-006).
   *
   * @param code the chosen crop type, or empty
   */
  function setCrop(code: string): void {
    setValues((current) => {
      const before = CROP_TYPES.find((type) => type.code === current.cropType);
      const after = CROP_TYPES.find((type) => type.code === code);
      const followsCrop =
        current.title.trim() === '' || (before !== undefined && current.title === titleOf(before));
      return {
        ...current,
        cropType: code,
        title: followsCrop ? (after === undefined ? '' : titleOf(after)) : current.title,
      };
    });
  }

  /**
   * Fills in a chosen template and moves on to the title; without template everything stays as it
   * is (037 FR-006).
   *
   * @param chosen the template, or undefined
   */
  function chooseTemplate(chosen: PositionTemplate | undefined): void {
    if (chosen === undefined) {
      set('templateId', '');
      return;
    }
    flushSync(() => {
      setValues((current) => ({
        ...fillFromTemplate(current, chosen, template, mandate),
        templateId: chosen.id,
        proposeTemplate: 'no',
      }));
    });
    titleField.current?.focus();
  }

  /** Checks the amount, then saves. */
  async function save(): Promise<void> {
    const amount = calculated
      ? ({ ok: true, value: shownAmount ?? '0.00' } as const)
      : parseAmount(values.amount);
    const local: Record<string, string> = isHarvest ? { ...harvest.errors } : {};
    const titleRequired = !isHarvest || values.cropType === 'SPECIAL_CROP';
    if (titleRequired && values.title.trim() === '') {
      local.title = FIELD_MESSAGES.REQUIRED ?? '';
    }
    if (!amount.ok) {
      local.amount = AMOUNT_MESSAGES[amount.error] ?? '';
    }
    if (calculated && harvest.factors !== undefined && shownAmount === undefined) {
      local.amount = FIELD_MESSAGES.TOO_LARGE ?? '';
    }
    if (removesDetails !== undefined && !confirmRemoval) {
      local.kind = `Bitte bestätigen, dass ${removesDetails} entfernt werden.`;
    }
    const quantity = values.quantity.trim();
    if (singleItem && inSingleItems && quantity !== '' && quantity !== '1') {
      local.quantity = FIELD_MESSAGES.SINGLE_ITEM_QUANTITY ?? '';
    }
    let itemPrice: string | null = null;
    if (singleItem && values.itemPrice.trim() !== '') {
      const parsed = parseAmount(values.itemPrice);
      if (parsed.ok) {
        itemPrice = parsed.value;
      } else {
        local['singleItem.price'] = AMOUNT_MESSAGES[parsed.error] ?? '';
      }
    }
    setErrors(local);
    if (!amount.ok || Object.keys(local).length > 0) {
      return;
    }
    setSending(true);
    setFailure(undefined);
    try {
      // A continued draft may still hold the tick of a position proposed or assigned meanwhile.
      const decided = shownOrigin !== undefined || state?.proposed === true;
      const input = toInput(
        decided ? { ...values, proposeTemplate: 'no' } : values,
        amount.value,
        harvest,
        singleItem ? singleItemInput(values, itemPrice) : null,
        template,
      );
      const changed =
        position === undefined
          ? await createPosition(mandate, { ...input, templateId: optionalText(values.templateId) })
          : await updatePosition(mandate, position.id, input, confirmRemoval);
      const created = addedId(mandate.positions ?? [], changed.positions ?? []);
      await draft.control.markSaved(
        position === undefined && created !== undefined
          ? { mandateId: mandate.id, objectId: created }
          : undefined,
      );
      onDone(changed);
    } catch (error: unknown) {
      if (error instanceof ApiProblem && error.fieldErrors.length > 0) {
        const fromServer: Record<string, string> = {};
        for (const fieldError of error.fieldErrors) {
          const special =
            fieldError.field === 'singleItem' && fieldError.code === 'REQUIRED'
              ? MISSING_SINGLE_ITEM
              : fieldError.field === 'templateId'
                ? UNKNOWN_TEMPLATE
                : fieldError.field.startsWith('singleItem')
                  ? SINGLE_ITEM_MESSAGES[fieldError.code]
                  : undefined;
          fromServer[fieldError.field] =
            special ?? FIELD_MESSAGES[fieldError.code] ?? positionProblemText(error);
        }
        setErrors(fromServer);
      }
      setFailure(positionProblemText(error));
      setSending(false);
    }
  }

  /**
   * A text field of the form.
   *
   * @param key the value
   * @param label the label
   * @param options whether required, a hint, the error key and input attributes
   * @param options.required whether the field is required
   * @param options.hint the hint
   * @param options.errorKey field path of server errors, if not the key
   * @param options.inputMode the input mode
   * @param options.type the input type
   * @param options.describedBy the ID of a notice the field also refers to, such as the value
   *   basis of an optierendes mandate (018 FR-003)
   * @returns the field
   */
  function textField(
    key: keyof PositionFormValues,
    label: string,
    options: {
      readonly required?: boolean;
      readonly hint?: string;
      readonly errorKey?: string;
      readonly inputMode?: 'decimal' | 'numeric';
      readonly type?: 'text' | 'date';
      readonly describedBy?: string | undefined;
    } = {},
  ): React.JSX.Element {
    return (
      <Field
        label={label}
        required={options.required}
        hint={options.hint}
        error={errors[options.errorKey ?? key]}
        saved={draft.hints[key]}
      >
        {(id, fieldDescribedBy) => {
          const describedBy = [options.describedBy, fieldDescribedBy]
            .filter((part) => part !== undefined && part !== '')
            .join(' ');
          return (
            <input
              ref={key === 'title' ? titleField : undefined}
              id={id}
              type={options.type ?? 'text'}
              inputMode={options.inputMode}
              autoComplete="off"
              aria-describedby={describedBy === '' ? undefined : describedBy}
              aria-invalid={errors[options.errorKey ?? key] === undefined ? undefined : true}
              value={values[key]}
              onChange={(event) => {
                set(key, event.target.value);
              }}
            />
          );
        }}
      </Field>
    );
  }

  /**
   * The choice of a group of the chosen sum; left out if the sum has none.
   *
   * @returns the field, or nothing
   */
  function groupField(): React.JSX.Element | null {
    const groups = groupsOf(mandate, values.insuredSum);
    if (groups.length === 0) {
      return null;
    }
    // Under 4 every position belongs to a room or standard group; without a choice the server
    // takes „Sonstiges häusliches Inventar“ of the first building (016 FR-004).
    const householdDefault =
      values.insuredSum === 'householdContents' ? householdDefaultGroupId(mandate) : undefined;
    const value = values.groupId === '' ? (householdDefault ?? '') : values.groupId;
    // With several buildings the choice is grouped by building (016 FR-008).
    const sections = values.insuredSum === 'householdContents' ? householdSections(mandate) : [];
    return (
      <Field
        label={groupWord(values.insuredSum)}
        error={errors.groupId}
        saved={savedChoice('groupId', (id) =>
          id === ''
            ? ungroupedLabel(values.insuredSum)
            : (mandate.positionGroups ?? []).find((group) => group.id === id)?.name,
        )}
      >
        {(id, describedBy) => (
          <select
            id={id}
            aria-describedby={describedBy === '' ? undefined : describedBy}
            value={value}
            onChange={(event) => {
              set('groupId', event.target.value);
            }}
          >
            {householdDefault === undefined && (
              <option value="">{ungroupedLabel(values.insuredSum)}</option>
            )}
            {sections.length > 1
              ? sections.map((section) => (
                  <optgroup key={section.building.id} label={section.building.name}>
                    {groups
                      .filter((group) => group.buildingId === section.building.id)
                      .map((group) => (
                        <option key={group.id} value={group.id}>
                          {group.name}
                        </option>
                      ))}
                  </optgroup>
                ))
              : groups.map((group) => (
                  <option key={group.id} value={group.id}>
                    {group.name}
                  </option>
                ))}
          </select>
        )}
      </Field>
    );
  }

  /**
   * A long text field of the form.
   *
   * @param key the value
   * @param label the label
   * @param hint the hint
   * @returns the field
   */
  function longField(
    key: keyof PositionFormValues,
    label: string,
    hint?: string,
  ): React.JSX.Element {
    return (
      <Field label={label} hint={hint} error={errors[key]} saved={draft.hints[key]}>
        {(id, describedBy) => (
          <textarea
            id={id}
            rows={3}
            aria-describedby={describedBy === '' ? undefined : describedBy}
            value={values[key]}
            onChange={(event) => {
              set(key, event.target.value);
            }}
          />
        )}
      </Field>
    );
  }

  /**
   * A yes/no choice as radio buttons in a fieldset.
   *
   * @param key the value
   * @param legend the question
   * @returns the fieldset
   */
  function yesNo(key: 'itemOutside' | 'itemCommunity', legend: string): React.JSX.Element {
    return (
      <fieldset className="yes-no">
        <legend>{legend}</legend>
        {(['no', 'yes'] as const).map((choice) => (
          <label key={choice}>
            <input
              type="radio"
              name={`${fieldId}-${key}`}
              checked={values[key] === choice}
              onChange={() => {
                set(key, choice);
              }}
            />
            {choice === 'yes' ? 'Ja' : 'Nein'}
          </label>
        ))}
        {draft.hints[key] !== undefined && (
          <DraftDifference
            id={`${fieldId}-${key}-saved`}
            saved={draft.hints[key] === 'yes' ? 'Ja' : 'Nein'}
          />
        )}
      </fieldset>
    );
  }

  /**
   * The details of a single item above the value limit (019 contracts/ui.md: Positionsformular).
   *
   * @param rules the rules of today, or undefined if they could not be loaded
   * @returns the fieldset
   */
  function singleItemFields(rules: SingleItemRules | undefined): React.JSX.Element {
    return (
      <fieldset>
        <legend>
          {rules === undefined
            ? 'Einzelstück über der Wertgrenze'
            : `Einzelstück über ${wholeEuro(rules.valueLimit)}`}
        </legend>
        {yesNo(
          'itemOutside',
          rules === undefined
            ? 'Überwiegend außerhalb des Versicherungsbetriebs eingesetzt'
            : `Mehr als ${germanPercent(rules.outsideSharePercent)} % außerhalb des Versicherungsbetriebs eingesetzt`,
        )}
        {yesNo('itemCommunity', 'Gehört zu einer fremdarbeitenden Bruchteilsgemeinschaft')}
        {belongsTo2c && (
          <p className="notice">
            Dieser Gegenstand gehört nach 2c (Totes Inventar Einzelstücke) und wird dort
            abgeschrieben.
          </p>
        )}
        {inSingleItems &&
          textField('itemFirst', 'Erste Abschreibung zum', {
            required: true,
            type: 'date',
            errorKey: 'singleItem.firstDepreciationOn',
            hint: 'immer ein 1. Januar; im Jahr der Aufnahme wird nicht abgeschrieben',
          })}
        {textField('itemAcquired', 'Anschaffungsdatum', {
          type: 'date',
          errorKey: 'singleItem.acquiredOn',
        })}
        {textField('itemPrice', 'Preis in Euro', {
          inputMode: 'decimal',
          errorKey: 'singleItem.price',
          hint: 'optional; Beispiel: 1.234,50',
          describedBy: basisNote,
        })}
        {values.kind === 'GENERAL' && (
          <>
            {textField('itemModel', 'Bauart / Typ', { errorKey: 'singleItem.model' })}
            {textField('itemYear', 'Baujahr', {
              inputMode: 'numeric',
              errorKey: 'singleItem.yearOfManufacture',
              hint: 'vierstellig, z. B. 2015',
            })}
            {textField('itemPlate', 'Polizeiliches Kennzeichen', {
              errorKey: 'singleItem.registrationPlate',
            })}
            {textField('itemSerial', 'Maschinen- bzw. Fahrgestellnummer', {
              errorKey: 'singleItem.serialNumber',
            })}
          </>
        )}
      </fieldset>
    );
  }

  /**
   * The inputs of a harvest value: crop type, then only the fields of that crop type, and the
   * amount as text (014 contracts/ui.md).
   *
   * @returns the fields
   */
  function harvestFields(): React.JSX.Element {
    const crop = harvest.crop;
    const unit =
      crop?.unit ??
      (values.yieldUnit === '' ? 'Einheit' : yieldUnitLabel(values.yieldUnit as HarvestYieldUnit));
    const priceLabel = vatDeductible
      ? `Preis ohne Umsatzsteuer (€ je ${unit})`
      : `Preis (€ je ${unit})`;
    return (
      <>
        <Field
          label="Fruchtart"
          required
          error={errors['harvest.cropType']}
          saved={savedChoice('cropType', (code) =>
            code === '' ? 'leer' : CROP_TYPES.find((type) => type.code === code)?.label,
          )}
        >
          {(id, describedBy) => (
            <select
              id={id}
              aria-describedby={describedBy === '' ? undefined : describedBy}
              value={values.cropType}
              onChange={(event) => {
                setCrop(event.target.value);
              }}
            >
              <option value="">bitte wählen</option>
              {CROP_TYPES.map((type) => (
                <option key={type.code} value={type.code}>
                  {type.label}
                </option>
              ))}
            </select>
          )}
        </Field>
        {crop?.code === 'SPECIAL_CROP'
          ? textField('title', 'Bezeichnung', { required: true, hint: 'z. B. Hopfen' })
          : textField('title', 'Titel', { hint: 'vorbelegt mit der Fruchtart, änderbar' })}
        {crop?.inputs === 'area' && (
          <>
            {textField('area', 'Fläche (ha)', {
              required: true,
              inputMode: 'decimal',
              errorKey: 'harvest.area',
            })}
            {crop.code === 'SPECIAL_CROP' && (
              <Field
                label="Einheit"
                required
                error={errors['harvest.yieldUnit']}
                saved={savedChoice('yieldUnit', (code) =>
                  code === '' ? 'leer' : YIELD_UNITS.find((type) => type.code === code)?.label,
                )}
              >
                {(id, describedBy) => (
                  <select
                    id={id}
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    value={values.yieldUnit}
                    onChange={(event) => {
                      set('yieldUnit', event.target.value);
                    }}
                  >
                    <option value="">bitte wählen</option>
                    {YIELD_UNITS.map((type) => (
                      <option key={type.code} value={type.code}>
                        {type.label}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
            )}
            {textField('yieldPerHectare', `Ertrag (${unit} je ha)`, {
              required: true,
              inputMode: 'decimal',
              errorKey: 'harvest.yieldPerHectare',
            })}
            {referenceHint(yieldHint(crop.code, references))}
          </>
        )}
        {crop?.inputs === 'quantity' &&
          textField('harvestQuantity', `Menge (${unit})`, {
            required: true,
            inputMode: 'decimal',
            errorKey: 'harvest.quantity',
          })}
        {crop?.inputs === 'quantity' && referenceHint(yieldHint(crop.code, references))}
        {crop !== undefined &&
          crop.inputs !== 'amount' &&
          textField('price', priceLabel, {
            required: true,
            inputMode: 'decimal',
            errorKey: 'harvest.price',
            describedBy: basisNote,
          })}
        {crop !== undefined &&
          crop.inputs !== 'amount' &&
          referenceHint(priceHint(crop.code, references))}
        {crop?.inputs === 'amount' &&
          textField('amount', 'Betrag (€)', {
            required: true,
            inputMode: 'decimal',
            hint: 'Beispiel: 1.234,50',
            describedBy: basisNote,
          })}
        {calculated && (
          <p role="status">
            Betrag: {shownAmount === undefined ? '–' : `${formatAmount(shownAmount)} €`}
            {vatDeductible && unrounded !== undefined && (
              <>
                <br />
                <span className="hint">{vatHint(unrounded)}</span>
              </>
            )}
          </p>
        )}
        {calculated && errors.amount !== undefined && <p role="alert">{errors.amount}</p>}
      </>
    );
  }

  return (
    <SidePanel title={position === undefined ? 'Position hinzufügen' : 'Position ändern'}>
      <p>
        Mandat <strong>{mandate.mandateNumber}</strong>, Versicherungsnehmer{' '}
        <strong>{policyholderName(mandate.content.policyholder)}</strong>
      </p>
      {draft.offer !== undefined ? (
        <DraftOffer
          savedAt={draft.offer.savedAt}
          mandateChanged={draft.offer.mandateChanged}
          onContinue={draft.continueDraft}
          onDiscard={draft.discardOffer}
        />
      ) : (
        <form
          noValidate
          onSubmit={(event) => {
            event.preventDefault();
            void save();
          }}
        >
          <DraftStatus
            status={draft.control.status}
            loadFailed={draft.phase === 'failed'}
            onRetry={draft.retry}
          />
          {position === undefined ? (
            <PositionTemplatePicker
              catalog={catalog}
              chosen={template}
              templateId={values.templateId}
              hint={template === undefined ? undefined : groupHint(mandate, template, values)}
              error={errors.templateId}
              onChoose={chooseTemplate}
            />
          ) : (
            shownOrigin !== undefined && (
              <PositionOrigin catalog={catalog} templateId={shownOrigin} />
            )
          )}
          {isHarvest ? (
            <p>
              Art: <strong>{KIND_LABELS.HARVEST}</strong>
            </p>
          ) : (
            <Field
              label="Art"
              required
              error={errors.kind}
              saved={savedChoice('kind', (kind) => KIND_LABELS[kind as PositionKind])}
            >
              {(id, describedBy) => (
                <select
                  id={id}
                  aria-describedby={describedBy === '' ? undefined : describedBy}
                  value={values.kind}
                  onChange={(event) => {
                    const chosen = CHOOSABLE_KINDS.find((kind) => kind === event.target.value);
                    set('kind', chosen ?? 'GENERAL');
                  }}
                >
                  {CHOOSABLE_KINDS.map((kind) => (
                    <option key={kind} value={kind}>
                      {KIND_LABELS[kind]}
                    </option>
                  ))}
                </select>
              )}
            </Field>
          )}
          {removesDetails !== undefined && (
            <label className="warning">
              <input
                type="checkbox"
                checked={confirmRemoval}
                onChange={(event) => {
                  setConfirmRemoval(event.target.checked);
                }}
              />
              {removesDetails} beim Speichern entfernen
            </label>
          )}
          <Field
            label="Versicherungssumme"
            saved={savedChoice('insuredSum', (field) =>
              SUM_FIELDS.includes(field as SumField) ? sumLabel(field as SumField) : undefined,
            )}
            required
            hint="Die Summe ergibt sich aus Betrag × Anzahl aller ihrer Positionen."
            error={errors.insuredSum}
          >
            {(id, describedBy) => (
              <select
                id={id}
                aria-describedby={describedBy === '' ? undefined : describedBy}
                value={values.insuredSum}
                onChange={(event) => {
                  const chosen = SUM_FIELDS.find((field) => field === event.target.value);
                  if (chosen !== undefined) {
                    setSum(chosen);
                  }
                }}
              >
                {sumOptions()}
              </select>
            )}
          </Field>
          {basis !== undefined && (
            // A plain notice, never a confirmation (018 clarification 2026-12-21).
            <p id={basisId} className="notice">
              {BASIS_NOTICES[basis]}
            </p>
          )}
          {groupField()}
          {isHarvest && harvestFields()}
          {!isHarvest && textField('title', 'Titel', { required: true })}
          {values.templateId === '' && shownOrigin === undefined && state !== undefined && (
            <ProposalField
              proposed={state.proposed}
              checked={values.proposeTemplate === 'yes'}
              error={errors.proposeTemplate}
              saved={savedChoice('proposeTemplate', (value) => (value === 'yes' ? 'Ja' : 'Nein'))}
              onChange={(checked) => {
                set('proposeTemplate', checked ? 'yes' : 'no');
              }}
            />
          )}
          {!isHarvest &&
            textField('amount', 'Betrag je Stück in Euro', {
              required: true,
              inputMode: 'decimal',
              hint: 'Beispiel: 1.234,50',
              describedBy: basisNote,
            })}
          {!isHarvest &&
            textField('quantity', 'Anzahl', {
              inputMode: 'numeric',
              hint: singleItem && inSingleItems ? 'Einzelstück: immer 1' : 'leer = 1',
            })}
          {errors.singleItem !== undefined && (
            <p role="alert" className="field-error">
              {errors.singleItem}
            </p>
          )}
          {singleItem && singleItemFields(singleItemRules)}
          {textField('sortOrder', 'Sortierreihenfolge', {
            inputMode: 'numeric',
            hint: 'optional, ganze Zahl 0 bis 9999; kleinere Zahlen stehen weiter oben',
          })}
          {longField('description', 'Beschreibung')}
          {longField('publicNote', 'Bemerkung extern', 'für den Versicherungsnehmer bestimmt')}
          {longField('internalNote', 'Bemerkung intern', 'nur für die Vertrauensperson')}
          {values.kind === 'VEHICLE' && (
            <fieldset>
              <legend>Fahrzeug</legend>
              {textField('registrationPlate', 'Amtliches Kennzeichen', {
                errorKey: 'vehicle.registrationPlate',
                hint: 'Kennzeichen oder Fahrzeug-Identnummer ist Pflicht',
              })}
              {textField('vin', 'Fahrzeug-Identnummer (FIN)', { errorKey: 'vehicle.vin' })}
              {textField('manufacturer', 'Hersteller', { errorKey: 'vehicle.manufacturer' })}
              {textField('model', 'Typ / Modell', { errorKey: 'vehicle.model' })}
              <Field
                label="Fahrzeugart"
                error={errors['vehicle.vehicleType']}
                saved={savedChoice('vehicleType', (value) =>
                  value === ''
                    ? 'keine Angabe'
                    : VEHICLE_TYPES.find((type) => type.value === value)?.label,
                )}
              >
                {(id, describedBy) => (
                  <select
                    id={id}
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    value={values.vehicleType}
                    onChange={(event) => {
                      set('vehicleType', event.target.value);
                    }}
                  >
                    <option value="">keine Angabe</option>
                    {VEHICLE_TYPES.map((type) => (
                      <option key={type.value} value={type.value}>
                        {type.label}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
              {textField('firstRegistration', 'Erstzulassung', {
                type: 'date',
                errorKey: 'vehicle.firstRegistration',
              })}
            </fieldset>
          )}
          {values.kind === 'MACHINE' && (
            <fieldset>
              <legend>Maschine</legend>
              {textField('machineManufacturer', 'Fabrikat', {
                required: true,
                errorKey: 'machine.manufacturer',
              })}
              {textField('machineModel', 'Typ', { errorKey: 'machine.model' })}
              {textField('serialNumber', 'Fahrgestell- oder Seriennummer', {
                errorKey: 'machine.serialNumber',
              })}
              {textField('yearOfManufacture', 'Baujahr', {
                inputMode: 'numeric',
                errorKey: 'machine.yearOfManufacture',
                hint: 'vierstellig, z. B. 2015',
              })}
              {textField('variant', 'Ausführung', { errorKey: 'machine.variant' })}
              <Field
                label="Maschinenart"
                error={errors['machine.machineType']}
                saved={savedChoice('machineType', (value) =>
                  value === ''
                    ? 'keine Angabe'
                    : MACHINE_TYPES.find((type) => type.value === value)?.label,
                )}
              >
                {(id, describedBy) => (
                  <select
                    id={id}
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    value={values.machineType}
                    onChange={(event) => {
                      set('machineType', event.target.value);
                    }}
                  >
                    <option value="">keine Angabe</option>
                    {MACHINE_TYPES.map((type) => (
                      <option key={type.value} value={type.value}>
                        {type.label}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
            </fieldset>
          )}
          {values.kind !== 'VEHICLE' && !isHarvest && (
            <fieldset>
              <legend>Menge</legend>
              {textField('measureValue', 'Menge', {
                inputMode: 'decimal',
                errorKey: 'measure.value',
                hint: 'optional, mit Einheit; Beispiel: 3.000 oder 18,5',
              })}
              <Field
                label="Einheit"
                error={errors['measure.unit']}
                saved={savedChoice('measureUnit', (value) =>
                  value === ''
                    ? 'keine Angabe'
                    : MEASURE_UNITS.find((unit) => unit.value === value)?.label,
                )}
              >
                {(id, describedBy) => (
                  <select
                    id={id}
                    aria-describedby={describedBy === '' ? undefined : describedBy}
                    value={values.measureUnit}
                    onChange={(event) => {
                      set('measureUnit', event.target.value);
                    }}
                  >
                    <option value="">keine Angabe</option>
                    {MEASURE_UNITS.map((unit) => (
                      <option key={unit.value} value={unit.value}>
                        {unit.label}
                      </option>
                    ))}
                  </select>
                )}
              </Field>
            </fieldset>
          )}
          {failure !== undefined && <p role="alert">{failure}</p>}
          <div className="dialog-actions">
            <button type="button" onClick={onCancel}>
              Abbrechen
            </button>
            <button type="submit" className="primary" disabled={sending}>
              Speichern
            </button>
          </div>
        </form>
      )}
    </SidePanel>
  );
}

/**
 * A hint with reference values; nothing without a text (014 FR-014, FR-020).
 *
 * @param text the hint, or undefined
 * @returns the paragraph, or null
 */
function referenceHint(text: string | undefined): React.JSX.Element | null {
  return text === undefined ? null : <p className="hint reference-hint">{text}</p>;
}

/**
 * Options of the insured sum: all sums except the single values, 2a to 2c under group 2 (012
 * FR-001, FR-005).
 *
 * @returns the options
 */
function sumOptions(): React.JSX.Element[] {
  const options: React.JSX.Element[] = [];
  for (const field of SUM_FIELDS) {
    if (field === DEAD_STOCK_FIELDS[0]) {
      options.push(
        <optgroup key="deadStock" label={DEAD_STOCK_GROUP}>
          {DEAD_STOCK_FIELDS.map((part) => sumOption(part))}
        </optgroup>,
      );
    } else if (!isDeadStock(field) && !isSingleValue(field)) {
      options.push(sumOption(field));
    }
  }
  return options;
}

/**
 * One option of the insured sum.
 *
 * @param field the sum
 * @returns the option
 */
function sumOption(field: SumField): React.JSX.Element {
  return (
    <option key={field} value={field}>
      {sumLabel(field)}
    </option>
  );
}

/**
 * The title a crop type gives a position: its name, none for Sonderkultur (014 FR-006).
 *
 * @param crop the crop type
 * @returns the title
 */
function titleOf(crop: CropTypeInfo): string {
  return crop.code === 'SPECIAL_CROP' ? '' : crop.label;
}
