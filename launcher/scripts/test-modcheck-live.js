// Live test of the mod check against the real Modrinth API: builds throwaway instances with real jars from
// Modrinth, checks that the recommended fixes are right (always the newest version that works), applies
// "Fix all" and checks the instance is clean afterwards. Needs the internet; takes a minute or two.
// Run: node launcher/scripts/test-modcheck-live.js   (KEEP=1 keeps the temp folder)
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');

// Outside Electron: paths.js asks electron for the userData folder, so point it at a temp folder.
const root = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-modcheck-'));
const electronId = require.resolve('electron');
require.cache[electronId] = {
  id: electronId,
  filename: electronId,
  loaded: true,
  exports: { app: { getPath: () => root, isPackaged: false, getVersion: () => '0.0.0' } },
};

const instances = require('../src/main/instances');
const modcheck = require('../src/main/modcheck');
const { latestFabricLoader } = require('../src/main/versions');
const { downloadFile, USER_AGENT } = require('../src/main/download');

const API = 'https://api.modrinth.com/v2';
const q = (v) => encodeURIComponent(JSON.stringify(v));
const get = async (p) => {
  const res = await fetch(API + p, { headers: { 'User-Agent': USER_AGENT } });
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${p}`);
  return res.json();
};
const versionsOf = async (slug, mc) =>
  (await get(`/project/${slug}/version?loaders=${q(['fabric'])}&game_versions=${q([mc])}`)).sort((a, b) => b.date_published.localeCompare(a.date_published));

/** Puts a real jar from Modrinth into an instance. pick: index, or a version_number test. track: as if installed from the launcher. */
async function addJar(inst, slug, mc, pick = 0, track = false) {
  const list = await versionsOf(slug, mc);
  const version = typeof pick === 'number' ? list[pick] : list.find((v) => pick.test(v.version_number));
  assert.ok(version, `${slug} has a version for ${mc} matching ${pick}`);
  const file = version.files.find((f) => f.primary) || version.files[0];
  await downloadFile({ url: file.url, path: path.join(instances.dir(inst.id), 'mods', file.filename), sha1: file.hashes.sha1, size: file.size });
  if (track) {
    const project = await get(`/project/${slug}`);
    const mods = { ...(instances.get(inst.id).mods || {}) };
    mods[project.id] = { projectId: project.id, slug, versionId: version.id, versionNumber: version.version_number, filename: file.filename, title: project.title, icon: null };
    instances.update(inst.id, { mods });
  }
  return { version, file };
}

async function newest(slug, mc) {
  return (await versionsOf(slug, mc))[0];
}

let loader263 = null;
async function makeInstance(name, mc, loaderVersion) {
  const inst = instances.create({ name, mcVersion: mc, loader: 'fabric' });
  return instances.update(inst.id, { loaderVersion: loaderVersion || (await latestFabricLoader(mc)) });
}

const results = [];
async function scenario(name, fn) {
  const started = Date.now();
  try {
    await fn();
    results.push(`PASS ${name} (${((Date.now() - started) / 1000).toFixed(1)}s)`);
  } catch (err) {
    results.push(`FAIL ${name}: ${err.message}`);
    console.error(err);
  }
  console.log(results[results.length - 1]);
}

const show = (r) => r.items.map((i) => `    - ${i.text}${i.fix ? `  => [${i.fix.label}]${i.fix.also.length ? ` (also ${i.fix.also.join(', ')})` : ''}` : `  (no fix${i.note ? `: ${i.note}` : ''})`}`).join('\n');
const actionsText = (r) => r.plan.actions.map((a) => `${a.type} ${a.title || a.file || a.version}${a.modVersion ? ` ${a.modVersion}` : ''}`).join(', ');

async function check(inst) {
  const java = await modcheck.javaMajorFor(instances.get(inst.id));
  const r = await modcheck.run(inst.id, { javaMajor: java });
  console.log(`  ${inst.name}: ${r.ok ? 'clean' : `${r.items.length} problem(s)`}${r.ok ? '' : `\n${show(r)}\n    plan: ${actionsText(r)}`}`);
  return r;
}

async function fixAllAndRecheck(inst) {
  const after = await modcheck.applyFixes(inst.id, 'all');
  assert.ok(after.ok, `clean after Fix all, got: ${after.items.map((i) => i.text).join(' | ')}`);
  // and a fresh check from disk agrees
  const again = await modcheck.run(inst.id, { javaMajor: await modcheck.javaMajorFor(instances.get(inst.id)) });
  assert.ok(again.ok, 'a fresh check is clean too');
  return after;
}

const findFix = (r, re) => r.items.find((i) => i.fix && re.test(i.fix.label));

(async () => {
  const MC = '26.3';
  loader263 = await latestFabricLoader(MC);
  console.log(`userData: ${root}\nMinecraft ${MC}, Fabric Loader ${loader263}`);

  await scenario('(a) Sodium Extra without Sodium -> install the newest Sodium for 26.3', async () => {
    const inst = await makeInstance('a sodium extra', MC);
    await addJar(inst, 'sodium-extra', MC);
    const r = await check(inst);
    assert.ok(!r.ok);
    const sodium = await newest('sodium', MC);
    const item = findFix(r, /^Install Sodium /);
    assert.ok(item, 'an Install Sodium fix');
    assert.match(item.text, /Sodium Extra needs Sodium .*isn't installed/);
    assert.ok(r.plan.actions.some((a) => a.type === 'install' && a.versionId === sodium.id), `plan installs Sodium ${sodium.version_number}`);
    await fixAllAndRecheck(inst);
  });

  await scenario('(b) Mod Menu built for 1.21.1 in a 26.3 instance -> update Mod Menu to the newest 26.3 build', async () => {
    const inst = await makeInstance('b old modmenu', MC);
    await addJar(inst, 'modmenu', '1.21.1', 0, true);
    const r = await check(inst);
    assert.ok(!r.ok);
    const mm = await newest('modmenu', MC);
    const item = findFix(r, /^Update Mod Menu to /);
    assert.ok(item, 'an Update Mod Menu fix');
    assert.match(item.text, /^Mod Menu 11\.0\.5 is made for Minecraft 1\.21.*, not 26\.3\.$/);
    assert.ok(r.plan.actions.some((a) => a.type === 'update' && a.versionId === mm.id), `plan updates Mod Menu to ${mm.version_number}`);
    await fixAllAndRecheck(inst);
    const tracked = Object.values(instances.get(inst.id).mods || {}).find((m) => m.slug === 'modmenu');
    assert.strictEqual(tracked?.versionId, mm.id, 'instance.json tracks the new Mod Menu');
    const backups = fs.readdirSync(path.join(instances.dir(inst.id), 'stellar-backups'));
    assert.ok(backups.length >= 1, 'the old jar went to stellar-backups');
  });

  await scenario('(c) AppleSkin without Fabric API -> install Fabric API (single fix button)', async () => {
    const inst = await makeInstance('c appleskin', MC);
    await addJar(inst, 'appleskin', MC);
    const r = await check(inst);
    const api = await newest('fabric-api', MC);
    const item = findFix(r, /^Install Fabric API /);
    assert.ok(item, 'an Install Fabric API fix');
    assert.ok(item.fix.actions.some((a) => a.versionId === api.id), `the newest Fabric API (${api.version_number})`);
    // the item's own button, not Fix all
    const after = await modcheck.applyFixes(inst.id, item.id);
    assert.ok(after.ok, 'clean after the one fix');
  });

  await scenario('(d) Konkrete with an old Fabric API (0.160.5) -> update Fabric API', async () => {
    const inst = await makeInstance('d old fabric api', MC);
    await addJar(inst, 'konkrete', MC);
    await addJar(inst, 'fabric-api', MC, /^0\.160\.5\+/);
    const r = await check(inst);
    const api = await newest('fabric-api', MC);
    const item = findFix(r, /^Update Fabric API to /);
    assert.ok(item, 'an Update Fabric API fix');
    assert.match(item.text, /Konkrete needs Fabric API 0\.160\.7 or newer\. You have 0\.160\.5\./);
    assert.ok(r.plan.actions.some((a) => a.type === 'update' && a.versionId === api.id), `to the newest (${api.version_number})`);
    await fixAllAndRecheck(inst);
  });

  await scenario('(e) Model Fix has no 26.x build -> turn it off', async () => {
    const inst = await makeInstance('e modelfix', MC);
    await addJar(inst, 'modelfix', '1.21.8');
    const r = await check(inst);
    const item = findFix(r, /^Turn off /);
    assert.ok(item, 'a Turn off fix');
    assert.ok(r.plan.actions.every((a) => a.type === 'disable'), 'only turns it off');
    await fixAllAndRecheck(inst);
    const files = fs.readdirSync(path.join(instances.dir(inst.id), 'mods'));
    assert.ok(files.some((f) => f.endsWith('.jar.disabled')), 'renamed to .disabled, not deleted');
  });

  await scenario('(f) Sodium Extra 0.9.6 (wants Sodium 0.9.3) next to Sodium 0.9.4 -> update Sodium Extra', async () => {
    const inst = await makeInstance('f outdated sodium extra', MC);
    await addJar(inst, 'sodium-extra', MC, /^mc26\.3-0\.9\.6\+fabric$/);
    await addJar(inst, 'sodium', MC);
    await addJar(inst, 'fabric-api', MC);
    const r = await check(inst);
    const se = await newest('sodium-extra', MC);
    assert.ok(findFix(r, /^Update Sodium Extra to /), 'an Update Sodium Extra fix (not a Sodium downgrade)');
    assert.ok(r.plan.actions.some((a) => a.type === 'update' && a.versionId === se.id), `to ${se.version_number}`);
    assert.ok(!r.plan.actions.some((a) => a.downgrade), 'no downgrades');
    await fixAllAndRecheck(inst);
  });

  await scenario('(g) Fabric Loader too old for Sodium Extra -> update the loader', async () => {
    const inst = await makeInstance('g old loader', MC, '0.19.2');
    await addJar(inst, 'sodium-extra', MC);
    await addJar(inst, 'sodium', MC);
    await addJar(inst, 'fabric-api', MC);
    const r = await check(inst);
    const item = findFix(r, /^Update Fabric Loader to /);
    assert.ok(item, 'an Update Fabric Loader fix');
    assert.match(item.text, /Sodium Extra needs Fabric Loader 0\.20\.1 or newer\. You have 0\.19\.2\./);
    await fixAllAndRecheck(inst);
    assert.notStrictEqual(instances.get(inst.id).loaderVersion, '0.19.2');
  });

  await scenario('(h) Sodium installed twice -> turn off the older copy', async () => {
    const inst = await makeInstance('h duplicate', MC);
    await addJar(inst, 'sodium', MC, 0);
    await addJar(inst, 'sodium', MC, 1);
    await addJar(inst, 'fabric-api', MC);
    const r = await check(inst);
    assert.ok(r.items.some((i) => /installed twice/.test(i.text) && i.fix?.verb === 'disable'));
    await fixAllAndRecheck(inst);
  });

  await scenario('(i) Sodium breaks Iris 1.11.7 -> update Iris', async () => {
    const inst = await makeInstance('i breaks', MC);
    await addJar(inst, 'sodium', MC);
    await addJar(inst, 'iris', MC, /^1\.11\.7/);
    await addJar(inst, 'fabric-api', MC);
    const r = await check(inst);
    const iris = await newest('iris', MC);
    assert.ok(findFix(r, /^Update Iris( Shaders)? to /), 'an Update Iris fix');
    assert.ok(r.plan.actions.some((a) => a.versionId === iris.id), `to ${iris.version_number}`);
    await fixAllAndRecheck(inst);
  });

  await scenario('(j) 1.21.1: Sodium Extra without Sodium -> install Sodium for 1.21.1', async () => {
    const inst = await makeInstance('j 1.21.1', '1.21.1');
    await addJar(inst, 'sodium-extra', '1.21.1');
    const r = await check(inst);
    const sodium = await newest('sodium', '1.21.1');
    assert.ok(r.plan.actions.some((a) => a.versionId === sodium.id), `installs Sodium ${sodium.version_number}`);
    await fixAllAndRecheck(inst);
  });

  await scenario('(k) a clean instance stays clean and the launch check skips Modrinth', async () => {
    const inst = await makeInstance('k clean', MC);
    await addJar(inst, 'sodium', MC);
    await addJar(inst, 'fabric-api', MC);
    const java = await modcheck.javaMajorFor(instances.get(inst.id));
    assert.strictEqual(await modcheck.precheck(inst.id, { javaMajor: java }), null);
    const t = Date.now();
    assert.strictEqual(await modcheck.precheck(inst.id, { javaMajor: java }), null);
    assert.ok(Date.now() - t < 500, 'the second check is the cached fingerprint');
  });

  await scenario('(l) Zoomify alone -> installs its whole chain of required mods', async () => {
    const inst = await makeInstance('l zoomify', MC);
    await addJar(inst, 'zoomify', MC);
    const r = await check(inst);
    const slugs = r.plan.actions.filter((a) => a.type === 'install').map((a) => a.slug);
    assert.ok(slugs.includes('yacl'), 'YACL');
    assert.ok(slugs.includes('fabric-api'), 'Fabric API (YACL and Zoomify need it)');
    await fixAllAndRecheck(inst);
  });

  await scenario('(n) an old Fabric API Modrinth can\'t identify (repacked jar) -> replaced, not doubled', async () => {
    const inst = await makeInstance('n unknown jar', MC);
    await addJar(inst, 'konkrete', MC);
    const { file } = await addJar(inst, 'fabric-api', MC, /^0\.160\.5\+/);
    const AdmZip = require('adm-zip');
    const jarPath = path.join(instances.dir(inst.id), 'mods', file.filename);
    const zip = new AdmZip(jarPath);
    zip.addZipComment('repacked by hand');
    fs.rmSync(jarPath);
    zip.writeZip(path.join(instances.dir(inst.id), 'mods', 'my-fabric-api.jar'));
    const r = await check(inst);
    const api = await newest('fabric-api', MC);
    assert.ok(r.plan.actions.some((a) => a.type === 'update' && a.file === 'my-fabric-api.jar' && a.versionId === api.id), 'replaces my-fabric-api.jar with the newest Fabric API');
    await fixAllAndRecheck(inst);
    const jars = fs.readdirSync(path.join(instances.dir(inst.id), 'mods')).filter((f) => /fabric-api/.test(f));
    assert.deepStrictEqual(jars, [api.files.find((f) => f.primary).filename]);
  });

  await scenario('(o) Stellar instance: its own jar counts like any mod but is never turned off', async () => {
    const inst = await makeInstance('o stellar', MC);
    instances.update(inst.id, { stellar: true });
    await addJar(inst, 'fabric-api', MC, /^0\.160\.5\+/);
    const AdmZip = require('adm-zip');
    const zip = new AdmZip();
    const meta = { schemaVersion: 1, id: 'stellarclient', version: '1.0.0', name: 'Stellar Client', depends: { 'fabric-api': '>=0.165.0', minecraft: '~26.3', sodium: '*' } };
    zip.addFile('fabric.mod.json', Buffer.from(JSON.stringify(meta)));
    zip.writeZip(path.join(instances.dir(inst.id), 'mods', 'stellar-client.jar'));
    const r = await check(inst);
    assert.ok(r.plan.actions.some((a) => a.type === 'update' && a.slug === 'fabric-api'), 'updates Fabric API');
    assert.ok(r.plan.actions.some((a) => a.type === 'install' && a.slug === 'sodium'), 'installs Sodium');
    assert.ok(!r.plan.actions.some((a) => a.file === 'stellar-client.jar'), 'never touches stellar-client.jar');
    await fixAllAndRecheck(inst);
    // made for another Minecraft version: no fix offered, Stellar updates itself
    meta.depends.minecraft = '~26.4';
    zip.updateFile('fabric.mod.json', Buffer.from(JSON.stringify(meta)));
    zip.writeZip(path.join(instances.dir(inst.id), 'mods', 'stellar-client.jar'));
    const r2 = await check(inst);
    assert.strictEqual(r2.plan.actions.length, 0);
    assert.match(r2.items[0].note || '', /Stellar Client updates itself/);
  });

  await scenario('(m) offline: the problems still show, without fixes', async () => {
    const inst = await makeInstance('m offline', MC);
    await addJar(inst, 'appleskin', MC);
    const realFetch = global.fetch;
    global.fetch = async () => {
      const err = new TypeError('fetch failed');
      err.cause = Object.assign(new Error('getaddrinfo ENOTFOUND api.modrinth.com'), { code: 'ENOTFOUND' });
      throw err;
    };
    try {
      const r = await modcheck.run(inst.id, { javaMajor: 25 });
      assert.ok(!r.ok);
      assert.ok(r.offline, 'marked offline');
      assert.strictEqual(r.plan.actions.length, 0);
      assert.match(r.items[0].text, /AppleSkin needs Fabric API, which isn't installed\./);
      assert.strictEqual(r.items[0].fix, null);
    } finally {
      global.fetch = realFetch;
    }
  });

  const failed = results.filter((r) => r.startsWith('FAIL')).length;
  console.log(`\nmodcheck live tests: ${results.length - failed} passed, ${failed} failed`);
  if (!process.env.KEEP) fs.rmSync(root, { recursive: true, force: true });
  process.exit(failed ? 1 : 0);
})().catch((err) => {
  console.error(err);
  process.exit(1);
});
