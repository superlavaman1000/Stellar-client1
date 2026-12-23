// Mods from Modrinth (main/modrinth.js) and the daily update of the performance mods (main/optimizations.js
// autoUpdate): nothing gets lost when installs overlap, releases win over betas, and an update only replaces a jar
// when the profile still loads with it. Modrinth is a stand-in for fetch; nothing goes online.
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { sandbox, writeModJar, stellarJar, snapshot, hold } = require('./helpers');

const sha1 = (data) => crypto.createHash('sha1').update(data).digest('hex');
const IDS = { 'fabric-api': 'P7dR8mSH', sodium: 'AANobbMI', lithium: 'gvQqBUqZ', moreculling: '51shyZVL', 'sodium-extra': 'PtjYWJkn', iris: 'YL57xq9U', flashback: '4das1Fjq' };
const MOD_IDS = { 'fabric-api': 'fabric-api', flashback: 'flashback' };

/**
 * A made-up Modrinth. publish(slug, number, { type, day, mc, depends, breaks, deps }) adds a version; the newest
 * day comes first, like Modrinth lists them. slow: ms every download takes.
 */
function modrinthStub() {
  const all = []; // { slug, version, jar }
  const net = { up: true, slow: 0, asked: [], broken: new Set() };
  const publish = (slug, number, { type = 'release', day = 1, mc = ['26.3'], depends = {}, breaks = {}, deps = [], modId } = {}) => {
    const zip = new AdmZip();
    zip.addFile('fabric.mod.json', Buffer.from(JSON.stringify({ schemaVersion: 1, id: modId || MOD_IDS[slug] || slug, version: number, depends, breaks })));
    const jar = zip.toBuffer();
    const filename = `${slug}-${number}.jar`;
    const version = {
      id: `${slug}@${number}`, project_id: IDS[slug], version_number: number, version_type: type, game_versions: mc,
      date_published: new Date(Date.UTC(2026, 10, day)).toISOString(),
      dependencies: deps.map((d) => ({ dependency_type: 'required', project_id: IDS[d] })),
      files: [{ primary: true, filename, size: jar.length, url: `https://cdn.modrinth.com/data/${IDS[slug]}/versions/x/${filename}`, hashes: { sha1: sha1(jar) } }],
    };
    all.push({ slug, version, jar });
    all.sort((a, b) => Date.parse(b.version.date_published) - Date.parse(a.version.date_published));
    return version;
  };
  const answer = (url, init) => {
    const u = new URL(url);
    if (u.host === 'cdn.modrinth.com') {
      const hit = all.find((a) => a.version.files[0].url === url);
      return net.broken.has(hit.slug) ? Buffer.from('damaged') : hit.jar;
    }
    const body = init.body ? JSON.parse(init.body) : null;
    const of = (hash) => all.find((a) => a.version.files[0].hashes.sha1 === hash);
    if (u.pathname === '/v2/version_files') return Object.fromEntries(body.hashes.map((h) => [h, of(h)?.version]).filter(([, v]) => v));
    if (u.pathname === '/v2/version_files/update') {
      const next = (h) => of(h) && all.find((a) => a.slug === of(h).slug && a.version.game_versions.includes(body.game_versions[0]) && (!body.version_types || body.version_types.includes(a.version.version_type)))?.version;
      return Object.fromEntries(body.hashes.map((h) => [h, next(h)]).filter(([, v]) => v));
    }
    const m = /^\/v2\/project\/([^/]+)(\/version)?$/.exec(u.pathname);
    const slug = m && Object.keys(IDS).find((s) => s === m[1] || IDS[s] === m[1]);
    if (!slug) return null;
    if (!m[2]) return { id: IDS[slug], slug, title: slug, icon_url: null };
    const mc = JSON.parse(u.searchParams.get('game_versions') || 'null');
    return all.filter((a) => a.slug === slug && (!mc || a.version.game_versions.includes(mc[0]))).map((a) => a.version);
  };
  const fetch = async (url, init = {}) => {
    net.asked.push(url);
    if (!net.up) throw new TypeError('fetch failed');
    if (net.slow && url.includes('cdn.')) await new Promise((r) => setTimeout(r, net.slow));
    const out = answer(url, init);
    if (out === null) return new Response('no', { status: 404 });
    return new Response(Buffer.isBuffer(out) ? out : JSON.stringify(out));
  };
  return { publish, net, fetch };
}

function setup({ stellar = true } = {}) {
  const box = sandbox();
  const instances = box.load('instances');
  const modrinth = box.load('modrinth');
  const opt = box.load('optimizations');
  opt._resetCache();
  let inst = instances.create({ name: 'Stellar Client', mcVersion: '26.3', loader: 'fabric' });
  inst = instances.update(inst.id, { stellar, loaderVersion: '0.20.1' });
  const mr = modrinthStub();
  const before = global.fetch;
  global.fetch = mr.fetch;
  const modsDir = path.join(instances.dir(inst.id), 'mods');
  return {
    ...mr, box, instances, modrinth, opt, id: inst.id, modsDir,
    files: () => fs.readdirSync(modsDir).sort(),
    versions: () => Object.fromEntries(Object.values(instances.get(inst.id).mods || {}).map((m) => [m.slug, m.versionNumber])),
    /** The last check was this many hours ago. */
    checked: (hours, ok = true) => instances.set(inst.id, { modUpdates: { at: Date.now() - hours * 3600000, ok } }),
    done: () => {
      global.fetch = before;
      box.cleanup();
    },
  };
}

test('newestOf: a release before a newer beta, a beta before a newer alpha', () => {
  const box = sandbox();
  const { newestOf } = box.load('modrinth');
  const v = (id, version_type) => ({ id, version_type });
  assert.equal(newestOf([v(1, 'alpha'), v(2, 'beta'), v(3, 'release'), v(4, 'release')]).id, 3);
  assert.equal(newestOf([v(1, 'alpha'), v(2, 'beta')]).id, 2);
  assert.equal(newestOf([v(1, 'alpha')]).id, 1);
  assert.equal(newestOf([]), null);
  assert.equal(newestOf(null), null);
  box.cleanup();
});

test('installs at the same time all stay in the profile\'s list, with one copy of what they share', async () => {
  const t = setup();
  try {
    t.publish('fabric-api', '1.0');
    for (const slug of ['sodium', 'lithium', 'moreculling']) t.publish(slug, '1.0', { deps: ['fabric-api'] });
    t.net.slow = 30;
    const added = await Promise.all(['sodium', 'lithium', 'moreculling'].map((s) => t.modrinth.installMod(t.id, s)));
    assert.deepEqual(Object.keys(t.versions()).sort(), ['fabric-api', 'lithium', 'moreculling', 'sodium']);
    assert.deepEqual(t.files(), ['fabric-api-1.0.jar', 'lithium-1.0.jar', 'moreculling-1.0.jar', 'sodium-1.0.jar']);
    assert.equal(added.flat().filter((m) => m.slug === 'fabric-api').length, 1);
    assert.deepEqual(added.map((a) => a[0].slug), ['sodium', 'lithium', 'moreculling'], 'the mod asked for comes first');
    assert.deepEqual(fs.readdirSync(path.join(t.box.root, 'cache', 'mod-staging')), []);
  } finally {
    t.done();
  }
});

test('an install takes the release, not the newer beta; a version with only a beta still installs', async () => {
  const t = setup();
  try {
    t.publish('sodium', '0.9.3', { day: 1 });
    t.publish('sodium', '0.9.4-beta.1', { day: 2, type: 'beta' });
    t.publish('moreculling', '1.10.0-beta.1', { type: 'beta' });
    await t.modrinth.installMod(t.id, 'sodium');
    await t.modrinth.installMod(t.id, 'moreculling');
    assert.deepEqual(t.versions(), { sodium: '0.9.3', moreculling: '1.10.0-beta.1' });
    // the tab says so, and doesn't recommend a beta
    const info = await t.opt.info(t.id, { fetchProjects: async () => [] });
    const row = (slug) => info.mods.find((m) => m.slug === slug);
    assert.deepEqual([row('sodium').channel, row('sodium').recommended], ['', true]);
    assert.deepEqual([row('moreculling').channel, row('moreculling').recommended], ['beta', false]);
    await assert.rejects(t.modrinth.installMod(t.id, 'lithium'), (e) => e.noBuild === true);
  } finally {
    t.done();
  }
});

test('a download that comes through damaged leaves the profile as it was', async () => {
  const t = setup();
  try {
    t.publish('sodium', '0.9.3');
    await t.modrinth.installMod(t.id, 'sodium');
    t.publish('sodium', '0.9.4', { day: 2 });
    t.net.broken.add('sodium');
    await assert.rejects(t.modrinth.installMod(t.id, 'sodium'), /Checksum/);
    assert.deepEqual(t.files(), ['sodium-0.9.3.jar']);
    assert.deepEqual(t.versions(), { sodium: '0.9.3' });
  } finally {
    t.done();
  }
});

test('Check for updates: newer releases only, never back from a newer beta, and the new jar replaces the old one', async () => {
  const t = setup();
  try {
    t.publish('sodium', '0.9.3', { day: 1 });
    t.publish('lithium', '1.0', { day: 1 });
    t.publish('iris', '1.0', { day: 5, type: 'beta' });
    for (const s of ['sodium', 'lithium', 'iris']) await t.modrinth.installMod(t.id, s);
    t.publish('sodium', '0.9.4-beta.1', { day: 2, type: 'beta' });
    t.publish('lithium', '1.1', { day: 3 });
    t.publish('iris', '0.9', { day: 2 }); // a release older than the beta that is installed
    t.modrinth.setModEnabled(t.id, 'lithium-1.0.jar', false);
    let updates = await t.modrinth.checkUpdates(t.id);
    assert.deepEqual(updates.map((u) => `${u.title} ${u.to}`), ['lithium 1.1']);
    assert.equal(await t.modrinth.applyUpdates(t.id, updates), 1);
    assert.deepEqual(t.files(), ['iris-1.0.jar', 'lithium-1.1.jar.disabled', 'sodium-0.9.3.jar'], 'a mod that is off stays off');
    assert.equal(t.versions().lithium, '1.1');

    // no release at all: a newer beta is an update
    const only = t.publish('moreculling', '1.0-beta.1', { type: 'beta' });
    await t.modrinth.installMod(t.id, 'moreculling');
    t.publish('moreculling', '1.0-beta.2', { type: 'beta', day: 4 });
    updates = await t.modrinth.checkUpdates(t.id);
    assert.deepEqual(updates.map((u) => u.to), ['1.0-beta.2'], only.id);
  } finally {
    t.done();
  }
});

test('autoUpdate: performance mods and Fabric API move to the newest release, once a day, old jars kept aside', async () => {
  const t = setup();
  try {
    t.publish('fabric-api', '1.0');
    t.publish('sodium', '0.9.3', { deps: ['fabric-api'] });
    t.publish('iris', '1.0');
    for (const s of ['sodium', 'iris']) await t.modrinth.installMod(t.id, s);
    t.publish('fabric-api', '1.1', { day: 2 });
    t.publish('sodium', '0.9.4', { day: 2, depends: { 'fabric-api': '>=1.1' } });
    t.publish('sodium', '0.9.5-beta.1', { day: 3, type: 'beta' });
    t.publish('iris', '1.1', { day: 2 });
    const notes = await t.opt.autoUpdate(t.id);
    assert.match(notes.join(), /Updated Fabric API to 1\.1, Sodium to 0\.9\.4/);
    assert.deepEqual(t.versions(), { 'fabric-api': '1.1', sodium: '0.9.4', iris: '1.0' }, 'the player\'s other mods are theirs to update');
    assert.deepEqual(t.files(), ['fabric-api-1.1.jar', 'iris-1.0.jar', 'sodium-0.9.4.jar']);
    assert.deepEqual(fs.readdirSync(path.join(t.instances.dir(t.id), 'stellar-backups', 'auto-update')).sort(), ['fabric-api-1.0.jar', 'sodium-0.9.3.jar']);

    t.publish('sodium', '0.9.6', { day: 4 });
    t.net.asked.length = 0;
    t.checked(23);
    assert.deepEqual(await t.opt.autoUpdate(t.id), []);
    assert.deepEqual(t.net.asked, [], 'not twice in a day');
    t.checked(25);
    await t.opt.autoUpdate(t.id);
    assert.equal(t.versions().sodium, '0.9.6');
  } finally {
    t.done();
  }
});

test('autoUpdate leaves alone what is pinned, switched off, added by hand or swapped by the player', async () => {
  const t = setup();
  try {
    for (const s of ['sodium', 'lithium', 'moreculling', 'sodium-extra', 'fabric-api']) t.publish(s, '1.0');
    for (const s of ['sodium', 'lithium', 'moreculling', 'sodium-extra']) await t.modrinth.installMod(t.id, s);
    for (const s of ['sodium', 'lithium', 'moreculling', 'sodium-extra', 'fabric-api']) t.publish(s, '1.1', { day: 2 });
    t.opt.setPinned(t.id, 'sodium', true);
    t.modrinth.setModEnabled(t.id, 'lithium-1.0.jar', false);
    fs.rmSync(path.join(t.modsDir, 'moreculling-1.0.jar')); // deleted by hand
    writeModJar(path.join(t.modsDir, 'sodium-extra-1.0.jar'), { schemaVersion: 1, id: 'sodium-extra', version: '1.0-mine' }); // another jar under the same name
    writeModJar(path.join(t.modsDir, 'my-api.jar'), { schemaVersion: 1, id: 'fabric-api', version: '1.0' });
    const before = t.files();
    await t.opt.autoUpdate(t.id);
    assert.deepEqual(t.files(), before);
    assert.equal(t.instances.get(t.id).modUpdates.ok, true);
    let row = (await t.opt.info(t.id, { fetchProjects: async () => [] })).mods.find((m) => m.slug === 'sodium');
    assert.deepEqual([row.canPin, row.pinned], [true, true]);

    // the pin outlives an update by hand, and can be taken off again
    await t.modrinth.applyUpdates(t.id, await t.modrinth.checkUpdates(t.id).then((l) => l.filter((u) => u.title === 'sodium')));
    assert.equal(t.versions().sodium, '1.1');
    t.publish('sodium', '1.2', { day: 3 });
    t.checked(25);
    await t.opt.autoUpdate(t.id);
    assert.equal(t.versions().sodium, '1.1');
    t.opt.setPinned(t.id, 'sodium', false);
    t.checked(25);
    await t.opt.autoUpdate(t.id);
    assert.equal(t.versions().sodium, '1.2');
    assert.throws(() => t.opt.setPinned(t.id, 'dynamic-fps', true), /installed/);
  } finally {
    t.done();
  }
});

test('autoUpdate: an update that would stop the profile from loading waits, the others still go in', async () => {
  const t = setup();
  try {
    t.publish('sodium', '0.9.3');
    t.publish('sodium-extra', '0.9.3', { depends: { sodium: '0.9.3' } });
    t.publish('iris', '1.0', { depends: { sodium: '0.9.3' } });
    t.publish('lithium', '1.0');
    t.publish('fabric-api', '1.0');
    for (const s of ['sodium', 'sodium-extra', 'lithium', 'iris', 'fabric-api']) await t.modrinth.installMod(t.id, s);
    t.publish('sodium', '0.9.4', { day: 2 });
    t.publish('sodium-extra', '0.9.4', { day: 2, depends: { sodium: '0.9.4' } });
    t.publish('lithium', '1.1', { day: 2 });
    t.publish('fabric-api', '1.1', { day: 2, depends: { fabricloader: '>=0.30' } });
    // Iris (the player's) wants the old Sodium, so Sodium waits and Sodium Extra with it; the loader is too old for Fabric API
    const notes = await t.opt.autoUpdate(t.id);
    assert.deepEqual(t.versions(), { sodium: '0.9.3', 'sodium-extra': '0.9.3', iris: '1.0', lithium: '1.1', 'fabric-api': '1.0' });
    assert.match(notes.join('\n'), /Not updated yet.*Fabric API 1\.1, Sodium 0\.9\.4, Sodium Extra 0\.9\.4/);
    // without Iris both go together
    t.modrinth.removeMod(t.id, IDS.iris);
    t.checked(25);
    await t.opt.autoUpdate(t.id);
    assert.equal(t.versions().sodium, '0.9.4');
    assert.equal(t.versions()['sodium-extra'], '0.9.4');
  } finally {
    t.done();
  }
});

test('autoUpdate: offline, damaged or not the mod it should be: the old jar stays and Play goes on', async () => {
  const t = setup();
  try {
    for (const s of ['sodium', 'lithium', 'moreculling']) {
      t.publish(s, '1.0');
      await t.modrinth.installMod(t.id, s);
    }
    t.net.up = false;
    let notes = await t.opt.autoUpdate(t.id);
    assert.match(notes.join(), /Couldn't check/);
    assert.equal(t.instances.get(t.id).modUpdates.ok, false);
    t.net.asked.length = 0;
    assert.deepEqual(await t.opt.autoUpdate(t.id), [], 'not again on the very next Play');
    assert.deepEqual(t.net.asked, []);

    t.net.up = true;
    t.publish('sodium', '1.1', { day: 2 });
    t.publish('lithium', '1.1', { day: 2 });
    t.publish('moreculling', '1.1', { day: 2, modId: 'something-else' });
    t.net.broken.add('sodium');
    t.checked(2, false);
    notes = await t.opt.autoUpdate(t.id);
    assert.deepEqual(t.versions(), { sodium: '1.0', lithium: '1.1', moreculling: '1.0' });
    assert.deepEqual(t.files(), ['lithium-1.1.jar', 'moreculling-1.0.jar', 'sodium-1.0.jar']);
    assert.equal(t.instances.get(t.id).modUpdates.ok, false, 'the rest is tried again in an hour, not tomorrow');
  } finally {
    t.done();
  }
});

test('Looks and extras: off by default, not part of the recommended set or the updates, installed when asked for', async () => {
  const t = setup();
  try {
    const looks = t.opt.CATALOG.filter((m) => m.group === 'looks');
    assert.deepEqual(looks.map((m) => [m.slug, m.projectId]), [['flashback', '4das1Fjq'], ['not-enough-animations', 'MPCX6s5C'], ['3dskinlayers', 'zV5r3pPn']]);
    for (const m of looks) assert.ok(m.license && m.what && !m.core && !m.recommended, m.slug);
    t.publish('fabric-api', '1.0');
    t.publish('flashback', '0.49', { deps: ['fabric-api'] });
    const row = async () => (await t.opt.info(t.id, { fetchProjects: async () => [] })).mods.find((m) => m.slug === 'flashback');
    assert.deepEqual([(await row()).group, (await row()).enabled, (await row()).comesOnPlay], ['looks', false, false]);
    await t.opt.set(t.id, 'flashback', true);
    assert.deepEqual(t.files(), ['fabric-api-1.0.jar', 'flashback-0.49.jar']);
    t.publish('flashback', '0.50', { day: 2 });
    await t.opt.autoUpdate(t.id);
    assert.equal(t.versions().flashback, '0.49');
    await t.opt.set(t.id, 'flashback', false);
    assert.deepEqual(t.files(), ['fabric-api-1.0.jar']);
  } finally {
    t.done();
  }
});

test('Play on the Stellar profile: missing mods install together, a hand-added one is not doubled, no build is remembered', async () => {
  const t = setup();
  try {
    const stellar = t.box.load('stellar');
    stellarJar(path.join(t.modsDir, 'stellar-client.jar'));
    writeModJar(path.join(t.modsDir, 'my-lithium.jar'), { schemaVersion: 1, id: 'lithium', version: '1' });
    t.publish('fabric-api', '1.0');
    t.publish('sodium', '1.0', { deps: ['fabric-api'] });
    t.publish('lithium', '1.0');
    await stellar.prepare(t.id, () => {});
    assert.deepEqual(t.files(), ['fabric-api-1.0.jar', 'my-lithium.jar', 'sodium-1.0.jar', 'stellar-client.jar']);
    assert.ok(!t.net.asked.some((u) => u.includes('/project/lithium')));
    // The next Play: only GitHub is asked (404 here, so it counts as offline).
    t.net.asked.length = 0;
    await stellar.prepare(t.id, () => {});
    // mods this made-up Modrinth has never heard of (404) are looked for again; that is not "no build"
    assert.ok(!t.net.asked.some((u) => /sodium|fabric-api/.test(u)));
  } finally {
    t.done();
  }
});

test('"no build for this version" is remembered for some hours, and forgotten when the tab finds one', async () => {
  const t = setup();
  try {
    const stellar = t.box.load('stellar');
    stellarJar(path.join(t.modsDir, 'stellar-client.jar'));
    t.publish('fabric-api', '1.0');
    t.publish('sodium', '1.0', { mc: ['26.2'] });
    const asked = () => t.net.asked.filter((u) => u.includes('/project/sodium')).length;
    await stellar.prepare(t.id, () => {});
    assert.ok(asked() > 0);
    t.net.asked.length = 0;
    await stellar.prepare(t.id, () => {});
    assert.equal(asked(), 0);
    t.publish('sodium', '1.1', { day: 2 });
    await t.opt.info(t.id, { fetchProjects: async () => [] });
    await stellar.prepare(t.id, () => {});
    assert.equal(t.versions().sodium, '1.1');
  } finally {
    t.done();
  }
});

/** Sodium and Sodium Extra 0.9.3, which only go together, and 0.9.4 of both waiting on Modrinth. */
async function pairWithUpdate(t) {
  t.publish('sodium', '0.9.3');
  t.publish('sodium-extra', '0.9.3', { depends: { sodium: '0.9.3' } });
  for (const s of ['sodium', 'sodium-extra']) await t.modrinth.installMod(t.id, s);
  t.publish('sodium', '0.9.4', { day: 2 });
  t.publish('sodium-extra', '0.9.4', { day: 2, depends: { sodium: '0.9.4' } });
}

test('autoUpdate: a virus scanner that holds the fresh downloads doesn\'t keep them out', async () => {
  const t = setup();
  const releases = [];
  try {
    await pairWithUpdate(t);
    const stage = async (...args) => {
      const got = await t.modrinth.stage(...args);
      releases.unshift(hold(got.staged));
      return got;
    };
    const notes = await t.opt.autoUpdate(t.id, () => {}, { stage });
    assert.match(notes.join(), /^Updated .*Sodium to 0\.9\.4/);
    assert.deepEqual(t.files(), ['sodium-0.9.4.jar', 'sodium-extra-0.9.4.jar']);
    assert.deepEqual(t.versions(), { sodium: '0.9.4', 'sodium-extra': '0.9.4' });
    assert.equal(t.instances.get(t.id).modUpdates.ok, true);
  } finally {
    for (const release of releases) release();
    t.done();
  }
});

for (const held of ['sodium-0.9.3.jar', 'sodium-extra-0.9.3.jar']) {
  test(`autoUpdate: ${held} held by another program: nothing at all changes, and Play goes on`, async () => {
    const t = setup();
    let release = () => {};
    try {
      await pairWithUpdate(t);
      const before = snapshot(t.modsDir);
      const list = t.instances.get(t.id).mods;
      release = hold(path.join(t.modsDir, held));
      const notes = await t.opt.autoUpdate(t.id);
      assert.deepEqual(snapshot(t.modsDir), before);
      assert.deepEqual(t.instances.get(t.id).mods, list);
      assert.ok(notes.join().includes(held), notes.join());
      assert.equal(t.instances.get(t.id).modUpdates.ok, false);
      assert.equal(await t.box.load('modcheck').precheck(t.id, { javaMajor: 25 }), null, 'the mod check lets it start');

      release();
      release = () => {};
      t.checked(2, false);
      await t.opt.autoUpdate(t.id);
      assert.deepEqual(t.versions(), { sodium: '0.9.4', 'sodium-extra': '0.9.4' });
      assert.deepEqual(t.files(), ['sodium-0.9.4.jar', 'sodium-extra-0.9.4.jar']);
    } finally {
      release();
      t.done();
    }
  });
}

test('whatever can\'t be written half way through an update, the mods folder matches the profile\'s list', async () => {
  const t = setup();
  const real = { copyFileSync: fs.copyFileSync, renameSync: fs.renameSync, rmSync: fs.rmSync, openSync: fs.openSync };
  const refuse = (name, when) => {
    fs[name] = (...args) => {
      if (when(...args)) throw Object.assign(new Error(`EPERM: ${name}`), { code: 'EPERM', path: String(args[0]) });
      return real[name](...args);
    };
  };
  try {
    await pairWithUpdate(t);
    const before = snapshot(t.modsDir);
    const matches = () => {
      const mods = Object.values(t.instances.get(t.id).mods);
      assert.deepEqual(t.files().filter((f) => f.endsWith('.jar')), mods.map((m) => m.filename).sort());
      for (const m of mods) assert.ok(m.filename.endsWith(`-${m.versionNumber}.jar`));
    };
    const update = async () => {
      t.checked(2, false);
      await t.opt.autoUpdate(t.id);
    };

    // the second jar can't get its name
    const last = path.join(t.modsDir, 'sodium-extra-0.9.4.jar');
    refuse('renameSync', (_from, to) => to === last);
    refuse('copyFileSync', (_from, to) => to === last);
    await update();
    matches();
    assert.deepEqual(snapshot(t.modsDir), before);

    // and the first new one can't be taken out again either: then it stays, and the list says so
    refuse('rmSync', (p) => p === path.join(t.modsDir, 'sodium-0.9.4.jar'));
    await update();
    matches();
    assert.deepEqual(t.versions(), { sodium: '0.9.4', 'sodium-extra': '0.9.3' });
    Object.assign(fs, real);
    await update();
    matches();
    assert.deepEqual(t.files(), ['sodium-0.9.4.jar', 'sodium-extra-0.9.4.jar'], 'and nothing is left lying around');

    // the profile's list itself can't be saved
    t.publish('sodium', '0.9.5', { day: 3 });
    const now = snapshot(t.modsDir);
    const list = path.join(t.instances.dir(t.id), 'instance.json');
    refuse('renameSync', (_from, to) => to === list);
    refuse('openSync', (p, flags) => p === list && flags === 'r+');
    await assert.rejects(t.modrinth.installMod(t.id, 'sodium'), /instance\.json can't be replaced/);
    Object.assign(fs, real);
    matches();
    assert.deepEqual(snapshot(t.modsDir), now);
  } finally {
    Object.assign(fs, real);
    t.done();
  }
});

test('updates by hand and the mod check\'s fixes: a held jar stays as it was, and the error names it', async () => {
  const t = setup();
  let release = () => {};
  try {
    t.publish('sodium', '0.9.3');
    await t.modrinth.installMod(t.id, 'sodium');
    const own = t.publish('lithium', '1.0');
    fs.writeFileSync(path.join(t.modsDir, 'mine.jar'), Buffer.from(await (await t.fetch(own.files[0].url)).arrayBuffer()));
    const next = t.publish('sodium', '0.9.4', { day: 2 });
    t.publish('lithium', '1.1', { day: 2 });
    const updates = await t.modrinth.checkUpdates(t.id);
    const apply = (title) => t.modrinth.applyUpdates(t.id, updates.filter((u) => u.title === title));
    const file = next.files[0];
    const spec = { projectId: IDS.sodium, slug: 'sodium', versionId: next.id, versionNumber: '0.9.4', url: file.url, sha1: file.hashes.sha1, size: file.size, filename: file.filename, file: 'sodium-0.9.3.jar' };
    const backup = path.join(t.box.root, 'aside');
    const fix = () => t.modrinth.installVersion(t.id, spec, backup);
    const before = snapshot(t.modsDir);
    for (const [name, run] of [['mine.jar', () => apply('mine')], ['sodium-0.9.3.jar', () => apply('sodium')], ['sodium-0.9.3.jar', fix]]) {
      release = hold(path.join(t.modsDir, name));
      await assert.rejects(run(), (err) => err.message.startsWith(name));
      release();
      release = () => {};
      assert.deepEqual(snapshot(t.modsDir), before);
      assert.deepEqual(t.versions(), { sodium: '0.9.3' });
    }
    await fix();
    await apply('mine');
    assert.deepEqual(t.files(), ['lithium-1.1.jar', 'sodium-0.9.4.jar']);
    assert.deepEqual(fs.readdirSync(backup), ['sodium-0.9.3.jar'], 'the mod check keeps the jar it replaced');
    assert.deepEqual(t.versions(), { sodium: '0.9.4' });
  } finally {
    release();
    t.done();
  }
});

test('Play after a version switch: a held jar of another mod waits for the next Play instead of stopping this one', async () => {
  const t = setup();
  let release = () => {};
  try {
    const stellar = t.box.load('stellar');
    stellarJar(path.join(t.modsDir, 'stellar-client.jar'));
    t.publish('fabric-api', '1.0');
    t.publish('iris', '1.0', { mc: ['26.2', '26.3'] });
    await t.modrinth.installMod(t.id, 'iris');
    t.publish('iris', '1.1', { day: 2 });
    t.instances.set(t.id, { stellarMovedFrom: '26.2' });
    release = hold(path.join(t.modsDir, 'iris-1.0.jar'));
    await stellar.prepare(t.id, () => {});
    assert.equal(t.versions().iris, '1.0');
    assert.ok(t.files().includes('iris-1.0.jar'));
    release();
    release = () => {};
    await stellar.prepare(t.id, () => {});
    assert.equal(t.versions().iris, '1.1');
    assert.equal(t.instances.get(t.id).stellarMovedFrom, null);
  } finally {
    release();
    t.done();
  }
});

test('Play on the Stellar profile: a Fabric API the player added is not doubled by a mod that needs it', async () => {
  const t = setup();
  try {
    const stellar = t.box.load('stellar');
    stellarJar(path.join(t.modsDir, 'stellar-client.jar'));
    writeModJar(path.join(t.modsDir, 'my-fabric-api.jar'), { schemaVersion: 1, id: 'fabric-api', version: '1.0' });
    t.publish('fabric-api', '1.0');
    t.publish('sodium', '1.0', { deps: ['fabric-api'] });
    await stellar.prepare(t.id, () => {});
    assert.deepEqual(t.files(), ['my-fabric-api.jar', 'sodium-1.0.jar', 'stellar-client.jar']);
    assert.deepEqual(t.versions(), { sodium: '1.0' });
    assert.equal(await t.box.load('modcheck').precheck(t.id, { javaMajor: 25 }), null);

    // one that is off doesn't count: Sodium needs a Fabric API that loads
    t.modrinth.removeMod(t.id, IDS.sodium);
    t.modrinth.setModEnabled(t.id, 'my-fabric-api.jar', false);
    await t.modrinth.installMod(t.id, 'sodium');
    assert.deepEqual(t.versions(), { sodium: '1.0', 'fabric-api': '1.0' });
  } finally {
    t.done();
  }
});

test('"Launch anyway" outlives the daily update, but not a new mod for another version', async () => {
  const t = setup();
  try {
    const modcheck = t.box.load('modcheck');
    const check = () => modcheck.precheck(t.id, { javaMajor: 25 });
    t.publish('sodium', '1.0');
    await t.modrinth.installMod(t.id, 'sodium');
    /** The player drops in a jar Modrinth lists for 26.2 only, though there is one for 26.3. */
    const dropIn = async (slug) => {
      const old = t.publish(slug, '1.0', { mc: ['26.2'] });
      t.publish(slug, '1.1', { day: 2 });
      fs.writeFileSync(path.join(t.modsDir, `${slug}-1.0.jar`), Buffer.from(await (await t.fetch(old.files[0].url)).arrayBuffer()));
    };
    await dropIn('iris');
    assert.match((await check()).items[0].text, /iris.*26\.2, not 26\.3/);
    assert.ok(modcheck.accept(t.id));
    assert.equal(await check(), null);

    t.publish('sodium', '1.1', { day: 2 });
    await t.opt.autoUpdate(t.id);
    assert.equal(t.versions().sodium, '1.1');
    assert.equal(await check(), null, 'the player changed nothing');
    assert.equal((await modcheck.run(t.id, { javaMajor: 25 })).ok, false, 'asked for by hand, the check still tells');

    await dropIn('moreculling');
    assert.match((await check()).items.map((i) => i.text).join(), /moreculling/);
  } finally {
    t.done();
  }
});

test('a modpack that names a path as its Minecraft or Fabric version is refused, and touches nothing', async () => {
  const t = setup();
  try {
    const pack = async (minecraft, loader) => {
      const zip = new AdmZip();
      zip.addFile('modrinth.index.json', Buffer.from(JSON.stringify({ files: [], dependencies: { minecraft, 'fabric-loader': loader } })));
      const data = zip.toBuffer();
      const version = { id: 'v', version_type: 'release', files: [{ primary: true, filename: 'p.mrpack', url: 'https://cdn.modrinth.com/p', size: data.length }] };
      global.fetch = async (url) => new Response(url.includes('cdn.') ? data : JSON.stringify(url.includes('/version') ? [version] : { id: 'p', title: 'Nice Pack' }));
      return t.modrinth.installModpack('p');
    };
    for (const [mc, loader] of [['../settings', '0.20.1'], ['26.3', '/../../../settings'], [{ a: 1 }, '0.20.1']]) await assert.rejects(pack(mc, loader), /broken/);
    assert.equal(t.instances.list().length, 1, 'no half-made profile');
    const made = await pack('1.21.1', '0.16.9');
    assert.deepEqual([made.mcVersion, made.loaderVersion], ['1.21.1', '0.16.9']);
  } finally {
    t.done();
  }
});

test('Play on the Stellar profile goes on when its Stellar jar is held open by another program', async () => {
  const t = setup();
  let release = () => {};
  try {
    const stellar = t.box.load('stellar');
    const target = path.join(t.modsDir, 'stellar-client.jar');
    stellarJar(target, { version: '1.0' });
    stellarJar(path.join(t.box.root, 'stellar-mod', 'stellar-client-1.1.jar'), { version: '1.1' });
    t.publish('fabric-api', '1.0');
    const before = fs.readFileSync(target);
    release = hold(target, { write: false });
    assert.match((await stellar.prepare(t.id, () => {})).join(), /couldn't be renewed/);
    release();
    assert.deepEqual(fs.readFileSync(target), before);
    await stellar.prepare(t.id, () => {});
    assert.notDeepEqual(fs.readFileSync(target), before);
  } finally {
    release();
    t.done();
  }
});
