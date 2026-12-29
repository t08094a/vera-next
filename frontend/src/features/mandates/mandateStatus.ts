/**
 * Status texts of mandates in list and view (contracts/ui.md: Formulare; FR-065, FR-069).
 */
import type { components } from '../../shared/api/schema';
import { formatDate } from '../../shared/format/date';
import type { BadgeState } from '../../shared/ui/StatusBadge';

/** Effective status of a mandate. */
export type MandateStatus = components['schemas']['MandateStatus'];

/** Kind of a termination. */
export type TerminationKind = components['schemas']['TerminationKind'];

/** Names of the kinds of a termination. */
export const TERMINATION_KINDS: Readonly<Record<TerminationKind, string>> = {
  ORDINARY: 'Kündigung',
  ACQUIRER_IMMEDIATE: 'Kündigung durch den Erwerber mit sofortiger Wirkung',
  ACQUIRER_YEAR_END: 'Kündigung durch den Erwerber zum Jahresende',
  NON_PAYMENT: 'Ausschluss wegen Nichtzahlung',
};

/**
 * Describes the status of a mandate.
 *
 * @param status the effective status
 * @param kind the kind of the termination, if any
 * @param endsOn the end of the contract, if terminated
 * @returns for example „aktiv“, „gekündigt zum 31.12.2026“ or „ausgeschlossen zum 15.03.2026“
 */
export function statusText(
  status: MandateStatus,
  kind: TerminationKind | null | undefined,
  endsOn: string | null | undefined,
): string {
  if (kind === 'NON_PAYMENT' && endsOn !== null && endsOn !== undefined) {
    return `ausgeschlossen zum ${formatDate(endsOn)}`;
  }
  if (status === 'ARCHIVED') {
    return 'archiviert';
  }
  if (endsOn !== null && endsOn !== undefined) {
    return `gekündigt zum ${formatDate(endsOn)}`;
  }
  return 'aktiv';
}

/**
 * Chooses the edge of the status mark (031 FR-010).
 *
 * @param status the effective status
 * @param endsOn the end of the contract, if terminated
 * @returns the state of the mark
 */
export function badgeState(status: MandateStatus, endsOn: string | null | undefined): BadgeState {
  if (status === 'ARCHIVED') {
    return 'archived';
  }
  return endsOn === null || endsOn === undefined ? 'running' : 'terminated';
}
