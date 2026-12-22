// The fast graphics card: what is written to Windows, and that a player's own choice is never overwritten.
// The registry is a stand-in here.
const test = require('node:test');
const assert = require('node:assert/strict');
const { sandbox } = require('./helpers');

const JAVA = 'C:\\Users\\Zoë\\AppData\\Roaming\\Stellar Launcher\\runtimes\\java\\bin\\javaw.exe';

function setup(values = {}) {
  const box = sandbox();
  const gpu = box.load('gpu-preference');
  const calls = [];
  const reg = async (args) => {
    calls.push(args[0]);
    const name = args[args.indexOf('/v') + 1];
    if (args[0] === 'query') return name in values ? `\r\n${gpu.KEY}\r\n    ${name}    REG_SZ    ${values[name]}\r\n\r\n` : null;
    if (args[0] === 'add') values[name] = args[args.indexOf('/d') + 1];
    if (args[0] === 'delete') delete values[name];
    return 'The operation completed successfully.';
  };
  return { box, gpu, values, calls, deps: { platform: 'win32', reg } };
}

test('asks once per Java, then leaves Windows alone', async () => {
  const t = setup();
  try {
    assert.match(await t.gpu.apply(JAVA, true, t.deps), /fast graphics card/);
    assert.equal(t.values[JAVA], 'GpuPreference=2;');
    // The player picks power saving in Windows later: it stays.
    t.values[JAVA] = 'GpuPreference=1;';
    assert.equal(await t.gpu.apply(JAVA, true, t.deps), null);
    assert.equal(t.values[JAVA], 'GpuPreference=1;');
    assert.deepEqual(t.calls, ['query', 'add']);
    // Nor does switching the setting off take it away.
    assert.equal(await t.gpu.apply(JAVA, false, t.deps), null);
    assert.equal(t.values[JAVA], 'GpuPreference=1;');
  } finally {
    t.box.cleanup();
  }
});

test('a choice that was already there is kept, also when the setting goes off', async () => {
  const t = setup({ [JAVA]: 'GpuPreference=2;' });
  try {
    assert.equal(await t.gpu.apply(JAVA, true, t.deps), null);
    await t.gpu.apply(JAVA, false, t.deps);
    assert.equal(t.values[JAVA], 'GpuPreference=2;');
  } finally {
    t.box.cleanup();
  }
});

test('switched off: takes back what the launcher wrote, and on again writes it again', async () => {
  const t = setup();
  try {
    await t.gpu.apply(JAVA, true, t.deps);
    assert.match(await t.gpu.apply(JAVA, false, t.deps), /Windows picks/);
    assert.ok(!(JAVA in t.values));
    await t.gpu.apply(JAVA, true, t.deps);
    assert.equal(t.values[JAVA], 'GpuPreference=2;');
  } finally {
    t.box.cleanup();
  }
});

test('does nothing off Windows, for a bare "java", or when the registry refuses', async () => {
  const t = setup();
  try {
    assert.equal(await t.gpu.apply(JAVA, true, { ...t.deps, platform: 'linux' }), null);
    assert.equal(await t.gpu.apply('java', true, t.deps), null);
    assert.deepEqual(t.calls, []);
    const refused = { platform: 'win32', reg: async () => null };
    assert.equal(await t.gpu.apply(JAVA, true, refused), null);
    // Not remembered as done: the next launch tries again.
    assert.match(await t.gpu.apply(JAVA, true, t.deps), /fast graphics card/);
  } finally {
    t.box.cleanup();
  }
});
