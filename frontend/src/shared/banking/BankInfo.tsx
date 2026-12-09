import type { BankLookup } from './bankDirectoryApi';

/** Properties of {@link BankInfo}. */
interface BankInfoProps {
  /** The result of the lookup. */
  readonly lookup: BankLookup;
  /** Id for `aria-describedby`, if any. */
  readonly id?: string | undefined;
}

/**
 * Shows the bank of a German IBAN as plain text: "Name, Ort · BIC", with the source, or a hint
 * for an unknown bank code (007 FR-006, FR-007, contracts/ui.md). Nothing for other IBANs.
 *
 * @param props the properties
 * @returns the line, or nothing
 */
export function BankInfo(props: BankInfoProps): React.JSX.Element | null {
  if (props.lookup.kind === 'none') {
    return null;
  }
  if (props.lookup.kind === 'unknown') {
    return (
      <p id={props.id} className="hint bank-info">
        Bank unbekannt, bitte IBAN mit dem Mitglied abgleichen
      </p>
    );
  }
  const { name, place, bic } = props.lookup.bank;
  return (
    <p id={props.id} className="hint bank-info">
      {`${name}, ${place}`}
      {bic !== null && ` · ${bic}`}
      <span className="bank-source"> (Quelle: Deutsche Bundesbank)</span>
    </p>
  );
}
