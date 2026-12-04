/**
 * Requests of the account creation (002 contracts/openapi.yaml, tag registration).
 */
import { apiRequest } from '../../shared/api/client';
import type { AuthState } from '../../app/SessionContext';

/**
 * Redeems a code.
 *
 * @param code the entered code
 * @returns the new AuthState
 */
export function redeemInvitation(code: string): Promise<AuthState> {
  return apiRequest<AuthState>('POST', '/api/registration/invitation', { code });
}

/**
 * Sets the own password of the account creation.
 *
 * @param newPassword the new password
 * @returns the new AuthState
 */
export function setRegistrationPassword(newPassword: string): Promise<AuthState> {
  return apiRequest<AuthState>('POST', '/api/registration/password', { newPassword });
}

/**
 * Aborts the account creation; the code stays valid.
 *
 * @returns nothing
 */
export function abortRegistration(): Promise<undefined> {
  return apiRequest('DELETE', '/api/registration');
}
