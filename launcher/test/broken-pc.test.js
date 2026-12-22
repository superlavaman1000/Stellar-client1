// What goes wrong on real PCs: power cuts, full disks, dropped downloads, locked files, crashes. The launcher
// has to come out of each without losing a profile, and with advice that works.
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');
const { sandbox, writeModJar } = require('./helpers');

function box(t) {
  const s = sandbox();
  t.after(() => s.cleanup());
  return s;
}

/** A web server that answers request number n with answer(n, res). */
async function server(t, answer) {
  let n = 0;
  const srv = http.createServer((_req, res) => answer(++n, res));
  await new Promise((r) => srv.listen(0, '127.0.0.1', r));
  t.after(() => srv.close());
  return { url: `http://127.0.0.1:${srv.address().port}/file`, asked: () => n };
}

const sha1 = (buf) => crypto.createHash('sha1').update(buf).digest('hex');

test('a download that stops half way, or comes through damaged, is tried again', async (t) => {
  const s = box(t);
  const body = Buffer.alloc(200000, 7);
  const srv = await server(t, (n, res) => {
    if (n === 1) {
      res.writeHead(200, { 'content-length': body.length });
      res.write(body.subarray(0, 1000));
      setTimeout(() => res.destroy(), 20);
    } else res.end(n === 2 ? Buffer.from('damaged') : body);
  });
  const file = path.join(s.root, 'lib.jar');
  await s.load('download').downloadFile({ url: srv.url, path: file, sha1: sha1(body), size: body.length });
  assert.deepEqual(fs.readFileSync(file), body);
  assert.equal(srv.asked(), 3);
});

test('a download that is damaged every time fails, and leaves nothing behind', async (t) => {
  const s = box(t);
  const srv = await server(t, (_n, res) => res.end('wrong'));
  const file = path.join(s.root, 'lib.jar');
  await assert.rejects(s.load('download').downloadFile({ url: srv.url, path: file, sha1: sha1('right') }), /Checksum mismatch/);
  assert.equal(srv.asked(), 3);
  assert.equal(fs.existsSync(file), false);
});

test('a saved version file that was cut off is fetched again, not read forever', async (t) => {
  const s = box(t);
  const srv = await server(t, (_n, res) => res.end('{"id":"26.3"}'));
  const file = path.join(s.root, '26.3.json');
  fs.writeFileSync(file, '{"id":"26.');
  assert.equal((await s.load('download').cachedJson(srv.url, file, { immutable: true })).id, '26.3');
  assert.equal((await s.load('download').cachedJson(srv.url, file, { immutable: true })).id, '26.3');
  assert.equal(srv.asked(), 1);
});

test('a profile whose instance.json is empty keeps its place, its worlds and its settings', (t) => {
  const s = box(t);
  const instances = s.load('instances');
  const stellar = s.load('stellar');
  const profile = stellar.getOrCreate();
  instances.set(profile.id, { launches: 12 });
  fs.writeFileSync(path.join(instances.dir(profile.id), 'instance.json'), '');
  assert.deepEqual(instances.list().map((i) => i.id), [profile.id]);
  assert.equal(instances.get(profile.id).launches, 12);
  // and no second, empty Stellar Client profile is made
  assert.equal(stellar.getOrCreate().id, profile.id);
  assert.equal(instances.list().length, 1);
});

test('damaged settings.json: the last saved settings come back', (t) => {
  let s = box(t);
  s.load('settings').save({ memoryMb: 6144, username: 'Nova' });
  fs.writeFileSync(path.join(s.root, 'settings.json'), '{"memo');
  delete require.cache[require.resolve('../src/main/settings.js')];
  const settings = s.load('settings').get();
  assert.equal(settings.memoryMb, 6144);
  assert.equal(settings.username, 'Nova');
});

test('copying a profile that fails (disk full) leaves only the original', async (t) => {
  const s = box(t);
  const instances = s.load('instances');
  const a = instances.create({ name: 'A', mcVersion: '26.3', loader: 'fabric' });
  const { cp } = fs.promises;
  t.after(() => (fs.promises.cp = cp));
  fs.promises.cp = async (...args) => {
    await cp(...args);
    assert.deepEqual(instances.list().map((i) => i.id), [a.id], 'listed twice while copying');
    throw Object.assign(new Error('ENOSPC: no space left on device'), { code: 'ENOSPC' });
  };
  await assert.rejects(instances.duplicate(a.id), /ENOSPC/);
  assert.deepEqual(fs.readdirSync(path.join(s.root, 'instances')), [a.id]);
});

test('a mod whose dependency has no build for this version is not installed without it', async (t) => {
  const s = box(t);
  const instances = s.load('instances');
  const a = instances.create({ name: 'A', mcVersion: '26.3', loader: 'fabric' });
  const { fetch } = global;
  t.after(() => (global.fetch = fetch));
  const json = (body) => ({ ok: true, status: 200, json: async () => body });
  global.fetch = async (url) => {
    const m = /\/project\/(\w+)(\/version)?/.exec(String(url));
    if (!m[2]) return json({ id: m[1], slug: m[1], title: m[1].toUpperCase() });
    if (m[1] === 'dep') return json([]);
    return json([{ id: 'v1', version_number: '1', files: [{ primary: true, filename: 'mod.jar', url: 'https://x/mod.jar' }], dependencies: [{ dependency_type: 'required', project_id: 'dep' }] }]);
  };
  await assert.rejects(s.load('modrinth').installMod(a.id, 'mod'), /DEP has no version/);
  assert.deepEqual(fs.readdirSync(path.join(instances.dir(a.id), 'mods')), []);
});

// ---------- crash advice ----------

function crash(t, { settings = {}, mods = [], report, log }) {
  const s = box(t);
  const instances = s.load('instances');
  const diagnostics = s.load('diagnostics');
  const { id } = instances.create({ name: 'A', mcVersion: '26.3', loader: 'fabric' });
  if (Object.keys(settings).length) instances.saveSettings(id, settings);
  for (const m of mods) writeModJar(path.join(instances.dir(id), 'mods', `${m.id}.jar`), m);
  if (report) {
    fs.mkdirSync(path.join(instances.dir(id), 'crash-reports'), { recursive: true });
    fs.writeFileSync(path.join(instances.dir(id), 'crash-reports', 'crash.txt'), report);
  }
  return {
    d: diagnostics.analyze(id, log, Date.now()),
    fix: (d) => diagnostics.applyFix(id, d.fix.action, {}),
    used: () => s.load('profile-settings').effective(s.load('settings').get(), instances.get(id)),
    launcher: () => s.load('settings').get(),
    save: (patch) => s.load('settings').save(patch),
    again: () => diagnostics.analyze(id, log, Date.now()),
  };
}

test('a crash with Iris installed is only blamed on shaders when shaders broke', (t) => {
  const iris = '[main/INFO] (Iris) Shaders are disabled because no valid shaderpack is selected';
  const c = crash(t, {
    mods: [{ id: 'badmod', name: 'Bad Mod' }],
    report: 'Description: Ticking entity\nSuspected Mods: \n\tBad Mod (badmod), Version 1\n',
    log: [iris, 'java.lang.NullPointerException'],
  });
  assert.match(c.d.title, /Bad Mod/);
  const real = crash(t, { log: [iris, 'net.irisshaders.iris.gl.shader.ShaderCompileException: composite.fsh'] });
  assert.match(real.d.title, /shader pack/);
});

test('more memory goes to the profile when it has its own setting', async (t) => {
  const c = crash(t, { settings: { memoryMb: 2048 }, log: ['java.lang.OutOfMemoryError: Java heap space'] });
  const before = c.launcher().memoryMb;
  assert.match(c.d.explanation, /2048 MB/);
  await c.fix(c.d);
  assert.ok(c.used().memoryMb > 2048);
  assert.equal(c.launcher().memoryMb, before);
});

test('"not enough free memory" always offers less than it had', async (t) => {
  const c = crash(t, { log: ['Could not reserve enough space for object heap'] });
  for (const [had, gets] of [[8192, 4096], [4096, 2048], [1536, 1024]]) {
    c.save({ memoryMb: had });
    await c.fix(c.again());
    assert.equal(c.launcher().memoryMb, gets);
  }
  assert.equal(c.again().fix, null);
});

test('a wrong Java picked for one profile can be put back', async (t) => {
  const c = crash(t, { settings: { javaPath: 'C:\\old\\java.exe' }, log: ['java.lang.UnsupportedClassVersionError: x'] });
  await c.fix(c.d);
  assert.equal(c.used().javaPath, '');
});

test('a full disk and a locked file are said in plain words', (t) => {
  const { friendly } = box(t).load('friendly');
  const err = (code, syscall) => Object.assign(new Error(`${code}: something, ${syscall} 'C:\\x'`), { code, syscall });
  const { warn } = console;
  console.warn = () => {};
  t.after(() => (console.warn = warn));
  assert.match(friendly(err('ENOSPC', 'write')).message, /disk is full/);
  assert.match(friendly(err('EBUSY', 'copyfile')).message, /Close Minecraft/);
  assert.match(friendly(err('EPERM', 'rename')).message, /Close Minecraft/);
  // starting a program is not a file being in use
  assert.match(friendly(err('EACCES', 'spawn java')).message, /EACCES/);
});
