/** Tests of the check code in scanned texts (047 FR-004, FR-012; plan T-P8). */
import { describe, expect, it } from 'vitest';
import { findCheckCode } from './checkCode';

/** An invented check code. */
const CODE = '10042.3.8D7B939A1BBE3AAEE08B822D64D4E576';

describe('findCheckCode', () => {
  it.each([
    ['Link', `https://vera.example/pruefung#${CODE}`],
    ['Link mit Port', `https://localhost:8080/pruefung#${CODE}`],
    ['nur der Code', CODE],
    ['Kleinbuchstaben', `https://vera.example/pruefung#${CODE.toLowerCase()}`],
    ['Handscanner mit englischer Belegung', `httpsÖ--vera.example-pruefung§${CODE}`],
    ['Leerzeichen am Rand', ` ${CODE}\r\n`],
  ])('liest den Prüfcode: %s', (_, text) => {
    expect(findCheckCode(text)).toBe(CODE);
  });

  it.each([
    ['leer', ''],
    ['fremde Adresse', 'https://example.org/'],
    ['Signatur zu kurz', CODE.slice(0, -1)],
    ['Signatur zu lang', `${CODE}0`],
    ['etwas dahinter', `${CODE}?x=1`],
    ['führende Null', `0${CODE}`],
    ['Mandatsnummer zu lang', `1234567890.1.${'A'.repeat(32)}`],
    ['Version zu lang', `10042.123456.${'A'.repeat(32)}`],
    [
      'Probedokument',
      'PROBEDOKUMENT. DIESER QR-CODE IST KEIN PRUEFCODE UND BESTAETIGT KEINEN VERSICHERUNGSSCHEIN.',
    ],
  ])('findet keinen Prüfcode: %s', (_, text) => {
    expect(findCheckCode(text)).toBeUndefined();
  });
});
