/**
 * A small PDF that prepares the decoder of pdf.js for a scan (032 SC-002, research R4).
 *
 * Browsers translate the decoder into fast code only while it runs. Chromium throws that code away once
 * at the second to fourth large picture and needs one to two seconds for it instead of a quarter. After
 * many tiny pictures that does not happen any more, and those take about a tenth of a second.
 */

/** Number of pictures; with 20 the pause still came, with 100 not any more. */
const PICTURES = 200;

/** Side of a picture in pixels. */
const SIDE = 16;

/** Coloured noise as JPEG, made for this purpose. */
const PICTURE =
  '/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA0JCgsKCA0LCgsODg0PEyAVExISEyccHhcgLikxMC4pLSwzOko+MzZGNy' +
  'wtQFdBRkxOUlNSMj5aYVpQYEpRUk//2wBDAQ4ODhMREyYVFSZPNS01T09PT09PT09PT09PT09PT09PT09PT09PT09P' +
  'T09PT09PT09PT09PT09PT09PT09PT0//wAARCAAQABADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAw' +
  'QFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkK' +
  'FhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmq' +
  'KjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEB' +
  'AQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRob' +
  'HBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOE' +
  'hYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+P' +
  'n6/9oADAMBAAIRAxEAPwCGWaW4QRbgFfETxEqY8ekYHv0B7e3WeK6TeYgscjxQgoyJ87qSVJ+YN82SCfXjsCakuZmk' +
  'dCAnlgMysMEquAzDjGAcHpkgnt2piRHgSPyZVjhHmZU7dv8AEzYJHP3QMcNjqORQ4pRt/X3/AIb99UDlzJp76/1+SP' +
  '/Z';

/**
 * Builds the PDF: one page that shows the picture many times. Each time it is an object of its own,
 * since pdf.js decodes the same object only once.
 *
 * @returns the PDF
 */
export function warmUpPdf(): Uint8Array<ArrayBuffer> {
  const picture = atob(PICTURE);
  const names = Array.from({ length: PICTURES }, (_, index) => `/I${String(index)}`);
  const content = names.map((name) => `${name} Do`).join('\n');
  // The first picture is the fifth object.
  const resources = names.map((name, index) => `${name} ${String(index + 5)} 0 R`).join(' ');
  const image =
    `<< /Type /XObject /Subtype /Image /Width ${String(SIDE)} /Height ${String(SIDE)}` +
    ` /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${String(picture.length)} >>` +
    `\nstream\n${picture}\nendstream`;
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    `<< /Type /Page /Parent 2 0 R /MediaBox [0 0 100 100] /Contents 4 0 R /Resources << /XObject << ${resources} >> >> >>`,
    `<< /Length ${String(content.length)} >>\nstream\n${content}\nendstream`,
    ...names.map(() => image),
  ];
  let file = '%PDF-1.7\n';
  let table = '';
  objects.forEach((object, index) => {
    table += `${String(file.length).padStart(10, '0')} 00000 n \n`;
    file += `${String(index + 1)} 0 obj\n${object}\nendobj\n`;
  });
  const size = String(objects.length + 1);
  file +=
    `xref\n0 ${size}\n0000000000 65535 f \n${table}` +
    `trailer << /Size ${size} /Root 1 0 R >>\nstartxref\n${String(file.length)}\n%%EOF`;
  return Uint8Array.from(file, (character) => character.charCodeAt(0));
}
