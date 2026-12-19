import { copyFileSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { join } from 'node:path';
import assert from 'node:assert/strict';

const require = createRequire(import.meta.url);
const out = process.argv[2];
const { devDependencies } = require('../package.json');
const version = require('@mdi/font/package.json').version;
for (const pkg of ['@mdi/font', '@mdi/svg']) {
  assert.equal(require(pkg + '/package.json').version, version);
  assert.equal(devDependencies[pkg], version, 'Run npm ci at the repository root');
}

const meta = require('@mdi/svg/meta.json');
const scss = readFileSync(require.resolve('@mdi/font/scss/_variables.scss'), 'utf8');
const icons = new Map(Array.from(scss.matchAll(/"([^"]+)": ([A-F0-9]+)/g), m => [m[1], m[2]]));
assert.equal(icons.size, meta.length);
assert(icons.has('help-circle-outline'));
for (const { name, codepoint, aliases } of meta) {
  assert.equal(icons.get(name), codepoint, name);
  // Canonical names always win. For shared aliases use the first entry in meta.json.
  for (const alias of aliases) if (!icons.has(alias)) icons.set(alias, codepoint);
}
mkdirSync(out, { recursive: true });
writeFileSync(join(out, 'index.txt'), Array.from(icons, ([name, hex]) => name + ' ' + hex).join('\n'));
copyFileSync(require.resolve('@mdi/font/fonts/materialdesignicons-webfont.ttf'), join(out, 'mdi.ttf'));
copyFileSync(require.resolve('@mdi/font/LICENSE'), join(out, 'Pictogrammers.txt'));
console.log('MDI', version, meta.length, 'icons,', icons.size - meta.length, 'additional aliases');
