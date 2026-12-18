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

test('readJar accepts comments and trailing commas (lenient JSON)', () => {
  const zip = new AdmZip();
  zip.addFile('fabric.mod.json', Buffer.from('{\n // a comment with "quotes"\n "schemaVersion": 1, "id": "x", "version": "1.0", "name": "a // not a comment",\n}'));
  const read = mc.readJar(zip.toBuffer());
  assert.strictEqual(read.mods[0].name, 'a // not a comment');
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

console.log(`modcheck unit tests: ${passed} passed, ${failed} failed`);
process.exit(failed ? 1 : 0);
