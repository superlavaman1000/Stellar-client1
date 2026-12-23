// Instances: what the window may change (the name, nothing else) and the play-time counters.
const test = require('node:test');
const assert = require('node:assert/strict');
const { sandbox } = require('./helpers');

test('rename changes the name and only the name', () => {
  const box = sandbox();
  try {
    const instances = box.load('instances');
    const inst = instances.create({ name: 'First', mcVersion: '26.3', loader: 'fabric' });
    const renamed = instances.rename(inst.id, '  Second  ');
    assert.equal(renamed.name, 'Second');
    assert.equal(renamed.mcVersion, '26.3');
    assert.equal(renamed.loader, 'fabric');
    assert.equal(instances.get(inst.id).name, 'Second');
    // An empty name keeps the old one.
    assert.equal(instances.rename(inst.id, '   ').name, 'Second');
  } finally {
    box.cleanup();
  }
});

test('play time and launches add up per instance', () => {
  const box = sandbox();
  try {
    const instances = box.load('instances');
    const inst = instances.create({ name: 'Counted', mcVersion: '26.3', loader: 'vanilla' });
    instances.addPlayTime(inst.id, 60000);
    instances.addPlayTime(inst.id, 30000);
    instances.addPlayTime(inst.id, -5); // a clock that went backwards counts the launch, not the time
    const after = instances.get(inst.id);
    assert.equal(after.playMs, 90000);
    assert.equal(after.launches, 3);
  } finally {
    box.cleanup();
  }
});

test('a version is a name, never a path: every real one is taken, whatever could lead elsewhere is refused', () => {
  const box = sandbox();
  try {
    const instances = box.load('instances');
    const real = [
      '26.3', '26.4-pre-1', '26.1-snapshot-1', '1.21.11', '1.14 Pre-Release 5', '1.RV-Pre1', '3D Shareware v1.34', '22w13oneblockatatime', '24w14potato', '13w16a',
      '20w14infinite', 'b1.7.3', 'b1.3_01', 'a1.0.4', 'a1.2.2b', 'inf-20100618', 'c0.30_01c', 'c0.0.13a_03', 'rd-132211', 'fabric-loader-0.16.9-1.21.1', '0.4.2+build.132',
    ];
    for (const v of real) assert.equal(instances.create({ name: 'x', mcVersion: v, loader: 'vanilla' }).mcVersion, v);
    const { id } = instances.create({ name: 'x', mcVersion: '26.3', loader: 'fabric' });
    instances.setVersion(id, '26.3', '0.4.2+build.132');
    const bad = [
      '../settings', '..\\settings', '..', '.', 'a/b', 'a\\b', 'C:', 'C:x', 'C:\\x', '/etc', '', ' ', '1.21 ', '1.21.', '1..2', '.hidden',
      'con', 'NUL', 'nul.json', 'com1', 'Lpt9.1', 'aux .x', 'x:y', 'x\0', '1.21\n', 'x'.repeat(200),
    ];
    for (const v of bad) {
      const refused = (fn) => assert.throws(fn, undefined, JSON.stringify(v));
      refused(() => instances.create({ name: 'x', mcVersion: v, loader: 'vanilla' }));
      refused(() => instances.setVersion(id, v, null));
      refused(() => instances.set(id, { mcVersion: v }));
      if (!v) continue; // no loader version yet is fine
      refused(() => instances.setVersion(id, '26.3', v));
      refused(() => instances.update(id, { loaderVersion: v }));
    }
    const kept = instances.get(id);
    assert.deepEqual([kept.mcVersion, kept.loaderVersion], ['26.3', '0.4.2+build.132']);
    assert.equal(instances.list().length, real.length + 1);
    // The same rule where a name becomes a path, for a file nobody checked.
    const { versionFile, isVersionName } = box.load('paths');
    for (const v of [...bad, null, undefined, 5, ['26.3']]) {
      assert.ok(!isVersionName(v), String(v));
      assert.throws(() => versionFile(v, 'json'), /isn't a version/);
    }
  } finally {
    box.cleanup();
  }
});
