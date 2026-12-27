/**
 * Message after an action of the administration (031 FR-009): success and failure differ by sign and
 * edge, not only by colour.
 */

/** What an action led to. */
export interface Result {
  /** The message. */
  readonly text: string;
  /** Whether the action was refused or failed. */
  readonly failed: boolean;
}

/**
 * The result of an action that was carried out.
 *
 * @param text the message
 * @returns the result
 */
export function succeeded(text: string): Result {
  return { text, failed: false };
}

/**
 * The result of an action that was refused or failed.
 *
 * @param text the message
 * @returns the result
 */
export function refused(text: string): Result {
  return { text, failed: true };
}

/**
 * The message, which screen readers read without interrupting.
 *
 * @param props the properties
 * @param props.result the result, or `undefined` before an action
 * @returns the message, or nothing
 */
export function ResultMessage({
  result,
}: {
  readonly result: Result | undefined;
}): React.JSX.Element | null {
  if (result === undefined) {
    return null;
  }
  return (
    <p role="status" className={result.failed ? 'failure' : 'success'}>
      {result.text}
    </p>
  );
}
