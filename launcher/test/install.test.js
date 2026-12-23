// Installing a version (main/install.js, java.js, versions.js): Java, libraries and assets together with honest
// progress, a launch without internet once everything is there, and native libraries that a running game uses.
// Mojang is a stand-in for fetch; nothing goes online.
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { sandbox, snapshot } = require('./helpers');

const sha1 = (data) => crypto.createHash('sha1').update(data).digest('hex');
const COMPONENT = 'java-runtime-test';

function zipOf(files) {
  const zip = new AdmZip();
  for (const [name, text] of Object.entries(files)) zip.addFile(name, Buffer.from(text));
  return zip.toBuffer();
}

/** Minecraft "1.18-test" as Mojang would serve it: url -> bytes, plus what was asked and how much at once. */
function mojang({ natives = { 'lwjgl.dll': 'native one', 'META-INF/MANIFEST.MF': 'x' } } = {}) {
  const files = new Map();
  const add = (url, data) => {
    files.set(url, Buffer.from(data));
    return { url, sha1: sha1(data), size: Buffer.byteLength(data) };
  };
  const json = (url, value) => add(url, JSON.stringify(value));
  const objects = {};
  for (let i = 0; i < 40; i++) {
    const data = `asset ${i}`;
    const hash = sha1(data);
    objects[`minecraft/sounds/${i}.ogg`] = { hash, size: data.length };
    add(`https://resources.download.minecraft.net/${hash.slice(0, 2)}/${hash}`, data);
  }
  const nativeJar = zipOf(natives);
  const version = {
    id: '1.18-test',
    type: 'release',
    javaVersion: { component: COMPONENT, majorVersion: 17 },
    assetIndex: { id: 'test', ...json('https://meta/assets.json', { objects }) },
    downloads: { client: add('https://meta/client.jar', 'the client') },
    libraries: [
      { name: 'a:lib:1', downloads: { artifact: { path: 'a/lib/1/lib-1.jar', ...add('https://meta/lib.jar', 'a library') } } },
      {
        name: 'a:native:1',
        natives: { windows: 'natives', linux: 'natives', osx: 'natives' },
        extract: { exclude: ['META-INF/'] },
        downloads: { classifiers: { natives: { path: 'a/native/1/native-1.jar', url: 'https://meta/native.jar', sha1: sha1(nativeJar), size: nativeJar.length } } },
      },
    ],
  };
  files.set('https://meta/native.jar', nativeJar);
  json('https://meta/version.json', version);
  json('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json', { versions: [{ id: '1.18-test', type: 'release', url: 'https://meta/version.json' }] });
  const runtime = json('https://meta/java.json', {
    files: { bin: { type: 'directory' }, 'bin/javaw.exe': { type: 'file', executable: true, downloads: { raw: add('https://meta/javaw.exe', 'java') } } },
  });
  const list = {};
  for (const p of ['windows-x64', 'windows-arm64', 'windows-x86', 'mac-os', 'mac-os-arm64', 'linux', 'linux-i386']) list[p] = { [COMPONENT]: [{ manifest: runtime }] };
  json('https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json', list);
  return files;
}

function setup(files = mojang()) {
  const box = sandbox();
  const asked = [];
  const net = { up: true, delay: 30, running: new Set(), together: new Set() };
  const before = global.fetch;
  global.fetch = async (url) => {
    asked.push(url);
    if (!net.up) throw new TypeError('fetch failed');
    const kind = /resources\.download/.test(url) ? 'assets' : /javaw/.test(url) ? 'java' : /\.jar$/.test(url) ? 'game' : 'info';
    const mine = { kind };
    net.running.add(mine);
    for (const r of net.running) if (r.kind !== kind) net.together.add([r.kind, kind].sort().join('+'));
    await new Promise((r) => setTimeout(r, net.delay));
    net.running.delete(mine);
    return files.has(url) ? new Response(files.get(url)) : new Response('no', { status: 404 });
  };
  const done = () => {
    global.fetch = before;
    box.cleanup();
  };
  return { box, asked, net, gameDir: path.join(box.root, 'game'), versions: box.load('versions'), install: box.load('install'), done };
}

const instance = { mcVersion: '1.18-test', loader: 'vanilla' };

test('first install: Java, libraries and assets download together, and the progress never lies or goes back', async () => {
  const t = setup();
  try {
    const version = await t.versions.resolveVersion(instance);
    const seen = [];
    const got = await t.install.installVersion(version, t.gameDir, (stage, done, total) => seen.push([stage, done, total]), { java: COMPONENT });
    assert.ok(fs.existsSync(got.javaPath) || process.platform !== 'win32', got.javaPath);
    assert.match(got.javaPath, new RegExp(COMPONENT));
    assert.ok(got.classpath.every((f) => fs.existsSync(f)));
    assert.equal(fs.readFileSync(path.join(got.nativesDir, 'lwjgl.dll'), 'utf8'), 'native one');
    assert.ok(!fs.existsSync(path.join(got.nativesDir, 'MANIFEST.MF')), 'excluded entries stay out');
    assert.ok(t.net.together.has('assets+game') && t.net.together.has('assets+java'), [...t.net.together].join(' '));

    const order = ['Downloading Java', 'Downloading game files', 'Downloading assets', 'Unpacking native libraries'];
    let last = [0, 0];
    for (const [stage, done, total] of seen) {
      const step = order.indexOf(stage);
      assert.ok(step >= last[0], `${stage} after ${order[last[0]]}`);
      if (step > last[0]) last = [step, 0];
      assert.ok(done >= last[1] && done <= total);
      last[1] = done;
    }
    assert.deepEqual(seen.filter(([s]) => s === 'Downloading assets').at(-1), ['Downloading assets', 40, 40]);
  } finally {
    t.done();
  }
});

test('once installed, a launch asks nobody, online or not', async () => {
  const t = setup();
  try {
    const launch = async () => t.install.installVersion(await t.versions.resolveVersion(instance), t.gameDir, () => {}, { java: COMPONENT });
    const first = await launch();
    t.asked.length = 0;
    assert.deepEqual(await launch(), first);
    assert.deepEqual(t.asked, []);
    t.net.up = false;
    assert.deepEqual(await launch(), first);
    // not even with lists from last month: the Java list is only refreshed on the side
    const old = new Date(Date.now() - 30 * 24 * 3600 * 1000);
    for (const f of fs.readdirSync(path.join(t.box.root, 'meta'))) fs.utimesSync(path.join(t.box.root, 'meta', f), old, old);
    assert.deepEqual(await launch(), first);
    assert.ok(t.asked.every((u) => /java-runtime/.test(u)), t.asked.join(' '));
  } finally {
    t.done();
  }
});

test('a version file broken by a crash is fetched again; a version missing from a saved list is looked for', async () => {
  const t = setup();
  try {
    const file = path.join(t.box.root, 'versions', '1.18-test', '1.18-test.json');
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, '{"id":"1.18-te');
    // the saved list is fresh but from before this version came out
    fs.mkdirSync(path.join(t.box.root, 'meta'), { recursive: true });
    fs.writeFileSync(path.join(t.box.root, 'meta', 'version_manifest_v2.json'), '{"versions":[]}');
    assert.equal((await t.versions.resolveVersion(instance)).id, '1.18-test');
    assert.equal(JSON.parse(fs.readFileSync(file, 'utf8')).id, '1.18-test');
    await assert.rejects(t.versions.resolveVersion({ ...instance, mcVersion: '9.9' }), /9\.9 was not found/);
  } finally {
    t.done();
  }
});

test('one missing file fails the install once, with nothing left running', async () => {
  const files = mojang();
  files.delete('https://meta/lib.jar');
  const t = setup(files);
  try {
    const version = await t.versions.resolveVersion(instance);
    await assert.rejects(t.install.installVersion(version, t.gameDir, () => {}, { java: COMPONENT }), /HTTP 404/);
    const asked = t.asked.length;
    await new Promise((r) => setTimeout(r, 60));
    assert.equal(t.asked.length, asked);
  } finally {
    t.done();
  }
});

test('a second start never deletes or rewrites the native libraries a running game uses', async () => {
  const t = setup();
  const { extractNatives } = t.install._internal;
  try {
    const jar = path.join(t.box.root, 'n.jar');
    fs.writeFileSync(jar, zipOf({ 'lwjgl.dll': 'v1', 'openal.dll': 'v1' }));
    const base = path.join(t.box.root, 'versions', 'x', 'natives');
    const natives = [{ path: jar, sha1: sha1('v1'), exclude: [] }];
    const dir = await extractNatives(natives, base);
    const dll = path.join(dir, 'lwjgl.dll');
    // the running game: the file is open, and Windows would refuse to replace or delete a loaded DLL
    const before = fs.statSync(dll);
    fs.writeFileSync(path.join(dir, 'made-by-the-game.dll'), 'keep');
    fs.rmSync(path.join(dir, 'openal.dll'));
    assert.equal(await extractNatives(natives, base), dir);
    assert.equal(fs.statSync(dll).mtimeMs, before.mtimeMs);
    assert.equal(fs.statSync(dll).ino, before.ino);
    assert.equal(fs.readFileSync(path.join(dir, 'openal.dll'), 'utf8'), 'v1', 'a missing one comes back');
    assert.equal(fs.readFileSync(path.join(dir, 'made-by-the-game.dll'), 'utf8'), 'keep');

    // two starts at the same moment
    const both = await Promise.all([extractNatives(natives, `${base}2`), extractNatives(natives, `${base}2`)]);
    assert.equal(both[0], both[1]);
    assert.deepEqual(Object.keys(snapshot(both[0])).sort(), ['.stellar-natives.json', 'lwjgl.dll', 'openal.dll']);

    // other natives get their own folder; the first one stays as it was
    const other = await extractNatives([{ path: jar, sha1: sha1('v2'), exclude: [] }], base);
    assert.notEqual(other, dir);
    assert.ok(fs.existsSync(dll));

    // Repair puts a damaged one right
    fs.writeFileSync(dll, 'xx');
    await t.box.load('download').withVerification(() => extractNatives(natives, base));
    assert.equal(fs.readFileSync(dll, 'utf8'), 'v1');
  } finally {
    t.done();
  }
});

test('a version id from a file never leads out of the versions folder, and no file is deleted for what it says', async () => {
  const t = setup();
  try {
    const outside = path.join(t.box.root, 'settings.json');
    fs.writeFileSync(outside, '{"memoryMb":2048}');
    fs.mkdirSync(path.join(t.box.root, 'versions'), { recursive: true });
    // straight from an instance.json that nobody checked
    const refused = (mcVersion, loaderVersion = null) => assert.rejects(t.versions.resolveVersion({ mcVersion, loader: loaderVersion ? 'fabric' : 'vanilla', loaderVersion }), (err) => {
      assert.ok(fs.existsSync(outside), 'the launcher\'s own settings.json is still there');
      return /isn't a version/.test(err.message);
    });
    await refused('../settings');
    await refused('../settings', '0.16.9');
    await refused('1.18-test', '/../../settings');
    await assert.rejects(t.versions.fabricLoaders('/../../settings'), /isn't a version/);
    assert.equal(fs.readFileSync(outside, 'utf8'), '{"memoryMb":2048}');

    // something else under the version's own name: not used, not deleted, and written over once Mojang answers
    const file = path.join(t.box.root, 'versions', '1.18-test', '1.18-test.json');
    fs.rmSync(path.join(t.box.root, 'versions'), { recursive: true });
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, '{"id":"someone else"}');
    t.net.up = false;
    await assert.rejects(t.versions.resolveVersion(instance));
    assert.ok(fs.existsSync(file));
    t.net.up = true;
    assert.equal((await t.versions.resolveVersion(instance)).id, '1.18-test');
    assert.equal(JSON.parse(fs.readFileSync(file, 'utf8')).id, '1.18-test');
  } finally {
    t.done();
  }
});
