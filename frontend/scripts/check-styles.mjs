/**
 * Check of the appearance (031 FR-001, FR-013, FR-017, FR-018; research R2, R3, R9; ADR 0030).
 *
 * Builds the application without writing files and fails if
 * - a rule of the built CSS also applies in print, except print rules, variables and known rules,
 * - the built CSS names an address of another server or embeds data (CSP, no foreign requests),
 * - a colour value stands outside the token file, except in print rules,
 * - a source file sets styles on an element, which the CSP "style-src 'self'" would block,
 * - a colour pair of data-model.md „Geprüfte Farbpaare“ has too little contrast.
 */
import { readdir, readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/** Folder of the frontend. */
const ROOT = fileURLToPath(new URL('..', import.meta.url));

/** The only file with colour values on screen. */
const TOKEN_FILE = path.join('src', 'styles', 'app.css');

/** Least contrast of text, and of borders and focus (WCAG 1.4.3, 1.4.11). */
const TEXT = 4.5;
const BORDER = 3;

/** Foreground, backgrounds and least contrast, as in data-model.md „Geprüfte Farbpaare“. */
const PAIRS = [
  ['ink', ['page', 'surface'], TEXT],
  ['muted', ['page', 'surface', 'accent-soft'], TEXT],
  ['accent', ['page', 'surface', 'accent-soft', 'danger-soft'], TEXT],
  ['surface', ['accent-strong'], TEXT],
  ['control', ['page', 'surface', 'accent-soft'], BORDER],
  ['danger', ['surface', 'danger-soft'], TEXT],
  ['success', ['surface', 'success-soft'], TEXT],
  ['ink', ['mark', 'mark-soft'], TEXT],
  ['ink', ['accent-soft', 'danger-soft', 'success-soft'], TEXT],
];

/** Rules that apply on screen and in print on purpose, with exactly these declarations. */
const KNOWN_RULES = new Map([
  // Amounts of the mandate list (028); in print since before the appearance.
  ['.mandate-list .amount', 'text-align:right;white-space:nowrap'],
  // Parts of a page beside a form (031): without a box they look as before, in print too.
  ['.locked-area', 'display:contents'],
]);

/** The colour names of CSS; system colours such as `Canvas` and `currentcolor` are allowed. */
const COLOR_NAMES =
  'aliceblue antiquewhite aqua aquamarine azure beige bisque black blanchedalmond blue blueviolet ' +
  'brown burlywood cadetblue chartreuse chocolate coral cornflowerblue cornsilk crimson cyan ' +
  'darkblue darkcyan darkgoldenrod darkgray darkgreen darkgrey darkkhaki darkmagenta ' +
  'darkolivegreen darkorange darkorchid darkred darksalmon darkseagreen darkslateblue ' +
  'darkslategray darkslategrey darkturquoise darkviolet deeppink deepskyblue dimgray dimgrey ' +
  'dodgerblue firebrick floralwhite forestgreen fuchsia gainsboro ghostwhite gold goldenrod gray ' +
  'green greenyellow grey honeydew hotpink indianred indigo ivory khaki lavender lavenderblush ' +
  'lawngreen lemonchiffon lightblue lightcoral lightcyan lightgoldenrodyellow lightgray ' +
  'lightgreen lightgrey lightpink lightsalmon lightseagreen lightskyblue lightslategray ' +
  'lightslategrey lightsteelblue lightyellow lime limegreen linen magenta maroon ' +
  'mediumaquamarine mediumblue mediumorchid mediumpurple mediumseagreen mediumslateblue ' +
  'mediumspringgreen mediumturquoise mediumvioletred midnightblue mintcream mistyrose moccasin ' +
  'navajowhite navy oldlace olive olivedrab orange orangered orchid palegoldenrod palegreen ' +
  'paleturquoise palevioletred papayawhip peachpuff peru pink plum powderblue purple ' +
  'rebeccapurple red rosybrown royalblue saddlebrown salmon sandybrown seagreen seashell sienna ' +
  'silver skyblue slateblue slategray slategrey snow springgreen steelblue tan teal thistle ' +
  'tomato turquoise violet wheat white whitesmoke yellow yellowgreen';

/** A fixed colour: hexadecimal, a colour function or a name. */
const COLOR = new RegExp(
  '#[0-9a-f]{3,8}\\b|\\b(?:rgba?|hsla?|hwb|lab|lch|oklab|oklch|color)\\(|' +
    `(?<![\\w-])(?:${COLOR_NAMES.replaceAll(' ', '|')})(?![\\w-])`,
  'i',
);

/** An address of another server or embedded data. */
const FOREIGN_ADDRESS = /https?:|data:|\/\//i;

/** Tailwind classes with a free value, such as `bg-[#fff]` or `[color:red]`. */
const FREE_VALUES = /-\[([^\]\s]+)\]|\[([a-z-]+:[^\]\s]+)\]/g;

/** Ways to set styles on an element. */
const ELEMENT_STYLES =
  /\bstyle=["'{]|\.style\b\s*[.=[]|setAttribute\(\s*['"]style['"]|<style\b|createElement\(\s*['"]style['"]/g;

/**
 * Splits a stylesheet into nested blocks. Comments are dropped; braces and semicolons in quotes and
 * parentheses do not count.
 *
 * A block has the `prelude` before its brace (selector or at-rule, empty for the whole file), the
 * `statements` (declarations and at-rules without a block) and the nested `blocks`.
 *
 * @param {string} css the stylesheet
 * @returns {object} the file as a block
 */
function parse(css) {
  const root = { prelude: '', statements: [], blocks: [] };
  const open = [root];
  let text = '';
  /** Ends a declaration or an at-rule without a block. */
  function endStatement() {
    if (text.trim() !== '') {
      open.at(-1).statements.push(text.trim());
    }
    text = '';
  }
  const parts = css.matchAll(
    /\/\*[\s\S]*?\*\/|"(?:\\[\s\S]|[^"\\])*"|'(?:\\[\s\S]|[^'\\])*'|\((?:"(?:\\[\s\S]|[^"\\])*"|'(?:\\[\s\S]|[^'\\])*'|[^()"'{}])*\)|\\[\s\S]|[\s\S]/g,
  );
  for (const [part] of parts) {
    if (part.startsWith('/*')) {
      continue;
    }
    if (part === '{') {
      const block = { prelude: text.trim(), statements: [], blocks: [] };
      open.at(-1).blocks.push(block);
      open.push(block);
      text = '';
    } else if (part === '}') {
      endStatement();
      if (open.length === 1) {
        throw new Error('Unerwartete schließende Klammer im CSS.');
      }
      open.pop();
    } else if (part === ';') {
      endStatement();
    } else {
      text += part;
    }
  }
  endStatement();
  if (open.length > 1) {
    throw new Error(`Block ohne Ende im CSS: ${open.at(-1).prelude}`);
  }
  return root;
}

/**
 * Tells whether a block restricts its content to one medium.
 *
 * @param {object} block the block
 * @param {string} medium `screen` or `print`
 * @returns {boolean} true if every query of the list needs the medium
 */
function onlyFor(block, medium) {
  const query = /^@media\b(.*)$/is.exec(block.prelude)?.[1];
  const needed = new RegExp(`^\\s*(?:only\\s+)?${medium}\\s*(?:and\\b.*)?$`, 'is');
  return query !== undefined && query.split(',').every((part) => needed.test(part));
}

/**
 * Lists the blocks of a stylesheet, without those inside the given media.
 *
 * @param {object} block where to start
 * @param {string[]} media the media to leave out
 * @returns {object[]} the block and all blocks inside
 */
function blocksOutside(block, media) {
  return media.some((medium) => onlyFor(block, medium))
    ? []
    : [block, ...block.blocks.flatMap((inner) => blocksOutside(inner, media))];
}

/**
 * Finds rules that would also apply in print (FR-017).
 *
 * @param {string} css the built stylesheet
 * @returns {string[]} the problems
 */
export function screenProblems(css) {
  return blocksOutside(parse(css), ['screen', 'print'])
    .filter(({ prelude, statements }) => {
      const declarations = statements.filter((statement) => !statement.startsWith('@'));
      const known = KNOWN_RULES.get(prelude);
      return (
        !/^@(?:property|(?:-webkit-)?keyframes)\b/i.test(prelude) &&
        !declarations.every((declaration) => declaration.startsWith('--')) &&
        declarations.map((declaration) => declaration.replace(/\s*:\s*/, ':')).join(';') !== known
      );
    })
    .map(({ prelude }) => `Regel gilt auch im Druck, nicht nur am Bildschirm: ${prelude}`);
}

/**
 * Finds imports, addresses of other servers and embedded data (FR-018).
 *
 * @param {string} css the built stylesheet
 * @returns {string[]} the problems
 */
export function addressProblems(css) {
  return blocksOutside(parse(css), [])
    .flatMap(({ statements }) => statements)
    .filter((statement) => /^@import\b/i.test(statement) || FOREIGN_ADDRESS.test(statement))
    .map((statement) => `Fremde oder eingebettete Adresse: ${statement.slice(0, 120)}`);
}

/**
 * Finds colour values outside the token file (FR-001): in stylesheets except print rules, in other
 * files in class names with a free value.
 *
 * @param {string} file the path, for the message
 * @param {string} source the content
 * @returns {string[]} the problems
 */
export function sourceProblems(file, source) {
  const candidates = file.endsWith('.css')
    ? blocksOutside(parse(source), ['print']).flatMap(({ statements }) =>
        statements.map((statement) => statement.slice(statement.indexOf(':') + 1)),
      )
    : [...source.matchAll(FREE_VALUES)].map((match) => match[1] ?? match[2]);
  return candidates
    .filter((candidate) => COLOR.test(candidate))
    .map((candidate) => `${file}: Farbwert statt Token: ${candidate.trim()}`);
}

/**
 * Finds styles set on elements, which the CSP blocks (FR-018).
 *
 * @param {string} file the path, for the message
 * @param {string} source the content
 * @returns {string[]} the problems
 */
export function styleAttributeProblems(file, source) {
  return [...source.matchAll(ELEMENT_STYLES)].map(
    (match) => `${file}: Gestaltung am Element statt in einer Klasse: ${match[0]}`,
  );
}

/**
 * Reads the colour tokens.
 *
 * @param {string} css the token file
 * @returns {Map<string, string>} value by name, for example `ink` to `#1c2333`
 */
export function tokensOf(css) {
  return new Map(
    [...css.matchAll(/--color-([a-z-]+):\s*(#[0-9a-f]{6})\s*;/gi)].map((match) => [
      match[1],
      match[2],
    ]),
  );
}

/**
 * Relative luminance of a colour (WCAG 2.2).
 *
 * @param {string} color the colour as `#rrggbb`
 * @returns {number} 0 for black to 1 for white
 */
function luminance(color) {
  const [red, green, blue] = [1, 3, 5].map((start) => {
    const share = Number.parseInt(color.slice(start, start + 2), 16) / 255;
    return share <= 0.04045 ? share / 12.92 : ((share + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
}

/**
 * Contrast of two colours (WCAG 2.2).
 *
 * @param {string} first a colour as `#rrggbb`
 * @param {string} second a colour as `#rrggbb`
 * @returns {number} 1 to 21
 */
export function contrast(first, second) {
  const [dark, light] = [luminance(first), luminance(second)].sort((a, b) => a - b);
  return (light + 0.05) / (dark + 0.05);
}

/**
 * Finds colour pairs with too little contrast or without a value (FR-013).
 *
 * @param {Map<string, string>} tokens the colour tokens
 * @returns {string[]} the problems
 */
export function contrastProblems(tokens) {
  return PAIRS.flatMap(([front, backs, least]) =>
    backs.flatMap((back) => {
      const missing = [front, back].filter((name) => !tokens.has(name));
      if (missing.length > 0) {
        return [`Token fehlt für den Kontrast: ${missing.join(', ')}`];
      }
      const found = contrast(tokens.get(front), tokens.get(back));
      return found >= least
        ? []
        : [
            `Kontrast zu schwach: ${front} auf ${back} ${found.toLocaleString('de-DE')}, ` +
              `mindestens ${least.toLocaleString('de-DE')}`,
          ];
    }),
  );
}

/**
 * Builds the application in memory.
 *
 * @returns {Promise<string>} all stylesheets of the build
 */
async function builtCss() {
  const { build } = await import('vite');
  const { output } = await build({ root: ROOT, logLevel: 'error', build: { write: false } });
  return output
    .filter(({ fileName }) => fileName.endsWith('.css'))
    .map(({ source }) => String(source))
    .join('\n');
}

/**
 * Reads the sources of the application, without tests and generated types.
 *
 * @returns {Promise<{ file: string, source: string }[]>} path and content
 */
async function sources() {
  const names = await readdir(path.join(ROOT, 'src'), { recursive: true });
  const files = names
    .filter((name) => /\.(?:css|tsx?)$/.test(name) && !/\.(?:test\.tsx?|d\.ts)$/.test(name))
    .map((name) => path.join('src', name));
  return Promise.all(
    ['index.html', ...files].map(async (file) => ({
      file,
      source: await readFile(path.join(ROOT, file), 'utf8'),
    })),
  );
}

if (import.meta.main) {
  const [css, files] = await Promise.all([builtCss(), sources()]);
  const tokenFile = files.find(({ file }) => file === TOKEN_FILE);
  const problems = [
    ...(css === '' ? ['Der Build enthält kein CSS.'] : []),
    ...screenProblems(css),
    ...addressProblems(css),
    ...files
      .filter(({ file }) => file !== TOKEN_FILE)
      .flatMap(({ file, source }) => sourceProblems(file, source)),
    ...files.flatMap(({ file, source }) => styleAttributeProblems(file, source)),
    ...contrastProblems(tokensOf(tokenFile?.source ?? '')),
  ];
  for (const problem of problems) {
    console.error(problem);
  }
  if (problems.length > 0) {
    process.exit(1);
  }
  console.log(
    `Gestaltung geprüft: ${String(files.length)} Dateien, ${String(css.length)} Zeichen CSS.`,
  );
}
