/**
 * Requests of the own access (contracts/openapi.yaml, tag account; US6).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** The session state of the server. */
export type AuthState = components['schemas']['AuthState'];

/** One own passkey. */
export interface Passkey {
  readonly credentialId: string;
  readonly label: string;
  readonly createdAt: string;
  readonly lastUsedAt?: string | null;
}

/** Last reset and last lock period of the own account (003 FR-020). */
export type AccessHistory = components['schemas']['AccessHistory'];

/** One active session. */
export interface SessionEntry {
  readonly sessionRef: string;
  readonly createdAt: string;
  readonly lastAccessAt: string;
  readonly userAgent?: string;
  readonly sourceAddress?: string;
  readonly current: boolean;
}

/**
 * Password step of a renewed login.
 *
 * @param password the password exactly as entered
 * @returns the session state
 */
export function reauthenticate(password: string): Promise<AuthState> {
  return apiRequest<AuthState>('POST', '/api/account/reauthentication', { password });
}

/**
 * Recovery code as second factor of a renewed login.
 *
 * @param recoveryCode the code without grouping
 * @returns the session state
 */
export function reauthenticateWithRecoveryCode(recoveryCode: string): Promise<AuthState> {
  return apiRequest<AuthState>('POST', '/api/auth/recovery-code', { recoveryCode });
}

/**
 * Changes the password.
 *
 * @param currentPassword the current password
 * @param newPassword the new password
 * @returns nothing
 */
export function changePassword(currentPassword: string, newPassword: string): Promise<undefined> {
  return apiRequest('PUT', '/api/account/password', { currentPassword, newPassword });
}

/**
 * Lists the own passkeys.
 *
 * @returns the passkeys
 */
export function listPasskeys(): Promise<Passkey[]> {
  return apiRequest<Passkey[]>('GET', '/api/account/passkeys');
}

/**
 * Removes an own passkey.
 *
 * @param credentialId the credential ID
 * @returns nothing
 */
export function removePasskey(credentialId: string): Promise<undefined> {
  return apiRequest('DELETE', `/webauthn/register/${encodeURIComponent(credentialId)}`);
}

/**
 * Creates new recovery codes; all earlier ones become invalid.
 *
 * @returns the ten codes
 */
export async function regenerateRecoveryCodes(): Promise<readonly string[]> {
  const answer = await apiRequest<{ recoveryCodes: string[] }>(
    'POST',
    '/api/account/recovery-codes',
  );
  return answer.recoveryCodes;
}

/**
 * Lists the active sessions.
 *
 * @returns the sessions
 */
export function listSessions(): Promise<SessionEntry[]> {
  return apiRequest<SessionEntry[]>('GET', '/api/account/sessions');
}

/**
 * Ends one session.
 *
 * @param sessionRef the reference of the session
 * @returns nothing
 */
export function endSession(sessionRef: string): Promise<undefined> {
  return apiRequest('DELETE', `/api/account/sessions/${encodeURIComponent(sessionRef)}`);
}

/**
 * Ends all other sessions.
 *
 * @returns nothing
 */
export function endOtherSessions(): Promise<undefined> {
  return apiRequest('POST', '/api/account/sessions/terminate-others');
}

/**
 * Reads the last reset and the last lock period of the own account (003 FR-020).
 *
 * @returns the history
 */
export function getAccessHistory(): Promise<AccessHistory> {
  return apiRequest<AccessHistory>('GET', '/api/account/access-history');
}

/**
 * Acknowledges the notice of an unlock (003 FR-009).
 *
 * @returns nothing
 */
export function acknowledgeNotice(): Promise<undefined> {
  return apiRequest('POST', '/api/account/notice/acknowledgement');
}
