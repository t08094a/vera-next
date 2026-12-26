/**
 * Lint rules for the frontend (constitution IV, V; research R12): type-aware TypeScript rules
 * in strict mode, React hook rules and mandatory documentation comments for every function,
 * class and method, exported or not.
 */
import js from '@eslint/js';
import jsdoc from 'eslint-plugin-jsdoc';
import reactHooks from 'eslint-plugin-react-hooks';
import globals from 'globals';
import tseslint from 'typescript-eslint';

export default tseslint.config(
  {
    ignores: [
      'dist/',
      'coverage/',
      'playwright-report/',
      'test-results/',
      'src/shared/api/schema.d.ts',
    ],
  },
  js.configs.recommended,
  {
    files: ['**/*.{ts,tsx}'],
    extends: [tseslint.configs.strictTypeChecked, tseslint.configs.stylisticTypeChecked],
    languageOptions: {
      parserOptions: {
        projectService: true,
        tsconfigRootDir: import.meta.dirname,
      },
      globals: globals.browser,
    },
  },
  {
    files: ['**/*.{js,mjs}'],
    languageOptions: { globals: globals.node },
  },
  reactHooks.configs.flat.recommended,
  jsdoc.configs['flat/recommended-typescript-error'],
  {
    files: ['**/*.{js,mjs}'],
    extends: [jsdoc.configs['flat/recommended-error']],
  },
  {
    rules: {
      'jsdoc/require-jsdoc': [
        'error',
        {
          publicOnly: false,
          require: {
            FunctionDeclaration: true,
            FunctionExpression: true,
            ArrowFunctionExpression: true,
            ClassDeclaration: true,
            MethodDefinition: true,
          },
          checkConstructors: true,
          contexts: ['TSInterfaceDeclaration', 'TSTypeAliasDeclaration'],
          exemptEmptyFunctions: false,
        },
      ],
      'jsdoc/require-description': 'error',
      'jsdoc/tag-lines': ['error', 'any', { startLines: 1 }],
      'no-console': ['error', { allow: ['warn', 'error'] }],
      // ASVS 15.3.5: strict comparison only.
      eqeqeq: ['error', 'always'],
      // ASVS 1.2.1, 3.2.2: values are rendered as text, never as HTML or code.
      'no-restricted-syntax': [
        'error',
        {
          selector: "JSXAttribute[name.name='dangerouslySetInnerHTML']",
          message: 'Werte nur als Text darstellen (ASVS 1.2.1, 3.2.2).',
        },
        {
          selector: 'AssignmentExpression[left.property.name=/^(innerHTML|outerHTML)$/]',
          message: 'Werte nur als Text darstellen (ASVS 1.2.1, 3.2.2).',
        },
      ],
      'no-eval': 'error',
    },
  },
  {
    // pdf.js processes foreign files; only these two places may know it (032 plan, structure decision).
    files: ['src/**/*.{ts,tsx}'],
    ignores: ['src/shared/preview/previewDocument.ts', 'src/shared/preview/pdf.worker.ts'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            {
              group: ['pdfjs-dist', 'pdfjs-dist/*'],
              message: 'pdf.js nur über shared/preview/previewDocument.ts benutzen (032).',
            },
          ],
        },
      ],
    },
  },
  {
    files: ['scripts/**/*.mjs'],
    rules: { 'no-console': 'off' },
  },
);
