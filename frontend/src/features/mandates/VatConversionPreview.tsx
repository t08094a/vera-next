/**
 * Preview of the insured sums without VAT when a stored mandate is set to "Optierend = Ja"
 * (008 US2, US3; FR-004 to FR-010; research R6 to R8).
 *
 * The preview only computes; nothing is saved here. "Übernehmen" puts the converted amounts into
 * the form, saving happens with the normal change of the mandate. While the preview is shown, a
 * print sheet is rendered into `body`; print.css hides it on screen and shows only it in print,
 * so the browser's print dialog can print it or save it as PDF. The sheet carries only mandate
 * number, name of the policyholder and the sums (FR-009); React writes all values as text.
 */
import { Fragment } from 'react';
import { createPortal } from 'react-dom';
import { formatAmount } from '../../shared/format/amount';
import { formatDate } from '../../shared/format/date';
import { DEAD_STOCK_FIELDS, DEAD_STOCK_GROUP, isDeadStock, sumLabel } from './sumGroups';
import { vatHint } from './harvest';
import {
  formatRate,
  sumOf,
  type ConvertedHarvest,
  type ConvertedSum,
  type VatRate,
} from './vatConversion';
import { TableScroll } from '../../shared/ui/TableScroll';

/** Properties of the preview. */
export interface VatConversionPreviewProps {
  /** Mandate number of the stored mandate. */
  readonly mandateNumber: number;
  /** Name of the policyholder as stored. */
  readonly policyholderName: string;
  /** Rows computed from the sums before any conversion was applied. */
  readonly rows: readonly ConvertedSum[];
  /** Converted harvest values with old and new price (014 FR-011). */
  readonly harvests?: readonly ConvertedHarvest[];
  /** The rates the administrators offer (008 FR-012). */
  readonly rates: readonly VatRate[];
  /** The chosen VAT rate as the API carries it. */
  readonly rate: string;
  /**
   * Chooses another rate.
   *
   * @param rate the rate as the API carries it
   */
  readonly onRateChange: (rate: string) => void;
  /** Whether the converted amounts are in the form. */
  readonly applied: boolean;
  /** Day shown on the sheet. */
  readonly today: Date;
  /** Puts the converted amounts into the form. */
  readonly onApply: () => void;
  /** Puts the amounts from before the conversion back. */
  readonly onUndo: () => void;
}

/** Text on the sheet about the situation (US3). */
const SITUATION =
  'Das Mitglied hat mitgeteilt, dass es zum Vorsteuerabzug berechtigt ist; bei Landwirten durch ' +
  'Verzicht auf die Durchschnittssatzbesteuerung nach § 24 Abs. 4 UStG, der mindestens fünf ' +
  'Kalenderjahre bindet. Im Schadenfall wird die Umsatzsteuer dann nicht ersetzt; die ' +
  'Versicherungssummen gelten ohne Umsatzsteuer. Die Tabelle zeigt die bisherigen Summen und die ' +
  'Summen ohne Umsatzsteuer. Häusliches Inventar ist privat und bleibt mit Umsatzsteuer.';

/** Text on the sheet about the nature of the numbers. */
const DISCLAIMER =
  'Die umgerechneten Beträge sind ein Vorschlag. Maßgeblich sind die Versicherungsbedingungen ' +
  'und die Satzung der Brandversicherung. Keine Steuerberatung.';

/**
 * The preview with buttons and the print sheet.
 *
 * @param props the properties
 * @returns the preview
 */
export function VatConversionPreview(props: VatConversionPreviewProps): React.JSX.Element {
  return (
    <section aria-labelledby="vat-preview-title" className="vat-preview box">
      <h2 id="vat-preview-title">Vorschau: Summen ohne Umsatzsteuer</h2>
      <p>
        „Optierend“ wird auf „Ja“ gestellt. Die Summen gelten dann ohne Umsatzsteuer. Noch ist
        nichts geändert; übernehmen Sie die Beträge und speichern Sie das Mandat.
      </p>
      <fieldset>
        <legend>Umsatzsteuersatz zum Herausrechnen</legend>
        <p className="hint">
          Es gilt der Satz, mit dem die versicherten Sachen wiederbeschafft würden. Meist ist das
          der allgemeine Satz. Häusliches Inventar wird nie umgerechnet.
        </p>
        {props.rates.map((choice) => (
          <div key={choice.label}>
            <label>
              <input
                type="radio"
                name="vatRate"
                value={choice.rate}
                checked={props.rate === choice.rate}
                onChange={() => {
                  props.onRateChange(choice.rate);
                }}
              />{' '}
              {formatRate(choice.rate)}: {choice.label}
            </label>
            <p className="hint">
              {validity(choice)}
              {choice.note === undefined ? '' : ` ${choice.note}`}
            </p>
          </div>
        ))}
      </fieldset>
      <TableScroll label="Tabelle der Beträge">
        <ConversionTable rows={props.rows} />
      </TableScroll>
      <HarvestTable harvests={props.harvests ?? []} />
      <p className="hint">{rateNote(props.rate)}</p>
      {props.applied ? (
        <p>
          Die umgerechneten Beträge stehen im Formular.{' '}
          <button type="button" onClick={props.onUndo}>
            Übernahme rückgängig machen
          </button>
        </p>
      ) : (
        <button type="button" onClick={props.onApply}>
          Umgerechnete Beträge übernehmen
        </button>
      )}{' '}
      <button
        type="button"
        onClick={() => {
          window.print();
        }}
      >
        Drucken / als PDF sichern
      </button>
      {createPortal(<PrintSheet {...props} />, document.body)}
    </section>
  );
}

/**
 * Note on the rate used.
 *
 * @param rate the rate as the API carries it
 * @returns the note
 */
function rateNote(rate: string): string {
  return `Herausgerechnet: ${formatRate(rate)} Umsatzsteuer aus allen Summen außer Häuslichem Inventar, gerundet auf volle Cent.`;
}

/**
 * Shows an amount or the note that it cannot be read.
 *
 * @param amount amount in API format, or undefined
 * @returns the text
 */
function amountText(amount: string | undefined): string {
  return amount === undefined ? 'nicht umrechenbar' : `${formatAmount(amount)} €`;
}

/**
 * Table of the sums before and after the conversion.
 *
 * @param props the properties
 * @param props.rows the rows of the preview
 * @returns the table
 */
function ConversionTable(props: { readonly rows: readonly ConvertedSum[] }): React.JSX.Element {
  const deadStock = props.rows.filter((row) => isDeadStock(row.field));
  return (
    <table className="vat-table">
      <thead>
        <tr>
          <th scope="col">Summe</th>
          <th scope="col" className="amount">
            bisher
          </th>
          <th scope="col">Umsatzsteuer</th>
          <th scope="col" className="amount">
            ohne Umsatzsteuer
          </th>
        </tr>
      </thead>
      <tbody>
        {props.rows.map((row) => (
          <Fragment key={row.field}>
            {row.field === DEAD_STOCK_FIELDS[0] && (
              <tr className="subtotal">
                <th scope="row">{DEAD_STOCK_GROUP} (Zwischensumme)</th>
                <td className="amount">
                  {amountText(sumOf(deadStock.map((part) => part.before)))}
                </td>
                <td />
                <td className="amount">{amountText(sumOf(deadStock.map((part) => part.after)))}</td>
              </tr>
            )}
            <tr>
              <th scope="row">{sumLabel(row.field)}</th>
              <td className="amount">{amountText(row.before)}</td>
              <td>{row.rate === null ? 'unverändert (privat)' : formatRate(row.rate)}</td>
              <td className="amount">{amountText(row.after)}</td>
            </tr>
          </Fragment>
        ))}
      </tbody>
      <tfoot>
        <tr>
          <th scope="row">Gesamte Versicherungssumme</th>
          <td className="amount">{amountText(sumOf(props.rows.map((row) => row.before)))}</td>
          <td />
          <td className="amount">{amountText(sumOf(props.rows.map((row) => row.after)))}</td>
        </tr>
      </tfoot>
    </table>
  );
}

/**
 * The sheet for printing; hidden on screen by print.css.
 *
 * @param props the properties of the preview
 * @returns the sheet
 */
function PrintSheet(props: VatConversionPreviewProps): React.JSX.Element {
  return (
    <article className="print-sheet" aria-hidden="true">
      <p className="print-mark">Vorschau – noch nicht gespeichert</p>
      <h1>Umstellung auf „optierend“: Versicherungssummen ohne Umsatzsteuer</h1>
      <dl>
        <dt>Mandatsnummer</dt>
        <dd>{props.mandateNumber}</dd>
        <dt>Versicherungsnehmer</dt>
        <dd>{props.policyholderName}</dd>
        <dt>Datum</dt>
        <dd>{props.today.toLocaleDateString('de-DE')}</dd>
      </dl>
      <h2>Hinweis zur Situation</h2>
      <p>{SITUATION}</p>
      <ConversionTable rows={props.rows} />
      <HarvestTable harvests={props.harvests ?? []} />
      <p>{rateNote(props.rate)}</p>
      <p>{DISCLAIMER}</p>
    </article>
  );
}

/**
 * Describes the period of a rate (008 FR-012).
 *
 * @param rate the rate of today
 * @returns for example „Gilt seit 01.01.2021.“ or „Gilt vom 01.07.2020 bis 31.12.2020.“
 */
function validity(rate: VatRate): string {
  return rate.validUntil === undefined
    ? `Gilt seit ${formatDate(rate.validFrom)}.`
    : `Gilt vom ${formatDate(rate.validFrom)} bis ${formatDate(rate.validUntil)}.`;
}

/**
 * Table of the calculated harvest values with old and new price (014 FR-011); nothing without
 * such positions.
 *
 * @param props the rows
 * @param props.harvests the converted harvest values
 * @returns the table, or nothing
 */
function HarvestTable(props: {
  readonly harvests: readonly ConvertedHarvest[];
}): React.JSX.Element | null {
  if (props.harvests.length === 0) {
    return null;
  }
  return (
    <TableScroll label="Tabelle der Erntewerte">
      <table className="vat-table">
        <caption>Erntewerte</caption>
        <thead>
          <tr>
            <th scope="col">Position</th>
            <th scope="col" className="amount">
              Preis bisher
            </th>
            <th scope="col" className="amount">
              Preis ohne Umsatzsteuer
            </th>
            <th scope="col" className="amount">
              Betrag neu
            </th>
          </tr>
        </thead>
        <tbody>
          {props.harvests.map((row, index) => (
            <tr key={`${row.title}-${index.toString()}`}>
              <th scope="row">{row.title}</th>
              <td className="amount">{formatAmount(row.priceBefore)} €</td>
              <td className="amount">{formatAmount(row.priceAfter)} €</td>
              <td className="amount">
                {amountText(row.amount)}
                <br />
                <span className="hint">{vatHint(row.unrounded)}</span>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}
