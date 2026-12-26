import path from 'node:path';
import { fileURLToPath } from 'node:url';

import js from '@eslint/js';
import simpleImportSort from 'eslint-plugin-simple-import-sort';
import globals from 'globals';
import tseslint from 'typescript-eslint';

// The root of this checkout; agent tooltrees inside it (.slim, .claude) carry their own tsconfig copies.
const here = path.dirname(fileURLToPath(import.meta.url));

export default tseslint.config(
  {
    ignores: [
      '**/build/**',
      '**/dist/**',
      '**/.gradle/**',
      '.agents/**',
      '.claude/**',
      '.slim/**',
      'packages/test-addons/.media/**',
    ],
  },
  js.configs.recommended,
  tseslint.configs.recommended,
  {
    languageOptions: {
      globals: globals.node,
      parserOptions: { tsconfigRootDir: here },
    },
    linterOptions: { reportUnusedDisableDirectives: 'error' },
    plugins: { 'simple-import-sort': simpleImportSort },
    rules: {
      '@typescript-eslint/no-unused-vars': [
        'error',
        { argsIgnorePattern: '^_', varsIgnorePattern: '^_' },
      ],
      'no-console': ['error', { allow: ['error'] }],
      'simple-import-sort/exports': 'error',
      'simple-import-sort/imports': 'error',
    },
  },
  {
    files: ['**/*.config.js'],
    languageOptions: { sourceType: 'commonjs' },
  },
  {
    files: ['core/designsystem/src/commonMain/composeResources/files/remote/**'],
    languageOptions: { globals: globals.browser },
  }
);
