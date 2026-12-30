/**
 * Requests and messages of the positions and their photos (spec 010, contracts/openapi.yaml tag
 * positions). Every change answers with the whole mandate and its new version.
 */
import { ApiProblem, apiDownload, apiRequest, apiUpload } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { PreviewFile } from '../../shared/preview/previewRequest';
import type { Mandate } from './mandateFormValues';
import { RESTORE_PROBLEMS } from './restoreProblem';

/** A stored position as the server returns it. */
export type Position = components['schemas']['Position'];

/** The input of a position. */
export type PositionInput = components['schemas']['PositionInput'];

/** The vehicle details of a position. */
export type VehicleInput = components['schemas']['VehicleInput'];

/** The machine details of a position. */
export type MachineInput = components['schemas']['MachineInput'];

/** Inputs of a single item above the value limit (019). */
export type SingleItemInput = components['schemas']['SingleItemInput'];

/** The measure with unit of a position. */
export type MeasureInput = components['schemas']['MeasureInput'];

/** Kinds of a position (010 FR-010, 011 FR-001). */
export type PositionKind = 'GENERAL' | 'VEHICLE' | 'MACHINE' | 'HARVEST';

/** Inputs of a harvest value (014). */
export type HarvestInput = components['schemas']['HarvestInput'];

/** Machine types with their German labels (011 FR-002). */
export const MACHINE_TYPES: readonly { readonly value: string; readonly label: string }[] = [
  { value: 'SOIL_AND_CROP_CARE', label: 'Bodenbearbeitung, Saat und Pflege' },
  { value: 'HARVESTER', label: 'Erntemaschine' },
  { value: 'COMBINE_HARVESTER', label: 'Mähdrescher' },
  { value: 'LOADING_AND_TRANSPORT', label: 'Lade- und Transportgerät' },
  { value: 'INDOOR_AND_INSTALLATIONS', label: 'Innenwirtschaft und Anlagen' },
  { value: 'WORKSHOP', label: 'Werkstatt' },
  { value: 'OTHER', label: 'Sonstiges' },
];

/** Units of a measure with their German symbols and names (011 FR-022). */
export const MEASURE_UNITS: readonly {
  readonly value: string;
  readonly symbol: string;
  readonly label: string;
}[] = [
  { value: 'TONNE', symbol: 't', label: 'Tonnen (t)' },
  { value: 'QUINTAL', symbol: 'dt', label: 'Doppelzentner (dt)' },
  { value: 'KILOGRAM', symbol: 'kg', label: 'Kilogramm (kg)' },
  { value: 'CUBIC_METRE', symbol: 'm³', label: 'Kubikmeter (m³)' },
  { value: 'LITRE', symbol: 'l', label: 'Liter (l)' },
  { value: 'SQUARE_METRE', symbol: 'm²', label: 'Quadratmeter (m²)' },
  { value: 'METRE', symbol: 'm', label: 'Meter (m)' },
  { value: 'KILOWATT', symbol: 'kW', label: 'Kilowatt (kW)' },
];

/**
 * A measure in German notation with its unit symbol, e.g. "3.000 l".
 *
 * @param measure the measure as the server returns it
 * @returns the text
 */
export function formatMeasure(measure: MeasureInput): string {
  const number = Number(measure.value ?? '');
  const text = Number.isFinite(number)
    ? new Intl.NumberFormat('de-DE', { maximumFractionDigits: 3 }).format(number)
    : (measure.value ?? '');
  const symbol = MEASURE_UNITS.find((unit) => unit.value === measure.unit)?.symbol ?? '';
  return `${text} ${symbol}`.trim();
}

/**
 * A measure as typed in German notation, for the server: comma is the decimal separator, a point
 * groups thousands ("3.000" = 3000, "18,5" = 18.5); a single point with up to two or more than
 * three digits after it is read as decimal point ("18.5").
 *
 * @param text the typed text
 * @returns the measure in API notation, or null if empty
 */
export function parseMeasure(text: string): string | null {
  const compact = text.replace(/\s/g, '');
  if (compact === '') {
    return null;
  }
  if (compact.includes(',')) {
    return compact.replace(/\./g, '').replace(',', '.');
  }
  if (/^\d{1,3}(\.\d{3})+$/.test(compact)) {
    return compact.replace(/\./g, '');
  }
  return compact;
}

/** Vehicle types with their German labels (010 FR-011). */
export const VEHICLE_TYPES: readonly { readonly value: string; readonly label: string }[] = [
  { value: 'CAR', label: 'Pkw' },
  { value: 'TRUCK', label: 'Lkw' },
  { value: 'TRACTOR', label: 'Traktor / Zugmaschine' },
  { value: 'TRAILER', label: 'Anhänger' },
  { value: 'SELF_PROPELLED_MACHINE', label: 'Selbstfahrende Arbeitsmaschine' },
  { value: 'MOTORCYCLE', label: 'Motorrad' },
  { value: 'OTHER', label: 'Sonstiges' },
];

/** Labels of the kinds. */
export const KIND_LABELS: Readonly<Record<PositionKind, string>> = {
  GENERAL: 'Allgemein',
  VEHICLE: 'Kfz',
  MACHINE: 'Maschine',
  HARVEST: 'Erntewert',
};

/**
 * Path of the positions of a mandate.
 *
 * @param mandateId the mandate
 * @returns the path
 */
function base(mandateId: string): string {
  return `/api/mandates/${encodeURIComponent(mandateId)}/positions`;
}

/**
 * Creates a position.
 *
 * @param mandate the mandate with its current version
 * @param position the input
 * @returns the mandate after the change
 */
export function createPosition(mandate: Mandate, position: PositionInput): Promise<Mandate> {
  return apiRequest<Mandate>('POST', base(mandate.id), { version: mandate.version, position });
}

/**
 * Changes a position.
 *
 * @param mandate the mandate with its current version
 * @param positionId the position
 * @param position the input
 * @param confirmDetailsRemoval confirms removing the vehicle details (FR-012)
 * @returns the mandate after the change
 */
export function updatePosition(
  mandate: Mandate,
  positionId: string,
  position: PositionInput,
  confirmDetailsRemoval: boolean,
): Promise<Mandate> {
  return apiRequest<Mandate>('PUT', `${base(mandate.id)}/${encodeURIComponent(positionId)}`, {
    version: mandate.version,
    position,
    confirmDetailsRemoval,
  });
}

/**
 * Removes a position and its photo.
 *
 * @param mandate the mandate with its current version
 * @param positionId the position
 * @returns the mandate after the change
 */
export function deletePosition(mandate: Mandate, positionId: string): Promise<Mandate> {
  return apiRequest<Mandate>(
    'DELETE',
    `${base(mandate.id)}/${encodeURIComponent(positionId)}?version=${String(mandate.version)}`,
  );
}

/**
 * Uploads or replaces the photo of a position.
 *
 * @param mandate the mandate with its current version
 * @param positionId the position
 * @param image JPEG or PNG
 * @returns the mandate after the change
 */
export function uploadPhoto(mandate: Mandate, positionId: string, image: Blob): Promise<Mandate> {
  return apiUpload<Mandate>(
    `${base(mandate.id)}/${encodeURIComponent(positionId)}/photo?version=${String(mandate.version)}`,
    image,
  );
}

/**
 * Removes the photo of a position.
 *
 * @param mandate the mandate with its current version
 * @param positionId the position
 * @returns the mandate after the change
 */
export function deletePhoto(mandate: Mandate, positionId: string): Promise<Mandate> {
  return apiRequest<Mandate>(
    'DELETE',
    `${base(mandate.id)}/${encodeURIComponent(positionId)}/photo?version=${String(mandate.version)}`,
  );
}

/**
 * Address of the thumbnail of a photo.
 *
 * @param mandate the mandate
 * @param positionId the position
 * @returns the path
 */
export function thumbnailUrl(mandate: Mandate, positionId: string): string {
  return photoUrl(mandate, positionId, 'THUMBNAIL');
}

/**
 * Fetches the large photo of a position. It belongs to the opening of the mandate, which is already in
 * the log, so it is no further reading access (032 FR-025).
 *
 * @param mandate the mandate
 * @param positionId the position
 * @returns the photo; its name for saving leaves out the title of the position, which may contain the
 *   name of a person (032 FR-010)
 */
export async function loadPhoto(mandate: Mandate, positionId: string): Promise<PreviewFile> {
  const { blob } = await apiDownload(photoUrl(mandate, positionId, 'FULL'));
  return { blob, fileName: `Foto-${String(mandate.mandateNumber)}.jpg` };
}

/**
 * Describes why a photo could not be fetched (032 FR-031).
 *
 * @param error the error
 * @returns the German message
 */
export function photoProblemText(error: unknown): string {
  return error instanceof ApiProblem && error.code === 'NOT_FOUND'
    ? 'Dieses Foto gibt es nicht mehr. Bitte die Seite neu laden.'
    : 'Das Foto konnte nicht geladen werden. Bitte später erneut versuchen.';
}

/**
 * Address of the photo of a position; the version makes a replaced photo load again.
 *
 * @param mandate the mandate
 * @param positionId the position
 * @param size the stored photo or its thumbnail
 * @returns the path
 */
function photoUrl(mandate: Mandate, positionId: string, size: 'FULL' | 'THUMBNAIL'): string {
  return `${base(mandate.id)}/${encodeURIComponent(positionId)}/photo?size=${size}&v=${String(mandate.version)}`;
}

/** Messages of problems by code or by field and code. */
const MESSAGES: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  STALE_VERSION: 'Das Mandat wurde inzwischen geändert. Bitte die Seite neu laden.',
  ARCHIVED: 'Das Mandat ist archiviert und kann nicht mehr geändert werden.',
  NOT_FOUND: 'Diese Position gibt es nicht mehr. Bitte die Seite neu laden.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits sehr viele Änderungen gespeichert. Weitere Änderungen sind ab morgen möglich.',
  ALREADY_PROPOSED:
    'Diese Position ist bereits für alle vorgeschlagen. Bitte den Haken entfernen und erneut speichern.',
  ALREADY_ASSIGNED:
    'Diese Position gehört inzwischen zu einer Vorlage. Bitte den Haken entfernen und erneut speichern.',
  PAYLOAD_TOO_LARGE: 'Das Foto ist größer als 10 MB.',
  UNSUPPORTED_MEDIA_TYPE: 'Bitte ein Foto im Format JPEG oder PNG wählen.',
  'positions:CONTENT_TOO_LARGE':
    'Das Mandat wird mit dieser Änderung zu groß zum Speichern. Bitte Texte der Positionen kürzen oder Positionen zusammenfassen.',
  'positions:TOO_MANY':
    'Das Mandat hat bereits die Höchstzahl an Positionen, die die Prüfgrenzen erlauben.',
  'groupId:GROUP_NOT_IN_SUM':
    'Die gewählte Gruppe gehört nicht zu dieser Versicherungssumme. Bitte neu wählen.',
  'amount:SUM_TOO_LARGE':
    'Die Summe der Positionen wäre größer als 999.999.999,99 €. Bitte Betrag oder Anzahl prüfen.',
  'insuredSum:SINGLE_VALUE':
    'Vorsorge, Feuerwehrkosten sowie Aufräumungs- und Rettungskosten sind Einzelwerte ohne Positionen. Bitte eine andere Versicherungssumme wählen.',
  'kind:KIND_NOT_ALLOWED': 'Unter „1. Erntewerte“ sind nur Positionen der Art „Erntewert“ möglich.',
  'insuredSum:KIND_NOT_ALLOWED': 'Erntewerte gehören immer zu „1. Erntewerte“.',
  'amount:TOO_LARGE':
    'Der berechnete Betrag wäre größer als 999.999.999,99 €. Bitte die Angaben prüfen.',
  'photo:SIZE': 'Das Foto ist leer oder größer als 10 MB.',
  'photo:FORMAT': 'Bitte ein Foto im Format JPEG oder PNG wählen.',
  'photo:DIMENSIONS': 'Das Foto hat zu viele Bildpunkte (höchstens 40 Megapixel).',
  'photo:UNREADABLE': 'Das Foto lässt sich nicht lesen. Bitte ein anderes wählen.',
};

/**
 * German text of a failed request.
 *
 * @param error the error
 * @returns the text
 */
export function positionProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const field = error.fieldErrors[0];
    const message =
      (field === undefined ? undefined : MESSAGES[`${field.field}:${field.code}`]) ??
      MESSAGES[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Angabe konnte nicht verarbeitet werden. Bitte die Eingabe prüfen.';
}

/** Messages of field errors of the position form, by code. */
export const FIELD_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  FORMAT: 'Bitte das Format prüfen.',
  RANGE: 'Der Wert liegt außerhalb des erlaubten Bereichs.',
  LENGTH: 'Der Text ist zu lang.',
  INVALID_CHARACTERS: 'Der Text enthält unzulässige Zeichen.',
  DATE_RANGE: 'Das Datum darf nicht in der Zukunft und nicht vor 1900 liegen.',
  PLATE_OR_VIN_REQUIRED: 'Bitte Kennzeichen oder Fahrzeug-Identnummer angeben.',
  SUM_TOO_LARGE: 'Die Summe der Positionen wäre zu groß.',
  SINGLE_VALUE: 'Einzelwerte haben keine Positionen. Bitte eine andere Versicherungssumme wählen.',
  NOT_ALLOWED: 'Diese Angabe gehört nicht zur gewählten Fruchtart.',
  KIND_NOT_ALLOWED: 'Diese Art passt nicht zur gewählten Versicherungssumme.',
  TOO_LARGE: 'Der berechnete Betrag ist zu groß.',
  GROUP_NOT_IN_SUM: 'Bitte eine Gruppe dieser Versicherungssumme wählen.',
  NOT_JANUARY_FIRST: 'Bitte einen 1. Januar wählen.',
  SINGLE_ITEM_QUANTITY: 'Ein Einzelstück über der Wertgrenze hat die Anzahl 1.',
};
