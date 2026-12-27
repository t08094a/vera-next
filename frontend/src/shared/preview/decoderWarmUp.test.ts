/**
 * Tests of the small PDF that prepares the decoder of pdf.js (032 SC-002, research R4). Its effect is
 * checked by the E2E test with the scan.
 */
import { expect, it } from 'vitest';
import { warmUpPdf } from './decoderWarmUp';

/** The PDF as text with one character for each byte. */
const TEXT = [...warmUpPdf()].map((byte) => String.fromCharCode(byte)).join('');

it('enthält 200 einzelne JPEGs auf einer Seite', () => {
  expect(TEXT.startsWith('%PDF-1.7\n')).toBe(true);
  expect(TEXT.match(/\/Subtype \/Image/g)).toHaveLength(200);
  expect(TEXT.match(/\/I\d+ Do/g)).toHaveLength(200);
  expect(TEXT.match(/\/Type \/Page /g)).toHaveLength(1);
});

it('ist fehlerfrei aufgebaut, denn eine Warnung von pdf.js gälte dem Schreiben', () => {
  const start = Number(/startxref\n(\d+)\n%%EOF$/.exec(TEXT)?.[1]);
  const entries = TEXT.slice(start).match(/^\d{10} 00000 n $/gm) ?? [];

  expect(TEXT.slice(start)).toMatch(/^xref\n0 205\n0{10} 65535 f \n/);
  expect(entries).toHaveLength(204);
  entries.forEach((entry, index) => {
    const object = `${String(index + 1)} 0 obj\n`;
    expect(TEXT.slice(Number(entry.slice(0, 10))).startsWith(object)).toBe(true);
  });
});
