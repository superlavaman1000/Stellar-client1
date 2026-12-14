import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import tokens from '../../../shared/design-tokens.json';

// Keeps the launcher's CSS variables in step with the shared token file.
describe('design tokens', () => {
  const css = readFileSync(new URL('../styles/tokens.css', import.meta.url), 'utf8');
  for (const [name, value] of Object.entries(tokens.color)) {
    const cssName = '--' + name.replace(/[A-Z0-9]/g, (c) => '-' + c.toLowerCase());
    it(`${cssName} matches ${value}`, () => {
      expect(css).toMatch(new RegExp(`${cssName}:\\s*${value};`, 'i'));
    });
  }
});
