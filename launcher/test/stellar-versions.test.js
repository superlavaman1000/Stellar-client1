// The Minecraft version picker for the Stellar Client profile: which versions are offered, which Stellar jar
// each one gets (from a local build, a GitHub release or the download cache), and switching the profile from
// one version to another. Everything runs in temp folders with made-up jars; GitHub is never asked.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { sandbox, writeModJar, stellarJar, snapshot } = require('./helpers');

/** The "minecraft" dependency in the fabric.mod.json of a jar. */
const depOf = (jar) => JSON.parse(new AdmZip(jar).getEntry('fabric.mod.json').getData().toString('utf8')).depends.minecraft;

/** Sets a file's modification time, seconds from now (negative: in the past). */
function age(file, seconds) {
  const t = new Date(Date.now() + seconds * 1000);
  fs.utimesSync(file, t, t);
  return file;
}

/** No network in tests: a fetch that fails the way an offline PC does. */
function offline() {
  const before = global.fetch;
  global.fetch = async () => {
    throw new TypeError('fetch failed');
  };
  return () => {
    global.fetch = before;
  };
}

test('every Minecraft version from 1.21 to 26.4.1 is offered, each in one family', () => {
  const box = sandbox();
  const v = box.load('stellar-versions');
  const all = v.allVersions();
  for (const version of [
    '1.21', '1.21.1', '1.21.2', '1.21.3', '1.21.4', '1.21.5', '1.21.6', '1.21.7', '1.21.8', '1.21.9', '1.21.10', '1.21.11',
    '26.1', '26.1.1', '26.1.2', '26.2', '26.3', '26.4', '26.4.1',
  ]) {
    assert.ok(all.includes(version), `${version} is offered`);
  }
  assert.equal(new Set(all).size, all.length, 'no version twice');
  // newest first
  assert.deepEqual(all.slice().sort((a, b) => -v.compareMinecraft(a, b)), all);
  assert.equal(v.familyOf('26.4.1'), '26.4');
  assert.equal(v.familyOf('1.21.10'), '1.21.9');
  assert.equal(v.familyOf('1.21.11'), '1.21.11');
  assert.equal(v.familyOf('1.21.1'), '1.21');
  assert.equal(v.familyOf('1.20.1'), null);
  assert.equal(v.DEFAULT_VERSION, '26.3');
  box.cleanup();
});

test('builtVersions() matches the versions the mod is built for (versions/*/gradle.properties)', () => {
  const box = sandbox();
  const v = box.load('stellar-versions');
  const dir = path.join(__dirname, '..', '..', 'versions');
  const built = fs.readdirSync(dir).flatMap((family) => {
    const file = path.join(dir, family, 'gradle.properties');
    const text = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '';
    if (!/^stellar\.ported=true\s*$/m.test(text)) return [];
    return /^stellar\.mc_versions=(.+)$/m.exec(text)[1].trim().split(',');
  });
  assert.deepEqual(v.builtVersions().sort(), built.sort());
  box.cleanup();
});

test('a jar\'s file name says its family; a name without "+mc" is a 26.3 jar', () => {
  const box = sandbox();
  const v = box.load('stellar-versions');
  assert.equal(v.familyOfJarName('stellar-client-0.10.5+mc26.4.jar'), '26.4');
  assert.equal(v.familyOfJarName('stellar-client-0.10.5+mc1.21.11.jar'), '1.21.11');
  assert.equal(v.familyOfJarName('stellar-client-0.10.5+mc1.21.jar'), '1.21');
  assert.equal(v.familyOfJarName('stellar-client-0.10.4.jar'), '26.3');
  assert.equal(v.familyOfJarName('stellar-client-0.10.5+mc26.4-sources.jar'), null);
  assert.equal(v.familyOfJarName('fabric-api-0.169.0+26.3.jar'), null);
  box.cleanup();
});

test('releases: the asset for the picked version, older releases for versions the newest lacks, never another version', () => {
  const box = sandbox();
  const { releaseAssetFor } = box.load('stellar')._internal;
  const asset = (name) => ({ name, size: 1, browser_download_url: `https://example.invalid/${name}` });
  const releases = [
    { tag_name: 'v0.12.0', draft: true, assets: [asset('stellar-client-0.12.0+mc26.2.jar')] },
    { tag_name: 'v0.11.1', prerelease: true, assets: [asset('stellar-client-0.11.1+mc1.21.4.jar')] },
    {
      tag_name: 'v0.11.0',
      assets: [asset('stellar-client-0.11.0+mc26.3.jar'), asset('stellar-client-0.11.0+mc26.3-sources.jar'), asset('stellar-client-0.11.0+mc26.4.jar')],
    },
    { tag_name: 'v0.10.5', assets: [asset('stellar-client-0.10.5.jar'), asset('stellar-client-0.10.5+mc1.21.11.jar')] },
  ];
  const pick = (mc) => {
    const found = releaseAssetFor(releases, mc);
    return found ? `${found.release.tag_name} ${found.asset.name}` : null;
  };
  assert.equal(pick('26.3'), 'v0.11.0 stellar-client-0.11.0+mc26.3.jar');
  assert.equal(pick('26.4'), 'v0.11.0 stellar-client-0.11.0+mc26.4.jar');
  assert.equal(pick('26.4.1'), 'v0.11.0 stellar-client-0.11.0+mc26.4.jar');
  assert.equal(pick('1.21.11'), 'v0.10.5 stellar-client-0.10.5+mc1.21.11.jar');
  // only in a draft or a pre-release: not out yet
  assert.equal(pick('26.2'), null);
  assert.equal(pick('1.21.4'), null);
  assert.equal(pick('1.21.5'), null);
  // an old release with only the un-suffixed jar: that jar is 26.3's
  assert.equal(pick('26.3') && releaseAssetFor([releases[3]], '26.3').asset.name, 'stellar-client-0.10.5.jar');
  box.cleanup();
});

test('the download cache: the newest jar for the picked version, not the newest jar', () => {
  const box = sandbox();
  const stellar = box.load('stellar');
  const { newestCachedJar, jarFits } = stellar._internal;
  const cache = path.join(box.root, 'stellar-mod');
  const old263 = age(stellarJar(path.join(cache, 'stellar-client-0.10.4.jar'), { minecraft: '26.3' }), -300);
  const new263 = age(stellarJar(path.join(cache, 'stellar-client-0.10.5+mc26.3.jar'), { minecraft: '~26.3' }), -200);
  const jar264 = age(stellarJar(path.join(cache, 'stellar-client-0.10.5+mc26.4.jar'), { minecraft: '~26.4' }), -100);
  const jar121 = age(stellarJar(path.join(cache, 'stellar-client-0.10.5+mc1.21.jar'), { minecraft: '>=1.21 <=1.21.1' }), -50);
  assert.equal(newestCachedJar('26.3'), new263);
  assert.equal(newestCachedJar('26.4'), jar264);
  assert.equal(newestCachedJar('26.4.1'), jar264);
  assert.equal(newestCachedJar('1.21.1'), jar121);
  assert.equal(newestCachedJar('1.21.2'), null);
  assert.equal(newestCachedJar('26.2'), null);
  // the old un-suffixed jar is 26.3's, and is used when it is the only one
  assert.equal(jarFits(old263, '26.3'), true);
  fs.rmSync(new263);
  assert.equal(newestCachedJar('26.3'), old263);
  // nothing for the version: knownModJar says so instead of handing out another version's jar
  assert.equal(stellar.knownModJar('26.2'), null);
  box.cleanup();
});

test('a local build (developer mode): the jar built for the picked version', () => {
  const box = sandbox();
  const { pickJar } = box.load('stellar')._internal;
  const libs = path.join(box.root, 'libs');
  const a = age(stellarJar(path.join(libs, 'stellar-client-0.10.5+mc26.3.jar'), { minecraft: '~26.3' }), -100);
  const b = age(stellarJar(path.join(libs, 'stellar-client-0.10.5+mc26.4.jar'), { minecraft: '~26.4' }), -10);
  const all = fs.readdirSync(libs).map((f) => path.join(libs, f));
  assert.equal(pickJar(all, '26.3'), a, 'the 26.4 jar is newer but is not for 26.3');
  assert.equal(pickJar(all, '26.4'), b);
  assert.equal(pickJar(all, '1.21.11'), null);
  box.cleanup();
});

/** A Stellar Client profile on Minecraft `from`, its Stellar jar in place, plus stand-ins for the downloads. */
function profileSetup({ from = '26.3', jars = { '26.3': '~26.3', '26.4': '~26.4' } } = {}) {
  const box = sandbox();
  const instances = box.load('instances');
  const stellar = box.load('stellar');
  let inst = instances.create({ name: 'Stellar Client', mcVersion: from, loader: 'fabric' });
  inst = instances.update(inst.id, { stellar: true, loaderVersion: '0.20.1' });
  const gameDir = instances.dir(inst.id);
  const modsDir = path.join(gameDir, 'mods');
  const target = path.join(modsDir, 'stellar-client.jar');
  const released = {};
  for (const [family, range] of Object.entries(jars)) {
    released[family] = stellarJar(path.join(box.root, 'downloads', `stellar-client-0.10.5+mc${family}.jar`), { minecraft: range });
  }
  const family = box.load('stellar-versions').familyOf;
  fs.copyFileSync(released[family(from)], target);
  const calls = { prepare: 0, via: 0, loader: [] };
  const deps = {
    findModJarFor: async (_progress, mc) => ({ jar: released[family(mc)] || null, offline: false }),
    latestFabricLoader: async (mc) => {
      calls.loader.push(mc);
      return '0.21.0';
    },
    prepare: async () => {
      calls.prepare++;
      return ['prepared'];
    },
    ensureViaFabricPlus: async () => {
      calls.via++;
      return [];
    },
  };
  return { box, instances, stellar, id: inst.id, gameDir, modsDir, target, released, deps, calls };
}

test('switching versions: the jar for the new version replaces the old one, Fabric follows, worlds stay', async () => {
  const t = profileSetup();
  // a world and the player's own mods (not from Modrinth through the launcher)
  fs.mkdirSync(path.join(t.gameDir, 'saves', 'My World'), { recursive: true });
  fs.writeFileSync(path.join(t.gameDir, 'saves', 'My World', 'level.dat'), 'world data');
  writeModJar(path.join(t.modsDir, 'only-263.jar'), { schemaVersion: 1, id: 'only263', version: '1.0.0', depends: { minecraft: '~26.3' } });
  writeModJar(path.join(t.modsDir, 'any-version.jar'), { schemaVersion: 1, id: 'anyver', version: '1.0.0', depends: { minecraft: '*' } });
  writeModJar(path.join(t.modsDir, 'also-264.jar'), { schemaVersion: 1, id: 'also264', version: '1.0.0', depends: { minecraft: '>=26.3' } });
  const savesBefore = snapshot(path.join(t.gameDir, 'saves'));
  const stages = [];

  const result = await t.stellar.setVersion(t.id, '26.4', (p) => stages.push(p.stage), t.deps);
  const inst = t.instances.get(t.id);
  assert.equal(inst.mcVersion, '26.4');
  assert.equal(inst.loaderVersion, '0.21.0');
  assert.deepEqual(t.calls.loader, ['26.4']);
  assert.equal(depOf(t.target), '~26.4', 'the 26.4 jar is in mods/');
  assert.deepEqual(fs.readFileSync(t.target), fs.readFileSync(t.released['26.4']));
  assert.deepEqual(result.warnings, ['only-263.jar'], 'the 26.3-only mod is named; the others run on 26.4');
  assert.ok(fs.existsSync(path.join(t.modsDir, 'only-263.jar')), "the player's mod is left in place");
  assert.equal(t.calls.prepare, 1);
  assert.equal(t.calls.via, 1);
  assert.ok(stages.some((s) => /26\.4/.test(s)));
  assert.deepEqual(snapshot(path.join(t.gameDir, 'saves')), savesBefore, 'worlds are not touched');
  assert.equal(t.stellar.isSwitching(), false);

  // and back down to 26.3
  await t.stellar.setVersion(t.id, '26.3', () => {}, t.deps);
  assert.equal(t.instances.get(t.id).mcVersion, '26.3');
  assert.equal(depOf(t.target), '~26.3');
  t.box.cleanup();
});

test('a patch version uses its family\'s jar', async () => {
  const t = profileSetup();
  await t.stellar.setVersion(t.id, '26.4.1', () => {}, t.deps);
  assert.equal(t.instances.get(t.id).mcVersion, '26.4.1');
  assert.equal(depOf(t.target), '~26.4');
  t.box.cleanup();
});

test('a version with no Stellar jar yet ("coming soon") changes nothing', async () => {
  const t = profileSetup();
  const before = snapshot(t.modsDir);
  await assert.rejects(t.stellar.setVersion(t.id, '1.21.4', () => {}, t.deps), /isn't out yet/);
  assert.equal(t.instances.get(t.id).mcVersion, '26.3');
  assert.deepEqual(snapshot(t.modsDir), before);
  assert.deepEqual(t.calls.loader, []);
  // offline: says so instead
  t.deps.findModJarFor = async () => ({ jar: null, offline: true });
  await assert.rejects(t.stellar.setVersion(t.id, '26.4', () => {}, t.deps), /internet/);
  assert.equal(t.instances.get(t.id).mcVersion, '26.3');
  t.box.cleanup();
});

test('versions Stellar is not made for, and other instances, are refused', async () => {
  const t = profileSetup();
  await assert.rejects(t.stellar.setVersion(t.id, '1.20.1', () => {}, t.deps), /isn't made for Minecraft 1\.20\.1/);
  const other = t.instances.create({ name: 'Mine', mcVersion: '26.3', loader: 'fabric' });
  await assert.rejects(t.stellar.setVersion(other.id, '26.4', () => {}, t.deps), /Only the Stellar Client profile/);
  t.box.cleanup();
});

test('Fabric not reachable: the profile stays on its version with its jar', async () => {
  const t = profileSetup();
  t.deps.latestFabricLoader = async () => {
    throw new TypeError('fetch failed');
  };
  await assert.rejects(t.stellar.setVersion(t.id, '26.4', () => {}, t.deps), /fetch failed/);
  assert.equal(t.instances.get(t.id).mcVersion, '26.3');
  assert.equal(depOf(t.target), '~26.3');
  assert.equal(t.stellar.isSwitching(), false);
  t.box.cleanup();
});

test('before a launch: a Stellar jar for another version never stays in mods/', async () => {
  const restore = offline();
  try {
    // The profile says 26.4 but mods/ has the 26.3 jar, and 26.4 was never downloaded (offline).
    const t = profileSetup({ from: '26.3' });
    t.instances.setVersion(t.id, '26.4', '0.21.0');
    await assert.rejects(t.stellar.prepare(t.id, () => {}), /Couldn't download Stellar Client for Minecraft 26\.4/);
    assert.ok(!fs.existsSync(t.target), 'the 26.3 jar was taken out');
    t.box.cleanup();
  } finally {
    restore();
  }
});

test('the picker list: every version, with the ones that have a jar marked available', async () => {
  const restore = offline();
  try {
    const box = sandbox();
    const stellar = box.load('stellar');
    stellarJar(path.join(box.root, 'stellar-mod', 'stellar-client-0.10.5+mc26.3.jar'), { minecraft: '~26.3' });
    const releases = [{ tag_name: 'v0.11.0', assets: [{ name: 'stellar-client-0.11.0+mc26.4.jar', size: 1 }] }];
    const info = await stellar.versionsInfo({ fetchReleases: async () => releases });
    assert.equal(info.current, '26.3');
    assert.equal(info.offline, false);
    const available = info.versions.filter((v) => v.available).map((v) => v.version);
    assert.deepEqual(available, ['26.4.1', '26.4', '26.3']);
    assert.equal(info.versions.find((v) => v.version === '1.21.10').family, '1.21.9');
    // offline: only what is on this PC
    const off = await stellar.versionsInfo();
    assert.equal(off.offline, true);
    assert.deepEqual(off.versions.filter((v) => v.available).map((v) => v.version), ['26.3']);
    box.cleanup();
  } finally {
    restore();
  }
});
