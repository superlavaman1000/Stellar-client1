// Settings and profiles survive a save that was cut short (safe-json.js).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox, hold } = require('./helpers');

test('settings: a damaged file falls back to the save before it', () => {
  const box = sandbox();
  try {
    /** The launcher opened again: nothing remembered from before. */
    const reopened = () => {
      delete require.cache[path.join(__dirname, '..', 'src', 'main', 'settings.js')];
      return box.load('settings');
    };
    let settings = reopened();
    settings.save({ memoryMb: 2048 });
    settings.save({ memoryMb: 3072 });
    const file = path.join(box.root, 'settings.json');
    assert.equal(JSON.parse(fs.readFileSync(file, 'utf8')).memoryMb, 3072);
    assert.ok(!fs.existsSync(`${file}.tmp`));

    fs.writeFileSync(file, fs.readFileSync(file, 'utf8').slice(0, 40)); // cut short
    settings = reopened();
    assert.equal(settings.get().memoryMb, 2048, 'one save old, not the defaults');

    // Saving over the damaged file must not put the damage into the backup.
    settings.save({ joinServer: 'play.example.net' });
    fs.writeFileSync(file, '\0\0\0\0');
    assert.equal(reopened().get().memoryMb, 2048);

    // Deleting settings.json is how you start fresh.
    fs.rmSync(file);
    settings = reopened();
    assert.equal(settings.get().joinServer, '');
  } finally {
    box.cleanup();
  }
});

test('profiles: a damaged instance.json keeps the profile in the library, and a copy has no old backup', async () => {
  const box = sandbox();
  try {
    const instances = box.load('instances');
    const { id } = instances.create({ name: 'Pack', mcVersion: '26.3', loader: 'fabric' });
    instances.rename(id, 'Better name');
    instances.set(id, { playMs: 5 });
    fs.writeFileSync(path.join(instances.dir(id), 'instance.json'), '{"id": "pa');
    assert.deepEqual(instances.list().map((i) => i.name), ['Better name']);
    instances.set(id, { playMs: 6 });
    assert.equal(instances.get(id).playMs, 6);
    const copy = await instances.duplicate(id);
    assert.ok(!fs.existsSync(path.join(instances.dir(copy.id), 'instance.json.bak')), 'it would name the original');
    assert.equal(instances.get(copy.id).id, copy.id);
  } finally {
    box.cleanup();
  }
});

test('new settings are checked', () => {
  const box = sandbox();
  try {
    const settings = box.load('settings');
    assert.equal(settings.get().graphicsCard, 'auto');
    assert.equal(settings.get().gcPreset, 'optimized', 'the default preset stays');
    assert.equal(settings.save({ graphicsCard: 'high', gcPreset: 'mojang' }).graphicsCard, 'high');
    assert.equal(settings.get().gcPreset, 'mojang');
    assert.equal(settings.save({ graphicsCard: 'nonsense' }).graphicsCard, 'auto');
  } finally {
    box.cleanup();
  }
});

test('a profile another program holds open is not read from its older backup, so no change gets lost', () => {
  const box = sandbox();
  const { readFileSync } = fs;
  try {
    const instances = box.load('instances');
    const { id } = instances.create({ name: 'Pack', mcVersion: '26.3', loader: 'fabric' });
    instances.update(id, { stellar: true, mods: { a: { filename: 'a.jar' } } });
    instances.update(id, { mods: { a: { filename: 'a.jar' }, b: { filename: 'b.jar' } } });
    const file = path.join(instances.dir(id), 'instance.json');
    /** Reading is refused this many times, then the other program is done. */
    const busy = (times) => {
      fs.readFileSync = (p, ...rest) => {
        if (p === file && times-- > 0) throw Object.assign(new Error('EBUSY'), { code: 'EBUSY' });
        return readFileSync(p, ...rest);
      };
    };
    busy(2);
    assert.deepEqual(Object.keys(instances.get(id).mods), ['a', 'b'], 'a moment later it can be read');
    busy(Infinity);
    assert.throws(() => instances.get(id), /EBUSY/);
    assert.throws(() => instances.set(id, { playMs: 5 }), /EBUSY/);
    // no second Stellar Client profile because the first can't be read for a moment
    assert.throws(() => box.load('stellar').getOrCreate(), /EBUSY/);
    fs.readFileSync = readFileSync;
    assert.deepEqual(Object.keys(instances.get(id).mods), ['a', 'b']);
    assert.equal(instances.list().length, 1);
  } finally {
    fs.readFileSync = readFileSync;
    box.cleanup();
  }
});

test('settings another program holds open: defaults for that moment only, and never saved over them', () => {
  const box = sandbox();
  let release = () => {};
  try {
    box.load('settings').save({ memoryMb: 2048, social: false });
    box.load('settings').save({ memoryMb: 3072 });
    delete require.cache[path.join(__dirname, '..', 'src', 'main', 'settings.js')];
    const settings = box.load('settings');
    const file = path.join(box.root, 'settings.json');
    const before = fs.readFileSync(file, 'utf8');
    release = hold(file, { all: true });
    assert.equal(settings.get().social, false, 'Social may be switched off, so it stays off');
    assert.throws(() => settings.save({ joinServer: 'play.example.net' }), /another program/);
    release();
    assert.equal(fs.readFileSync(file, 'utf8'), before);
    // free again right after it couldn't be read: the save must not go through with the defaults
    const { readFileSync } = fs;
    let tries = 6;
    fs.readFileSync = (p, ...rest) => {
      if (p === file && tries-- > 0) throw Object.assign(new Error('EBUSY'), { code: 'EBUSY' });
      return readFileSync(p, ...rest);
    };
    release = () => Object.assign(fs, { readFileSync });
    assert.throws(() => settings.save({ joinServer: 'play.example.net' }), /another program/);
    release();
    assert.equal(fs.readFileSync(file, 'utf8'), before);
    assert.equal(settings.get().memoryMb, 3072);
  } finally {
    release();
    box.cleanup();
  }
});

test('a file that can\'t be replaced but can be written to is still saved, with its backup', () => {
  const box = sandbox();
  let release = () => {};
  try {
    const safeJson = box.load('safe-json');
    const file = path.join(box.root, 'x.json');
    safeJson.write(file, { text: 'a much longer text than the next one' });
    release = hold(file);
    safeJson.write(file, { text: 'ü' });
    release();
    assert.deepEqual(JSON.parse(fs.readFileSync(file, 'utf8')), { text: 'ü' });
    assert.deepEqual(JSON.parse(fs.readFileSync(`${file}.bak`, 'utf8')), { text: 'a much longer text than the next one' });
    assert.ok(!fs.existsSync(`${file}.tmp`));
  } finally {
    release();
    box.cleanup();
  }
});
