// The Java flags a game starts with (jvm-args.js) and the version file rules behind Mojang's own list (rules.js).
const test = require('node:test');
const assert = require('node:assert/strict');
const { rulesAllow } = require('../src/main/rules');
const { javaFlags, performanceFlags, heapArgs, withoutHeap, COLLECTOR } = require('../src/main/jvm-args');

const WIN11 = { name: 'windows', arch: 'x64', version: '10.0.26100' };
const at = (version) => ({ ...WIN11, version });

// arguments["default-user-jvm"] of 26.3, as Mojang serves it.
const BLOCK_26_3 = [
  { value: ['-Xms2G', '-Xmx4G', '-XX:+UseCompactObjectHeaders', '-XX:+AlwaysPreTouch', '-XX:+UseStringDeduplication'] },
  { rules: [{ action: 'allow', os: { name: 'osx' } }, { action: 'allow', os: { name: 'linux' } }, { action: 'allow', os: { name: 'windows', versionRange: { min: '10.0.17134' } } }], value: ['-XX:+UseZGC'] },
  { rules: [{ action: 'allow', os: { name: 'windows', versionRange: { max: '10.0.17134' } } }], value: ['-XX:+UnlockExperimentalVMOptions', '-XX:+UseG1GC', '-XX:G1NewSizePercent=20', '-XX:G1ReservePercent=20', '-XX:MaxGCPauseMillis=50', '-XX:G1HeapRegionSize=32M'] },
];
const collectors = (flags) => flags.filter((f) => COLLECTOR.test(f));

test('versionRange compares numbers, with min inside and max outside', () => {
  const rule = (versionRange) => [{ action: 'allow', os: { name: 'windows', versionRange } }];
  assert.equal(rulesAllow(rule({ min: '10.0.17134' }), {}, at('10.0.17134')), true);
  assert.equal(rulesAllow(rule({ min: '10.0.17134' }), {}, at('10.0.9999')), false, '9999 is below 17134');
  assert.equal(rulesAllow(rule({ max: '10.0.17134' }), {}, at('10.0.17134')), false);
  assert.equal(rulesAllow(rule({ max: '10.0.17134' }), {}, at('6.1.7601')), true);
  assert.equal(rulesAllow(rule({ min: '6.1', max: '10' }), {}, at('6.3.9600')), true);
  assert.equal(rulesAllow(rule({ min: '6.1', max: '10' }), {}, at('10.0.17134')), false);
  assert.equal(rulesAllow(rule({ min: '1' }), {}, { ...WIN11, name: 'linux' }), false);
});

test("Mojang's list gives one collector on every Windows, and leaves the memory to the launcher", () => {
  for (const [version, want] of [['10.0.16299', '-XX:+UseG1GC'], ['10.0.17134', '-XX:+UseZGC'], ['10.0.26100', '-XX:+UseZGC'], ['6.1.7601', '-XX:+UseG1GC']]) {
    const { launcher } = javaFlags({ memoryMb: 3072, preset: 'mojang', javaMajor: 25, mojangBlock: BLOCK_26_3, sys: at(version) });
    assert.deepEqual(collectors(launcher), [want], version);
    assert.deepEqual(launcher.filter((f) => /^-Xm/.test(f)), ['-Xmx3072M', '-Xms512M']);
    assert.ok(launcher.includes('-XX:+UseCompactObjectHeaders'));
  }
  // 26.4.1 sizes the memory with other flags.
  const newer = [{ value: ['-XX:ErgoHeapSizeLimit=4G', '-XX:MaxRAMPercentage=25', '-XX:+AlwaysPreTouch'] }];
  assert.deepEqual(performanceFlags('mojang', 25, newer, WIN11), ['-XX:+AlwaysPreTouch']);
  // Even if both entries ever applied, only one collector may reach Java.
  assert.deepEqual(collectors(performanceFlags('mojang', 25, ['-XX:+UseZGC', '-XX:+UseG1GC'], WIN11)), ['-XX:+UseZGC']);
  // Before 26.1 the version files have no list.
  assert.deepEqual(collectors(performanceFlags('mojang', 8, null, WIN11)), ['-XX:+UseG1GC']);
});

test('low latency is the generational ZGC on every Java that has it', () => {
  const zgc = (major) => performanceFlags('lowlatency', major);
  assert.ok(zgc(21).includes('-XX:+ZGenerational'));
  assert.ok(zgc(22).includes('-XX:+ZGenerational'));
  for (const major of [17, 23, 24, 25]) {
    assert.ok(zgc(major).includes('-XX:+UseZGC'));
    assert.ok(!zgc(major).includes('-XX:+ZGenerational'), `Java ${major}`);
  }
  assert.ok(zgc(8).includes('-XX:+UseG1GC'));
  assert.deepEqual(performanceFlags('default', 25), []);
});

test("the player's collector replaces the preset's, with its tuning", () => {
  const all = (preset, own) => {
    const f = javaFlags({ memoryMb: 4096, preset, javaMajor: 21, own });
    return [...f.launcher, ...f.own];
  };
  const zgc = all('optimized', ['-XX:+UseZGC']);
  assert.deepEqual(collectors(zgc), ['-XX:+UseZGC']);
  assert.ok(!zgc.some((f) => /G1|MaxGCPauseMillis/.test(f)));
  const g1 = all('lowlatency', ['-XX:+UseG1GC']);
  assert.deepEqual(collectors(g1), ['-XX:+UseG1GC']);
  assert.ok(!g1.includes('-XX:+ZGenerational'));
  const same = all('optimized', ['-XX:+UseG1GC']);
  assert.deepEqual(collectors(same), ['-XX:+UseG1GC']);
  assert.ok(same.includes('-XX:G1NewSizePercent=20'), 'the same collector keeps its tuning');
  assert.deepEqual(collectors(all('optimized', ['-XX:+UseZGC', '-XX:+UseSerialGC'])), ['-XX:+UseSerialGC'], 'two of their own: the last');
  assert.equal(collectors(all('optimized', ['-XX:+UseConcMarkSweepGC', '-XX:+UseParNewGC'])).length, 2, 'a pair that belongs together');
});

test("the player's memory sizes win and never contradict the launcher's", () => {
  assert.deepEqual(heapArgs(4096), ['-Xmx4096M', '-Xms512M']);
  assert.deepEqual(heapArgs(4096, ['-Xmx8G']), ['-Xms512M']);
  assert.deepEqual(heapArgs(4096, ['-Xmx256m']), [], 'a start size above the maximum would stop Java');
  assert.deepEqual(heapArgs(4096, ['-Xms2G']), ['-Xmx4096M']);
  assert.deepEqual(heapArgs(4096, ['-Xms6G']), ['-Xmx6144M'], 'the maximum follows a bigger start size');
  assert.deepEqual(heapArgs(4096, ['-Xms2G', '-Xmx2G']), []);
  assert.deepEqual(heapArgs(4096, ['-XX:MaxRAMPercentage=50']), ['-Xms512M']);
  assert.equal(withoutHeap('-Xmx2G -XX:+AlwaysPreTouch -Xms1G'), '-XX:+AlwaysPreTouch');
});
