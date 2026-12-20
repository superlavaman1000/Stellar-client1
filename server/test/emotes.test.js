'use strict';
// Emotes: relayed through Stellar Social only to players who have the sender near them, at most one a second.
const test = require('node:test');
const assert = require('node:assert');
const WebSocket = require('ws');
const { createServer, EMOTES, COSMETICS, LIMITS } = require('../src/server');
const stardust = require('../src/stardust');

const A = { name: 'Alice', uuid: '11111111-1111-1111-1111-111111111111' };
const B = { name: 'Bob', uuid: '22222222-2222-2222-2222-222222222222' };
const C = { name: 'Cara', uuid: '33333333-3333-3333-3333-333333333333' };

// These tests send bursts on purpose; the general flood limit (messages per second per connection) is tested
// elsewhere, so lift it here (each test file runs in its own process).
LIMITS.messagesPerSecond = 1000;

/** A test client: records messages, waits for one, and can check that none of a kind arrived. */
async function connect(port, who, client = 'mod') {
  const ws = new WebSocket(`ws://127.0.0.1:${port}`);
  const inbox = [];
  const waiters = [];
  ws.on('message', (raw) => {
    const msg = JSON.parse(raw.toString());
    const w = waiters.find((x) => x.fn(msg));
    if (w) {
      waiters.splice(waiters.indexOf(w), 1);
      w.resolve(msg);
    } else {
      inbox.push(msg);
    }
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
        waiters.push({ fn, resolve });
        setTimeout(() => reject(new Error(`timed out waiting for ${label}`)), 2000);
      });
    },
    emote: () => c.wait((m) => m.t === 'emote', 'emote'),
    /** Everything this client sent before now has been handled once its own cosmetics answer comes back. */
    async settled() {
      c.send({ t: 'cosmetics_get', uuids: [] });
      await c.wait((m) => m.t === 'cosmetics', 'cosmetics');
    },
    emotes: () => inbox.filter((m) => m.t === 'emote'),
  };
  c.send({ t: 'hello', name: who.name, uuid: who.uuid, client });
  await c.wait((m) => m.t === 'challenge');
  c.send({ t: 'auth' });
  await c.wait((m) => m.t === 'welcome');
  return c;
}

/** Marks `them` as players in this client's world (the game asks about their cosmetics). */
async function sees(client, ...them) {
  client.send({ t: 'cosmetics_get', uuids: them.map((p) => p.uuid) });
  await client.wait((m) => m.t === 'cosmetics', 'cosmetics');
}

/** A server whose clock the test moves by hand. */
function start(extra = {}) {
  const clock = { t: 1_000_000 };
  const server = createServer({ dev: true, dataFile: null, now: () => clock.t, ...extra });
  return { server, clock };
}

test('the catalog has emotes, some free, and they are not wearable', () => {
  assert.ok(EMOTES.size >= 12, `only ${EMOTES.size} emotes`);
  const free = [...EMOTES].filter((id) => stardust.PRICES[id] === 0);
  assert.ok(free.length >= 3 && free.length < EMOTES.size, `${free.length} free emotes`);
  assert.ok(free.includes('EMOTE_WAVE'));
  assert.ok([...EMOTES].every((id) => id in stardust.PRICES), 'every emote has a price');
  assert.equal(COSMETICS.emote, undefined);
});

test('an emote reaches only nearby players who have the sender in their world', async () => {
  const { server } = start();
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    const c = await connect(port, C);
    await sees(b, A, C); // Bob's game has Alice near it; Cara's doesn't
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid, C.uuid] });
    assert.deepEqual(await b.emote(), { t: 'emote', from: A.uuid, id: 'EMOTE_WAVE' });
    await a.settled();
    await c.settled();
    assert.equal(c.emotes().length, 0, 'Cara has not seen Alice, so she gets nothing');
    assert.equal(a.emotes().length, 0, 'the sender gets no copy');
  } finally {
    await server.close();
  }
});

test('an emote only goes to the players the sender listed, never to the sender or the launcher', async () => {
  const { server, clock } = start();
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    const bLauncher = await connect(port, B, 'launcher');
    const c = await connect(port, C);
    await sees(b, A);
    await sees(c, A);
    await sees(a, A); // even "near yourself" sends you nothing
    a.send({ t: 'emote', id: 'EMOTE_CLAP', to: [B.uuid, A.uuid, B.uuid.toUpperCase(), 'not-a-uuid', 7] });
    assert.equal((await b.emote()).id, 'EMOTE_CLAP');
    await a.settled();
    await b.settled();
    await c.settled();
    await bLauncher.settled();
    assert.equal(b.emotes().length, 0, 'listed twice, delivered once');
    assert.equal(c.emotes().length, 0, 'Cara was not listed');
    assert.equal(a.emotes().length, 0);
    assert.equal(bLauncher.emotes().length, 0, 'the launcher shows no emotes');
    // No list at all: nobody.
    clock.t += 5000;
    a.send({ t: 'emote', id: 'EMOTE_CLAP' });
    a.send({ t: 'emote', id: 'EMOTE_CLAP', to: 'everyone' });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    // A launcher can't send emotes either.
    await sees(a, B);
    bLauncher.send({ t: 'emote', id: 'EMOTE_WAVE', to: [A.uuid] });
    await bLauncher.settled();
    await a.settled();
    assert.equal(a.emotes().length, 0);
  } finally {
    await server.close();
  }
});

test('emotes are rate limited to one a second per player', async () => {
  const { server, clock } = start();
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    await sees(b, A);
    for (let i = 0; i < 6; i++) a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid] });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 1, 'a burst of six shows one');
    b.inbox.length = 0;
    // Just under the interval: still dropped. At the interval: through.
    clock.t += LIMITS.emoteIntervalMs - 1;
    a.send({ t: 'emote', id: 'EMOTE_CLAP', to: [B.uuid] });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    clock.t += 1;
    a.send({ t: 'emote', id: 'EMOTE_CLAP', to: [B.uuid] });
    assert.equal((await b.emote()).id, 'EMOTE_CLAP');
    // A dropped emote doesn't push the next allowed time back.
    clock.t += LIMITS.emoteIntervalMs;
    a.send({ t: 'emote', id: 'EMOTE_GG', to: [B.uuid] });
    assert.equal((await b.emote()).id, 'EMOTE_GG');
    // The limit is per player: Bob can still emote while Alice is limited.
    await sees(a, B);
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid] });
    b.send({ t: 'emote', id: 'EMOTE_WAVE', to: [A.uuid] });
    assert.equal((await a.emote()).from, B.uuid);
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
  } finally {
    await server.close();
  }
});

test('stopping an emote is relayed once per emote started', async () => {
  const { server, clock } = start();
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    await sees(b, A);
    // A stop with nothing playing goes nowhere.
    a.send({ t: 'emote', id: null, to: [B.uuid] });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    a.send({ t: 'emote', id: 'EMOTE_SIT', to: [B.uuid] });
    // Sit isn't free: Alice doesn't own it, so nothing is shown and there is nothing to stop.
    a.send({ t: 'emote', to: [B.uuid] });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid] });
    assert.equal((await b.emote()).id, 'EMOTE_WAVE');
    // The stop isn't held back by the rate limit, but only the first one counts.
    for (let i = 0; i < 4; i++) a.send({ t: 'emote', id: null, to: [B.uuid] });
    assert.deepEqual(await b.emote(), { t: 'emote', from: A.uuid, id: null });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    // Stopping doesn't let the next emote start early.
    a.send({ t: 'emote', id: 'EMOTE_CLAP', to: [B.uuid] });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    clock.t += LIMITS.emoteIntervalMs;
    a.send({ t: 'emote', id: 'EMOTE_CLAP', to: [B.uuid] });
    assert.equal((await b.emote()).id, 'EMOTE_CLAP');
  } finally {
    await server.close();
  }
});

test('only emotes you own are shown: unknown ids, cosmetics and unbought emotes are dropped', async () => {
  const { server, clock } = start({ founders: [C.uuid] });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    const c = await connect(port, C);
    await sees(b, A, C);
    const paid = [...EMOTES].find((id) => stardust.PRICES[id] > 0);
    for (const id of ['NOPE', 'SOLITUDE', paid, 42, { id: 'EMOTE_WAVE' }]) {
      a.send({ t: 'emote', id, to: [B.uuid] });
      clock.t += 5000;
    }
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    // Once bought it plays.
    stardust.grant(server.store.get(A.uuid), 5000);
    a.send({ t: 'shop_buy', id: paid });
    await a.wait((m) => m.t === 'wallet' && m.owned.includes(paid), 'wallet after buying');
    a.send({ t: 'emote', id: paid, to: [B.uuid] });
    assert.equal((await b.emote()).id, paid);
    // A founder owns everything.
    c.send({ t: 'emote', id: paid, to: [B.uuid] });
    assert.equal((await b.emote()).from, C.uuid);
    // Wearing an emote as a cosmetic does nothing.
    a.send({ t: 'cosmetics_set', equipped: { emote: 'EMOTE_WAVE', cape: 'SOLITUDE' } });
    await a.settled();
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { cape: 'SOLITUDE' });
  } finally {
    await server.close();
  }
});

test('emotes skip players who blocked you, are on another server, or stopped seeing you', async () => {
  const { server, clock } = start();
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    const c = await connect(port, C);
    await sees(b, A);
    await sees(c, A);
    // Different servers (both shared): not plausible. Same server, any case: fine. Unknown server: fine.
    a.send({ t: 'presence', server: 'mc.hypixel.net' });
    b.send({ t: 'presence', server: 'pvp.land' });
    c.send({ t: 'presence', server: 'MC.Hypixel.net' });
    await b.settled();
    await c.settled();
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid, C.uuid] });
    assert.equal((await c.emote()).id, 'EMOTE_WAVE');
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0, 'Bob is on another server');
    b.send({ t: 'presence', server: null });
    await b.settled();
    clock.t += 2000;
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid, C.uuid] });
    await b.emote();
    await c.emote();
    // Cara blocks Alice.
    c.send({ t: 'block', uuid: A.uuid });
    await c.wait((m) => m.t === 'ok');
    clock.t += 2000;
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid, C.uuid] });
    await b.emote();
    await a.settled();
    await c.settled();
    assert.equal(c.emotes().length, 0, 'Cara blocked Alice');
    // Bob hasn't had Alice in his world for a while: he stops getting her emotes until he sees her again.
    clock.t += LIMITS.nearbyMs + 1;
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid] });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0);
    await sees(b, A);
    clock.t += 2000;
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid] });
    await b.emote();
    // Going offline forgets who was near: after signing back in Bob has to see Alice again.
    b.ws.close();
    await new Promise((r) => setTimeout(r, 50));
    const b2 = await connect(port, B);
    clock.t += 2000;
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid] });
    await a.settled();
    await b2.settled();
    assert.equal(b2.emotes().length, 0);
  } finally {
    await server.close();
  }
});

test('one emote goes to at most the recipient limit', async () => {
  const { server } = start();
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    await sees(b, A);
    const filler = Array.from({ length: LIMITS.emoteRecipients }, (_, i) => `00000000-0000-0000-0000-${String(i).padStart(12, '0')}`);
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [...filler, B.uuid] });
    await a.settled();
    await b.settled();
    assert.equal(b.emotes().length, 0, 'Bob is past the limit');
  } finally {
    await server.close();
  }
});

test('the seed an emote leaves to chance is passed on as it is, and nothing else is', async () => {
  const { server, clock } = start();
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    await sees(b, A);
    a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid], seed: 4242, extra: 'dropped' });
    assert.deepEqual(await b.emote(), { t: 'emote', from: A.uuid, id: 'EMOTE_WAVE', seed: 4242 });
    for (const bad of [-1, 65536, 1.5, '7', null]) {
      clock.t += 5000;
      a.send({ t: 'emote', id: 'EMOTE_WAVE', to: [B.uuid], seed: bad });
      assert.deepEqual(await b.emote(), { t: 'emote', from: A.uuid, id: 'EMOTE_WAVE' }, `seed ${bad}`);
    }
  } finally {
    await server.close();
  }
});
