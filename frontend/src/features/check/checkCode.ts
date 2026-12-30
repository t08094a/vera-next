/**
 * The check code inside the text of a QR code (047 FR-004, FR-012).
 *
 * The text comes from a camera, a hand scanner or a link and is not trusted: only the check code at
 * its end is taken over, the address before it is neither read nor opened. Hand scanners with an
 * English layout garble the address, but not digits, dots and the letters A to F.
 */

/** Mandate number, version and signature at the end of the text. */
const CODE_AT_END = /(?:^|\D)([1-9]\d{0,8}\.[1-9]\d{0,4}\.[0-9A-F]{32})$/i;

/**
 * Takes the check code out of a scanned text.
 *
 * @param text the content of the QR code
 * @returns the check code, or `undefined` if the text has none
 */
export function findCheckCode(text: string): string | undefined {
  return CODE_AT_END.exec(text.trim())?.[1]?.toUpperCase();
}
