/**
 * Checks of presented certificates (contracts/openapi.yaml: checkCertificate,
 * checkLegacyCertificate; 047).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** Main data of a genuine certificate. */
export type CheckedCertificate = components['schemas']['CheckedCertificate'];

/** Values of a certificate of the old system. */
export type LegacyCertificate = components['schemas']['LegacyCertificateCheckRequest'];

/** Texts of refusals (contracts/ui.md). */
const PROBLEMS: Readonly<Record<string, string>> = {
  CHECK_NOT_POSSIBLE:
    'Dieser Versicherungsschein lässt sich derzeit nicht prüfen. Bitte versuchen Sie es später erneut.',
  LEGACY_CHECK_UNAVAILABLE:
    'Prüfcodes aus dem Altsystem können hier nicht geprüft werden. Bitte wenden Sie sich an den Betreiber.',
  USAGE_LIMIT_EXCEEDED: 'Zu viele Prüfungen. Bitte versuchen Sie es in 10 Minuten erneut.',
};

/**
 * Checks the code of a QR code.
 *
 * @param code mandate number, version and signature
 * @returns the main data, or `null` if the code is not genuine
 */
export async function checkCertificate(code: string): Promise<CheckedCertificate | null> {
  const answer = await apiRequest<components['schemas']['CertificateCheck']>(
    'POST',
    '/api/office/checks',
    { code },
  );
  return answer.result === 'GENUINE' ? answer.certificate : null;
}

/**
 * Checks a code of the old system.
 *
 * @param certificate total, number of positions and code
 * @returns whether the code belongs to these values
 */
export async function checkLegacyCertificate(certificate: LegacyCertificate): Promise<boolean> {
  const answer = await apiRequest<components['schemas']['LegacyCertificateCheck']>(
    'POST',
    '/api/office/legacy-checks',
    certificate,
  );
  return answer.result === 'GENUINE';
}

/**
 * The text of a failed check.
 *
 * @param error what the request ended with
 * @returns the text
 */
export function checkProblem(error: unknown): string {
  return (
    (error instanceof ApiProblem ? PROBLEMS[error.code] : undefined) ??
    'Die Prüfung hat nicht geklappt. Bitte versuchen Sie es erneut.'
  );
}
