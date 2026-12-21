'use strict';
const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const WebSocket = require('ws');
const { createServer } = require('../src/server');
const { Store } = require('../src/store');
const { createLinker, normalizeCode, loadSecret, authorized, LINK, ALPHABET } = require('../src/link');

const A = { name: 'Alice', uuid: '11111111-1111-1111-1111-111111111111' };
const B = { name: 'Bob', uuid: '22222222-2222-2222-2222-222222222222' };
const D1 = '123456789012345678';
const D2 = '223456789012345678';
const D3 = '323456789012345678';
const SECRET = 'test-secret-0123456789abcdef0123456789abcdef';

async function connect(port, who, client = 'launcher') {
  const ws = new WebSocket(`ws://127.0.0.1:${port}`);
  const inbox = [];
  const waiters = [];
  ws.on('message', (raw) => {
    const msg = JSON.parse(raw.toString());
    const w = waiters.find((x) => x.fn(msg));
    if (w) {
      waiters.splice(waiters.indexOf(w), 1);
      w.resolve(msg);
    } else inbox.push(msg);
  });
  await new Promise((r) => ws.on('open', r));
  const c = {
    ws,
    inbox,
    send: (m) => ws.send(JSON.stringify(m)),
    wait(fn, label = 'message') {
      const found = inbox.find(fn);
      if (found) {
        inbox.splice(inbox.indexOf(found), 1);
        return Promise.resolve(found);
      }
      return new Promise((resolve, reject) => {
        const w = { fn, resolve };
        waiters.push(w);
        setTimeout(() => reject(new Error(`timed out waiting for ${label}`)), 2000);
      });
    },
  };
  c.send({ t: 'hello', name: who.name, uuid: who.uuid, client });
  await c.wait((m) => m.t === 'challenge');
  c.send({ t: 'auth' });
  await c.wait((m) => m.t === 'welcome');
  return c;
}

async function post(port, route, body, headers = { authorization: `Bearer ${SECRET}` }) {
  const res = await fetch(`http://127.0.0.1:${port}${route}`, {
    method: 'POST',
    headers: { 'content-type': 'application/json', ...headers },
    body: JSON.stringify(body),
  });
  return { status: res.status, body: await res.json() };
}

/** A Store in memory with two accounts, and a linker over it with a clock the test moves. */
function rig() {
  const store = new Store(null);
  store.touch(A.uuid, A.name);
  store.touch(B.uuid, B.name);
  const clock = { t: 1_000_000 };
  const granted = [];
  const linker = createLinker(store, {
    now: () => clock.t,
    grant: (u, n) => {
      granted.push([u.name, n]);
      u.stardust = (u.stardust || 0) + n;
    },
  });
  return { store, clock, granted, linker };
}

test('codes: six easy-to-read characters, typed any way', () => {
  const { linker } = rig();
  const { code, ttlMs } = linker.issue(A.uuid);
  assert.equal(code.length, LINK.codeLength);
  for (const ch of code) assert.ok(ALPHABET.includes(ch));
  assert.equal(ttlMs, LINK.codeTtlMs);
  assert.equal(normalizeCode(` ${code.slice(0, 3).toLowerCase()}-${code.slice(3)} `), code);
  assert.equal(normalizeCode('ABC'), '');
  assert.equal(normalizeCode('ABCDE0'), ''); // 0 is never used
  // Asking again while it's fresh gives the same code.
  assert.equal(linker.issue(A.uuid).code, code);
});

test('a code links once, gives the reward once, and is used up', () => {
  const { store, linker, granted } = rig();
  const { code } = linker.issue(A.uuid);
  const ok = linker.claim({ discordId: D1, discordName: 'alice#0', code });
  assert.deepStrictEqual(ok, { ok: true, uuid: A.uuid, name: 'Alice', reward: LINK.reward });
  assert.deepStrictEqual(granted, [['Alice', 1000]]);
  assert.ok(store.get(A.uuid).awards.includes('DISCORD_LINKED'));
  assert.equal(store.get(A.uuid).discord.id, D1);
  assert.deepStrictEqual(linker.status(A.uuid), { id: D1, name: 'alice#0', at: store.get(A.uuid).discord.at });
  assert.equal(store.discord.links[D1], A.uuid);

  // The same code again, from another Discord account: it's gone.
  assert.equal(linker.claim({ discordId: D2, discordName: 'x', code }).error, 'bad_code');
  // The same Discord account with a code for another player: already linked, no second reward.
  const bobCode = linker.issue(B.uuid).code;
  const again = linker.claim({ discordId: D1, discordName: 'alice#0', code: bobCode });
  assert.equal(again.error, 'discord_linked');
  assert.match(again.message, /Alice/);
  // A linked account can't ask for another code.
  assert.match(linker.issue(A.uuid).error, /already linked/);
  assert.equal(granted.length, 1);
  assert.equal(store.get(A.uuid).awards.filter((a) => a === 'DISCORD_LINKED').length, 1);
});

test('one reward per Minecraft account: a second Discord account cannot link it again', () => {
  const { store, linker, granted } = rig();
  const { code } = linker.issue(A.uuid);
  // The account got linked another way while this code was still out (say, a second launcher's code).
  store.get(A.uuid).discord = { id: D1, name: 'one', at: 1 };
  store.discord.links[D1] = A.uuid;
  const r = linker.claim({ discordId: D2, discordName: 'two', code });
  assert.equal(r.error, 'account_linked');
  assert.equal(granted.length, 0);
  assert.equal(store.discord.links[D2], undefined);
  assert.equal(store.get(A.uuid).discord.id, D1);
  // The failed claim doesn't block D2 from linking a different account.
  assert.ok(linker.claim({ discordId: D2, discordName: 'two', code: linker.issue(B.uuid).code }).ok);
  assert.deepStrictEqual(granted, [['Bob', 1000]]);
});

test('codes expire after ten minutes', () => {
  const { linker, clock, granted } = rig();
  const { code } = linker.issue(A.uuid);
  const bobs = linker.issue(B.uuid).code;
  // Good up to the last millisecond...
  clock.t += LINK.codeTtlMs - 1;
  assert.ok(linker.claim({ discordId: D2, discordName: 'bob', code: bobs }).ok);
  // ...and not after.
  clock.t += 1;
  const late = linker.claim({ discordId: D1, discordName: 'x', code });
  assert.equal(late.error, 'expired');
  assert.equal(granted.length, 1);
  // A new code is handed out after expiry, and works.
  const fresh = linker.issue(A.uuid).code;
  assert.notEqual(fresh, undefined);
  assert.ok(linker.claim({ discordId: D1, discordName: 'x', code: fresh }).ok);
});

test('a nearly expired code is replaced by a new one; the old one stops working', () => {
  const { linker, clock } = rig();
  const old = linker.issue(A.uuid).code;
  clock.t += LINK.codeTtlMs - LINK.reuseMinMs + 1;
  const next = linker.issue(A.uuid).code;
  assert.notEqual(next, old);
  assert.equal(linker.claim({ discordId: D1, discordName: 'x', code: old }).error, 'bad_code');
  assert.ok(linker.claim({ discordId: D1, discordName: 'x', code: next }).ok);
});

test('failed /link tries are limited per Discord account', () => {
  // Failed tries from one Discord account stop after the limit, even with the right code afterwards.
  const r3 = rig();
  const good = r3.linker.issue(B.uuid).code;
  const wrong = good === 'AAAAAA' ? 'BBBBBB' : 'AAAAAA';
  for (let i = 0; i < LINK.failsPerWindow; i++) assert.equal(r3.linker.claim({ discordId: D3, discordName: 'x', code: wrong }).error, 'bad_code');
  assert.equal(r3.linker.claim({ discordId: D3, discordName: 'x', code: good }).error, 'rate_limited');
  // Other Discord accounts aren't held up.
  assert.equal(r3.linker.claim({ discordId: D2, discordName: 'y', code: wrong }).error, 'bad_code');
  // The limit lifts after the window (the old code has expired by then, so with a new one).
  r3.clock.t += LINK.windowMs;
  assert.ok(r3.linker.claim({ discordId: D3, discordName: 'x', code: r3.linker.issue(B.uuid).code }).ok);
});

test('code requests are limited per account', () => {
  const store = new Store(null);
  store.touch(A.uuid, A.name);
  const clock = { t: 5_000_000 };
  const linker = createLinker(store, { now: () => clock.t });
  const codes = new Set();
  // Step just far enough that the old code is too old to hand out again, all inside one window.
  const step = Math.floor((LINK.windowMs - 1) / LINK.codesPerWindow);
  const saved = LINK.reuseMinMs;
  LINK.reuseMinMs = LINK.codeTtlMs; // every request makes a new code
  try {
    for (let i = 0; i < LINK.codesPerWindow; i++) {
      codes.add(linker.issue(A.uuid).code);
      clock.t += step;
    }
    assert.equal(codes.size, LINK.codesPerWindow);
    assert.match(linker.issue(A.uuid).error, /lot of codes/);
    clock.t += LINK.windowMs;
    assert.ok(linker.issue(A.uuid).code);
  } finally {
    LINK.reuseMinMs = saved;
  }
});

test('bad input is refused without counting as a link', () => {
  const { linker } = rig();
  const { code } = linker.issue(A.uuid);
  assert.equal(linker.claim({ discordId: 'nope', discordName: 'x', code }).error, 'bad_request');
  assert.equal(linker.claim({ discordId: D1, discordName: 'x', code: '' }).error, 'bad_code');
  assert.ok(linker.claim({ discordId: D1, discordName: 'x', code }).ok);
});

test('links and the invite survive a restart', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-link-'));
  try {
    const file = path.join(dir, 'users.json');
    const store = new Store(file);
    store.touch(A.uuid, A.name);
    const linker = createLinker(store, { grant: () => {} });
    assert.ok(linker.claim({ discordId: D1, discordName: 'x', code: linker.issue(A.uuid).code }).ok);
    store.discord.invite = 'https://discord.gg/abc123';
    store.flush();
    const again = new Store(file);
    assert.equal(again.discord.links[D1], A.uuid);
    assert.equal(again.discord.invite, 'https://discord.gg/abc123');
    const linker2 = createLinker(again, { grant: () => {} });
    assert.match(linker2.issue(A.uuid).error, /already linked/);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('the secret file is made once and kept; the header check is exact', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-secret-'));
  try {
    const file = path.join(dir, 'data', 'link-secret.txt');
    const s1 = loadSecret(file);
    assert.match(s1, /^[0-9a-f]{64}$/);
    assert.equal(loadSecret(file), s1);
    assert.ok(authorized(`Bearer ${s1}`, s1));
    assert.ok(!authorized(`Bearer ${s1}x`, s1));
    assert.ok(!authorized(s1, s1));
    assert.ok(!authorized(undefined, s1));
    assert.ok(!authorized(`Bearer ${s1}`, null));
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('over the wire: launcher code, bot claim, wallet and "linked as" pushed straight away', async () => {
  const server = createServer({ dev: true, dataFile: null, linkSecret: SECRET });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A, 'launcher');
    const game = await connect(port, A, 'mod');
    assert.deepStrictEqual((await a.wait((m) => m.t === 'discord')).linked, null);
    const before = (await a.wait((m) => m.t === 'wallet')).stardust;

    // /health: online counts and no invite yet.
    let health = await (await fetch(`http://127.0.0.1:${port}/health`)).json();
    assert.equal(health.online, 1);
    assert.equal(health.playing, 1);
    assert.equal(health.discord, undefined);

    a.send({ t: 'discord_code' });
    const { code, ttlMs } = await a.wait((m) => m.t === 'discord_code');
    assert.equal(ttlMs, LINK.codeTtlMs);

    // No secret, a wrong one, or through the tunnel: refused.
    assert.equal((await post(port, '/discord/claim', { discordId: D1, code }, {})).status, 401);
    assert.equal((await post(port, '/discord/claim', { discordId: D1, code }, { authorization: 'Bearer nope' })).status, 401);
    assert.equal((await post(port, '/discord/claim', { discordId: D1, code }, { authorization: `Bearer ${SECRET}`, 'cf-connecting-ip': '1.2.3.4' })).status, 403);

    const bad = await post(port, '/discord/claim', { discordId: D1, discordName: 'alice', code: 'ZZZZZZ' });
    assert.equal(bad.status, 409);
    assert.equal(bad.body.error, 'bad_code');

    const ok = await post(port, '/discord/claim', { discordId: D1, discordName: 'alice', code });
    assert.equal(ok.status, 200);
    assert.deepStrictEqual(ok.body, { ok: true, name: 'Alice', reward: 1000 });
    const linked = await a.wait((m) => m.t === 'discord' && m.linked);
    assert.equal(linked.linked.name, 'alice');
    assert.equal(linked.reward, 1000);
    const wallet = await a.wait((m) => m.t === 'wallet' && m.stardust === before + 1000);
    assert.equal(wallet.stardust, before + 1000);
    // The Discord Linked cape is the account's now (stardust.js AWARDS).
    assert.ok('DISCORD_LINKED' in wallet.earned);
    assert.ok(wallet.owned.includes('DISCORD_LINKED'));
    // The game gets the wallet too, but never the launcher-only "discord" message.
    await game.wait((m) => m.t === 'wallet' && m.stardust === before + 1000);
    assert.ok(!game.inbox.some((m) => m.t === 'discord'));
    assert.ok(server.store.get(A.uuid).awards.includes('DISCORD_LINKED'));

    // Double claim, and asking for a new code once linked.
    const twice = await post(port, '/discord/claim', { discordId: D1, discordName: 'alice', code });
    assert.equal(twice.body.error, 'discord_linked');
    a.send({ t: 'discord_code' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /already linked/);

    // The invite the bot reports shows up in /health; anything that isn't an invite is refused.
    assert.equal((await post(port, '/discord/invite', { url: 'https://evil.example/x' })).status, 400);
    assert.equal((await post(port, '/discord/invite', { url: 'https://discord.gg/Stellar1' })).status, 200);
    health = await (await fetch(`http://127.0.0.1:${port}/health`)).json();
    assert.equal(health.discord, 'https://discord.gg/Stellar1');

    // A reconnecting launcher hears it's linked.
    a.ws.close();
    const a2 = await connect(port, A, 'launcher');
    assert.equal((await a2.wait((m) => m.t === 'discord')).linked.id, D1);
    a2.ws.close();
    game.ws.close();
  } finally {
    await server.close();
  }
});

test('without a secret the bot endpoints stay shut', async () => {
  const server = createServer({ dev: true, dataFile: null });
  const port = await server.listen(0, '127.0.0.1');
  try {
    assert.equal((await post(port, '/discord/claim', { discordId: D1, code: 'AAAAAA' })).status, 503);
    const res = await fetch(`http://127.0.0.1:${port}/discord/claim`);
    assert.equal(res.status, 405);
  } finally {
    await server.close();
  }
});
