/**
 * The mark every printed sheet of the page „Beitragseinzug“ carries (027 FR-009).
 *
 * @returns the mark
 */
export function PrintMark(): React.JSX.Element {
  return <p className="print-mark">Vertraulich – nur für den Beitragseinzug, danach vernichten</p>;
}
