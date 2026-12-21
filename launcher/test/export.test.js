// Export profile (export.js) and opening a .mrpack (import.js): a profile goes out as a .mrpack and comes back in
// with its files; Modrinth's files become links; account files, turned-off mods, the Stellar jar and worlds (unless
// picked) stay out; bad download entries in someone else's .mrpack are dropped. No network: Modrinth is a stand-in.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');
const { sandbox, writeModJar, snapshot } = require('./helpers');

function write(file, data = 'x') {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, data);
  return file;
}

function profile(box, fields = {}) {
  const instances = box.load('instances');
  const inst = instances.create({ name: 'My PvP', mcVersion: '1.21.11', loader: 'fabric' });
  instances.set(inst.id, { loaderVersion: '0.19.5', addStellar: true, icon: 'data:image/png;base64,AAAA', settings: { javaPath: 'C:\\Java\\bin\\javaw.exe', hooks: { pre: 'calc.exe' } }, ...fields });
  const dir = instances.dir(inst.id);
  writeModJar(path.join(dir, 'mods', 'sodium.jar'), { schemaVersion: 1, id: 'sodium', version: '1' });
  writeModJar(path.join(dir, 'mods', 'handmade.jar'), { schemaVersion: 1, id: 'handmade', version: '1' });
  writeModJar(path.join(dir, 'mods', 'off.jar.disabled'), { schemaVersion: 1, id: 'off', version: '1' });
  writeModJar(path.join(dir, 'mods', 'stellar-client.jar'), { schemaVersion: 1, id: 'stellar', version: '1' });
  write(path.join(dir, 'config', 'sodium-options.json'), '{"quality":{}}');
  write(path.join(dir, 'config', 'essential', 'microsoft_accounts.json'), 'SECRET');
  write(path.join(dir, 'config', 'authtoken.txt'), 'SECRET');
  write(path.join(dir, 'resourcepacks', 'Low Fire.zip'), 'pack');
  write(path.join(dir, 'saves', 'Arena', 'level.dat'), 'world');
  write(path.join(dir, 'options.txt'), 'fov:0.5\n'.repeat(200));
  write(path.join(dir, 'servers.dat'), 'servers');
  write(path.join(dir, 'logs', 'latest.log'), 'log');
  return { inst: instances.get(inst.id), dir, instances };
}

const sha1 = (file) => crypto.createHash('sha1').update(fs.readFileSync(file)).digest('hex');

test('the export window lists each part with its files; worlds start unticked', () => {
  const box = sandbox();
  const { inst } = profile(box);
  const parts = box.load('export').summary(inst.id);
  const by = Object.fromEntries(parts.map((p) => [p.key, p]));
  assert.equal(by.mods.count, 2, 'sodium and handmade: not the turned-off mod, not the Stellar jar');
  assert.equal(by.config.count, 1, 'account files are not counted');
  assert.equal(by.saves.on, false);
  assert.equal(by.mods.on, true);
  box.cleanup();
});

test('export: Modrinth files become links, the rest is packed, private things never go in; it imports back', async () => {
  const box = sandbox();
  const { inst, dir, instances } = profile(box);
  const exporter = box.load('export');
  const importer = box.load('import');
  const sodiumHash = sha1(path.join(dir, 'mods', 'sodium.jar'));
  let asked = null;
  const fetchFn = async (url, opts) => {
    asked = { url, body: JSON.parse(opts.body) };
    return {
      ok: true,
      json: async () => ({
        [sodiumHash]: { files: [{ url: 'https://cdn.modrinth.com/data/AANobbMI/versions/abc123/sodium.jar', size: 10, hashes: { sha1: sodiumHash, sha512: 'f'.repeat(128) } }] },
      }),
    };
  };
  const dest = path.join(box.root, 'out', 'My PvP.mrpack');
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const res = await exporter.exportProfile(inst.id, dest, { fetchFn });
  assert.match(asked.url, /\/version_files$/);
  assert.equal(asked.body.algorithm, 'sha1');
  assert.equal(res.linked, 1);

  const zip = new AdmZip(dest);
  const names = zip.getEntries().map((e) => e.entryName);
  for (const e of zip.getEntries()) e.getData(); // every entry reads back (CRC checked)
  const index = JSON.parse(zip.readAsText('modrinth.index.json'));
  assert.deepEqual(index.dependencies, { minecraft: '1.21.11', 'fabric-loader': '0.19.5' });
  assert.deepEqual(index.files.map((f) => f.path), ['mods/sodium.jar']);
  assert.ok(names.includes('overrides/mods/handmade.jar'));
  assert.ok(names.includes('overrides/config/sodium-options.json'));
  assert.ok(names.includes('overrides/resourcepacks/Low Fire.zip'));
  assert.equal(zip.readAsText('overrides/options.txt'), 'fov:0.5\n'.repeat(200), 'deflated text reads back');
  assert.ok(!names.some((n) => /accounts|authtoken|stellar-client\.jar|off\.jar|saves\/|logs\//.test(n)), names.join(', '));
  const extras = JSON.parse(zip.readAsText('stellar.json'));
  assert.equal(extras.addStellar, true);
  assert.ok(!JSON.stringify(extras).includes('calc.exe') && !zip.readAsText('modrinth.index.json').includes('javaw'), 'no launch settings');

  // back in, as a friend would: Import > Pick a file
  const { items, cleanup } = importer.openZip(dest);
  assert.equal(items.length, 1);
  assert.equal(items[0].kind, 'mrpack');
  assert.equal(items[0].mcVersion, '1.21.11');
  assert.equal(items[0].loaderVersion, '0.19.5');
  assert.equal(items[0].contents.mods, 2, 'packed and linked mods both counted');
  assert.deepEqual(items[0].downloads.map((d) => d.path), ['mods/sodium.jar']);
  // the link is fetched at import; here it is already "downloaded" so nothing touches the network
  items[0].downloads = [];
  const back = await importer.importInstance(items[0]);
  cleanup();
  assert.equal(back.instance.addStellar, true);
  assert.equal(back.instance.icon, 'data:image/png;base64,AAAA');
  assert.ok(!back.instance.stellar, 'never a second Stellar Client profile');
  assert.ok(!back.instance.settings, 'no launch settings come along');
  const files = Object.keys(snapshot(instances.dir(back.instance.id)));
  assert.ok(files.includes('mods/handmade.jar') && files.includes('config/sodium-options.json') && files.includes('servers.dat'));
  box.cleanup();
});

test('worlds go in only when picked; offline puts everything in the pack', async () => {
  const box = sandbox();
  const { inst } = profile(box);
  const exporter = box.load('export');
  const dest = path.join(box.root, 'w.mrpack');
  const res = await exporter.exportProfile(inst.id, dest, { parts: ['saves', 'mods'], fetchFn: async () => { throw new Error('offline'); } });
  assert.equal(res.linked, 0);
  const names = new AdmZip(dest).getEntries().map((e) => e.entryName);
  assert.ok(names.includes('overrides/saves/Arena/level.dat'));
  assert.ok(names.includes('overrides/mods/sodium.jar'));
  assert.ok(!names.includes('overrides/options.txt'), 'only what was picked');
  box.cleanup();
});

test('someone else\'s .mrpack: downloads must be https from Modrinth\'s hosts, inside the profile, with a hash', () => {
  const box = sandbox();
  const importer = box.load('import');
  const zip = new AdmZip();
  const ok = { hashes: { sha1: 'a'.repeat(40) }, downloads: ['https://cdn.modrinth.com/data/P1/versions/V1/good.jar'] };
  zip.addFile('modrinth.index.json', Buffer.from(JSON.stringify({
    formatVersion: 1, game: 'minecraft', name: 'Friend Pack',
    dependencies: { minecraft: '1.21.11', 'fabric-loader': '0.19.5' },
    files: [
      { ...ok, path: 'mods/good.jar' },
      { ...ok, path: '../../evil.jar' },
      { ...ok, path: 'mods/http.jar', downloads: ['http://cdn.modrinth.com/x.jar'] },
      { ...ok, path: 'mods/elsewhere.jar', downloads: ['https://evil.example.com/x.jar'] },
      { ...ok, path: 'mods/nohash.jar', hashes: {} },
      { ...ok, path: 'mods/server.jar', env: { client: 'unsupported' } },
      { ...ok, path: 'config/session.json' },
    ],
  })));
  zip.addFile('overrides/options.txt', Buffer.from('fov:1'));
  zip.addFile('client-overrides/options.txt', Buffer.from('fov:2'));
  const file = path.join(box.root, 'friend.mrpack');
  zip.writeZip(file);
  const { items, cleanup } = importer.openZip(file);
  assert.equal(items[0].name, 'Friend Pack');
  assert.deepEqual(items[0].downloads.map((d) => d.path), ['mods/good.jar']);
  assert.equal(fs.readFileSync(path.join(items[0].gameDir, 'options.txt'), 'utf8'), 'fov:2', 'client-overrides win');
  assert.ok(!items[0].extras, 'not from Stellar: Stellar stays off');
  const [shown] = importer.remember(items, cleanup);
  assert.equal(shown.downloads, 1, 'the window gets a count, not the links');
  importer.forget();
  box.cleanup();
});

test('a file name for the save dialog', () => {
  const box = sandbox();
  const { fileName } = box.load('export');
  assert.equal(fileName({ name: 'My PvP' }), 'My PvP.mrpack');
  assert.equal(fileName({ name: 'a/b:c?' }), 'a b c.mrpack');
  assert.equal(fileName({ name: '...' }), 'Profile.mrpack');
  box.cleanup();
});
