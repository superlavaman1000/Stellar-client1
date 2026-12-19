// PvP Styles item icons: made from the player's own installed client jar, never shipped. Temp folders and
// made-up jars only (the textures here are blank stand-ins).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const os = require('os');
const path = require('path');
const AdmZip = require('adm-zip');
const icons = require('../src/main/pvp-item-icons');

const tmp = () => fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-pvp-icons-'));

test('every PvP style has an item, and the newest installed version is read first', () => {
  for (const id of ['crystal', 'sword', 'axe', 'mace', 'spear', 'pot', 'nethpot', 'uhc', 'smp', 'cart', 'hypixel', 'general']) {
    assert.ok(icons.SOURCES[id]?.length, id);
    for (const src of icons.SOURCES[id]) assert.ok(icons.entriesOf(src).every((e) => e.startsWith('assets/minecraft/textures/')));
  }
  assert.deepEqual(icons.newestFirst(['1.21.9', '26.3', '1.21.10', '26.2', 'fabric-loader-0.17-26.3']).slice(0, 4), ['fabric-loader-0.17-26.3', '26.3', '26.2', '1.21.10']);
});

test('the client jar is the one with item textures; no jar, no icons, and the cache is used as it is', () => {
  const root = tmp();
  const versions = path.join(root, 'versions');
  assert.equal(icons.findClientJar(versions), null);
  // A Fabric profile folder without textures, and a real-looking client jar.
  fs.mkdirSync(path.join(versions, '26.3'), { recursive: true });
  fs.mkdirSync(path.join(versions, '26.2'), { recursive: true });
  const fake = new AdmZip();
  fake.addFile('assets/minecraft/textures/item/netherite_sword.png', Buffer.from('png'));
  fake.writeZip(path.join(versions, '26.2', '26.2.jar'));
  new AdmZip().writeZip(path.join(versions, '26.3', '26.3.jar'));
  assert.equal(icons.findClientJar(versions), path.join(versions, '26.2', '26.2.jar'));
  // Without Electron's image tools nothing new is made; a cached icon is returned as a data URL.
  const cache = path.join(root, 'cache');
  assert.deepEqual(icons.load({ versionsDir: versions, cacheDir: cache }), {});
  fs.mkdirSync(path.join(cache, 'v1'), { recursive: true });
  fs.writeFileSync(path.join(cache, 'v1', 'uhc.png'), Buffer.from([1, 2, 3]));
  assert.deepEqual(icons.load({ versionsDir: versions, cacheDir: cache }), { uhc: 'data:image/png;base64,AQID' });
});

test('drawing: a potion is 16x16 with the bottle over the tinted liquid, the block is a 32x32 cube', () => {
  const solid = (r, g, b, a) => {
    const buf = Buffer.alloc(16 * 16 * 4);
    for (let i = 0; i < buf.length; i += 4) buf.set([r, g, b, a], i); // channel order doesn't matter for greys
    return buf;
  };
  const potion = icons.drawPotion(solid(0, 0, 0, 0), solid(255, 255, 255, 255), [0xf8, 0x24, 0x23]);
  assert.equal(potion.length, 16 * 16 * 4);
  assert.equal(potion[3], 255);
  const cube = icons.drawCube(solid(200, 200, 200, 255), solid(100, 100, 100, 255), [255, 255, 255]);
  assert.equal(cube.length, 32 * 32 * 4);
  assert.equal(cube[(0 * 32 + 0) * 4 + 3], 0, 'the corners stay clear');
  assert.equal(cube[(8 * 32 + 16) * 4 + 3], 255, 'the top face is drawn');
  assert.equal(cube[(24 * 32 + 8) * 4 + 3], 255, 'the left face is drawn');
});
