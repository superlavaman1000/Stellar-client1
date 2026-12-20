// The Optimizations tab (main/optimizations.js): which performance mods are offered for an instance's Minecraft
// version, what turning one on or off does, and that the Stellar profile remembers a mod switched off.
// Modrinth is replaced by stand-ins; nothing goes online.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox, writeModJar } = require('./helpers');

const build = (id) => ({ id, version_number: `${id}-1.0`, files: [] });

/**
 * A sandbox with one Fabric instance and stand-ins for Modrinth. builds: slug -> true when Modrinth has a build
 * for the instance's version (default: every catalog mod). offline: every lookup fails.
 */
function setup({ mcVersion = '26.3', stellar = false, builds = null, offline = false } = {}) {
  const box = sandbox();
  const instances = box.load('instances');
  const opt = box.load('optimizations');
  const modrinth = box.load('modrinth');
  opt._resetCache();
  let inst = instances.create({ name: stellar ? 'Stellar Client' : 'My Pack', mcVersion, loader: 'fabric' });
  if (stellar) inst = instances.update(inst.id, { stellar: true });
  const modsDir = path.join(instances.dir(inst.id), 'mods');
  const slugOf = (projectId) => opt.CATALOG.find((m) => m.projectId === projectId || m.slug === projectId)?.slug || projectId;
  const calls = { install: [], lookups: [] };
  const deps = {
    compatibleVersions: async (projectId, mc, loader) => {
      calls.lookups.push([slugOf(projectId), mc, loader]);
      if (offline) throw new Error('getaddrinfo ENOTFOUND api.modrinth.com');
      const slug = slugOf(projectId);
      return !builds || builds[slug] ? [build(`${slug}-${mc}`)] : [];
    },
    fetchProjects: async (ids) => {
      if (offline) throw new Error('getaddrinfo ENOTFOUND api.modrinth.com');
      return ids.map((id) => ({ id, icon_url: `https://cdn.modrinth.com/data/${id}/icon.png` }));
    },
    // What modrinth.installMod does, without the network: the jar lands in mods/ and instance.json tracks it.
    installMod: async (id, projectId) => {
      const entry = opt.CATALOG.find((m) => m.projectId === projectId);
      calls.install.push(entry.slug);
      const filename = `${entry.slug}-1.0.jar`;
      writeModJar(path.join(modsDir, filename), { schemaVersion: 1, id: entry.modIds[0], version: '1.0' });
      const mods = { ...(instances.get(id).mods || {}) };
      mods[projectId] = { projectId, slug: entry.slug, filename, title: entry.name, versionNumber: '1.0' };
      instances.update(id, { mods });
      return [mods[projectId]];
    },
  };
  return { box, instances, opt, modrinth, id: inst.id, modsDir, deps, calls };
}

const row = (info, slug) => info.mods.find((m) => m.slug === slug);

test('the catalog: the Stellar profile\'s core mods are exactly the ones stellar.js installs on every launch', () => {
  const box = sandbox();
  try {
    const opt = box.load('optimizations');
    const stellar = box.load('stellar');
    assert.deepEqual(opt.CATALOG.filter((m) => m.core).map((m) => m.slug).sort(), [...stellar.PERFORMANCE].sort());
    // Every entry has what the tab shows.
    for (const m of opt.CATALOG) {
      assert.ok(m.slug && m.projectId && m.name && m.what && m.modIds.length, m.slug);
      if (m.needs) assert.ok(opt.CATALOG.some((o) => o.slug === m.needs), `${m.slug} needs a catalog mod`);
    }
    // Mods that break Stellar are never offered.
    const offered = new Set(opt.CATALOG.map((m) => m.name.toLowerCase()));
    for (const n of opt.NOT_OFFERED) {
      assert.ok(n.why.length > 20, n.name);
      assert.ok(!offered.has(n.name.toLowerCase()), `${n.name} is both offered and not offered`);
    }
    for (const name of ['BadOptimizations', 'ModernFix', 'C2ME', 'Krypton']) assert.ok(opt.NOT_OFFERED.some((n) => n.name === name), name);
  } finally {
    box.cleanup();
  }
});

test('info: looks up each mod for the instance\'s own Minecraft version and Fabric, and greys out ones without a build', async () => {
  const t = setup({ mcVersion: '1.21.5', builds: { sodium: true, lithium: true, 'ferrite-core': true, immediatelyfast: true, entityculling: true } });
  try {
    const info = await t.opt.info(t.id, t.deps);
    assert.equal(info.mcVersion, '1.21.5');
    assert.equal(info.offline, false);
    assert.ok(t.calls.lookups.length >= t.opt.CATALOG.length);
    for (const [, mc, loader] of t.calls.lookups) {
      assert.equal(mc, '1.21.5');
      assert.equal(loader, 'fabric');
    }
    assert.equal(row(info, 'sodium').available, true);
    assert.equal(row(info, 'sodium').reason, '');
    assert.equal(row(info, 'scalablelux').available, false);
    assert.match(row(info, 'scalablelux').reason, /No Fabric build for Minecraft 1\.21\.5/);
    assert.match(row(info, 'sodium').icon, /^https:\/\/cdn\.modrinth\.com\//);
    assert.equal(row(info, 'sodium').installed, false);
    assert.equal(row(info, 'sodium').bundled, false, 'only the Stellar profile comes with Sodium');
    assert.ok(info.notOffered.length >= 3);
  } finally {
    t.box.cleanup();
  }
});

test('info: without internet the tab still shows what is installed, and says Modrinth couldn\'t be reached', async () => {
  const t = setup({ offline: true });
  try {
    writeModJar(path.join(t.modsDir, 'lithium-fabric-0.26.6+mc26.3.jar'), { schemaVersion: 1, id: 'lithium', version: '0.26.6' });
    const info = await t.opt.info(t.id, t.deps);
    assert.equal(info.offline, true);
    assert.equal(row(info, 'sodium').available, null);
    assert.match(row(info, 'sodium').reason, /Modrinth/);
    // A jar dropped in by hand is found by its fabric.mod.json id.
    assert.equal(row(info, 'lithium').installed, true);
    assert.equal(row(info, 'lithium').handAdded, true);
    assert.equal(row(info, 'lithium').icon, null);
  } finally {
    t.box.cleanup();
  }
});

test('set: on installs the build for this version, off removes it', async () => {
  const t = setup();
  try {
    await t.opt.set(t.id, 'moreculling', true, t.deps);
    assert.deepEqual(t.calls.install, ['moreculling']);
    let info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'moreculling').installed, true);
    assert.equal(row(info, 'moreculling').enabled, true);

    await t.opt.set(t.id, 'moreculling', false, t.deps);
    info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'moreculling').installed, false);
    assert.equal(fs.existsSync(path.join(t.modsDir, 'moreculling-1.0.jar')), false);
    assert.equal(t.instances.get(t.id).optimizationsOff, undefined, 'only the Stellar profile remembers switched-off mods');
  } finally {
    t.box.cleanup();
  }
});

test('set: a mod that is there but turned off is turned back on, not downloaded again', async () => {
  const t = setup();
  try {
    await t.opt.set(t.id, 'dynamic-fps', true, t.deps);
    t.modrinth.setModEnabled(t.id, 'dynamic-fps-1.0.jar', false);
    let info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'dynamic-fps').installed, true);
    assert.equal(row(info, 'dynamic-fps').enabled, false);
    await t.opt.set(t.id, 'dynamic-fps', true, t.deps);
    assert.deepEqual(t.calls.install, ['dynamic-fps']);
    info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'dynamic-fps').enabled, true);
  } finally {
    t.box.cleanup();
  }
});

test('set: a jar the player added by hand is only turned off, never deleted', async () => {
  const t = setup();
  try {
    const jar = writeModJar(path.join(t.modsDir, 'my-sodium.jar'), { schemaVersion: 1, id: 'sodium', version: '0.9.4' });
    await t.opt.set(t.id, 'sodium', false, t.deps);
    assert.equal(fs.existsSync(jar), false);
    assert.equal(fs.existsSync(`${jar}.disabled`), true);
    const info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'sodium').installed, true);
    assert.equal(row(info, 'sodium').enabled, false);
    // On again: the same jar, nothing downloaded.
    await t.opt.set(t.id, 'sodium', true, t.deps);
    assert.equal(fs.existsSync(jar), true);
    assert.deepEqual(t.calls.install, []);
  } finally {
    t.box.cleanup();
  }
});

test('set: Sodium off takes Sodium Extra with it, and is refused while Iris needs it', async () => {
  const t = setup();
  try {
    await t.opt.set(t.id, 'sodium', true, t.deps);
    await t.opt.set(t.id, 'sodium-extra', true, t.deps);
    const res = await t.opt.set(t.id, 'sodium', false, t.deps);
    assert.deepEqual(res.also, ['Sodium Extra']);
    let info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'sodium').installed, false);
    assert.equal(row(info, 'sodium-extra').installed, false);

    await t.opt.set(t.id, 'sodium', true, t.deps);
    writeModJar(path.join(t.modsDir, 'iris-1.10.jar'), { schemaVersion: 1, id: 'iris', version: '1.10' });
    const mods = { ...t.instances.get(t.id).mods, YL57xq9U: { projectId: 'YL57xq9U', slug: 'iris', filename: 'iris-1.10.jar', title: 'Iris' } };
    t.instances.update(t.id, { mods });
    await assert.rejects(t.opt.set(t.id, 'sodium', false, t.deps), /Iris \(shaders\) needs Sodium/);
    info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'sodium').enabled, true);
  } finally {
    t.box.cleanup();
  }
});

test('Stellar profile: core mods come with it; one switched off is remembered and left out on Play', async () => {
  const t = setup({ stellar: true });
  try {
    let info = await t.opt.info(t.id, t.deps);
    const sodium = row(info, 'sodium');
    assert.equal(sodium.bundled, true);
    assert.equal(sodium.comesOnPlay, true, 'not downloaded yet, but the next Play installs it');
    assert.equal(t.opt.isOn(sodium), true);
    assert.equal(row(info, 'moreculling').bundled, false);

    await t.opt.set(t.id, 'entityculling', true, t.deps);
    await t.opt.set(t.id, 'entityculling', false, t.deps);
    assert.deepEqual(t.instances.get(t.id).optimizationsOff, ['entityculling']);
    info = await t.opt.info(t.id, t.deps);
    assert.equal(row(info, 'entityculling').turnedOff, true);
    assert.equal(row(info, 'entityculling').comesOnPlay, false);
    assert.equal(t.opt.isOn(row(info, 'entityculling')), false);

    // Switching a core mod off before it was ever downloaded counts too.
    await t.opt.set(t.id, 'lithium', false, t.deps);
    assert.deepEqual(t.instances.get(t.id).optimizationsOff, ['entityculling', 'lithium']);

    await t.opt.set(t.id, 'entityculling', true, t.deps);
    assert.deepEqual(t.instances.get(t.id).optimizationsOff, ['lithium']);
  } finally {
    t.box.cleanup();
  }
});

test('Recommended set: switches on what is recommended and has a build, and says what it skipped', async () => {
  const t = setup({ mcVersion: '26.1', builds: { sodium: true, lithium: true, 'ferrite-core': true, immediatelyfast: true, entityculling: true } });
  try {
    await t.opt.set(t.id, 'lithium', true, t.deps);
    const progress = [];
    const res = await t.opt.applyRecommended(t.id, (p) => progress.push(p), t.deps);
    assert.deepEqual(res.added.sort(), ['Entity Culling', 'FerriteCore', 'ImmediatelyFast', 'Sodium']);
    assert.deepEqual(res.skipped.map((s) => s.name), ['More Culling']);
    assert.match(res.skipped[0].reason, /No Fabric build for Minecraft 26\.1/);
    assert.ok(!t.calls.install.includes('moreculling'));
    assert.equal(t.calls.install.filter((s) => s === 'lithium').length, 1, 'Lithium was already there');
    assert.ok(!t.calls.install.includes('dynamic-fps'), 'only recommended mods');
    assert.equal(progress.at(-1).stage, 'Done');
  } finally {
    t.box.cleanup();
  }
});

test('Recommended set on the Stellar profile: core mods coming on Play are left to Play; one switched off comes back', async () => {
  const t = setup({ stellar: true });
  try {
    await t.opt.set(t.id, 'ferrite-core', false, t.deps);
    const res = await t.opt.applyRecommended(t.id, () => {}, t.deps);
    assert.deepEqual(res.added.sort(), ['FerriteCore', 'More Culling']);
    assert.deepEqual(t.instances.get(t.id).optimizationsOff, []);
  } finally {
    t.box.cleanup();
  }
});

test('set: rejects mods that aren\'t in the catalog and non-Fabric instances', async () => {
  const t = setup();
  try {
    await assert.rejects(t.opt.set(t.id, 'badoptimizations', true, t.deps), /isn.t one of the optimization mods/);
    const vanilla = t.instances.create({ name: 'Vanilla', mcVersion: '26.3', loader: 'vanilla' });
    await assert.rejects(t.opt.info(vanilla.id, t.deps), /Fabric/);
  } finally {
    t.box.cleanup();
  }
});
