/**
 * Test files for the preview (032 research R4, R5; plan T-V11), written object by object, so that they
 * also contain what no ordinary program writes. All content is invented.
 *
 * Every new version of pdf.js must show the healthy files without a notice and mark the defective ones
 * (FR-028, FR-030).
 */
import type { Page } from '@playwright/test';
import { FAX, IMAGE_HEIGHT, IMAGE_WIDTH, JPEG, JPEG_2000 } from './previewImages';

/** Width and height of A4 in points. */
const A4 = [595, 842] as const;

/** Number of the catalog, the pages and the font; the objects of the pages follow. */
const CATALOG = 1;
const PAGES = 2;
const FONT = 3;
const FIRST_FREE = 4;

/** Objects of each page: page, content and image or second font. */
const OBJECTS_PER_PAGE = 3;

/** An image as an object of a PDF. */
interface PdfImage {
  /** Name of the filter and further entries. */
  readonly entries: string;
  /** The encoded image. */
  readonly data: Buffer;
  /** Width in pixels, if not that of the small images. */
  readonly width?: number;
  /** Height in pixels, if not that of the small images. */
  readonly height?: number;
}

/** A page to write. */
interface PdfPage {
  /** Width and height in points; without it A4 upright. */
  readonly size?: readonly [number, number];
  /** Drawing instructions; without them the image and one line of text. */
  readonly content?: string;
  /** The image; `null` names one that does not exist. */
  readonly image?: PdfImage | null;
  /** A second font as an object, for text in `content` after `/G`; it takes the place of the image. */
  readonly font?: string;
  /** Further entries of the page. */
  readonly entries?: string;
}

/** The small JPEG as an object. */
const JPEG_IMAGE: PdfImage = { entries: '/Filter /DCTDecode /ColorSpace /DeviceGray', data: JPEG };

/** The small JPEG 2000 as an object. */
const JPEG_2000_IMAGE: PdfImage = {
  entries: '/Filter /JPXDecode /ColorSpace /DeviceGray',
  data: JPEG_2000,
};

/**
 * Writes a stream.
 *
 * @param entries entries of its dictionary
 * @param data its content
 * @returns the bytes
 */
function stream(entries: string, data: Buffer): Buffer {
  return Buffer.concat([
    Buffer.from(`<< ${entries} /Length ${String(data.length)} >>\nstream\n`, 'latin1'),
    data,
    Buffer.from('\nendstream', 'latin1'),
  ]);
}

/**
 * Writes the objects of a page.
 *
 * @param page the page
 * @param first number of its first object
 * @param shared number of its image or second font, which may belong to an earlier page
 * @returns page, content and image
 */
function objectsOf(page: PdfPage, first: number, shared: number): Buffer[] {
  const [width, height] = page.size ?? A4;
  const content =
    page.content ??
    `q ${String(width)} 0 0 ${String(height)} 0 0 cm /I Do Q ` +
      'BT /F 20 Tf 50 60 Td (Text unter dem Bild) Tj ET';
  const { image } = page;
  return [
    Buffer.from(
      `<< /Type /Page /Parent ${String(PAGES)} 0 R /MediaBox [0 0 ${String(width)} ${String(height)}]` +
        ` /Contents ${String(first + 1)} 0 R /Resources << /Font << /F ${String(FONT)} 0 R /G ${String(shared)} 0 R >>` +
        ` /XObject << /I ${String(shared)} 0 R >> >> ${page.entries ?? ''} >>`,
      'latin1',
    ),
    stream('', Buffer.from(content, 'latin1')),
    image === undefined || image === null
      ? Buffer.from(page.font ?? 'null')
      : stream(
          `/Type /XObject /Subtype /Image /Width ${String(image.width ?? IMAGE_WIDTH)}` +
            ` /Height ${String(image.height ?? IMAGE_HEIGHT)}` +
            (image.entries.includes('/BitsPerComponent') ? '' : ' /BitsPerComponent 8') +
            ` ${image.entries}`,
          image.data,
        ),
  ];
}

/**
 * Writes a PDF. Pages with the same image or font share it in the file.
 *
 * @param pages its pages
 * @param catalog further entries of the catalog
 * @returns the bytes
 */
function pdf(pages: readonly PdfPage[], catalog = ''): Buffer {
  const numbers = pages.map((_, index) => FIRST_FREE + index * OBJECTS_PER_PAGE);
  const kids = numbers.map((number) => `${String(number)} 0 R`).join(' ');
  const objects = [
    Buffer.from(`<< /Type /Catalog /Pages ${String(PAGES)} 0 R ${catalog} >>`),
    Buffer.from(`<< /Type /Pages /Kids [${kids}] /Count ${String(pages.length)} >>`),
    // The font is not embedded, as in the insurance certificate (021 R2).
    Buffer.from(
      '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>',
    ),
    ...pages.flatMap((page, index) => {
      const first = numbers[index] ?? FIRST_FREE;
      const owner = pages.findIndex(
        ({ image, font }) => image === page.image && font === page.font,
      );
      return objectsOf(page, first, FIRST_FREE + owner * OBJECTS_PER_PAGE + 2);
    }),
  ];
  const parts = [Buffer.from('%PDF-1.7\n')];
  let length = parts[0]?.length ?? 0;
  const offsets = objects.map((object, index) => {
    const offset = length;
    const part = Buffer.concat([
      Buffer.from(`${String(index + CATALOG)} 0 obj\n`),
      object,
      Buffer.from('\nendobj\n'),
    ]);
    parts.push(part);
    length += part.length;
    return `${String(offset).padStart(10, '0')} 00000 n \n`;
  });
  const size = String(objects.length + 1);
  const end =
    `xref\n0 ${size}\n0000000000 65535 f \n${offsets.join('')}` +
    `trailer\n<< /Size ${size} /Root ${String(CATALOG)} 0 R >>\nstartxref\n${String(length)}\n%%EOF\n`;
  return Buffer.concat([...parts, Buffer.from(end)]);
}

/**
 * Bytes without a meaning, but the same in every run.
 *
 * @param length their number
 * @returns the bytes
 */
function noise(length: number): Buffer {
  let state = 1;
  return Buffer.from(
    Array.from({ length }, () => {
      state = (state * 48_271) % 2_147_483_647;
      return state & 0xff;
    }),
  );
}

/**
 * A document with text only, like an insurance certificate.
 *
 * @param pageCount number of pages
 * @returns the PDF
 */
export function textPdf(pageCount: number): Buffer {
  return pdf(
    Array.from({ length: pageCount }, (_, page) => {
      const lines = Array.from(
        { length: 55 },
        (__, line) =>
          `(Seite ${String(page + 1)}, Position ${String(line + 1)}: Schlepper Muster) Tj T*`,
      );
      return { content: `BT /F 9 Tf 13 TL 50 780 Td ${lines.join('\n')} ET` };
    }),
  );
}

/**
 * A page that covers itself with a link and holds a form field, and a document that wants to run a
 * script when it is opened (FR-020).
 *
 * @returns the PDF
 */
function activePdf(): Buffer {
  const link =
    '<< /Type /Annot /Subtype /Link /Rect [0 0 595 842] /A << /S /URI /URI (https://fremd.example/x) >> >>';
  const input =
    '<< /Type /Annot /Subtype /Widget /FT /Tx /T (Feld) /V (Wert) /Rect [50 400 300 430] >>';
  return pdf(
    [{ image: JPEG_IMAGE, entries: `/Annots [${link} ${input}]` }],
    '/OpenAction << /S /JavaScript /JS (app.alert\\("Skript"\\)) >>',
  );
}

/** Files that must be shown completely, without a notice; {@link scanPdf} is the sixth one. */
export const HEALTHY_PDFS: Readonly<Record<string, Buffer>> = {
  Text: textPdf(2),
  JPEG: pdf([{ image: JPEG_IMAGE }]),
  'JPEG 2000': pdf([{ image: JPEG_2000_IMAGE }]),
  Fax: pdf([
    {
      image: {
        entries:
          '/Filter /CCITTFaxDecode /ColorSpace /DeviceGray /BitsPerComponent 1' +
          ` /DecodeParms << /K -1 /BlackIs1 true /Columns ${String(IMAGE_WIDTH)} /Rows ${String(IMAGE_HEIGHT)} >>`,
        data: FAX,
      },
    },
  ]),
  'Links, Formular und Skript': activePdf(),
};

/** Files with something missing, which must never look complete (FR-030). */
export const DEFECTIVE_PDFS: Readonly<Record<string, Buffer>> = {
  'kein gültiges JPEG': pdf([
    { image: { ...JPEG_IMAGE, data: Buffer.concat([JPEG.subarray(0, 2), noise(5000)]) } },
  ]),
  'kein gültiges JPEG 2000': pdf([
    {
      image: {
        ...JPEG_2000_IMAGE,
        data: Buffer.concat([JPEG_2000.subarray(0, 60), noise(3000)]),
      },
    },
  ]),
  'abgeschnittenes JPEG': pdf([
    { image: { ...JPEG_IMAGE, data: JPEG.subarray(0, Math.floor(JPEG.length / 2)) } },
  ]),
  'Bild über 40 Megapixel': pdf([{ image: { ...JPEG_IMAGE, width: 30_000, height: 30_000 } }]),
  'fehlendes Bild': pdf([{ image: null }]),
};

/**
 * The second and the third page share a defective image; every page must be judged by itself.
 *
 * @returns the PDF
 */
export function partlyDefectivePdf(): Buffer {
  const defective = { ...JPEG_IMAGE, data: JPEG.subarray(0, Math.floor(JPEG.length / 2)) };
  return pdf([
    { image: JPEG_IMAGE },
    { image: defective },
    { image: defective },
    { image: JPEG_IMAGE },
  ]);
}

/**
 * Both pages use the same Chinese font, which is not embedded and which VERA does not deliver either
 * (research R3), so both miss their text. pdf.js alone would warn on the first page only.
 *
 * @returns the PDF
 */
export function missingFontPdf(): Buffer {
  const font =
    '<< /Type /Font /Subtype /Type0 /BaseFont /STSong-Light /Encoding /UniGB-UCS2-H /DescendantFonts [' +
    '<< /Type /Font /Subtype /CIDFontType0 /BaseFont /STSong-Light /CIDSystemInfo' +
    ' << /Registry (Adobe) /Ordering (GB1) /Supplement 2 >> >>] >>';
  const page = { font, content: 'BT /G 20 Tf 50 700 Td <4E2D6587> Tj ET' };
  return pdf([page, page]);
}

/**
 * Upright, across, and a small receipt in one document.
 *
 * @returns the PDF
 */
export function mixedPdf(): Buffer {
  return pdf([
    { image: JPEG_IMAGE },
    { image: JPEG_IMAGE, size: [842, 595] },
    { image: JPEG_IMAGE, size: [226, 400] },
  ]);
}

/**
 * A page with sides of 70 m (FR-023).
 *
 * @returns the PDF
 */
export function hugePagePdf(): Buffer {
  return pdf([{ image: JPEG_IMAGE, size: [200_000, 200_000] }]);
}

/**
 * A page of 400,000 curves, which takes long to draw (FR-023).
 *
 * @returns the PDF
 */
export function curvesPdf(): Buffer {
  const places = noise(8192);
  /**
   * Picks a coordinate.
   *
   * @param index its position
   * @returns the coordinate
   */
  const at = (index: number): number => (places[index % places.length] ?? 0) * 3;
  const curves = Array.from({ length: 400_000 }, (_, curve) => {
    const values = Array.from({ length: 8 }, (__, index) => at(curve * 7 + index));
    return `${values.slice(0, 2).join(' ')} m ${values.slice(2).join(' ')} c S`;
  });
  return pdf([{ content: `0.1 w\n${curves.join('\n')}` }]);
}

/**
 * A scan with pages of 300 dpi; 20 pages have just under 10 MB. The browser makes the image, since Node
 * cannot.
 *
 * @param page any page of the browser
 * @param pageCount number of pages
 * @returns the PDF
 */
export async function scanPdf(page: Page, pageCount = 20): Promise<Buffer> {
  const [width, height] = [2480, 3508];
  const encoded = await page.evaluate(
    ([imageWidth, imageHeight]) => {
      const canvas = document.createElement('canvas');
      canvas.width = imageWidth;
      canvas.height = imageHeight;
      const context = canvas.getContext('2d');
      if (context === null) {
        throw new Error('Der Browser zeichnet nicht.');
      }
      const image = context.createImageData(imageWidth, imageHeight);
      let state = 1;
      for (let index = 0; index < image.data.length; index += 4) {
        state = (state * 48_271) % 2_147_483_647;
        image.data.fill(225 + (state % 12), index, index + 3);
        image.data[index + 3] = 255;
      }
      context.putImageData(image, 0, 0);
      context.font = '40px sans-serif';
      for (let line = 1; line <= 60; line += 1) {
        context.fillText(`Musterdorf, Zeile ${String(line)} des Schreibens`, 200, 150 + line * 52);
      }
      return canvas.toDataURL('image/jpeg', 0.53).split(',')[1] ?? '';
    },
    [width, height] as const,
  );
  const image: PdfImage = {
    entries: '/Filter /DCTDecode /ColorSpace /DeviceRGB',
    data: Buffer.from(encoded, 'base64'),
    width,
    height,
  };
  // A copy for each page, so that every page has its own image as in a real scan.
  return pdf(Array.from({ length: pageCount }, () => ({ image: { ...image } })));
}

/**
 * A photo as VERA stores it.
 *
 * @returns the JPEG
 */
export function photo(): Buffer {
  return JPEG;
}
