/** Number and mandate numbers of a transfer (049 contracts/ui.md: „Übergaben“). */
import { mandateCount } from './transferTexts';

/** So many numbers still stand in the text; more open on demand. */
const SHORT = 20;

/**
 * The numbers.
 *
 * @param props the properties
 * @param props.numbers the mandate numbers
 * @returns for example „3 Mandate: 10001, 10002, 10003“
 */
export function MandateNumbers(props: { readonly numbers: readonly number[] }): React.JSX.Element {
  const { numbers } = props;
  const count = mandateCount(numbers.length);
  const list = numbers.join(', ');
  if (numbers.length <= SHORT) {
    return (
      <p>
        {count}: {list}
      </p>
    );
  }
  return (
    <details>
      <summary>{count}</summary>
      <p>{list}</p>
    </details>
  );
}
