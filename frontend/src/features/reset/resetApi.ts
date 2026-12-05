/**
 * Requests of the reset of the own access (003 contracts/openapi.yaml, tag reset).
 */
import { apiRequest } from '../../shared/api/client';
import type { AuthState } from '../../app/SessionContext';

/**
 * Redeems a reset code.
 *
 * @param username the entered user name
 * @param code the entered code
 * @returns the new AuthState
 */
export function redeemResetCode(username: string, code: string): Promise<AuthState> {
  return apiRequest<AuthState>('POST', '/api/reset/code', { username, code });
}

/**
 * Sets the new password of the reset; it applies only after the completion.
 *
 * @param newPassword the new password
 * @returns the new AuthState
 */
export function setResetPassword(newPassword: string): Promise<AuthState> {
  return apiRequest<AuthState>('POST', '/api/reset/password', { newPassword });
}

/**
 * Aborts the reset; the code stays valid until it expires.
 *
 * @returns nothing
 */
export function abortReset(): Promise<undefined> {
  return apiRequest('DELETE', '/api/reset');
}
