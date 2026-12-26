/**
 * Vite plugin for the preview (032 FR-022, research R3): delivers the fonts and image decoders of
 * pdf.js from VERA itself, below a folder with the version, so the files may be cached for ever.
 *
 * Only the listed files are delivered. WebAssembly would need a looser content security policy, and
 * scripts in a PDF never run (FR-020).
 */
import { readFile, readdir } from 'node:fs/promises';
import path from 'node:path';

/** The installed package. */
const PACKAGE = path.resolve(import.meta.dirname, '../node_modules/pdfjs-dist');

/** Fonts for PDFs without embedded ones. */
const FONTS = 'standard_fonts';

/** A font that must exist; without it the insurance certificate would look different (021 R2). */
const REQUIRED_FONT = 'LiberationSans-Regular.ttf';

/** Decoders as JavaScript with their licences, and the licence of pdf.js itself. */
const OTHER_FILES = [
  'wasm/openjpeg_nowasm_fallback.js',
  'wasm/jbig2_nowasm_fallback.js',
  'wasm/LICENSE_OPENJPEG',
  'wasm/LICENSE_JBIG2',
  'wasm/LICENSE_PDFJS_OPENJPEG',
  'wasm/LICENSE_PDFJS_JBIG2',
  'LICENSE',
];

/** Content types in the development server; the backend sets its own. */
const TYPES = new Map([
  ['.js', 'text/javascript'],
  ['.ttf', 'font/ttf'],
  ['.pfb', 'application/octet-stream'],
  ['', 'text/plain; charset=utf-8'],
]);

/**
 * Reads the files to deliver.
 *
 * @param {string} folder the package `pdfjs-dist`
 * @returns {Promise<Map<string, Buffer>>} the content of each file by its path at the server
 * @throws {Error} if a file is missing, for example after an update of the package
 */
export async function readAssets(folder) {
  const { version } = JSON.parse(await readFile(path.join(folder, 'package.json'), 'utf8'));
  const fonts = await readdir(path.join(folder, FONTS));
  const missing = fonts.includes(REQUIRED_FONT) ? [] : [REQUIRED_FONT];
  const assets = new Map();
  for (const file of [...fonts.sort().map((name) => `${FONTS}/${name}`), ...OTHER_FILES]) {
    const content = await readFile(path.join(folder, file)).catch(() => undefined);
    if (content === undefined) {
      missing.push(file);
    } else {
      assets.set(`assets/pdfjs-${version}/${path.basename(file)}`, content);
    }
  }
  if (missing.length > 0) {
    throw new Error(`In pdfjs-dist ${version} fehlen Dateien der Vorschau: ${missing.join(', ')}`);
  }
  return assets;
}

/**
 * Creates the plugin.
 *
 * @returns {import('vite').Plugin} the plugin for build and development server
 */
export function pdfjsAssets() {
  return {
    name: 'vera-pdfjs-assets',

    /**
     * Serves the files during development at the same addresses as in production.
     *
     * @param {import('vite').ViteDevServer} server the development server
     */
    async configureServer(server) {
      const assets = await readAssets(PACKAGE);
      server.middlewares.use((request, response, next) => {
        const name = (request.url ?? '').split('?')[0].slice(1);
        const content = assets.get(name);
        if (content === undefined) {
          next();
          return;
        }
        response.setHeader('Content-Type', TYPES.get(path.extname(name)));
        response.end(content);
      });
    },

    /** Adds the files to the build. */
    async generateBundle() {
      for (const [fileName, source] of await readAssets(PACKAGE)) {
        this.emitFile({ type: 'asset', fileName, source });
      }
    },
  };
}
