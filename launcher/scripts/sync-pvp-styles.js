#!/usr/bin/env node
'use strict';
// Copies the mod's PvP Styles catalogue (src/main/resources/assets/stellar/pvp/styles.json) into the
// launcher as src/main/pvp-styles.json, the copy Browse > PvP Styles uses when GitHub can't be reached,
// and writes src/main/stellar-modules.json (Stellar module id -> name, read from the mod's sources) so the
// launcher can name the in-game modules a style turns on.
// Runs before "npm run dist" and "npm run release"; run it by hand after editing styles.json:
//   node scripts/sync-pvp-styles.js          (from launcher/)
//   node scripts/sync-pvp-styles.js --check  (fails if the launcher's copies are out of date)
const fs = require('fs');
const path = require('path');

const launcher = path.join(__dirname, '..');
const repo = path.join(launcher, '..');
const source = path.join(repo, 'src/main/resources/assets/stellar/pvp/styles.json');
const stylesOut = path.join(launcher, 'src/main/pvp-styles.json');
const modulesOut = path.join(launcher, 'src/main/stellar-modules.json');

const lf = (text) => text.replace(/\r\n/g, '\n');

const styles = lf(fs.readFileSync(source, 'utf8'));
const data = JSON.parse(styles);
if (!Number.isInteger(data.revision) || !Array.isArray(data.styles) || !data.styles.length) {
  throw new Error('styles.json needs a whole-number "revision" and a non-empty "styles" list');
}

// Module names: every module is constructed as super("id", "Name", ...) or new Something("id", "Name", ...).
const names = {};
const javaRoot = path.join(repo, 'src/main/java');
const walk = (dir) => {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full);
    else if (entry.name.endsWith('.java')) {
      const src = fs.readFileSync(full, 'utf8');
      for (const m of src.matchAll(/(?:\bsuper|\bnew\s+\w+)\(\s*"([a-z0-9_]+)",\s*"((?:[^"\\]|\\.)+)"/g)) {
        if (!(m[1] in names)) names[m[1]] = m[2].replace(/\\"/g, '"');
      }
    }
  }
};
walk(javaRoot);
const wanted = new Set();
for (const s of data.styles) {
  for (const x of s.stellar || []) wanted.add(x.id);
  for (const b of s.builtin || []) for (const id of b.modules || []) wanted.add(id);
}
const modules = {};
const missing = [];
for (const id of [...wanted].sort()) {
  if (names[id]) modules[id] = names[id];
  else missing.push(id);
}
const modulesJson = JSON.stringify({ generated: 'launcher/scripts/sync-pvp-styles.js from the mod sources', modules }, null, 2) + '\n';

if (process.argv.includes('--check')) {
  const same = (file, text) => fs.existsSync(file) && lf(fs.readFileSync(file, 'utf8')) === text;
  if (!same(stylesOut, styles) || !same(modulesOut, modulesJson)) {
    console.error('The launcher\'s PvP Styles copy is out of date: run node scripts/sync-pvp-styles.js in launcher/');
    process.exit(1);
  }
  console.log('PvP Styles copy is up to date');
  process.exit(0);
}

fs.writeFileSync(stylesOut, styles);
fs.writeFileSync(modulesOut, modulesJson);
console.log(`Wrote src/main/pvp-styles.json (revision ${data.revision}, ${data.styles.length} styles) and src/main/stellar-modules.json (${Object.keys(modules).length} module names)`);
if (missing.length) console.warn(`No name found for: ${missing.join(', ')} (the launcher shows these by id)`);
