/** Notice on the login page while a scanned certificate waits (047 FR-007, contracts/ui.md). */
import { usePendingCheck } from './checkLink';

/**
 * The notice; it says nothing about the certificate.
 *
 * @returns the notice, or nothing if no check waits
 */
export function PendingCheckNotice(): React.JSX.Element | null {
  return usePendingCheck() ? (
    <p role="status" className="notice">
      Melden Sie sich als Geschäftsstelle an, um den Versicherungsschein zu prüfen.
    </p>
  ) : null;
}
