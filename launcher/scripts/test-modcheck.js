// Unit tests for the mod check (src/main/modcheck.js): Fabric Loader's version and predicate rules, the
// problem finder and the plain-words text. No network. Run: node launcher/scripts/test-modcheck.js
const assert = require('assert');
const AdmZip = require('adm-zip');
// Outside Electron: download.js asks electron for the app version, which must not start a download.
const electronId = require.resolve('electron');
require.cache[electronId] = { id: electronId, filename: electronId, loaded: true, exports: { app: null } };
const mc = require('../src/main/modcheck');

let passed = 0;
let failed = 0;
function test(name, fn) {
  try {
    fn();
    passed++;
  } catch (err) {
    failed++;
    console.error(`FAIL ${name}\n  ${err.message}`);
  }
}

const sign = (n) => (n < 0 ? -1 : n > 0 ? 1 : 0);
const cmp = (a, b) => sign(mc.compareVersions(a, b));
const ok = (pred, version) => mc.depMatches(pred, version);

// ---------- SemanticVersionImpl ----------

test('equal versions, zero padding', () => {
  assert.strictEqual(cmp('1.0.0', '1.0.0'), 0);
  assert.strictEqual(cmp('1.0', '1.0.0'), 0);
  assert.strictEqual(cmp('1', '1.0.0.0'), 0);
  assert.strictEqual(cmp('1.2.10', '1.2.9'), 1);
  assert.strictEqual(cmp('26.3', '1.21.11'), 1);
});

test('SemVer pre-release order (semver.org chain)', () => {
  const chain = ['1.0.0-alpha', '1.0.0-alpha.1', '1.0.0-alpha.beta', '1.0.0-beta', '1.0.0-beta.2', '1.0.0-beta.11', '1.0.0-rc.1', '1.0.0'];
  for (let i = 0; i + 1 < chain.length; i++) assert.strictEqual(cmp(chain[i], chain[i + 1]), -1, `${chain[i]} < ${chain[i + 1]}`);
});

test('empty pre-release sorts first', () => {
  assert.strictEqual(cmp('1.0.0-', '1.0.0-alpha'), -1);
  assert.strictEqual(cmp('1.0.0-', '1.0.0'), -1);
  assert.strictEqual(cmp('26.3-', '26.3-rc.1'), -1);
});

test('build metadata never counts', () => {
  assert.strictEqual(cmp('0.9.4+mc26.3', '0.9.4+mc1.21.1'), 0);
  assert.strictEqual(cmp('1.0.0+b', '1.0.0'), 0);
});

test('numeric pre-release parts compare by length then text (leading zero is not numeric)', () => {
  assert.strictEqual(cmp('1.0.0-beta.9', '1.0.0-beta.10'), -1);
  assert.strictEqual(cmp('1.0.0-01', '1.0.0-1'), 1); // "01" isn't an unsigned integer, so it sorts after numbers
  assert.strictEqual(cmp('1.0.0-1', '1.0.0-a'), -1);
});

test('leading zeros in components are numbers', () => {
  assert.strictEqual(mc.parseVersion('01.02').friendly, '1.2');
  assert.strictEqual(cmp('1.01', '1.1'), 0);
});

test('StringVersion fallbacks', () => {
  assert.strictEqual(mc.parseVersion('mc1.20.1-0.5.8').semantic, false);
  assert.strictEqual(mc.parseVersion('1.0.0-alpha..1').semantic, false); // empty pre-release part
  assert.strictEqual(mc.parseVersion('1..2').semantic, false);
  assert.strictEqual(mc.parseVersion('1.2.').semantic, false);
  assert.strictEqual(mc.parseVersion('v1.0').semantic, false);
  assert.strictEqual(mc.parseVersion('1.99999999999').semantic, false); // bigger than an int
  assert.strictEqual(mc.parseVersion('1.x').semantic, false); // x only counts in predicates
  assert.strictEqual(cmp('mc1.20-0.5.8', 'mc1.20-0.5.9'), -1);
  assert.strictEqual(cmp('abc', '1.0'), 1); // 'a' > '1' as text
});

// ---------- VersionPredicateParser / VersionComparisonOperator ----------

test('any', () => {
  assert.ok(ok('*', '1.0'));
  assert.ok(ok('', 'whatever'));
  assert.ok(ok('  ', '1.0')); // only spaces: no terms
});

test('operators', () => {
  assert.ok(ok('>=0.6', '0.6.0'));
  assert.ok(!ok('>=0.6', '0.5.8'));
  assert.ok(ok('<=1.2', '1.2'));
  assert.ok(!ok('<1.2', '1.2'));
  assert.ok(ok('>1.2', '1.2.1'));
  assert.ok(ok('=1.2', '1.2.0'));
  assert.ok(ok('1.2', '1.2.0'));
  assert.ok(!ok('1.2', '1.2.1'));
});

test('AND ranges with spaces', () => {
  const r = '>=1.20.5 <1.21.2';
  assert.ok(ok(r, '1.20.5'));
  assert.ok(ok(r, '1.21.1'));
  assert.ok(!ok(r, '1.21.2'));
  assert.ok(!ok(r, '1.20.4'));
  assert.ok(ok('  >=1.0   <2.0 ', '1.5'));
});

test('arrays are OR', () => {
  const r = ['>=1.0 <1.5', '>=2.0'];
  assert.ok(ok(r, '1.2'));
  assert.ok(!ok(r, '1.7'));
  assert.ok(ok(r, '2.1'));
  assert.ok(!ok([], '1.0')); // an empty list matches nothing
});

test('tilde: same major and minor', () => {
  assert.ok(ok('~1.21', '1.21.4'));
  assert.ok(ok('~1.21', '1.21'));
  assert.ok(!ok('~1.21', '1.22'));
  assert.ok(!ok('~1.21.3', '1.21.2'));
  assert.ok(ok('~1', '1.0.5')); // ~1 pins minor 0
  assert.ok(!ok('~1', '1.1'));
  assert.ok(ok('~26.3-', '26.3'));
  assert.ok(ok('~26.3-', '26.3.2'));
  assert.ok(ok('~26.3-', '26.3-rc.1'));
  assert.ok(!ok('~26.3-', '26.4'));
});

test('caret: same major', () => {
  assert.ok(ok('^1.2.3', '1.9'));
  assert.ok(!ok('^1.2.3', '2.0'));
  assert.ok(!ok('^1.2.3', '1.2.2'));
});

test('.x wildcards', () => {
  assert.ok(ok('1.21.x', '1.21'));
  assert.ok(ok('1.21.x', '1.21.10'));
  assert.ok(ok('1.21.x', '1.21-beta.1')); // ~1.21- includes its pre-releases
  assert.ok(!ok('1.21.x', '1.22'));
  assert.ok(!ok('1.21.x', '1.20.6'));
  assert.ok(ok('1.21.X', '1.21.3'));
  assert.ok(ok('1.21.*', '1.21.3'));
  assert.ok(ok('1.x', '1.99.3'));
  assert.ok(!ok('1.x', '2.0'));
  assert.ok(!ok('1.x', '0.9'));
  assert.ok(ok('1.x.x', '1.5')); // extra wildcards are dropped
  assert.ok(ok('=1.2.x', '1.2.7')); // "=" is allowed with .x
  assert.ok(ok('26.3.x', '26.3.1'));
  assert.ok(!ok('26.3', '26.3.1'));
});

test('a.b.c.x becomes >=a.b.c- <a.b.(c+1)-', () => {
  assert.ok(ok('1.2.3.x', '1.2.3.5'));
  assert.ok(ok('1.2.3.x', '1.2.3'));
  assert.ok(!ok('1.2.3.x', '1.2.4'));
  assert.ok(!ok('1.2.3.x', '1.2.4-alpha')); // 1.2.4-alpha > 1.2.4-
});

test('invalid predicates throw like Fabric', () => {
  assert.throws(() => mc.parsePredicate('>=1.2.x'), mc.VersionError);
  assert.throws(() => mc.parsePredicate('>='), mc.VersionError); // empty version
  assert.throws(() => mc.parsePredicate('>mc1.20'), mc.VersionError); // exclusive bound needs SemVer
  // an interjacent wildcard isn't SemVer either, so it becomes a plain string (equality only)
  assert.ok(!ok('1.x.2', '1.5.2'));
  assert.throws(() => mc.parsePredicate('x.x'), mc.VersionError);
  // a pre-release with an x-range isn't SemVer, so Fabric keeps it as a plain string to compare equal to
  assert.ok(!ok('1.x-beta', '1.5'));
  assert.ok(ok('1.x-beta', '1.x-beta'));
});

test('lone "x" is a string version, matching only "x"', () => {
  assert.ok(!ok('x', '1.0'));
  assert.ok(ok('x', 'x'));
});

test('non-SemVer predicates: inclusive operators become string equality', () => {
  assert.ok(ok('>=mc1.20-0.5.8', 'mc1.20-0.5.8'));
  assert.ok(!ok('>=mc1.20-0.5.8', 'mc1.20-0.5.9')); // Fabric does not order these
  assert.ok(!ok('>=0.5', 'mc1.20-0.5.8')); // SemVer bound, non-SemVer version: equality only
  assert.ok(!ok('<1.0', 'mc1.0')); // exclusive bound with a string version never matches
});

// Answers taken from Fabric Loader 0.20.1's own classes (a differential run of 11,778 cases agreed fully).
test('edge cases checked against Fabric Loader itself', () => {
  assert.ok(!ok('=*', '1.0')); // "*" after an operator is the string "*"
  assert.ok(!ok('>=*', '1.0'));
  assert.throws(() => mc.parsePredicate('*.x'), mc.VersionError);
  assert.ok(ok('>=01.02', '1.2'));
  assert.ok(ok('^0', '0.9'));
  assert.ok(!ok('~0', '0.1'));
  assert.ok(!ok('>=1.0 >=2.0', '1.5'));
  assert.ok(ok('<2 >1', '1.5'));
  assert.ok(ok('>=v1.0', 'v1.0'));
  assert.ok(!ok('>=v1.0', 'v1.1'));
  assert.ok(ok('1.0.0-beta.x', '1.0.0-beta.x')); // no x-ranges inside pre-releases
  assert.ok(ok('>1.0.0-rc', '1.0.0-rc.1'));
  assert.ok(ok('^1.0.0-alpha', '1.0.0-beta'));
  assert.ok(ok('>=1.0.0-', '1.0.0-alpha'));
  assert.ok(!ok('>=1.0', '1.0.0-+b'));
  assert.strictEqual(cmp('1.0.0+', '1.0.0'), 0);
  assert.strictEqual(cmp('99999999999', '1'), 1); // too big for an int: a string, and '9' > '1'
  assert.strictEqual(cmp('-1', '1'), -1);
});

test('build metadata in a predicate is ignored', () => {
  assert.ok(ok('0.9.4+mc26.3', '0.9.4+mc26.3'));
  assert.ok(ok('0.9.4+mc26.3', '0.9.4+other'));
  assert.ok(!ok('0.9.4+mc26.3', '0.9.5+mc26.3'));
});

test('Minecraft versions', () => {
  assert.ok(ok('>=1.21-beta.2', '26.3'));
  assert.ok(ok('~1.21', '1.21.1'));
  assert.ok(ok('>=26.3-', '26.3'));
  assert.ok(!ok('1.21.1', '26.3'));
  assert.strictEqual(mc.normalizeMinecraft('26.3'), '26.3');
  assert.strictEqual(mc.normalizeMinecraft('1.21.1'), '1.21.1');
  assert.strictEqual(mc.normalizeMinecraft('1.21-pre1'), '1.21-beta.1');
  assert.strictEqual(mc.normalizeMinecraft('1.21-rc1'), '1.21-rc.1');
  assert.strictEqual(mc.normalizeMinecraft('26.1-snapshot-2'), '26.1-alpha.2');
  assert.strictEqual(mc.normalizeMinecraft('26.1-pre-1'), '26.1-pre.1');
  assert.strictEqual(mc.normalizeMinecraft('24w10a'), null); // needs Mojang's release table: not checked
  assert.ok(ok('>=26.1-alpha.1', mc.normalizeMinecraft('26.1-pre-1')));
});

test('Java', () => {
  assert.ok(ok('>=21', '21'));
  assert.ok(!ok('>=25', '21'));
});

// ---------- words ----------

test('describeDep', () => {
  assert.strictEqual(mc.describeDep('>=0.6'), '0.6 or newer');
  assert.strictEqual(mc.describeDep('<0.6'), 'older than 0.6');
  assert.strictEqual(mc.describeDep('0.9.4+mc26.3'), '0.9.4');
  assert.strictEqual(mc.describeDep('~26.3-'), '26.3.x');
  assert.strictEqual(mc.describeDep('1.21.x'), '1.21.x');
  assert.strictEqual(mc.describeDep('~26.4'), '26.4.x');
  assert.strictEqual(mc.describeDep('~0.9.3'), '0.9.3 or a newer 0.9.x');
  assert.strictEqual(mc.describeDep('^2'), '2.x');
  assert.strictEqual(mc.describeDep('*'), '');
  assert.strictEqual(mc.describeDep('>=1.20.5 <1.21.2'), '1.20.5 or newer, but older than 1.21.2');
  assert.strictEqual(mc.describeDep(['1.21.1', '1.21.2']), '1.21.1 or 1.21.2');
  assert.strictEqual(mc.displayVersion('0.6.0+mc1.21.1'), '0.6.0');
});

// ---------- jars ----------

function fmj(obj, nested = []) {
  const zip = new AdmZip();
  zip.addFile('fabric.mod.json', Buffer.from(JSON.stringify({ schemaVersion: 1, ...obj, jars: nested.map((n) => ({ file: `META-INF/jars/${n.name}` })) })));
  for (const n of nested) zip.addFile(`META-INF/jars/${n.name}`, n.buffer);
  return zip.toBuffer();
}

test('readJar reads nested jars, provides and dependencies', () => {
  const inner = fmj({ id: 'fabric-screen-api-v1', version: '2.0.1', depends: { fabricloader: '>=0.15' } });
  const outer = fmj({ id: 'fabric-api', version: '0.169.4+26.3', name: 'Fabric API', provides: ['fabric-api-alias'], depends: { minecraft: '~26.3-' } }, [{ name: 'screen.jar', buffer: inner }]);
  const read = mc.readJar(outer);
  assert.strictEqual(read.mods.length, 2);
  assert.strictEqual(read.mods[0].id, 'fabric-api');
  assert.strictEqual(read.mods[0].nested, false);
  assert.deepStrictEqual(read.mods[0].provides, ['fabric-api-alias']);
  assert.strictEqual(read.mods[1].id, 'fabric-screen-api-v1');
  assert.strictEqual(read.mods[1].nested, true);
  assert.match(read.sha1, /^[0-9a-f]{40}$/);
  assert.match(read.sha512, /^[0-9a-f]{128}$/);
});

// A zip with one name twice, stored (adm-zip won't write one).
function dupZip(files) {
  const zlib = require('zlib');
  const locals = [];
  const central = [];
  let offset = 0;
  for (const [name, body] of files) {
    const data = Buffer.isBuffer(body) ? body : Buffer.from(body);
    const n = Buffer.from(name);
    const crc = zlib.crc32(data);
    const l = Buffer.alloc(30);
    l.writeUInt32LE(0x04034b50, 0); l.writeUInt16LE(10, 4); l.writeUInt32LE(crc, 14); l.writeUInt32LE(data.length, 18); l.writeUInt32LE(data.length, 22); l.writeUInt16LE(n.length, 26);
    const c = Buffer.alloc(46);
    c.writeUInt32LE(0x02014b50, 0); c.writeUInt16LE(20, 4); c.writeUInt16LE(10, 6); c.writeUInt32LE(crc, 16); c.writeUInt32LE(data.length, 20); c.writeUInt32LE(data.length, 24); c.writeUInt16LE(n.length, 28); c.writeUInt32LE(offset, 42);
    locals.push(l, n, data);
    central.push(c, n);
    offset += 30 + n.length + data.length;
  }
  const dir = Buffer.concat(central);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(files.length, 8); end.writeUInt16LE(files.length, 10); end.writeUInt32LE(dir.length, 12); end.writeUInt32LE(offset, 16);
  return Buffer.concat([...locals, dir, end]);
}

test('a jar holding fabric.mod.json twice is read like Java does (Dandelion inside Skyblocker; adm-zip refuses it)', () => {
  const two = (a, b) => dupZip([['fabric.mod.json', JSON.stringify({ schemaVersion: 1, id: a, version: '1.0.0' })], ['fabric.mod.json', JSON.stringify({ schemaVersion: 1, id: b, version: '1.0.0' })]]);
  // nested: read as a stream, the first copy wins
  const outer = fmj({ id: 'skyblockerx', version: '1.0.0' }, [{ name: 'dandelion.jar', buffer: two('dandelionx', 'libninepatchx') }]);
  assert.deepStrictEqual(mc.readJar(outer).mods.map((m) => m.id), ['skyblockerx', 'dandelionx']);
  // in the mods folder: java.util.zip.ZipFile, the last copy wins (checked with FabricCheck.java on Java 25)
  assert.deepStrictEqual(mc.readJar(two('first', 'last')).mods.map((m) => m.id), ['last']);
});

const rawJar = (text) => {
  const zip = new AdmZip();
  zip.addFile('fabric.mod.json', Buffer.isBuffer(text) ? text : Buffer.from(text));
  return mc.readJar(zip.toBuffer());
};

// Fabric Loader 0.20.1 reads fabric.mod.json with a strict gson JsonReader (checked with FabricCheck.java).
test('comments and trailing commas: Fabric refuses the jar, so it is flagged (named from a lenient read)', () => {
  const read = rawJar('{\n // a comment with "quotes"\n "schemaVersion": 1, "id": "x", "version": "1.0", "name": "a // not a comment",\n}');
  assert.strictEqual(read.mods.length, 1);
  assert.ok(read.mods[0].invalid);
  assert.strictEqual(read.mods[0].name, 'a // not a comment');
  assert.ok(rawJar('{"schemaVersion":1,"id":"xy","version":"1.0","depends":{"a":"*",},}').mods[0].invalid);
});

test('raw newlines and control characters inside strings are fine (Entity Texture Features has them)', () => {
  const read = rawJar('{"schemaVersion":1,"id":"entity_texture_features","version":"7.2.10","description":"line one\nline two\ttab \u0001","depends":{"fabricloader":">=0.15"}}'); // raw newline, tab and U+0001 inside a string
  assert.strictEqual(read.mods.length, 1);
  assert.ok(!read.mods[0].invalid);
  assert.deepStrictEqual(read.mods[0].depends, { fabricloader: '>=0.15' });
});

test('BOM, trailing text after the object, case-insensitive literals', () => {
  assert.strictEqual(rawJar(Buffer.concat([Buffer.from([0xef, 0xbb, 0xbf]), Buffer.from('{"schemaVersion":1,"id":"xy","version":"1.0"}')])).mods[0].id, 'xy');
  assert.ok(!rawJar('{"schemaVersion":1,"id":"xy","version":"1.0"} junk').mods[0].invalid);
  assert.ok(!rawJar('{"schemaVersion":1,"id":"xy","version":"1.0","custom":{"a":True,"b":NULL}}').mods[0].invalid);
});

test('schema 0: requires are dependencies, conflicts are breaks, side is the environment', () => {
  const m = rawJar('{"id":"old","version":"1.0","requires":{"fabric":"*"},"conflicts":{"other":"<2"},"side":"client"}').mods[0];
  assert.deepStrictEqual(m.depends, { fabric: '*' });
  assert.deepStrictEqual(m.breaks, { other: '<2' });
  assert.strictEqual(m.environment, 'client');
});

test('a key given twice: both blocks count, like Fabric', () => {
  const m = rawJar('{"schemaVersion":1,"id":"xy","version":"1.0","depends":{"a":"1"},"depends":{"b":"2"}}').mods[0];
  assert.deepStrictEqual(m.depends, { a: '1', b: '2' });
});

test('what Fabric refuses: bad ids, versions, environments, predicates, schema versions', () => {
  const bad = (json) => assert.ok(rawJar(json).mods[0]?.invalid, json);
  bad('{"schemaVersion":1,"id":"Upper","version":"1.0"}');
  bad('{"schemaVersion":1,"id":"a","version":"1.0"}');
  bad('{"schemaVersion":1,"id":"xy","version":1.5}');
  bad('{"schemaVersion":1,"id":"xy","version":""}');
  bad('{"schemaVersion":1,"id":"xy","version":"1.0","environment":"both"}');
  bad('{"schemaVersion":1,"id":"xy","version":"1.0","depends":{"a":">=1.x"}}');
  bad('{"schemaVersion":1,"id":"xy","version":"1.0","depends":{"a":1}}');
  bad('{"schemaVersion":1,"id":"xy","version":"1.0","provides":["Bad.Id"]}');
  bad('{"schemaVersion":2,"id":"xy","version":"1.0"}');
  bad('{"schemaVersion":"1","id":"xy","version":"1.0"}');
  bad('{"schemaVersion":1,"id":"xy","version":"1.0","name":"a\\qb"}');
  assert.ok(!rawJar('{"schemaVersion":1,"id":"a_1-b","version":"1.0","environment":"CLIENT"}').mods[0].invalid);
});

test('a jar Fabric cannot read is a problem with a fix (update or turn off)', () => {
  const read = rawJar('{"schemaVersion":1,"id":"xy","version":"1.0",}');
  const s = { jars: [{ key: 'xy.jar', file: 'xy.jar', mods: read.mods }], mc: '26.3', loader: '0.20.1', java: 25 };
  const p = mc.check(s);
  assert.deepStrictEqual(p.map((x) => x.kind), ['invalid']);
  assert.match(mc.sentence(s, p[0]), /Fabric can't read its fabric\.mod\.json/);
});

// ---------- the check ----------

const mod = (id, version, extra = {}) => ({ id, version, name: extra.name || id, provides: extra.provides || [], depends: extra.depends || {}, breaks: extra.breaks || {}, environment: extra.environment || '*', nested: Boolean(extra.nested) });
const jar = (key, ...mods) => ({ key, file: key, mods });
const state = (jars, extra = {}) => ({ jars, mc: '26.3', mcLabel: '26.3', loader: '0.20.1', java: 25, ...extra });
const kinds = (s) => mc.check(s).map((p) => `${p.kind}:${p.mod.id}${p.dep ? `>${p.dep.id}` : ''}`).sort();

test('clean set', () => {
  assert.deepStrictEqual(kinds(state([jar('a.jar', mod('a', '1.0', { depends: { b: '>=1', minecraft: '26.3', fabricloader: '>=0.16', java: '>=21' } })), jar('b.jar', mod('b', '1.2'))])), []);
});

test('missing dependency', () => {
  assert.deepStrictEqual(kinds(state([jar('se.jar', mod('sodium-extra', '0.9.7', { depends: { sodium: '0.9.4+mc26.3' } }))])), ['missing:sodium-extra>sodium']);
});

test('wrong version, with the plain sentence', () => {
  const s = state([jar('se.jar', mod('sodium-extra', '0.6.0', { name: 'Sodium Extra', depends: { sodium: '>=0.6' } })), jar('s.jar', mod('sodium', '0.5.8+mc1.20.1', { name: 'Sodium' }))]);
  const problems = mc.check(s);
  assert.deepStrictEqual(problems.map((p) => p.kind), ['wrong-version']);
  assert.strictEqual(mc.sentence(s, problems[0]), 'Sodium Extra needs Sodium 0.6 or newer. You have 0.5.8.');
});

test('Minecraft, loader and Java', () => {
  const s = state([jar('m.jar', mod('modmenu', '11.0.5', { depends: { minecraft: '~1.21', fabricloader: '>=0.21', java: '>=26' } }))]);
  assert.deepStrictEqual(kinds(s), ['java:modmenu>java', 'loader:modmenu>fabricloader', 'minecraft:modmenu>minecraft']);
  // unknown Minecraft (an old-style snapshot) or Java (custom Java): not checked
  assert.deepStrictEqual(kinds({ ...s, mc: null, java: null }), ['loader:modmenu>fabricloader']);
});

test('breaks', () => {
  const s = state([jar('sodium.jar', mod('sodium', '0.9.4', { breaks: { iris: '<=1.12.0' } })), jar('iris.jar', mod('iris', '1.11.7'))]);
  assert.deepStrictEqual(kinds(s), ['breaks:sodium>iris']);
  const fine = state([jar('sodium.jar', mod('sodium', '0.9.4', { breaks: { iris: '<=1.12.0' } })), jar('iris.jar', mod('iris', '1.12.3'))]);
  assert.deepStrictEqual(kinds(fine), []);
});

test('duplicates (two jars, same id)', () => {
  const s = state([jar('sodium-a.jar', mod('sodium', '0.9.3')), jar('sodium-b.jar', mod('sodium', '0.9.4'))]);
  const p = mc.check(s);
  assert.strictEqual(p.length, 1);
  assert.strictEqual(p[0].kind, 'duplicate');
  assert.strictEqual(p[0].jars[0].key, 'sodium-b.jar'); // newest first
});

test('provides and nested jars satisfy dependencies', () => {
  const s = state([
    jar('mm.jar', mod('modmenu', '21.0.3', { depends: { 'fabric-screen-api-v1': '*', indium: '*' } })),
    jar('api.jar', mod('fabric-api', '0.169.4'), mod('fabric-screen-api-v1', '2.0.1', { nested: true })),
    jar('sodium.jar', mod('sodium', '0.9.4', { provides: ['indium'] })),
  ]);
  assert.deepStrictEqual(kinds(s), []);
});

test('"fabric" is Fabric API', () => {
  assert.deepStrictEqual(kinds(state([jar('a.jar', mod('a', '1', { depends: { fabric: '*' } })), jar('api.jar', mod('fabric-api', '0.169.4'))])), []);
});

test('a jar in the mods folder beats a nested copy', () => {
  const s = state([
    jar('a.jar', mod('a', '1', { depends: { lib: '>=2' } }), mod('lib', '2.5', { nested: true })),
    jar('lib.jar', mod('lib', '1.0')),
  ]);
  assert.deepStrictEqual(kinds(s), ['wrong-version:a>lib']);
});

test('nested-only: any nested copy that fits will do', () => {
  const s = state([
    jar('a.jar', mod('a', '1', { depends: { lib: '<2' } }), mod('lib', '1.5', { nested: true })),
    jar('b.jar', mod('b', '1', { depends: { lib: '>=1' } }), mod('lib', '2.5', { nested: true })),
  ]);
  assert.deepStrictEqual(kinds(s), []);
});

// Fabric loads jar-in-jar mods only "if possible" (ModLoadCondition.IF_POSSIBLE): checked with FabricCheck.java.
const kindsSoft = (st) => mc.check(st).map((p) => `${p.soft ? 'soft ' : ''}${p.kind}:${p.mod.id}${p.dep ? `>${p.dep.id}` : ''}`).sort();

test('a nested module Fabric can\'t load is left out, not fatal (c2me natives on Java 21)', () => {
  const s = state([jar('c2me.jar', mod('c2me', '0.3.0', { depends: { java: '>=21' } }), mod('c2me-opts-natives-math', '0.3.0', { nested: true, depends: { java: '>=25', 'c2me-base': '*' } }), mod('c2me-base', '0.3.0', { nested: true }))], { java: 21 });
  assert.deepStrictEqual(kindsSoft(s), []);
});

test('a bundle whose modules need a missing library: soft (Fabric loads it), with the library named', () => {
  const s = state([jar('cca.jar', mod('cardinal-components', '8.1.0'), mod('cardinal-components-base', '8.1.0', { nested: true, depends: { 'fabric-api-base': '*' } }), mod('cardinal-components-entity', '8.1.0', { nested: true, depends: { 'cardinal-components-base': '*', 'fabric-api-base': '*' } }))]);
  assert.deepStrictEqual(kindsSoft(s), ['soft missing:cardinal-components-base>fabric-api-base', 'soft missing:cardinal-components-entity>fabric-api-base']);
});

test('a mod that needs a left-out module: hard, with the reason that module is left out', () => {
  const s = state([
    jar('cca.jar', mod('cardinal-components', '8.1.0'), mod('cardinal-components-base', '8.1.0', { nested: true, depends: { 'fabric-api-base': '*' } })),
    jar('user.jar', mod('user', '1.0', { depends: { 'cardinal-components-base': '>=8' } })),
  ]);
  assert.deepStrictEqual(kindsSoft(s), ['missing:cardinal-components-base>fabric-api-base']);
});

test('a nested module that breaks with a loaded mod is just left out', () => {
  const s = state([jar('a.jar', mod('a', '1'), mod('a-compat', '1', { nested: true, breaks: { b: '*' } })), jar('b.jar', mod('b', '1'))]);
  assert.deepStrictEqual(kindsSoft(s), []);
  const s2 = state([jar('a.jar', mod('a', '1', { breaks: { 'b-module': '*' } })), jar('b.jar', mod('b', '1'), mod('b-module', '1', { nested: true }))]);
  assert.deepStrictEqual(kindsSoft(s2), []);
});

test('a mod listing its own id under provides: Fabric sees it twice and refuses (checked with FabricCheck.java)', () => {
  const st = state([jar('same.jar', mod('fx-same', '1.0.0', { provides: ['fx-same'] }))]);
  assert.deepStrictEqual(kinds(st), ['invalid:fx-same']);
  assert.match(mc.sentence(st, mc.check(st)[0]), /lists its own id under "provides"/);
  // providing another mod's id is fine on its own
  assert.deepStrictEqual(kinds(state([jar('a.jar', mod('fx-a', '1.0.0', { provides: ['fx-b'] }))])), []);
});

test('server-only mods are ignored on the client', () => {
  assert.deepStrictEqual(kinds(state([jar('s.jar', mod('srv', '1', { environment: 'server', depends: { nothere: '*' } }))])), []);
});

test('mixinextras comes with Fabric Loader', () => {
  assert.deepStrictEqual(kinds(state([jar('a.jar', mod('a', '1', { depends: { mixinextras: '>=0.3.5' } }))])), []);
});

test('Fabric API module ids map to Fabric API', () => {
  const { knownSlug, guessVersion } = mc._internal;
  assert.strictEqual(knownSlug('fabric-key-binding-api-v1'), 'fabric-api');
  assert.strictEqual(knownSlug('cloth-config2'), 'cloth-config');
  assert.strictEqual(knownSlug('yet_another_config_lib_v3'), 'yacl');
  assert.strictEqual(knownSlug('fabric-language-kotlin'), 'fabric-language-kotlin');
  assert.strictEqual(guessVersion('mc26.3-0.9.4-fabric'), '0.9.4');
  assert.strictEqual(guessVersion('mc1.21.1-0.9.7+fabric'), '0.9.7');
  assert.strictEqual(guessVersion('0.169.4+26.3'), '0.169.4+26.3');
});

test('resolver output in a crash log is recognised', () => {
  assert.ok(mc.resolverFailed("Incompatible mods found!\n - Mod 'Sodium Extra' (sodium-extra) 0.9.7 requires version 0.9.4 of sodium, which is missing!"));
  assert.ok(mc.resolverFailed("Mod 'Mod Menu' (modmenu) 21.0.3 requires any version of fabric-screen-api-v1, which is missing!"));
  assert.ok(mc.resolverFailed("- Mod 'X' (x) 1.0 requires version 2.0 or later of y, but only the wrong version is present: 1.0!"));
  assert.ok(mc.resolverFailed("- Mod 'Sodium' (sodium) 0.9.4 is incompatible with any version of iris"));
  assert.ok(!mc.resolverFailed('java.lang.OutOfMemoryError: Java heap space'));
});

// ---------- planning, against a fake Modrinth ----------

/** A context like newContext's, answering from a table: projects { id: { slug, title, versions: [{ id, number, mods, deps }] } } (newest first). */
function fakeContext(projects, mcVersion = '26.3') {
  const versionObj = (pid, v) => ({ id: v.id, project_id: pid, version_number: v.number, date_published: v.date || '2026-01-01', game_versions: [mcVersion], dependencies: (v.deps || []).map((d) => ({ project_id: d, dependency_type: 'required' })), files: [{ primary: true, url: `https://cdn.modrinth.com/data/${pid}/${v.id}.jar`, filename: `${v.id}.jar`, size: 1, hashes: { sha1: v.id.padEnd(40, '0') } }] });
  const find = (ref) => Object.entries(projects).find(([id, p]) => id === ref || p.slug === ref);
  const ctx = { mc: mcVersion, offline: false, downloads: 0, notes: new Map(), depTitles: new Map(), onProgress: () => {} };
  ctx.project = async (ref) => {
    const hit = find(ref);
    return hit ? { id: hit[0], slug: hit[1].slug, title: hit[1].title, icon_url: null } : null;
  };
  ctx.projects = async (ids) => (await Promise.all([...new Set(ids)].map(ctx.project))).filter(Boolean);
  ctx.versions = async (pid) => (find(pid)?.[1].versions || []).map((v) => versionObj(find(pid)[0], v));
  ctx.versionMeta = async (version) => {
    const p = find(version.project_id)[1];
    const v = p.versions.find((x) => x.id === version.id);
    return { mods: v.mods, cacheFile: null, file: version.files[0] };
  };
  ctx.search = async () => ({ hits: [] });
  ctx.loaders = async () => [{ loader: { version: '0.20.1', stable: true } }];
  return ctx;
}
const planOf = async (ctx, jars) => {
  const base = { jars: new Map(jars.map((j) => [j.key, j])), loader: '0.20.1', actions: new Map(), mc: '26.3', java: 25 };
  const problems = mc.check({ jars, mc: '26.3', loader: '0.20.1', java: 25 });
  return mc._internal.planFixes(ctx, base, problems);
};
const atests = [];
const atest = (name, fn) => atests.push([name, fn]);

atest('an outdated jar is updated to the newest build even when that build needs one more library', async () => {
  const ctx = fakeContext({
    AAAA: { slug: 'alpha', title: 'Alpha', versions: [
      { id: 'a3', number: '3.0.0', deps: ['LLLL'], mods: [mod('alpha', '3.0.0', { depends: { minecraft: '~26.3', lib: '*' } })] },
      { id: 'a2', number: '2.0.0', mods: [mod('alpha', '2.0.0', { depends: { minecraft: '~26.3' } })] },
    ] },
    LLLL: { slug: 'lib', title: 'Lib', versions: [{ id: 'l1', number: '1.0.0', mods: [mod('lib', '1.0.0')] }] },
  });
  const old = { key: 'alpha-1.jar', file: 'alpha-1.jar', projectId: 'AAAA', mrVersion: { id: 'a1', game_versions: ['1.21.11'] }, otherVersion: { gameVersions: ['1.21.11'] }, mods: [mod('alpha', '1.0.0', { depends: { minecraft: '~1.21' } })] };
  const r = await planOf(ctx, [old]);
  const actions = [...r.plan.actions.values()];
  assert.ok(actions.some((a) => a.type === 'update' && a.versionId === 'a3'), `updates to 3.0.0, got ${actions.map((a) => `${a.type} ${a.versionId}`).join(', ')}`);
  assert.ok(actions.some((a) => a.type === 'install' && a.versionId === 'l1'), 'and installs Lib');
  assert.strictEqual(r.remaining.length, 0);
});

atest('the newest build is still passed over when it can\'t work (its library has no build)', async () => {
  const ctx = fakeContext({
    AAAA: { slug: 'alpha', title: 'Alpha', versions: [
      { id: 'a3', number: '3.0.0', mods: [mod('alpha', '3.0.0', { depends: { minecraft: '~26.3', nowhere: '*' } })] },
      { id: 'a2', number: '2.0.0', mods: [mod('alpha', '2.0.0', { depends: { minecraft: '~26.3' } })] },
    ] },
  });
  const old = { key: 'alpha-1.jar', file: 'alpha-1.jar', projectId: 'AAAA', mrVersion: { id: 'a1' }, mods: [mod('alpha', '1.0.0', { depends: { minecraft: '~1.21' } })] };
  const r = await planOf(ctx, [old]);
  assert.ok([...r.plan.actions.values()].some((a) => a.type === 'update' && a.versionId === 'a2'));
  assert.strictEqual(r.remaining.length, 0);
});

atest('a mod missing several libraries gets them installed, not swapped for an older build that lists them (BetterEnd)', async () => {
  const ctx = fakeContext({
    BEND: { slug: 'betterend', title: 'BetterEnd', versions: [
      { id: 'b2', number: '26.302.2', deps: ['FAPI', 'BCLB', 'WOVR'], mods: [mod('betterend', '26.302.2', { depends: { 'fabric-api': '>=0.155', bclib: '26.302.x', wover: '26.302.x' } })] },
      { id: 'b1', number: '26.302.1', deps: ['FAPI', 'BCLB', 'WOVR'], mods: [mod('betterend', '26.302.1', { depends: { 'fabric-api': '>=0.155', bclib: '26.302.x', wover: '26.302.x' } })] },
    ] },
    FAPI: { slug: 'fabric-api', title: 'Fabric API', versions: [{ id: 'f1', number: '0.170.0+26.3', mods: [mod('fabric-api', '0.170.0+26.3')] }] },
    BCLB: { slug: 'bclib', title: 'BCLib', versions: [{ id: 'c1', number: '26.302.2', mods: [mod('bclib', '26.302.2')] }] },
    WOVR: { slug: 'worldweaver', title: 'World Weaver', versions: [{ id: 'w1', number: '26.302.2', mods: [mod('wover', '26.302.2')] }] },
  });
  const mine = { key: 'betterend.jar', file: 'betterend.jar', sha1: 'b2'.padEnd(40, '0'), projectId: 'BEND', mrVersion: (await ctx.versions('BEND'))[0], mods: [mod('betterend', '26.302.2', { depends: { 'fabric-api': '>=0.155', bclib: '26.302.x', wover: '26.302.x' } })] };
  const r = await planOf(ctx, [mine]);
  const actions = [...r.plan.actions.values()];
  assert.deepStrictEqual(actions.map((a) => `${a.type} ${a.versionId}`).sort(), ['install c1', 'install f1', 'install w1']);
  assert.strictEqual(r.remaining.length, 0);
});

atest('builds for other Minecraft versions compare by date, not number (Sound Physics: 1.21.11-1.5.5 -> 1.5.5+26.3 is an update)', async () => {
  const ctx = fakeContext({
    SPRM: { slug: 'sound-physics-remastered', title: 'Sound Physics Remastered', versions: [
      { id: 's2', number: 'fabric-1.5.5+26.3', date: '2026-11-01', mods: [mod('sound_physics_remastered', '1.5.5+26.3', { depends: { minecraft: '26.3.x' } })] },
    ] },
  });
  const old = { key: 'spr.jar', file: 'spr.jar', sha1: 's1'.padEnd(40, '0'), projectId: 'SPRM', mrVersion: { id: 's1', date_published: '2026-06-01', game_versions: ['1.21.11'] }, mods: [mod('sound_physics_remastered', '1.21.11-1.5.5', { depends: { minecraft: '1.21.11' } })] };
  const r = await planOf(ctx, [old]);
  const fix = [...r.fixes.values()][0];
  assert.strictEqual(fix.label, 'Update Sound Physics Remastered to 1.5.5');
  assert.ok(!fix.actions[0].downgrade, 'not a downgrade');
});

atest('older builds of a mod are a last resort: not even downloaded when installing the library fixes it', async () => {
  const projects = {
    AAAA: { slug: 'alpha', title: 'Alpha', versions: [
      { id: 'a2', number: '2.0.0', date: '2026-10-01', deps: ['LLLL'], mods: [mod('alpha', '2.0.0', { depends: { lib: '*' } })] },
      { id: 'a1', number: '1.0.0', date: '2026-09-01', mods: [mod('alpha', '1.0.0')] },
    ] },
    LLLL: { slug: 'lib', title: 'Lib', versions: [{ id: 'l1', number: '1.0.0', mods: [mod('lib', '1.0.0')] }] },
  };
  const ctx = fakeContext(projects);
  const fetched = [];
  const meta = ctx.versionMeta;
  ctx.versionMeta = async (v) => (fetched.push(v.id), meta(v));
  const mine = { key: 'alpha.jar', file: 'alpha.jar', sha1: 'a2'.padEnd(40, '0'), projectId: 'AAAA', mrVersion: (await ctx.versions('AAAA'))[0], mods: projects.AAAA.versions[0].mods };
  const r = await planOf(ctx, [mine]);
  assert.deepStrictEqual([...r.plan.actions.values()].map((a) => `${a.type} ${a.versionId}`), ['install l1']);
  assert.ok(!fetched.includes('a1'), 'the older Alpha jar was not fetched');
  // with no Lib anywhere, the older build that doesn't need it beats turning Alpha off
  delete projects.LLLL;
  projects.AAAA.versions[0].deps = [];
  const r2 = await planOf(fakeContext(projects), [mine]);
  assert.deepStrictEqual([...r2.plan.actions.values()].map((a) => `${a.type} ${a.versionId}`), ['update a1']);
});

atest('a backport published after the new build is still an update from it (Sodium 0.8.15 for 1.21.1 -> 0.9.4 for 26.3)', async () => {
  const ctx = fakeContext({
    SODI: { slug: 'sodium', title: 'Sodium', versions: [{ id: 'n1', number: 'mc26.3-0.9.4-fabric', date: '2026-08-01', mods: [mod('sodium', '0.9.4+mc26.3', { depends: { minecraft: '~26.3' } })] }] },
  });
  const old = { key: 'sodium.jar', file: 'sodium.jar', sha1: 'o1'.padEnd(40, '0'), projectId: 'SODI', mrVersion: { id: 'o1', date_published: '2026-11-20', game_versions: ['1.21.1'] }, otherVersion: { gameVersions: ['1.21.1'] }, mods: [mod('sodium', '0.8.15+mc1.21.1', { depends: { minecraft: '>=1.21' } })] };
  const r = await planOf(ctx, [old]);
  const fix = [...r.fixes.values()][0];
  assert.strictEqual(fix.label, 'Update Sodium to 0.9.4');
  assert.ok(!fix.actions[0].downgrade);
});

atest('going back to the exact file already in the mods folder is no action at all', async () => {
  const ctx = fakeContext({ AAAA: { slug: 'alpha', title: 'Alpha', versions: [{ id: 'a1', number: '1.0.0', mods: [mod('alpha', '1.0.0')] }] } });
  const mine = { key: 'alpha.jar', file: 'alpha.jar', sha1: 'a1'.padEnd(40, '0'), projectId: 'AAAA', mods: [mod('alpha', '1.0.0')] };
  const plan = { jars: new Map([[mine.key, mine]]), loader: '0.20.1', actions: new Map(), mc: '26.3', java: 25 };
  const v = (await ctx.versions('AAAA'))[0];
  const back = mc._internal.putVersion(plan, await ctx.project('AAAA'), v, await ctx.versionMeta(v), mine);
  assert.strictEqual(back, mine);
  assert.strictEqual(plan.actions.size, 0);
  assert.strictEqual(plan.jars.get('alpha.jar'), mine);
});

atest('libraries Modrinth names differently from their mod id are found by looking inside (Rechiseled: supermartijn642corelib)', async () => {
  const rech = (n) => mod('rechiseled', n, { depends: { minecraft: '~26.3', corelibx: '>=1.1.20 <1.2.0', configlibx: '>=1.1.6', fusionx: '*' } });
  const ctx = fakeContext({
    RECH: { slug: 'rechiseled', title: 'Rechiseled', versions: [
      { id: 'r2', number: '1.3.0', date: '2026-12-14', deps: ['CORE', 'CONF', 'FUSE'], mods: [rech('1.3.0')] },
      { id: 'r1', number: '1.2.6a', date: '2026-10-06', deps: ['CORE', 'CONF', 'FUSE'], mods: [rech('1.2.6a')] },
    ] },
    CORE: { slug: 'martijns-core-lib', title: "Martijn's Core Lib", versions: [{ id: 'c1', number: '1.1.29', mods: [mod('corelibx', '1.1.29')] }] },
    CONF: { slug: 'martijns-config-lib', title: "Martijn's Config Lib", versions: [{ id: 'g1', number: '1.1.8', mods: [mod('configlibx', '1.1.8')] }] },
    FUSE: { slug: 'fusion-textures', title: 'Fusion (Connected Textures)', versions: [{ id: 'u1', number: '1.3.18', mods: [mod('fusionx', '1.3.18')] }] },
  });
  const mine = { key: 'rechiseled.jar', file: 'rechiseled.jar', sha1: 'r2'.padEnd(40, '0'), projectId: 'RECH', mrVersion: (await ctx.versions('RECH'))[0], mods: [rech('1.3.0')] };
  const r = await planOf(ctx, [mine]);
  const actions = [...r.plan.actions.values()];
  assert.deepStrictEqual(actions.map((a) => `${a.type} ${a.versionId}`).sort(), ['install c1', 'install g1', 'install u1'], `got ${actions.map((a) => `${a.type} ${a.versionId}`).join(', ')}`);
  assert.strictEqual(r.remaining.length, 0);
});

atest('an id written as one word is searched as words (acmelibrary -> Acme Library, like nanitelibrary), a "- Fabric" title still counts', async () => {
  const ctx = fakeContext({
    HAMR: { slug: 'just-hammers', title: 'Just Hammers', versions: [{ id: 'h1', number: '26.3.0.1', mods: [mod('justhammers', '26.3.0.1', { depends: { acmelibrary: '>=26.3.0.6', acme_structures: '*' } })] }] },
    NANI: { slug: 'acme-lib', title: 'Acme Library', versions: [{ id: 'n1', number: '26.3.0.6', mods: [mod('acmelibrary', '26.3.0.6')] }] },
    REPS: { slug: 'acme-structures-fabric', title: 'Acme Structures - Fabric', versions: [{ id: 's1', number: '7.8.6', mods: [mod('acme_structures', '7.8.6')] }] },
  });
  const queries = [];
  ctx.search = async (q) => {
    queries.push(q);
    const hits = { 'acme library': ['NANI'], 'acme structures': ['REPS'] }[q] || [];
    return { hits: await Promise.all(hits.map(async (id) => { const p = await ctx.project(id); return { project_id: id, slug: p.slug, title: p.title }; })) };
  };
  // No Modrinth listing to go on (like Chef's Delight, whose versions list no dependencies)
  const mine = { key: 'hammers.jar', file: 'hammers.jar', mods: (await ctx.versionMeta((await ctx.versions('HAMR'))[0])).mods };
  const r = await planOf(ctx, [mine]);
  const actions = [...r.plan.actions.values()];
  assert.deepStrictEqual(actions.map((a) => `${a.type} ${a.versionId}`).sort(), ['install n1', 'install s1'], `got ${actions.map((a) => `${a.type} ${a.versionId}`).join(', ')}; searched ${queries.join(' / ')}`);
  assert.ok(queries.includes('acme library'));
});

atest('every build breaking the same mod is not a fix, and fixes that undo each other stop (Shoulder Surfing vs Camera Utils)', async () => {
  const ss = (n) => mod('shouldersurfing', n, { breaks: { camerautils: '*' } });
  const ctx = fakeContext({
    SHSU: { slug: 'shoulder-surfing', title: 'Shoulder Surfing', versions: [
      { id: 's3', number: '5.4.0', date: '2026-12-01', mods: [ss('5.4.0')] },
      { id: 's2', number: '5.3.1', date: '2026-11-01', mods: [ss('5.3.1')] },
    ] },
    CAMU: { slug: 'camera-utils', title: 'Camera Utils', versions: [{ id: 'c1', number: '1.1.2', mods: [mod('camerautils', '1.1.2')] }] },
  });
  const a = { key: 'ss.jar', file: 'ss.jar', sha1: 's3'.padEnd(40, '0'), projectId: 'SHSU', mrVersion: (await ctx.versions('SHSU'))[0], mods: [ss('5.4.0')], mtime: 1 };
  const b = { key: 'cu.jar', file: 'cu.jar', sha1: 'c1'.padEnd(40, '0'), projectId: 'CAMU', mrVersion: (await ctx.versions('CAMU'))[0], mods: [mod('camerautils', '1.1.2')], mtime: 2 };
  const r = await planOf(ctx, [a, b]);
  const actions = [...r.plan.actions.values()];
  assert.deepStrictEqual(actions.map((x) => x.type), ['disable'], `one turn-off, no swapping to 5.3.1: ${actions.map((x) => `${x.type} ${x.versionId || x.file}`).join(', ')}`);
  assert.strictEqual(r.remaining.length, 0);
});

atest('a library another mod breaks is not installed: the mod that wants it is turned off (ViaVersion, ViaFabric, ViaFabricPlus)', async () => {
  const ctx = fakeContext({
    VIAV: { slug: 'viaversion', title: 'ViaVersion', versions: [{ id: 'v1', number: '5.13.3', mods: [mod('viaversion', '5.13.3', { depends: { viafabric: '>=0.4.14' } })] }] },
    VIAF: { slug: 'viafabric', title: 'ViaFabric', versions: [{ id: 'f1', number: '0.4.22', mods: [mod('viafabric', '0.4.22')] }] },
    VFPL: { slug: 'viafabricplus', title: 'ViaFabricPlus', versions: [{ id: 'p1', number: '5.1.5', mods: [mod('viafabricplus', '5.1.5', { breaks: { viafabric: '*' } })] }] },
  });
  const jarOf = async (pid, file) => { const v = (await ctx.versions(pid))[0]; return { key: file, file, sha1: v.files[0].hashes.sha1, projectId: pid, mrVersion: v, mods: (await ctx.versionMeta(v)).mods }; };
  const r = await planOf(ctx, [await jarOf('VIAV', 'viaversion.jar'), await jarOf('VFPL', 'viafabricplus.jar')]);
  const actions = [...r.plan.actions.values()];
  assert.deepStrictEqual(actions.map((x) => `${x.type} ${x.file || x.versionId}`), ['disable viaversion.jar'], actions.map((x) => `${x.type} ${x.file || x.versionId}`).join(', '));
  assert.strictEqual(r.remaining.length, 0);
});

atest('a mod that breaks an old copy bundled in another jar: install a jar of its own (Sodium, Fabric API inside Distant Horizons)', async () => {
  const ctx = fakeContext({
    SODI: { slug: 'sodium', title: 'Sodium', versions: [{ id: 'o1', number: '0.8.15', mods: [mod('sodium', '0.8.15', { breaks: { 'fabric-api': '<0.140.0' } })] }] },
    DIST: { slug: 'distanthorizons', title: 'Distant Horizons', versions: [{ id: 'd1', number: '3.4.1', mods: [mod('distanthorizons', '3.4.1', { depends: { 'fabric-api': '*' } }), mod('fabric-api', '0.100.0', { nested: true })] }] },
    FAPI: { slug: 'fabric-api', title: 'Fabric API', versions: [{ id: 'f1', number: '0.141.7', mods: [mod('fabric-api', '0.141.7')] }] },
  });
  const jarOf = async (pid, file) => { const v = (await ctx.versions(pid))[0]; return { key: file, file, sha1: v.files[0].hashes.sha1, projectId: pid, mrVersion: v, mods: (await ctx.versionMeta(v)).mods }; };
  const r = await planOf(ctx, [await jarOf('SODI', 'sodium.jar'), await jarOf('DIST', 'dh.jar')]);
  const actions = [...r.plan.actions.values()];
  assert.deepStrictEqual(actions.map((x) => `${x.type} ${x.versionId || x.file}`), ['install f1'], actions.map((x) => `${x.type} ${x.versionId || x.file}`).join(', '));
  assert.strictEqual(r.remaining.length, 0);
});

test('well-known ids whose project is named differently', () => {
  assert.strictEqual(mc._internal.knownSlug('farmersdelight'), 'farmers-delight-refabricated');
  assert.strictEqual(mc._internal.knownSlug('supermartijn642corelib'), 'supermartijn642s-core-lib');
  assert.strictEqual(mc._internal.knownSlug('xaeroworldmap'), 'xaeros-world-map');
});

// ---------- Modrinth's rate limit (300 a minute) ----------

async function withFetch(fake, fn) {
  const real = global.fetch;
  global.fetch = fake;
  try {
    return await fn();
  } finally {
    global.fetch = real;
  }
}
const reply = (status, body, headers = {}) => new Response(body, { status, headers });

atest('a 429 waits as long as Modrinth asks and tries again (it used to show "offline" after 1.5s)', async () => {
  let calls = 0;
  const t = Date.now();
  await withFetch(async () => (++calls === 1 ? reply(429, '', { 'retry-after': '1', 'x-ratelimit-remaining': '0', 'x-ratelimit-reset': '1' }) : reply(200, '{"ok":1}', { 'x-ratelimit-remaining': '299', 'x-ratelimit-reset': '60' })), async () => {
    const res = await mc._internal.modrinthFetch('https://api.modrinth.com/v2/test');
    assert.deepStrictEqual(await res.json(), { ok: 1 });
  });
  assert.strictEqual(calls, 2);
  assert.ok(Date.now() - t >= 1000, 'waited for Retry-After');
});

atest('with almost nothing left this minute, the next request waits for the reset', async () => {
  let calls = 0;
  const at = [];
  await withFetch(async () => {
    at.push(Date.now());
    return ++calls === 1 ? reply(200, '{}', { 'x-ratelimit-remaining': '1', 'x-ratelimit-reset': '1' }) : reply(200, '{}', { 'x-ratelimit-remaining': '298', 'x-ratelimit-reset': '59' });
  }, async () => {
    await mc._internal.modrinthFetch('https://api.modrinth.com/v2/a');
    await mc._internal.modrinthFetch('https://api.modrinth.com/v2/b');
  });
  assert.ok(at[1] - at[0] >= 1000, `second request waited (${at[1] - at[0]}ms)`);
});

atest('a 404 is answered at once, without retries', async () => {
  let calls = 0;
  await withFetch(async () => (calls++, reply(404, 'nope')), async () => {
    await assert.rejects(mc._internal.modrinthFetch('https://api.modrinth.com/v2/missing'), (err) => err.status === 404);
  });
  assert.strictEqual(calls, 1);
});

(async () => {
  for (const [name, fn] of atests) {
    try {
      await fn();
      passed++;
    } catch (err) {
      failed++;
      console.error(`FAIL ${name}\n  ${err.message}`);
    }
  }
  console.log(`modcheck unit tests: ${passed} passed, ${failed} failed`);
  process.exit(failed ? 1 : 0);
})();
