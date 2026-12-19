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
    // An instance deleted while its game was open is simply not counted.
    instances.remove(inst.id);
    assert.doesNotThrow(() => instances.addPlayTime(inst.id, 1000));
  } finally {
    box.cleanup();
  }
});
