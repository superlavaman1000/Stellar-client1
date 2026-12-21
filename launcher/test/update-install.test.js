const test = require('node:test');
const assert = require('node:assert');
const { EventEmitter } = require('node:events');
const { startInstaller, installerArgs, isBlocked } = require('../src/main/update-install');

function fakeSpawn(outcome) {
  const calls = [];
  const fn = (file, args, opts) => {
    calls.push({ file, args, opts });
    const child = new EventEmitter();
    child.unref = () => (child.unrefd = true);
    process.nextTick(() => (outcome instanceof Error ? child.emit('error', outcome) : child.emit('spawn')));
    fn.child = child;
    return child;
  };
  fn.calls = calls;
  return fn;
}

test('runs the installer silently, then the new launcher', () => {
  assert.deepStrictEqual(installerArgs(), ['--updated', '/S', '--force-run']);
});

test('resolves once Windows has started the installer', async () => {
  const spawnFn = fakeSpawn('ok');
  await startInstaller('C:/x/Setup.exe', { spawnFn });
  assert.strictEqual(spawnFn.calls[0].file, 'C:/x/Setup.exe');
  assert.strictEqual(spawnFn.calls[0].opts.detached, true);
  assert.strictEqual(spawnFn.child.unrefd, true);
});

test('rejects when Windows blocks the installer, so the launcher stays open', async () => {
  const err = Object.assign(new Error('spawn UNKNOWN'), { code: 'UNKNOWN', errno: -4094 });
  await assert.rejects(startInstaller('C:/x/Setup.exe', { spawnFn: fakeSpawn(err) }), /UNKNOWN/);
  assert.strictEqual(isBlocked(err), true);
});

test('rejects when spawn throws', async () => {
  const spawnFn = () => {
    throw new Error('bad');
  };
  await assert.rejects(startInstaller('C:/x/Setup.exe', { spawnFn }), /bad/);
});

test('a missing file is not reported as blocked by Windows', () => {
  assert.strictEqual(isBlocked(Object.assign(new Error('spawn ENOENT'), { code: 'ENOENT' })), false);
});
