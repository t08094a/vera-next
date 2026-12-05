/**
 * Requests of the administration (002 contracts/openapi.yaml, tag admin).
 */
import type { components } from '../../shared/api/schema';
import { apiRequest } from '../../shared/api/client';

/** An open invitation code without its value. */
export type InvitationSummary = components['schemas']['InvitationSummary'];

/** A created invitation code; the value is only in this answer. */
export type CreatedInvitation = InvitationSummary & { readonly code: string };

/** An account waiting for approval. */
export type PendingAccount = components['schemas']['PendingAccount'];

/** An account of the overview (003 contracts/openapi.yaml: ManagedAccount). */
export type ManagedAccount = components['schemas']['ManagedAccount'];

/**
 * Lists the open invitation codes.
 *
 * @returns the codes, newest first
 */
export function listOpenInvitations(): Promise<InvitationSummary[]> {
  return apiRequest<InvitationSummary[]>('GET', '/api/admin/invitations');
}

/**
 * Creates an invitation code.
 *
 * @param note the note of the administrator
 * @returns the code with its value
 */
export function createInvitation(note: string): Promise<CreatedInvitation> {
  return apiRequest<CreatedInvitation>('POST', '/api/admin/invitations', { note });
}

/**
 * Revokes an open invitation code.
 *
 * @param id the ID of the code
 * @returns nothing
 */
export function revokeInvitation(id: string): Promise<undefined> {
  return apiRequest('POST', `/api/admin/invitations/${encodeURIComponent(id)}/revocation`);
}

/**
 * Lists the accounts waiting for approval.
 *
 * @returns the accounts, oldest first
 */
export function listPendingAccounts(): Promise<PendingAccount[]> {
  return apiRequest<PendingAccount[]>('GET', '/api/admin/pending-accounts');
}

/**
 * Approves a pending account.
 *
 * @param id the account ID
 * @returns nothing
 */
export function approveAccount(id: string): Promise<undefined> {
  return apiRequest('POST', `/api/admin/pending-accounts/${encodeURIComponent(id)}/approval`);
}

/**
 * Rejects a pending account.
 *
 * @param id the account ID
 * @returns nothing
 */
export function rejectAccount(id: string): Promise<undefined> {
  return apiRequest('POST', `/api/admin/pending-accounts/${encodeURIComponent(id)}/rejection`);
}

/**
 * Lists the approved accounts and those waiting for a reset, locked or not (003 FR-004).
 *
 * @returns the accounts
 */
export function listAccounts(): Promise<ManagedAccount[]> {
  return apiRequest<ManagedAccount[]>('GET', '/api/admin/accounts');
}

/**
 * Sets the roles of another approved account.
 *
 * @param id the account ID
 * @param roles the complete new set of roles
 * @returns nothing
 */
export function changeRoles(id: string, roles: ManagedAccount['roles']): Promise<undefined> {
  return apiRequest('PUT', `/api/admin/accounts/${encodeURIComponent(id)}/roles`, { roles });
}

/**
 * Locks another account (003 FR-005, FR-006).
 *
 * @param id the account ID
 * @param note the reason for administrators
 * @returns the locked account
 */
export function lockAccount(id: string, note: string): Promise<ManagedAccount> {
  return apiRequest<ManagedAccount>('POST', `/api/admin/accounts/${encodeURIComponent(id)}/lock`, {
    note,
  });
}

/** A created reset code; the value is only in this answer (003 FR-010). */
export interface CreatedResetCode {
  /** The value of the code. */
  readonly code: string;
  /** End of its validity. */
  readonly expiresAt: string;
  /** The account, now waiting for its reset. */
  readonly account: ManagedAccount;
}

/**
 * Creates a reset code for another account; an open one is replaced (003 FR-010, FR-011).
 *
 * @param id the account ID
 * @returns the code, its end of validity and the account
 */
export function createResetCode(id: string): Promise<CreatedResetCode> {
  return apiRequest<CreatedResetCode>(
    'POST',
    `/api/admin/accounts/${encodeURIComponent(id)}/reset-code`,
  );
}

/**
 * Revokes the reset code of another account; its old factors apply again (003 FR-010).
 *
 * @param id the account ID
 * @returns the account
 */
export function revokeResetCode(id: string): Promise<ManagedAccount> {
  return apiRequest<ManagedAccount>(
    'POST',
    `/api/admin/accounts/${encodeURIComponent(id)}/reset-code/revocation`,
  );
}

/**
 * Ends the lock of another account (003 FR-009).
 *
 * @param id the account ID
 * @returns the account
 */
export function unlockAccount(id: string): Promise<ManagedAccount> {
  return apiRequest<ManagedAccount>('POST', `/api/admin/accounts/${encodeURIComponent(id)}/unlock`);
}
