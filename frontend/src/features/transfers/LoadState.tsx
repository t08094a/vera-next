/** Progress and failure of loading on the pages of the transfers (049 contracts/ui.md). */
import type { Loaded } from './useLoaded';

/**
 * Says that something loads or why it failed.
 *
 * @param props the properties
 * @param props.loaded what is loaded
 * @param props.progress the text while nothing is shown yet
 * @returns the message, or nothing
 */
export function LoadState(props: {
  readonly loaded: Loaded<unknown>;
  readonly progress: string;
}): React.JSX.Element | null {
  const { value, failure, busy, reload } = props.loaded;
  if (busy) {
    return value === undefined ? <p role="status">{props.progress}</p> : null;
  }
  if (failure === undefined) {
    return null;
  }
  return (
    <>
      <p role="alert">{failure}</p>
      <button type="button" onClick={reload}>
        Erneut versuchen
      </button>
    </>
  );
}
