// ViaFabricPlus next to Stellar: which build goes in (the one for the instance's Minecraft version), that it is
// kept up to date, and that a copy the player already has is never doubled. Modrinth is replaced by stand-ins.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox, writeModJar, snapshot, hold } = require('./helpers');

const PROJECT = 'rIC2XJV4';
const meta = (version) => ({ schemaVersion: 1, id: 'viafabricplus', version, depends: { minecraft: '26.3' } });
const modrinthVersion = (id, number, type = 'release') => ({ id, version_number: number, version_type: type });

/** A sandbox with one Fabric instance and stand-ins for Modrinth that record what they were asked. */
function setup({ mcVersion = '26.3', builds = { '26.3': [modrinthVersion('v515', '5.1.5'), modrinthVersion('v514', '5.1.4')] }, on = true } = {}) {
  const box = sandbox();
  const instances = box.load('instances');
  const via = box.load('viafabricplus');
  let inst = instances.create({ name: 'Stellar Client', mcVersion, loader: 'fabric' });
  inst = instances.update(inst.id, { loaderVersion: '0.20.1', stellar: true });
  if (on !== null) inst = instances.set(inst.id, { viaFabricPlus: on });
  const modsDir = path.join(instances.dir(inst.id), 'mods');
  fs.mkdirSync(modsDir, { recursive: true });
  const calls = { compatibleVersions: [], installMod: [] };
  const deps = {
    compatibleVersions: async (project, mc, loader) => {
      calls.compatibleVersions.push([project, mc, loader]);
      if (builds === null) throw new Error('getaddrinfo ENOTFOUND api.modrinth.com');
      return builds[mc] || [];
    },
    // What modrinth.installMod does: the newest build for the instance's version lands in mods/, an older file
    // of the same project is replaced, and instance.json tracks it.
    installMod: async (id, project) => {
      calls.installMod.push(project);
      const current = instances.get(id);
      const newest = (builds[current.mcVersion] || [])[0];
      const filename = `ViaFabricPlus-${newest.version_number}.jar`;
      const old = Object.values(current.mods || {}).find((m) => m.projectId === PROJECT);
      if (old && old.filename !== filename) fs.rmSync(path.join(modsDir, old.filename), { force: true });
      writeModJar(path.join(modsDir, filename), meta(newest.version_number));
      const entry = { projectId: PROJECT, slug: 'viafabricplus', versionId: newest.id, versionNumber: newest.version_number, filename, title: 'ViaFabricPlus' };
      instances.update(id, { mods: { ...(current.mods || {}), [PROJECT]: entry } });
      return [entry];
    },
  };
  return { box, instances, via, id: inst.id, modsDir, deps, calls };
}

const jarsOn = (dir) => fs.readdirSync(dir).sort();

test('plan: install, keep, update, and leave the player\'s own copy alone', () => {
  const box = sandbox();
  const { plan } = box.load('viafabricplus');
  const newest = modrinthVersion('v515', '5.1.5');
  const tracked = { projectId: PROJECT, slug: 'viafabricplus', versionId: 'v514', filename: 'ViaFabricPlus-5.1.4.jar' };

  assert.equal(plan({ jars: [], tracked: null, newest }).action, 'install');
  assert.equal(plan({ jars: [{ file: 'ViaFabricPlus-5.1.4.jar', enabled: true }], tracked, newest }).action, 'update');
  assert.equal(plan({ jars: [{ file: 'ViaFabricPlus-5.1.5.jar', enabled: true }], tracked: { ...tracked, versionId: 'v515', filename: 'ViaFabricPlus-5.1.5.jar' }, newest }).action, 'current');
  // Our jar was deleted by hand: put it back.
  assert.equal(plan({ jars: [], tracked, newest }).action, 'update');
  // A copy the launcher didn't put there (another file name), on or off: no second one.
  assert.equal(plan({ jars: [{ file: 'viafabricplus-dev.jar', enabled: true }], tracked: null, newest }).action, 'own');
  assert.equal(plan({ jars: [{ file: 'viafabricplus-dev.jar', enabled: false }], tracked: null, newest }).action, 'own');
  assert.equal(plan({ jars: [{ file: 'ViaFabricPlus-5.1.4.jar', enabled: true }, { file: 'mine.jar', enabled: true }], tracked, newest }).action, 'own');
  // Switched off for the instance: nothing installed, whatever is there.
  assert.equal(plan({ jars: [], tracked: null, newest, on: false }).action, 'off');
  assert.equal(plan({ jars: [{ file: 'ViaFabricPlus-5.1.4.jar', enabled: true }], tracked, newest, on: false }).action, 'off');
  // The player's own copy is still theirs when it's off.
  assert.equal(plan({ jars: [{ file: 'viafabricplus-dev.jar', enabled: true }], tracked: null, newest, on: false }).action, 'own');
  // No build for this Minecraft version, or Modrinth not asked.
  assert.equal(plan({ jars: [], tracked: null, newest: null }).action, 'unavailable');
  assert.equal(plan({ jars: [{ file: 'ViaFabricPlus-5.1.4.jar', enabled: true }], tracked, newest: undefined }).action, 'current');
  box.cleanup();
});

test('newestOf prefers a release over a newer beta', () => {
  const box = sandbox();
  const { newestOf } = box.load('viafabricplus');
  assert.equal(newestOf([modrinthVersion('b', '5.2.0-beta', 'beta'), modrinthVersion('r', '5.1.5')]).id, 'r');
  assert.equal(newestOf([modrinthVersion('b', '5.2.0-beta', 'beta')]).id, 'b');
  assert.equal(newestOf([]), null);
  box.cleanup();
});

test('installs the ViaFabricPlus build for the instance\'s Minecraft version, once', async () => {
  const t = setup();
  const notes = await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(t.calls.compatibleVersions, [[PROJECT, '26.3', 'fabric']]);
  assert.deepEqual(t.calls.installMod, [PROJECT]);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar']);
  assert.match(notes.join(' '), /Installed ViaFabricPlus 5\.1\.5/);

  // The next Play: already the newest, nothing downloaded.
  const again = await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(t.calls.installMod, [PROJECT]);
  assert.deepEqual(again, []);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar']);
  t.box.cleanup();
});

test('asks Modrinth for the instance\'s own Minecraft version', async () => {
  const t = setup({ mcVersion: '26.2', builds: { '26.2': [modrinthVersion('v503', '5.0.3')], '26.3': [modrinthVersion('v515', '5.1.5')] } });
  await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(t.calls.compatibleVersions, [[PROJECT, '26.2', 'fabric']]);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.0.3.jar']);
  t.box.cleanup();
});

test('keeps it up to date: a newer build replaces the old jar, never next to it', async () => {
  const builds = { '26.3': [modrinthVersion('v514', '5.1.4')] };
  const t = setup({ builds });
  await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.4.jar']);
  builds['26.3'] = [modrinthVersion('v515', '5.1.5'), modrinthVersion('v514', '5.1.4')];
  const notes = await t.via.ensure(t.id, () => {}, t.deps);
  assert.match(notes.join(' '), /Updated ViaFabricPlus 5\.1\.5/);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar']);
  assert.equal(t.instances.get(t.id).mods[PROJECT].versionId, 'v515');
  t.box.cleanup();
});

test('a ViaFabricPlus the player already has is used, not doubled, and not touched', async () => {
  const t = setup();
  writeModJar(path.join(t.modsDir, 'my-viafabricplus.jar'), meta('5.1.3'));
  const before = snapshot(t.modsDir);
  const notes = await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(t.calls.installMod, []);
  assert.deepEqual(t.calls.compatibleVersions, []);
  assert.deepEqual(snapshot(t.modsDir), before);
  assert.match(notes.join(' '), /your own ViaFabricPlus \(my-viafabricplus\.jar\)/);

  // Turned off by the player: still theirs, still no second copy.
  fs.renameSync(path.join(t.modsDir, 'my-viafabricplus.jar'), path.join(t.modsDir, 'my-viafabricplus.jar.disabled'));
  await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(t.calls.installMod, []);
  assert.deepEqual(jarsOn(t.modsDir), ['my-viafabricplus.jar.disabled']);
  t.box.cleanup();
});

test('off by default: a new instance gets no ViaFabricPlus, and Modrinth isn\'t asked', async () => {
  const t = setup({ on: null });
  assert.equal(t.via.info(t.id).on, false);
  assert.deepEqual(await t.via.ensure(t.id, () => {}, t.deps), []);
  assert.deepEqual(t.calls.compatibleVersions, []);
  assert.deepEqual(t.calls.installMod, []);
  assert.deepEqual(jarsOn(t.modsDir), []);
  t.box.cleanup();
});

test('an instance that had it from an older launcher: the launcher\'s copy is turned off, not deleted', async () => {
  const t = setup();
  await t.via.ensure(t.id, () => {}, t.deps);
  // what an older launcher left: the jar on and no choice stored
  const inst = t.instances.get(t.id);
  delete inst.viaFabricPlus;
  fs.writeFileSync(path.join(t.instances.dir(t.id), 'instance.json'), JSON.stringify(inst));
  const notes = await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar.disabled']);
  assert.match(notes.join(' '), /Turned off ViaFabricPlus/);
  // and the next Play says nothing more
  assert.deepEqual(await t.via.ensure(t.id, () => {}, t.deps), []);
  t.box.cleanup();
});

test('the switch turns the launcher\'s copy on and off now, and the choice is remembered', async () => {
  const t = setup();
  await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(t.via.setWanted(t.id, false), { on: false, own: null });
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar.disabled']);
  assert.deepEqual(await t.via.ensure(t.id, () => {}, t.deps), []);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar.disabled']);
  assert.equal(t.via.setWanted(t.id, true).on, true);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar']);
  t.box.cleanup();
});

test('switched on while the launcher\'s copy is off: it comes back on, not a second copy', async () => {
  const t = setup();
  await t.via.ensure(t.id, () => {}, t.deps);
  fs.renameSync(path.join(t.modsDir, 'ViaFabricPlus-5.1.5.jar'), path.join(t.modsDir, 'ViaFabricPlus-5.1.5.jar.disabled'));
  await t.via.ensure(t.id, () => {}, t.deps);
  assert.deepEqual(t.calls.installMod, [PROJECT]);
  assert.deepEqual(jarsOn(t.modsDir), ['ViaFabricPlus-5.1.5.jar']);
  t.box.cleanup();
});

test('turning the launcher\'s copy on or off in the mods list flips the switch too', async () => {
  const t = setup();
  await t.via.ensure(t.id, () => {}, t.deps);
  t.via.followModSwitch(t.id, 'ViaFabricPlus-5.1.5.jar', false);
  assert.equal(t.via.info(t.id).on, false);
  t.via.followModSwitch(t.id, 'ViaFabricPlus-5.1.5.jar.disabled', true);
  assert.equal(t.via.info(t.id).on, true);
  t.via.followModSwitch(t.id, 'sodium.jar', false);
  assert.equal(t.via.info(t.id).on, true);
  t.box.cleanup();
});

test('offline or no build for this version: the game still starts, with a note', async () => {
  const offline = setup({ builds: null });
  const notes = await offline.via.ensure(offline.id, () => {}, offline.deps);
  assert.deepEqual(offline.calls.installMod, []);
  assert.match(notes.join(' '), /Couldn't check Modrinth/);
  offline.box.cleanup();

  const none = setup({ mcVersion: '26.5', builds: {} });
  const notes2 = await none.via.ensure(none.id, () => {}, none.deps);
  assert.deepEqual(none.calls.installMod, []);
  assert.match(notes2.join(' '), /no build for Minecraft 26\.5/);
  none.box.cleanup();
});

test('a vanilla instance gets nothing', async () => {
  const t = setup();
  t.instances.set(t.id, { loader: 'vanilla' });
  assert.deepEqual(await t.via.ensure(t.id, () => {}, t.deps), []);
  assert.deepEqual(t.calls.compatibleVersions, []);
  t.box.cleanup();
});

test('a jar another program holds open is not turned on or off, and Play goes on', async () => {
  const t = setup();
  let release = () => {};
  try {
    await t.via.ensure(t.id, () => {}, t.deps);
    const jar = path.join(t.modsDir, 'ViaFabricPlus-5.1.5.jar');
    for (const [on, file] of [[false, jar], [true, `${jar}.disabled`]]) {
      t.instances.set(t.id, { viaFabricPlus: on });
      release = hold(file);
      assert.match((await t.via.ensure(t.id, () => {}, t.deps)).join(), /Couldn't turn ViaFabricPlus/);
      release();
      assert.deepEqual(jarsOn(t.modsDir), [path.basename(file)]);
      await t.via.ensure(t.id, () => {}, t.deps);
      assert.notDeepEqual(jarsOn(t.modsDir), [path.basename(file)], 'the next Play does it');
    }
  } finally {
    release();
    t.box.cleanup();
  }
});
