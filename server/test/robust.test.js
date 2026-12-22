'use strict';
// One odd client, a full disk or a damaged file must never take Stellar Social down for everyone.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const os = require('os');
const path = require('path');
const WebSocket = require('ws');
const { createServer } = require('../src/server');
const { Store } = require('../src/store');

const uuid = (i) => `00000000-0000-4000-8000-${String(i).padStart(12, '0')}`;

async function start(t) {
  const server = createServer({ dev: true, dataFile: null, linkSecretFile: null });
  const port = await server.listen(0);
  t.after(() => server.close());
  const { error } = console;
  console.error = () => {};
  t.after(() => (console.error = error));
  return (name, i) =>
    new Promise((resolve) => {
      const ws = new WebSocket(`ws://127.0.0.1:${port}`);
      ws.on('error', () => {});
      ws.on('open', () => ws.send(JSON.stringify({ t: 'hello', name, uuid: uuid(i), client: 'mod' })));
      ws.on('message', (raw) => {
        const msg = JSON.parse(raw);
        if (msg.t === 'challenge') ws.send('{"t":"auth"}');
        if (msg.t === 'welcome') resolve(ws);
      });
    });
}

/** Resolves when the server answers this client's next request. */
const answers = (ws) =>
  new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('no answer')), 3000);
    ws.on('message', (raw) => {
      if (JSON.parse(raw).t !== 'sync_data') return;
      clearTimeout(timer);
      resolve();
    });
    ws.send('{"t":"sync_pull"}');
  });

test('messages with nonsense in them are refused, and everyone stays connected', async (t) => {
  const join = await start(t);
  const odd = await join('Odd', 1);
  const other = await join('Other', 2);
  for (const msg of [
    { t: 'friend_add', name: { toString: 1 } },
    { t: 'friend_accept', uuid: '__proto__' },
    { t: 'friend_remove', uuid: '__proto__' },
    { t: 'block', uuid: '__proto__' },
    { t: 'workshop_like', id: '__proto__' },
    { t: 'workshop_get', id: { toString: 1 } },
    { t: 'constructor' },
    { t: '__proto__' },
  ]) odd.send(JSON.stringify(msg));
  await answers(odd);
  await answers(other);
});

test('a message over the size limit closes that connection only', async (t) => {
  const join = await start(t);
  const big = await join('Big', 1);
  const other = await join('Other', 2);
  const closed = new Promise((resolve) => big.on('close', resolve));
  big.send('x'.repeat(400 * 1024));
  await closed;
  await answers(other);
});

test('a damaged data file is kept, not replaced with an empty one', (t) => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-social-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const { error } = console;
  console.error = () => {};
  t.after(() => (console.error = error));
  const file = path.join(dir, 'users.json');
  fs.writeFileSync(file, '{"users":{"a":{"name":"Nova"');
  const store = new Store(file);
  store.touch(uuid(1), 'New');
  store.flush();
  const kept = fs.readdirSync(dir).find((f) => f.startsWith('users.json.damaged-'));
  assert.ok(kept);
  assert.match(fs.readFileSync(path.join(dir, kept), 'utf8'), /Nova/);
});

test('a save that fails is tried again', async (t) => {
  t.mock.timers.enable({ apis: ['setTimeout'] });
  const { error } = console;
  console.error = () => {};
  t.after(() => (console.error = error));
  const store = new Store(null);
  store.file = 'users.json';
  let tries = 0;
  store.flush = function () {
    this.timer = null;
    if (++tries === 1) throw new Error('EPERM');
  };
  store.save();
  t.mock.timers.tick(500);
  t.mock.timers.tick(5000);
  t.mock.timers.tick(500);
  assert.equal(tries, 2);
});
