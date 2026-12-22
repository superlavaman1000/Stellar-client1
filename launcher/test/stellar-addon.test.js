// "Add Stellar" for your own instances: the decision (can Stellar go into this instance, and what does
// the switch say?) and the install on Play. Everything runs in temp folders with made-up jars.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox, writeModJar, stellarJar, snapshot } = require('./helpers');

/** A sandbox with an instance in it, plus stand-ins for the three things prepare() would fetch. */
function setup({ mcVersion = '26.3', loader = 'fabric', loaderVersion = '0.20.1', jar = {} } = {}) {
  const box = sandbox();
  const instances = box.load('instances');
  const addon = box.load('stellar-addon');
  let inst = instances.create({ name: 'My Pack', mcVersion, loader });
  if (loader === 'fabric') inst = instances.update(inst.id, { loaderVersion });
  const modsDir = path.join(instances.dir(inst.id), 'mods');
  const release = jar === null ? null : stellarJar(path.join(box.root, 'downloads', 'stellar-client-0.10.2.jar'), jar);
  const calls = { installMod: [], latestFabricLoader: [] };
  const deps = {
    findModJar: async () => release,
    // What modrinth.installMod does, without Modrinth: the jar lands in mods/ and is tracked in instance.json.
    installMod: async (id, project) => {
      calls.installMod.push(project);
      writeModJar(path.join(modsDir, 'fabric-api-0.169.0+26.3.jar'), { id: 'fabric-api', version: '0.169.0+26.3' });
      const entry = { projectId: 'P7dR8mSH', slug: 'fabric-api', filename: 'fabric-api-0.169.0+26.3.jar', title: 'Fabric API' };
      instances.update(id, { mods: { ...(instances.get(id).mods || {}), [entry.projectId]: entry } });
      return [entry];
    },
    latestFabricLoader: async (mc) => {
      calls.latestFabricLoader.push(mc);
      return '0.21.0';
    },
  };
  return { box, instances, addon, id: inst.id, modsDir, release, deps, calls, target: path.join(modsDir, 'stellar-client.jar') };
}

test('minecraftMatches reads the mod\'s "minecraft" dependency as a range', () => {
  const box = sandbox();
  const { minecraftMatches } = box.load('stellar');
  assert.equal(minecraftMatches('~26.3', '26.3'), true);
  assert.equal(minecraftMatches('~26.3', '26.3.1'), true);
  assert.equal(minecraftMatches('~26.3', '26.4'), false);
  assert.equal(minecraftMatches('~26.3', '1.21.4'), false);
  assert.equal(minecraftMatches('26.3', '26.3'), true);
  assert.equal(minecraftMatches('=26.3', '26.3.0'), true);
  assert.equal(minecraftMatches('26.3', '26.3.1'), false);
  assert.equal(minecraftMatches('26.3.x', '26.3.2'), true);
  assert.equal(minecraftMatches('>=26.3 <26.4', '26.3.2'), true);
  assert.equal(minecraftMatches('>=26.3 <26.4', '26.4'), false);
  assert.equal(minecraftMatches('>=26.3 <26.4-', '26.3'), true);
  assert.equal(minecraftMatches(['~1.21.4', '~26.3'], '26.3'), true);
  assert.equal(minecraftMatches(['~1.21.4', '~26.3'], '26.4'), false);
  assert.equal(minecraftMatches('*', 'anything'), true);
  // Snapshots and wording this doesn't read: no answer, so the caller falls back to an exact match.
  assert.equal(minecraftMatches('~26.3', '26w14a'), null);
  assert.equal(minecraftMatches('${minecraft}', '26.3'), null);
  box.cleanup();
});

test('the decision: which instances can have Stellar, and what the switch says otherwise', () => {
  const box = sandbox();
  const addon = box.load('stellar-addon');
  const needs = { mcVersion: '26.3', dep: '~26.3' };

  const fabric = addon.decide({ name: 'A', mcVersion: '26.3', loader: 'fabric' }, needs);
  assert.equal(fabric.state, 'ready');
  assert.equal(fabric.ok, true);
  assert.equal(fabric.switchesLoader, false);

  // A hotfix of the supported version still counts.
  assert.equal(addon.decide({ name: 'A', mcVersion: '26.3.1', loader: 'fabric' }, needs).state, 'ready');

  const old = addon.decide({ name: 'B', mcVersion: '1.21.4', loader: 'fabric' }, needs);
  assert.equal(old.state, 'wrong-version');
  assert.equal(old.ok, false);
  assert.equal(old.needs, '26.3');
  // Says which version Stellar needs and which one the instance is on.
  assert.match(old.message, /needs Minecraft 26\.3/);
  assert.match(old.message, /on Minecraft 1\.21\.4/);

  const vanilla = addon.decide({ name: 'C', mcVersion: '26.3', loader: 'vanilla' }, needs);
  assert.equal(vanilla.state, 'needs-fabric');
  assert.equal(vanilla.ok, true);
  assert.equal(vanilla.switchesLoader, true);
  assert.match(vanilla.message, /Fabric/);

  // Vanilla on the wrong version: the version is the thing to say, not the loader.
  assert.equal(addon.decide({ name: 'D', mcVersion: '1.20.1', loader: 'vanilla' }, needs).state, 'wrong-version');
  // A modpack is an instance like any other.
  assert.equal(addon.decide({ name: 'E', mcVersion: '26.3', loader: 'fabric', modpack: { title: 'Pack' } }, needs).state, 'ready');
  assert.equal(addon.decide({ name: 'Stellar Client', mcVersion: '26.3', loader: 'fabric', stellar: true }, needs).state, 'builtin');

  // Only the version known (no mod downloaded yet): an exact match decides.
  const bare = { mcVersion: '26.3', dep: null };
  assert.equal(addon.decide({ name: 'F', mcVersion: '26.3', loader: 'fabric' }, bare).ok, true);
  assert.equal(addon.decide({ name: 'F', mcVersion: '26.3.1', loader: 'fabric' }, bare).ok, false);
  box.cleanup();
});

test('supported(): the Stellar profile\'s version (or the default), with the downloaded mod\'s own range', () => {
  const box = sandbox();
  const addon = box.load('stellar-addon');
  const stellar = box.load('stellar');
  const instances = box.load('instances');
  assert.deepEqual(addon.supported(), { mcVersion: stellar.STELLAR_MC_VERSION, dep: null });
  // A downloaded jar for another version doesn't move Stellar there.
  stellarJar(path.join(box.root, 'stellar-mod', 'stellar-client-0.11.0+mc26.4.jar'), { minecraft: '~26.4' });
  assert.deepEqual(addon.supported(), { mcVersion: '26.3', dep: null });
  // The jar for the version in use gives its range.
  stellarJar(path.join(box.root, 'stellar-mod', 'stellar-client-0.11.0+mc26.3.jar'), { minecraft: '~26.3' });
  assert.deepEqual(addon.supported(), { mcVersion: '26.3', dep: '~26.3' });
  // The player moved the Stellar profile to 26.4.
  const profile = instances.create({ name: 'Stellar Client', mcVersion: '26.4', loader: 'fabric' });
  instances.update(profile.id, { stellar: true });
  assert.deepEqual(addon.supported(), { mcVersion: '26.4', dep: '~26.4' });
  box.cleanup();
});

test('turning the switch on is refused, with the version Stellar needs, on an unsupported Minecraft', () => {
  const t = setup({ mcVersion: '1.20.4' });
  assert.throws(() => t.addon.setEnabled(t.id, true), /needs Minecraft 26\.3/);
  assert.ok(!t.instances.get(t.id).addStellar);
  const info = t.addon.info(t.id);
  assert.equal(info.ok, false);
  assert.equal(info.on, false);
  assert.equal(info.needs, '26.3');
  t.box.cleanup();
});

test('Play with the switch on installs the Stellar mod and Fabric API, and leaves other mods alone', async () => {
  const t = setup();
  // The player's own mods: one from Modrinth (tracked), one dropped in by hand, one turned off.
  writeModJar(path.join(t.modsDir, 'sodium-1.0.jar'), { id: 'sodium', version: '1.0' });
  writeModJar(path.join(t.modsDir, 'my-own-mod.jar'), { id: 'mine', version: '3' });
  writeModJar(path.join(t.modsDir, 'off-mod.jar.disabled'), { id: 'off', version: '1' });
  t.instances.update(t.id, { mods: { AANobbMI: { projectId: 'AANobbMI', slug: 'sodium', filename: 'sodium-1.0.jar', title: 'Sodium' } } });
  const before = snapshot(t.modsDir);

  t.addon.setEnabled(t.id, true);
  assert.equal(t.addon.info(t.id).on, true);
  // The switch alone downloads nothing.
  assert.deepEqual(snapshot(t.modsDir), before);

  const stages = [];
  const result = await t.addon.prepare(t.id, (p) => stages.push(p.stage), t.deps);
  assert.equal(result.active, true);
  assert.equal(result.notice, null);
  assert.deepEqual(t.calls.installMod, ['fabric-api']);
  assert.ok(stages.includes('Installing Stellar Client'));

  const after = snapshot(t.modsDir);
  assert.deepEqual(fs.readFileSync(t.target), fs.readFileSync(t.release));
  assert.ok(after['fabric-api-0.169.0+26.3.jar']);
  // Every file that was there before is byte for byte the same, under the same name.
  for (const [name, bytes] of Object.entries(before)) assert.equal(after[name], bytes, `${name} changed`);
  assert.deepEqual(Object.keys(after).sort(), [...Object.keys(before), 'fabric-api-0.169.0+26.3.jar', 'stellar-client.jar'].sort());

  const inst = t.instances.get(t.id);
  assert.equal(inst.mcVersion, '26.3');
  assert.equal(inst.loaderVersion, '0.20.1');
  assert.equal(inst.mods.AANobbMI.filename, 'sodium-1.0.jar');
  assert.deepEqual(t.calls.latestFabricLoader, []);
  assert.equal(t.addon.info(t.id).installed, true);
  t.box.cleanup();
});

test('a second Play updates the Stellar jar and does not install Fabric API twice', async () => {
  const t = setup();
  t.addon.setEnabled(t.id, true);
  await t.addon.prepare(t.id, () => {}, t.deps);
  // A newer release arrives.
  const newer = stellarJar(path.join(t.box.root, 'downloads', 'stellar-client-0.11.0.jar'), { version: '0.11.0' });
  const result = await t.addon.prepare(t.id, () => {}, { ...t.deps, findModJar: async () => newer });
  assert.equal(result.active, true);
  assert.deepEqual(t.calls.installMod, ['fabric-api']);
  assert.deepEqual(fs.readFileSync(t.target), fs.readFileSync(newer));
  assert.equal(fs.readdirSync(t.modsDir).filter((f) => /stellar/.test(f)).length, 1);
  t.box.cleanup();
});

test('Fabric API that is already there (a modpack\'s, not tracked by the launcher) is used as it is', async () => {
  const t = setup();
  writeModJar(path.join(t.modsDir, 'fabric-api-from-the-pack.jar'), { id: 'fabric-api', version: '0.160.0' });
  t.instances.update(t.id, { modpack: { projectId: 'x', title: 'Some Pack' } });
  t.addon.setEnabled(t.id, true);
  const before = snapshot(t.modsDir);
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, true);
  assert.deepEqual(t.calls.installMod, []);
  const after = snapshot(t.modsDir);
  assert.equal(after['fabric-api-from-the-pack.jar'], before['fabric-api-from-the-pack.jar']);
  assert.deepEqual(Object.keys(after).sort(), ['fabric-api-from-the-pack.jar', 'stellar-client.jar']);
  t.box.cleanup();
});

test('Fabric API that was turned off is turned back on rather than installed a second time', async () => {
  const t = setup();
  writeModJar(path.join(t.modsDir, 'fabric-api-0.160.0.jar.disabled'), { id: 'fabric-api', version: '0.160.0' });
  t.addon.setEnabled(t.id, true);
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, true);
  assert.deepEqual(t.calls.installMod, []);
  assert.ok(fs.existsSync(path.join(t.modsDir, 'fabric-api-0.160.0.jar')));
  assert.ok(result.notes.some((n) => /Fabric API was turned back on/.test(n)));
  t.box.cleanup();
});

test('an older Fabric Loader (pinned by a modpack) is updated when Stellar needs a newer one', async () => {
  const t = setup({ loaderVersion: '0.16.14' });
  t.addon.setEnabled(t.id, true);
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, true);
  assert.deepEqual(t.calls.latestFabricLoader, ['26.3']);
  assert.equal(t.instances.get(t.id).loaderVersion, '0.21.0');
  assert.ok(result.notes.some((n) => /Fabric Loader updated from 0\.16\.14 to 0\.21\.0/.test(n)));
  t.box.cleanup();
});

test('a loader that can\'t be updated stops the launch with words, not a crash in the game', async () => {
  const t = setup({ loaderVersion: '0.16.14' });
  t.addon.setEnabled(t.id, true);
  const offline = { ...t.deps, latestFabricLoader: async () => { throw new Error('fetch failed'); } };
  await assert.rejects(t.addon.prepare(t.id, () => {}, offline), /needs Fabric Loader 0\.20\.1 or newer/);
  assert.ok(!fs.existsSync(t.target));
  t.box.cleanup();
});

test('when Fabric API can\'t be installed the launch stops and says why', async () => {
  const t = setup();
  t.addon.setEnabled(t.id, true);
  const offline = { ...t.deps, installMod: async () => { throw new Error('No internet connection'); } };
  await assert.rejects(t.addon.prepare(t.id, () => {}, offline), /needs Fabric API.*No internet connection/s);
  assert.ok(!fs.existsSync(t.target));
  t.box.cleanup();
});

test('a Stellar release for a newer Minecraft: the instance keeps its version and the Stellar it has', async () => {
  const t = setup();
  t.addon.setEnabled(t.id, true);
  await t.addon.prepare(t.id, () => {}, t.deps);
  const kept = fs.readFileSync(t.target);
  const next = stellarJar(path.join(t.box.root, 'downloads', 'stellar-client-0.12.0.jar'), { minecraft: '~26.4', version: '0.12.0' });
  const result = await t.addon.prepare(t.id, () => {}, { ...t.deps, findModJar: async () => next });
  assert.equal(result.active, true);
  assert.equal(result.notice, null);
  assert.deepEqual(fs.readFileSync(t.target), kept);
  assert.equal(t.instances.get(t.id).mcVersion, '26.3');
  assert.ok(result.notes.some((n) => /newest Stellar Client is for Minecraft 26\.4/.test(n)));
  t.box.cleanup();
});

test('no Stellar for this Minecraft version: the game still starts, without it, and says which version it needs', async () => {
  const t = setup({ jar: { minecraft: '~26.4' } });
  writeModJar(path.join(t.modsDir, 'sodium-1.0.jar'), { id: 'sodium', version: '1.0' });
  // Switched on while 26.3 was the supported version; the mod has since moved on.
  t.instances.set(t.id, { addStellar: true });
  const before = snapshot(t.modsDir);
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, false);
  assert.match(result.notice, /needs Minecraft 26\.4/);
  assert.match(result.notice, /on Minecraft 26\.3/);
  assert.deepEqual(snapshot(t.modsDir), before);
  assert.deepEqual(t.calls.installMod, []);
  assert.equal(t.instances.get(t.id).mcVersion, '26.3');
  t.box.cleanup();
});

test('offline before the first download: the game starts without Stellar and says so', async () => {
  const t = setup({ jar: null });
  t.addon.setEnabled(t.id, true);
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, false);
  assert.match(result.notice, /couldn't be downloaded/);
  assert.deepEqual(t.calls.installMod, []);
  t.box.cleanup();
});

test('offline later on: the Stellar already in the instance keeps working', async () => {
  const t = setup();
  t.addon.setEnabled(t.id, true);
  await t.addon.prepare(t.id, () => {}, t.deps);
  const kept = fs.readFileSync(t.target);
  const result = await t.addon.prepare(t.id, () => {}, { ...t.deps, findModJar: async () => null });
  assert.equal(result.active, true);
  assert.deepEqual(fs.readFileSync(t.target), kept);
  t.box.cleanup();
});

test('a copy of Stellar the player added by hand is not doubled', async () => {
  const t = setup();
  stellarJar(path.join(t.modsDir, 'stellar-client-0.9.0-custom.jar'), { version: '0.9.0' });
  t.addon.setEnabled(t.id, true);
  const before = snapshot(t.modsDir);
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, true);
  assert.ok(!fs.existsSync(t.target));
  assert.equal(snapshot(t.modsDir)['stellar-client-0.9.0-custom.jar'], before['stellar-client-0.9.0-custom.jar']);
  assert.ok(result.notes.some((n) => /already has its own Stellar Client/.test(n)));
  t.box.cleanup();
});

test('with the switch off, Play installs nothing', async () => {
  const t = setup();
  writeModJar(path.join(t.modsDir, 'sodium-1.0.jar'), { id: 'sodium', version: '1.0' });
  const before = snapshot(t.modsDir);
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, false);
  assert.equal(result.notice, null);
  assert.deepEqual(snapshot(t.modsDir), before);
  t.box.cleanup();
});

test('a vanilla instance becomes Fabric with the switch, and vanilla again without it', async () => {
  const t = setup({ loader: 'vanilla' });
  assert.equal(t.addon.info(t.id).state, 'needs-fabric');
  t.addon.setEnabled(t.id, true);
  let inst = t.instances.get(t.id);
  assert.equal(inst.loader, 'fabric');
  assert.equal(inst.loaderVersion, null);
  // launch.js finds the Fabric Loader for an instance that has none yet.
  t.instances.update(t.id, { loaderVersion: '0.20.1' });
  const result = await t.addon.prepare(t.id, () => {}, t.deps);
  assert.equal(result.active, true);

  t.addon.setEnabled(t.id, false);
  inst = t.instances.get(t.id);
  assert.equal(inst.addStellar, false);
  assert.equal(inst.loader, 'vanilla');
  assert.deepEqual(fs.readdirSync(t.modsDir), []);
  assert.deepEqual(inst.mods, {});
  t.box.cleanup();
});

test('turning the switch off removes only the Stellar jar from an instance with other mods', async () => {
  const t = setup({ loader: 'vanilla' });
  t.addon.setEnabled(t.id, true);
  t.instances.update(t.id, { loaderVersion: '0.20.1' });
  await t.addon.prepare(t.id, () => {}, t.deps);
  // The player added a mod of their own afterwards.
  writeModJar(path.join(t.modsDir, 'my-own-mod.jar'), { id: 'mine', version: '3' });
  t.addon.setEnabled(t.id, false);
  const inst = t.instances.get(t.id);
  assert.equal(inst.loader, 'fabric');
  assert.deepEqual(fs.readdirSync(t.modsDir).sort(), ['fabric-api-0.169.0+26.3.jar', 'my-own-mod.jar']);
  t.box.cleanup();
});

test('the Stellar Client profile itself has no switch', () => {
  const t = setup();
  t.instances.set(t.id, { stellar: true });
  assert.equal(t.addon.info(t.id).state, 'builtin');
  assert.equal(t.addon.info(t.id).on, true);
  assert.throws(() => t.addon.setEnabled(t.id, false), /always part of the Stellar Client profile/);
  t.box.cleanup();
});

test('outfits from the launcher reach instances with Add Stellar on, and only those', () => {
  const t = setup();
  const wardrobe = t.box.load('wardrobe');
  const other = t.instances.create({ name: 'No Stellar', mcVersion: '26.3', loader: 'fabric' });
  t.addon.setEnabled(t.id, true);
  wardrobe.set({ cape: 'KOI' });
  const file = (id) => path.join(t.instances.dir(id), 'config', 'stellar', 'wardrobe.json');
  assert.deepEqual(JSON.parse(fs.readFileSync(file(t.id), 'utf8')), { cape: 'KOI' });
  assert.ok(!fs.existsSync(file(other.id)));
  t.box.cleanup();
});

test('small readers: the oldest Fabric Loader a mod runs on, and comparing version numbers', () => {
  const box = sandbox();
  const addon = box.load('stellar-addon');
  assert.equal(addon.minLoaderVersion('>=0.20.1'), '0.20.1');
  assert.equal(addon.minLoaderVersion(['>=0.16']), '0.16');
  assert.equal(addon.minLoaderVersion('*'), null);
  assert.equal(addon.minLoaderVersion(undefined), null);
  assert.equal(addon.compareVersions('0.16.9', '0.16.14'), -1);
  assert.equal(addon.compareVersions('0.20.1', '0.20.1'), 0);
  assert.equal(addon.compareVersions('0.21.0', '0.20.1'), 1);
  assert.equal(addon.compareVersions('0.20', '0.20.0'), 0);
  box.cleanup();
});

test('every instance on a version Stellar has a jar for gets it at launch, with the switch never touched', async () => {
  // The Stellar profile being on another version (here 1.21.11) makes no difference.
  for (const [mcVersion, loader] of [['26.3', 'fabric'], ['26.3', 'vanilla'], ['1.21.4', 'fabric'], ['1.21.4', 'vanilla']]) {
    const t = setup({ mcVersion, loader, jar: { minecraft: mcVersion } });
    const profile = t.instances.create({ name: 'Stellar Client', mcVersion: '1.21.11', loader: 'fabric' });
    t.instances.update(profile.id, { stellar: true });
    const info = t.addon.info(t.id);
    assert.equal(info.ok, true);
    assert.equal(info.on, true);
    const asked = [];
    const findModJar = async (_progress, mc) => {
      asked.push(mc);
      return t.release;
    };
    const result = await t.addon.atLaunch(t.id, () => {}, { ...t.deps, findModJar });
    assert.equal(result.active, true, `${mcVersion} ${loader}`);
    assert.deepEqual(asked, [mcVersion]);
    assert.ok(fs.existsSync(t.target));
    const inst = t.instances.get(t.id);
    assert.equal(inst.mcVersion, mcVersion);
    assert.equal(inst.loader, 'fabric');
    // a vanilla instance needs a loader version as well, or the game can't start
    assert.equal(inst.loaderVersion, loader === 'vanilla' ? '0.21.0' : '0.20.1');
    t.box.cleanup();
  }
});

test('Stellar turned off by the player stays off', async () => {
  for (const loader of ['fabric', 'vanilla']) {
    const t = setup({ mcVersion: '26.3', loader });
    t.addon.setEnabled(t.id, false);
    assert.equal(t.addon.info(t.id).on, false);
    const result = await t.addon.atLaunch(t.id, () => {}, t.deps);
    assert.equal(result.active, false);
    assert.equal(result.notice, null);
    assert.ok(!fs.existsSync(t.target));
    assert.equal(t.instances.get(t.id).loader, loader);
    t.box.cleanup();
  }
});

test('an instance that can\'t get Stellar this time starts as it was, and gets it the next time', async () => {
  const fail = async () => {
    throw new Error('offline');
  };
  for (const broken of [{ findModJar: fail }, { latestFabricLoader: fail }, { installMod: fail }]) {
    const t = setup({ mcVersion: '26.3', loader: 'vanilla' });
    const result = await t.addon.atLaunch(t.id, () => {}, { ...t.deps, ...broken });
    assert.equal(result.active, false);
    assert.match(result.notice, /without it this time/);
    const inst = t.instances.get(t.id);
    assert.equal(inst.loader, 'vanilla');
    assert.equal(inst.loaderVersion, null);
    assert.ok(!fs.existsSync(t.target));
    assert.equal((await t.addon.atLaunch(t.id, () => {}, t.deps)).active, true);
    t.box.cleanup();
  }
});

test('a version without a Stellar jar is left alone at launch', async () => {
  for (const mcVersion of ['1.20.4', '1.21.7']) {
    const t = setup({ mcVersion, loader: 'vanilla' });
    const result = await t.addon.atLaunch(t.id, () => {}, t.deps);
    assert.deepEqual(result, { active: false, notes: [], notice: null });
    assert.equal(t.instances.get(t.id).loader, 'vanilla');
    assert.equal(t.addon.info(t.id).on, false);
    t.box.cleanup();
  }
});

test('a version Stellar has no jar for yet is refused', () => {
  const t = setup({ mcVersion: '1.21.7' });
  assert.equal(t.addon.info(t.id).state, 'wrong-version');
  assert.throws(() => t.addon.setEnabled(t.id, true), /needs Minecraft 26\.3/);
  t.box.cleanup();
});
