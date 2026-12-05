/**
 * Remaining time and abort of a running reset (003 FR-013; contracts/ui.md: Zugang zurücksetzen).
 */
import { useState } from 'react';
import { navigation } from '../../shared/api/client';
import { formatDateTime } from '../../shared/format/date';
import { abortReset } from './resetApi';

/**
 * Shows the end of the reset and offers to abort it.
 *
 * @param props the properties
 * @param props.deadline end of the reset, 60 minutes after redeeming the code
 * @returns the section
 */
export function ResetDeadline({
  deadline,
}: {
  readonly deadline: string | null | undefined;
}): React.JSX.Element {
  const [shownAt] = useState(() => Date.now());

  /** Aborts the reset; provisional data is removed, the code stays valid. */
  async function abort(): Promise<void> {
    try {
      await abortReset();
    } finally {
      navigation.toReset(false);
    }
  }

  const minutes =
    deadline === undefined || deadline === null
      ? undefined
      : Math.max(0, Math.ceil((new Date(deadline).getTime() - shownAt) / 60_000));
  return (
    <div className="reset-deadline">
      {deadline !== undefined && deadline !== null && (
        <p>
          Das Zurücksetzen muss bis {formatDateTime(deadline)} abgeschlossen sein (noch{' '}
          {String(minutes)} Minuten); nach 15 Minuten ohne Eingabe endet es vorher.
        </p>
      )}
      <p>
        Sie können abbrechen. Ihr Rücksetzcode gilt dann bis zu seinem Ablauf weiter; Ihre
        bisherigen Faktoren funktionieren weiterhin nicht.{' '}
        <button type="button" onClick={() => void abort()}>
          Zurücksetzen abbrechen
        </button>
      </p>
    </div>
  );
}
