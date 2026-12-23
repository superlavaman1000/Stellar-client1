// Import instance (import.js): other launchers' instances are found, their version and loader read, and their
// files copied into a new instance, never moved or changed, and never their account files. Every launcher
// folder here is a made-up one under the temp folder; the real ones on this PC are never looked at.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { sandbox, writeModJar, snapshot } = require('./helpers');

function write(file, text = 'x') {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, text);
  return file;
}

/** A game folder with a mod, a world, a pack, options, and account files that must never be copied. */
function game(dir, { mods = true } = {}) {
  if (mods) writeModJar(path.join(dir, 'mods', 'sodium.jar'), { schemaVersion: 1, id: 'sodium', version: '1.0.0' });
  write(path.join(dir, 'config', 'sodium-options.json'), '{"quality":{}}');
  write(path.join(dir, 'saves', 'My World', 'level.dat'), 'world');
  write(path.join(dir, 'saves', 'My World', 'region', 'r.0.0.mca'), 'region');
  write(path.join(dir, 'resourcepacks', 'Faithful.zip'), 'pack');
  write(path.join(dir, 'shaderpacks', 'Complementary.zip'), 'shader');
  write(path.join(dir, 'options.txt'), 'fov:0.5\n');
  write(path.join(dir, 'servers.dat'), 'servers');
  // never copied
  write(path.join(dir, 'config', 'essential', 'microsoft_accounts.json'), 'SECRET');
  write(path.join(dir, 'config', '_IAS_ACCOUNTS_DO_NOT_SEND_TO_ANYONE', 'accounts.dat'), 'SECRET');
  write(path.join(dir, 'config', 'authtoken.txt'), 'SECRET');
  write(path.join(dir, 'config', '.env'), 'SECRET');
  write(path.join(dir, 'config', 'mymod', 'session.json'), 'SECRET');
  write(path.join(dir, 'accounts.dat'), 'SECRET');
  // not part of an instance's own files
  write(path.join(dir, 'logs', 'debug.log'), 'log');
  write(path.join(dir, 'crash-reports', 'crash.txt'), 'crash');
  return dir;
}

/** Fake launcher folders: APPDATA and the home folder both under the sandbox. */
function launchers(box) {
  const appData = path.join(box.root, 'fake', 'AppData', 'Roaming');
  const home = path.join(box.root, 'fake', 'home');
  const env = { APPDATA: appData, USERPROFILE: home };

  // Prism Launcher: Fabric 1.21.4
  const prism = path.join(appData, 'PrismLauncher', 'instances', 'PvP Pack');
  write(path.join(prism, 'instance.cfg'), '[General]\nInstanceType=OneSix\nname=PvP Pack\n');
  write(path.join(prism, 'mmc-pack.json'), JSON.stringify({
    formatVersion: 1,
    components: [
      { uid: 'org.lwjgl3', version: '3.3.3' },
      { uid: 'net.minecraft', version: '1.21.4' },
      { uid: 'net.fabricmc.intermediary', version: '1.21.4' },
      { uid: 'net.fabricmc.fabric-loader', version: '0.16.10' },
    ],
  }));
  game(path.join(prism, '.minecraft'));
  // Prism: Forge 1.20.1
  const forge = path.join(appData, 'PrismLauncher', 'instances', 'Forge Pack');
  write(path.join(forge, 'instance.cfg'), 'name=Forge Pack\n');
  write(path.join(forge, 'mmc-pack.json'), JSON.stringify({ components: [{ uid: 'net.minecraft', version: '1.20.1' }, { uid: 'net.minecraftforge', version: '47.2.0' }] }));
  game(path.join(forge, 'minecraft'));

  // CurseForge: Fabric 1.21.1
  const cf = path.join(home, 'curseforge', 'minecraft', 'Instances', 'CF Fabric');
  write(path.join(cf, 'minecraftinstance.json'), JSON.stringify({ name: 'CF Fabric', gameVersion: '1.21.1', baseModLoader: { name: 'fabric-0.16.5-1.21.1', type: 4, minecraftVersion: '1.21.1' } }));
  game(cf);
  // CurseForge: NeoForge
  const neo = path.join(home, 'curseforge', 'minecraft', 'Instances', 'Neo');
  write(path.join(neo, 'minecraftinstance.json'), JSON.stringify({ name: 'Neo', gameVersion: '1.21.1', baseModLoader: { name: 'neoforge-21.1.80', type: 6 } }));
  game(neo);

  // Modrinth App: an older one with profile.json, a newer one with only a game log
  const mrOld = path.join(appData, 'com.modrinth.theseus', 'profiles', 'Old Profile');
  write(path.join(mrOld, 'profile.json'), JSON.stringify({ metadata: { name: 'Old Profile', game_version: '1.20.4', loader: 'fabric', loader_version: { id: '0.15.7' } } }));
  game(mrOld);
  const mrNew = path.join(appData, 'ModrinthApp', 'profiles', 'Fabulously Optimized');
  game(mrNew);
  write(path.join(mrNew, 'logs', 'latest.log'), '[12:00:00] [main/INFO]: Loading Minecraft 1.21.5 with Fabric Loader 0.16.14\n');
  const mrBlank = path.join(appData, 'ModrinthApp', 'profiles', 'No Clue');
  game(mrBlank);

  // the Minecraft Launcher: .minecraft with one Fabric and one latest-release installation (and its account files)
  const mc = path.join(appData, '.minecraft');
  game(mc);
  write(path.join(mc, 'launcher_accounts.json'), 'SECRET');
  write(path.join(mc, 'launcher_msa_credentials.bin'), 'SECRET');
  write(path.join(mc, 'launcher_profiles.json'), JSON.stringify({
    profiles: {
      a: { name: 'Fabric', type: 'custom', lastVersionId: 'fabric-loader-0.16.10-1.21.4' },
      b: { name: '', type: 'latest-release', lastVersionId: 'latest-release' },
    },
  }));
  return { env, prism, forge, cf, neo, mrOld, mrNew, mrBlank, mc, home, appData };
}

test('account and login files are recognised wherever they are', () => {
  const box = sandbox();
  const { isPrivate } = box.load('import');
  for (const p of ['accounts.dat', 'config/essential/microsoft_accounts.json', 'config/_IAS_ACCOUNTS_DO_NOT_SEND_TO_ANYONE/x.dat', 'config/.env', '.env.local', 'launcher_accounts.json', 'launcher_msa_credentials.bin', 'config/x/token.json', 'config/mod/session.json', 'config/passwords.txt', 'config/secret.key', 'config/keys/me.pem']) {
    assert.ok(isPrivate(p), `${p} is private`);
  }
  // worlds and packs are named by the player: only exact account file names count there
  assert.ok(isPrivate('saves/My World/accounts.dat'));
  assert.ok(isPrivate('saves/x/.env'));
  for (const p of ['mods/sodium.jar', 'config/sodium-options.json', 'saves/My World/level.dat', 'options.txt', 'resourcepacks/Faithful.zip', 'saves/My Secret Base/level.dat', 'saves/Password Puzzle/region/r.0.0.mca', 'resourcepacks/Token Pack.zip']) {
    assert.ok(!isPrivate(p), `${p} is not`);
  }
  box.cleanup();
});

test('finds instances in every launcher\'s usual folder, with version and loader', () => {
  const box = sandbox();
  const importer = box.load('import');
  const L = launchers(box);
  const found = importer.detect(L.env, 'win32');
  const by = (name) => found.find((f) => f.name === name);

  assert.deepEqual([by('PvP Pack').kind, by('PvP Pack').mcVersion, by('PvP Pack').loader, by('PvP Pack').loaderVersion], ['prism', '1.21.4', 'fabric', '0.16.10']);
  assert.equal(by('PvP Pack').gameDir, path.join(L.prism, '.minecraft'));
  assert.equal(by('PvP Pack').contents.mods, 1);
  assert.equal(by('PvP Pack').contents.saves, 1);
  assert.deepEqual([by('Forge Pack').loader, by('Forge Pack').mcVersion], ['forge', '1.20.1']);
  assert.equal(by('Forge Pack').gameDir, path.join(L.forge, 'minecraft'));
  assert.match(by('Forge Pack').warnings.join(' '), /Forge mods can't run here/);

  assert.deepEqual([by('CF Fabric').kind, by('CF Fabric').mcVersion, by('CF Fabric').loader, by('CF Fabric').loaderVersion], ['curseforge', '1.21.1', 'fabric', '0.16.5']);
  assert.deepEqual([by('Neo').loader, by('Neo').mcVersion], ['neoforge', '1.21.1']);

  assert.deepEqual([by('Old Profile').kind, by('Old Profile').mcVersion, by('Old Profile').loaderVersion], ['modrinth', '1.20.4', '0.15.7']);
  assert.deepEqual([by('Fabulously Optimized').mcVersion, by('Fabulously Optimized').loader, by('Fabulously Optimized').loaderVersion], ['1.21.5', 'fabric', '0.16.14'], 'from the game log');
  assert.equal(by('No Clue').mcVersion, null);
  assert.equal(by('No Clue').loader, 'fabric', 'its mod jars are Fabric mods');
  assert.match(by('No Clue').warnings.join(' '), /Pick its Minecraft version/);

  assert.deepEqual([by('Fabric').kind, by('Fabric').mcVersion, by('Fabric').loader, by('Fabric').loaderVersion], ['vanilla', '1.21.4', 'fabric', '0.16.10']);
  assert.equal(by('Latest release').mcVersion, null, 'the newest release: the player picks');
  box.cleanup();
});

test('nothing installed: nothing found, nothing created', () => {
  const box = sandbox();
  const importer = box.load('import');
  const env = { APPDATA: path.join(box.root, 'empty', 'AppData'), USERPROFILE: path.join(box.root, 'empty', 'home') };
  assert.deepEqual(importer.detect(env, 'win32'), []);
  assert.deepEqual(box.load('instances').list(), []);
  box.cleanup();
});

test('importing copies mods, config, worlds, packs and options, and never account files or the source', async () => {
  const box = sandbox();
  const importer = box.load('import');
  const instances = box.load('instances');
  const L = launchers(box);
  const item = importer.detect(L.env, 'win32').find((f) => f.name === 'PvP Pack');
  const before = snapshot(L.prism);
  const progress = [];

  const res = await importer.importInstance(item, { onProgress: (p) => progress.push(p) });
  const inst = res.instance;
  assert.equal(inst.name, 'PvP Pack');
  assert.equal(inst.mcVersion, '1.21.4');
  assert.equal(inst.loader, 'fabric');
  assert.equal(inst.loaderVersion, '0.16.10');
  assert.equal(inst.importedFrom.kind, 'prism');
  assert.ok(!inst.stellar);

  const got = Object.keys(snapshot(instances.dir(inst.id))).filter((f) => !/^instance\.json(\.bak)?$/.test(f)).sort();
  assert.deepEqual(got, [
    'config/sodium-options.json',
    'mods/sodium.jar',
    'options.txt',
    'resourcepacks/Faithful.zip',
    'saves/My World/level.dat',
    'saves/My World/region/r.0.0.mca',
    'servers.dat',
    'shaderpacks/Complementary.zip',
  ]);
  const all = JSON.stringify(snapshot(instances.dir(inst.id)));
  assert.ok(!all.includes(Buffer.from('SECRET').toString('hex')), 'no account file came along');
  assert.ok(res.skippedPrivate >= 4);
  assert.equal(res.copied, 8);
  assert.ok(progress.length && progress.at(-1).done === progress.at(-1).total);
  assert.deepEqual(snapshot(L.prism), before, 'the other launcher\'s folder is exactly as it was');
  box.cleanup();
});

test('Forge and NeoForge instances come in as vanilla, without their mods and config', async () => {
  const box = sandbox();
  const importer = box.load('import');
  const instances = box.load('instances');
  const L = launchers(box);
  const item = importer.detect(L.env, 'win32').find((f) => f.name === 'Neo');
  const res = await importer.importInstance(item);
  assert.equal(res.instance.loader, 'vanilla');
  assert.equal(res.instance.loaderVersion, null);
  const files = Object.keys(snapshot(instances.dir(res.instance.id)));
  assert.ok(!files.some((f) => f.startsWith('mods/') || f.startsWith('config/')), 'no Forge mods');
  assert.ok(files.includes('saves/My World/level.dat'));
  assert.ok(files.includes('options.txt'));
  assert.ok(res.warnings.length);
  box.cleanup();
});

test('no version known: refused until the player picks one; a name can be given', async () => {
  const box = sandbox();
  const importer = box.load('import');
  const instances = box.load('instances');
  const L = launchers(box);
  const item = importer.detect(L.env, 'win32').find((f) => f.name === 'No Clue');
  await assert.rejects(importer.importInstance(item), /Pick a Minecraft version/);
  assert.deepEqual(instances.list(), [], 'nothing half-made');
  await assert.rejects(importer.importInstance(item, { mcVersion: '../../evil' }), /Pick a Minecraft version/);
  const res = await importer.importInstance(item, { mcVersion: '1.21.4', name: 'Mine' });
  assert.equal(res.instance.name, 'Mine');
  assert.equal(res.instance.mcVersion, '1.21.4');
  box.cleanup();
});

test('a picked folder: a single instance, a whole instances folder (MultiMC), or a plain game folder', () => {
  const box = sandbox();
  const importer = box.load('import');
  const L = launchers(box);
  assert.equal(importer.readFolder(L.cf)[0].kind, 'curseforge');
  // MultiMC is portable: the player picks its instances folder
  const mmc = path.join(box.root, 'fake', 'MultiMC', 'instances');
  fs.cpSync(L.prism, path.join(mmc, 'One'), { recursive: true });
  fs.cpSync(L.forge, path.join(mmc, 'Two'), { recursive: true });
  const many = importer.readFolder(mmc, 'multimc');
  assert.deepEqual(many.map((x) => x.kind), ['multimc', 'multimc']);
  // a bare game folder
  const bare = game(path.join(box.root, 'fake', 'Some Folder'));
  const plain = importer.readFolder(bare);
  assert.equal(plain.length, 1);
  assert.equal(plain[0].kind, 'folder');
  assert.equal(plain[0].name, 'Some Folder');
  assert.deepEqual(importer.readFolder(path.join(box.root, 'nothing-here')), []);
  box.cleanup();
});

test('another Stellar Launcher\'s instance (folder or zip) keeps its Modrinth mod list, never its Stellar flag', async () => {
  const box = sandbox();
  const importer = box.load('import');
  const instances = box.load('instances');
  const src = path.join(box.root, 'fake', 'other-stellar', 'pvp-abc123');
  game(src);
  write(path.join(src, 'instance.json'), JSON.stringify({
    id: 'pvp-abc123', name: 'Friend PvP', mcVersion: '26.3', loader: 'fabric', loaderVersion: '0.18.1', stellar: true,
    mods: { AANobbMI: { projectId: 'AANobbMI', slug: 'sodium', filename: 'sodium.jar' }, gone: { projectId: 'gone', slug: 'gone', filename: 'gone.jar' } },
  }));
  const [item] = importer.readFolder(src);
  assert.equal(item.kind, 'stellar');
  const res = await importer.importInstance(item);
  assert.equal(res.instance.mcVersion, '26.3');
  assert.equal(res.instance.loaderVersion, '0.18.1');
  assert.ok(!res.instance.stellar, 'not a second Stellar Client profile');
  assert.deepEqual(Object.keys(res.instance.mods), ['AANobbMI'], 'only mods that came along');
  assert.notEqual(res.instance.id, 'pvp-abc123');

  // the same, zipped
  const zipFile = path.join(box.root, 'fake', 'friend.zip');
  const zip = new AdmZip();
  zip.addLocalFolder(src, 'pvp-abc123');
  zip.writeZip(zipFile);
  const { items, cleanup } = importer.openZip(zipFile);
  assert.equal(items[0].name, 'Friend PvP');
  const res2 = await importer.importInstance(items[0]);
  cleanup();
  const files = Object.keys(snapshot(instances.dir(res2.instance.id)));
  assert.ok(files.includes('saves/My World/level.dat'));
  assert.ok(!files.some((f) => /accounts|IAS|\.env/i.test(f)));
  box.cleanup();
});

test('a zip with paths that climb out of its folder is refused', () => {
  const box = sandbox();
  const importer = box.load('import');
  const zipFile = path.join(box.root, 'bad.zip');
  const zip = new AdmZip();
  zip.addFile('instance.json', Buffer.from('{"mcVersion":"1.21.4","loader":"vanilla"}'));
  zip.addFile('saves/x/level.dat', Buffer.from('w'));
  zip.getEntries()[1].entryName = '../../escaped.txt';
  zip.writeZip(zipFile);
  assert.throws(() => importer.openZip(zipFile), /outside its own folder/);
  assert.ok(!fs.existsSync(path.join(box.root, '..', 'escaped.txt')));
  box.cleanup();
});

test('the window names instances by key only', async () => {
  const box = sandbox();
  const importer = box.load('import');
  const L = launchers(box);
  const shown = importer.remember(importer.detect(L.env, 'win32'));
  assert.ok(shown.every((s) => typeof s.key === 'string' && !('mods' in s)));
  const res = await importer.importByKey(shown.find((s) => s.name === 'CF Fabric').key);
  assert.equal(res.instance.mcVersion, '1.21.1');
  await assert.rejects(importer.importByKey('made-up'), /out of date/);
  importer.forget();
  await assert.rejects(importer.importByKey(shown[0].key), /out of date/);
  box.cleanup();
});

test('no launcher file says the loader: the mod jars decide, and mods that can\'t run are left out with a note', () => {
  const box = sandbox();
  const importer = box.load('import');
  const dir = path.join(box.root, 'fake', 'Forge Folder');
  game(dir, { mods: false });
  const forgeJar = new AdmZip();
  forgeJar.addFile('META-INF/mods.toml', Buffer.from('modLoader="javafml"'));
  fs.mkdirSync(path.join(dir, 'mods'), { recursive: true });
  forgeJar.writeZip(path.join(dir, 'mods', 'jei.jar'));
  const [item] = importer.readFolder(dir);
  assert.equal(item.loader, 'forge');
  assert.match(item.warnings.join(' '), /Forge mods can't run here/);
  // a vanilla installation that shares a mods folder: still vanilla, and says its mods stay behind
  const mc = path.join(box.root, 'fake', 'mc');
  game(mc);
  fs.writeFileSync(path.join(mc, 'launcher_profiles.json'), JSON.stringify({ profiles: { a: { name: 'Plain', lastVersionId: '1.21.4' } } }));
  const [plain] = importer.readFolder(mc);
  assert.equal(plain.loader, 'vanilla');
  assert.match(plain.warnings.join(' '), /mods are left out/);
  box.cleanup();
});

test('a profile on a Beta or Alpha version keeps it; other names are still for the player to pick', async () => {
  const box = sandbox();
  const dir = path.join(box.root, 'other launcher');
  try {
    const importer = box.load('import');
    const pack = (name, mcVersion) => {
      fs.mkdirSync(path.join(dir, name), { recursive: true });
      fs.writeFileSync(path.join(dir, name, 'instance.json'), JSON.stringify({ name, mcVersion, loader: 'vanilla' }));
      return importer.readFolder(path.join(dir, name))[0];
    };
    const old = pack('old', 'b1.7.3');
    assert.equal(old.mcVersion, 'b1.7.3');
    assert.equal((await importer.importInstance(old)).instance.mcVersion, 'b1.7.3');
    for (const v of ['../x', 'My Pack', '1.21/../../x', '1..2', 'nul']) assert.equal(pack('odd', v).mcVersion, null, v);
  } finally {
    box.cleanup();
  }
});
