// The Graphics card setting (gpu-preference.js), against a pretend registry.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox } = require('./helpers');

const JAVA = 'C:\\Users\\P\\AppData\\Roaming\\Stellar Launcher\\runtimes\\x\\bin\\javaw.exe';
function setup(values = {}) {
  const box = sandbox();
  const calls = [];
  const reg = {
    read: async (exe) => (calls.push('read'), values[exe] ?? null),
    write: async (exe, v) => (calls.push('write'), (values[exe] = v)),
    remove: async (exe) => (calls.push('remove'), delete values[exe]),
  };
  const gpu = box.load('gpu-preference');
  const opts = { reg, platform: 'win32' };
  return { box, values, calls, apply: (choice, exe = JAVA) => gpu.apply(exe, choice, opts), changed: (choice) => gpu.changed(choice, opts), gpu, opts };
}

test('Auto changes nothing', async () => {
  const s = setup({ [JAVA]: 'GpuPreference=1;' });
  try {
    await s.apply('auto');
    await s.changed('auto');
    assert.deepEqual(s.calls, [], 'not even a look');
    await s.gpu.apply(JAVA, 'high', { ...s.opts, platform: 'linux' });
    await s.apply('high', 'java');
    assert.deepEqual(s.values, { [JAVA]: 'GpuPreference=1;' }, 'only on Windows, only for a full path');
  } finally {
    s.box.cleanup();
  }
});

test('a choice is set when a game starts and undone by Auto', async () => {
  const s = setup();
  try {
    await s.apply('high');
    assert.equal(s.values[JAVA], 'GpuPreference=2;');
    await s.changed('low');
    assert.equal(s.values[JAVA], 'GpuPreference=1;');
    await s.changed('auto');
    assert.deepEqual(s.values, {}, 'as if it had never been there');
    assert.ok(!fs.existsSync(path.join(s.box.root, 'graphics-card.json')));
  } finally {
    s.box.cleanup();
  }
});

test("what Windows had is put back, with the program's other settings kept", async () => {
  const s = setup({ [JAVA]: 'SwapEffectUpgradeEnable=1;GpuPreference=1;' });
  try {
    await s.apply('high');
    assert.equal(s.values[JAVA], 'SwapEffectUpgradeEnable=1;GpuPreference=2;');
    await s.apply('high');
    await s.changed('auto');
    assert.equal(s.values[JAVA], 'SwapEffectUpgradeEnable=1;GpuPreference=1;');
  } finally {
    s.box.cleanup();
  }
});

test("a choice made in Windows since then is the player's and stays", async () => {
  const s = setup();
  try {
    await s.apply('high');
    s.values[JAVA] = 'GpuPreference=1;';
    await s.changed('auto');
    assert.equal(s.values[JAVA], 'GpuPreference=1;');
  } finally {
    s.box.cleanup();
  }
});

test('a choice Windows already had is not claimed as ours', async () => {
  const s = setup({ [JAVA]: 'GpuPreference=2;' });
  try {
    await s.apply('high');
    await s.changed('auto');
    assert.equal(s.values[JAVA], 'GpuPreference=2;');
  } finally {
    s.box.cleanup();
  }
});
