// The extras the Stellar profile gets on its own (Nuit, Gamma Utils): added where Modrinth has a build, never
// added back once the player removed or turned one off, and moved along when the profile switches versions.
// Modrinth is never asked: installMod is a stand-in that "downloads" made-up jars into a temp folder.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox, writeModJar, stellarJar } = require('./helpers');

/** Which projects have a Fabric build for which Minecraft versions, in this made-up Modrinth. */
const BUILDS = {
  '51shyZVL': ['26.3', '26.4'], // More Culling
  'fabric-api': ['26.3', '26.4', '1.21.9'],
  YBz7DOs8: ['26.3', '26.4'], // Nuit: none for 1.21.9 / 1.21.10
  wdLuzzEP: ['26.3', '26.4', '1.21.9'], // Gamma Utils
  '9s6osm5g': ['26.3', '26.4', '1.21.9'], // Cloth Config, which Gamma Utils needs
};
const SLUGS = { '51shyZVL': 'moreculling', YBz7DOs8: 'nuit', wdLuzzEP: 'gamma-utils', '9s6osm5g': 'cloth-config', 'fabric-api': 'fabric-api' };
const NEEDS = { wdLuzzEP: ['9s6osm5g'] };

function setup(mcVersion = '26.3') {
  const box = sandbox();
  const instances = box.load('instances');
  const modrinth = box.load('modrinth');
  const stellar = box.load('stellar');
  let inst = instances.create({ name: 'Stellar Client', mcVersion, loader: 'fabric' });
  inst = instances.update(inst.id, { stellar: true, loaderVersion: '0.20.1' });
  const modsDir = path.join(instances.dir(inst.id), 'mods');
  const calls = [];
  // The performance mods have no build here; only what BUILDS lists can be "downloaded".
  modrinth.installMod = async (instanceId, ref) => {
    calls.push(ref);
    const id = Object.keys(SLUGS).find((k) => k === ref || SLUGS[k] === ref);
    const now = instances.get(instanceId);
    if (!id || !BUILDS[id].includes(now.mcVersion)) throw new Error(`no version for Fabric ${now.mcVersion}`);
    const mods = { ...(now.mods || {}) };
    const added = [];
    for (const pid of [id, ...(NEEDS[id] || [])]) {
      if (mods[pid] && pid !== id) continue;
      const filename = `${SLUGS[pid]}-${now.mcVersion}.jar`;
      writeModJar(path.join(modsDir, filename), { schemaVersion: 1, id: SLUGS[pid].replace(/-/g, '_'), version: '1.0.0', depends: { minecraft: now.mcVersion } });
      mods[pid] = { projectId: pid, slug: SLUGS[pid], filename, title: SLUGS[pid] };
      added.push(mods[pid]);
    }
    instances.update(instanceId, { mods });
    return added;
  };
  // the Stellar jar is already there, and GitHub is "offline"
  stellarJar(path.join(modsDir, 'stellar-client.jar'), { minecraft: `~${mcVersion}` });
  const before = global.fetch;
  global.fetch = async () => {
    throw new TypeError('fetch failed');
  };
  const done = () => {
    global.fetch = before;
    box.cleanup();
  };
  return { box, instances, modrinth, stellar, id: inst.id, modsDir, calls, done };
}

const slugs = (t) => Object.values(t.instances.get(t.id).mods || {}).map((m) => m.slug).sort();

test('the extras are Nuit, Gamma Utils and More Culling, by their Modrinth project ids', () => {
  const box = sandbox();
  const { EXTRAS } = box.load('stellar');
  assert.deepEqual(EXTRAS.map((e) => e.slug), ['nuit', 'gamma-utils', 'moreculling']);
  assert.deepEqual(EXTRAS.map((e) => e.projectId), ['YBz7DOs8', 'wdLuzzEP', '51shyZVL']);
  for (const e of EXTRAS) assert.ok(e.name && e.license && e.why);
  box.cleanup();
});

test('before a launch: the extras are added with what they need, and only once', async () => {
  const t = setup('26.3');
  try {
    await t.stellar.prepare(t.id, () => {});
    assert.deepEqual(slugs(t), ['cloth-config', 'fabric-api', 'gamma-utils', 'nuit']);
    assert.deepEqual(t.instances.get(t.id).autoExtras.sort(), ['cloth-config', 'gamma-utils', 'nuit']);
    assert.ok(fs.existsSync(path.join(t.modsDir, 'nuit-26.3.jar')));
    t.calls.length = 0;
    await t.stellar.prepare(t.id, () => {});
    assert.ok(!t.calls.includes('YBz7DOs8') && !t.calls.includes('wdLuzzEP'), 'not downloaded again');
  } finally {
    t.done();
  }
});

test('a version with no build of an extra: skipped, the rest still added', async () => {
  const t = setup('1.21.9');
  try {
    await t.stellar.prepare(t.id, () => {});
    assert.deepEqual(slugs(t), ['cloth-config', 'fabric-api', 'gamma-utils']);
    assert.ok(!t.instances.get(t.id).autoExtras.includes('nuit'), 'Nuit is tried again later');
    t.calls.length = 0;
    await t.stellar.prepare(t.id, () => {});
    assert.deepEqual(t.calls, [], 'the next launch asks for nothing');
    const { noBuild } = t.instances.get(t.id);
    t.instances.set(t.id, { noBuild: Object.fromEntries(Object.keys(noBuild).map((k) => [k, Date.now() - 13 * 3600 * 1000])) });
    await t.stellar.prepare(t.id, () => {});
    assert.ok(t.calls.includes('YBz7DOs8'), 'asked again half a day later');
  } finally {
    t.done();
  }
});

test('an extra the player removed or turned off is never added back', async () => {
  const t = setup('26.3');
  try {
    await t.stellar.prepare(t.id, () => {});
    t.modrinth.removeMod(t.id, 'YBz7DOs8');
    t.modrinth.setModEnabled(t.id, 'gamma-utils-26.3.jar', false);
    t.calls.length = 0;
    await t.stellar.prepare(t.id, () => {});
    assert.ok(!t.calls.includes('YBz7DOs8'), 'removed Nuit stays out');
    assert.ok(!fs.existsSync(path.join(t.modsDir, 'nuit-26.3.jar')));
    assert.ok(fs.existsSync(path.join(t.modsDir, 'gamma-utils-26.3.jar.disabled')), 'Gamma Utils stays off');
  } finally {
    t.done();
  }
});

test('a version switch: the extras go and come back for the new version; one turned off stays off', async () => {
  const t = setup('26.3');
  try {
    await t.stellar.prepare(t.id, () => {});
    t.modrinth.setModEnabled(t.id, 'nuit-26.3.jar', false);
    const { moveToVersion } = t.stellar._internal;
    await moveToVersion(t.id, '26.4', () => {}, async () => '0.21.0');
    const moved = t.instances.get(t.id);
    assert.equal(moved.mcVersion, '26.4');
    assert.deepEqual(Object.values(moved.mods || {}).map((m) => m.slug), [], 'old builds are out');
    assert.ok(!fs.readdirSync(t.modsDir).some((f) => f.includes('26.3') && !f.startsWith('stellar')), 'no 26.3 jars left');
    assert.deepEqual(moved.autoExtras, ['nuit'], 'Nuit was off, so it stays out');
    const { installExtras } = t.stellar._internal;
    await installExtras(t.id, () => {});
    assert.deepEqual(slugs(t), ['cloth-config', 'gamma-utils']);
    assert.ok(fs.existsSync(path.join(t.modsDir, 'gamma-utils-26.4.jar')));
  } finally {
    t.done();
  }
});

test('Nuit or Gamma Utils the player installed themselves is left alone on a switch', async () => {
  const t = setup('26.3');
  try {
    await t.modrinth.installMod(t.id, 'YBz7DOs8');
    await t.stellar._internal.installExtras(t.id, () => {});
    assert.ok(!(t.instances.get(t.id).autoExtras || []).includes('nuit'), 'not counted as the launcher\'s');
    await t.stellar._internal.moveToVersion(t.id, '26.4', () => {}, async () => '0.21.0');
    assert.ok(slugs(t).includes('nuit'), 'the player\'s Nuit is updated by the usual "other mods" step, not removed');
  } finally {
    t.done();
  }
});

test('More Culling: added when its newest build is a release, never a beta, and stays out once removed', async () => {
  const t = setup('26.4');
  let type = 'beta';
  t.modrinth.compatibleVersions = async () => [{ id: 'v', version_type: type }];
  try {
    await t.stellar.prepare(t.id, () => {});
    assert.ok(!slugs(t).includes('moreculling'), 'a beta is left alone');
    type = 'release';
    t.instances.set(t.id, { noBuild: {} });
    await t.stellar.prepare(t.id, () => {});
    assert.ok(slugs(t).includes('moreculling'));
    t.modrinth.removeMod(t.id, '51shyZVL');
    await t.stellar.prepare(t.id, () => {});
    assert.ok(!slugs(t).includes('moreculling'), 'removed by the player');
  } finally {
    t.done();
  }
});
