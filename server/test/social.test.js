'use strict';
const test = require('node:test');
const assert = require('node:assert');
const WebSocket = require('ws');
const { createServer } = require('../src/server');

const A = { name: 'Alice', uuid: '11111111-1111-1111-1111-111111111111' };
const B = { name: 'Bob', uuid: '22222222-2222-2222-2222-222222222222' };
const C = { name: 'Cara', uuid: '33333333-3333-3333-3333-333333333333' };

/** A test client that records messages and can wait for one matching a filter. */
async function connect(port, who, client = 'mod', status) {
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
        const w = { fn, resolve };
        waiters.push(w);
        setTimeout(() => reject(new Error(`timed out waiting for ${label}`)), 2000);
      });
    },
    /** The latest state after a change, waiting for one that passes the check. */
    state(check = () => true) {
      return c.wait((m) => m.t === 'state' && check(m), 'state');
    },
  };
  c.send({ t: 'hello', name: who.name, uuid: who.uuid, client, status });
  await c.wait((m) => m.t === 'challenge');
  c.send({ t: 'auth' });
  await c.wait((m) => m.t === 'welcome');
  return c;
}

test('friends, presence, messages, parties and cosmetics', async () => {
  const server = createServer({ dev: true, dataFile: null });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);

    // Unknown names are refused.
    a.send({ t: 'friend_add', name: 'Nobody' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /hasn't used Stellar/);

    // Request, then accept.
    a.send({ t: 'friend_add', name: 'bob' });
    await b.wait((m) => m.t === 'notify' && m.kind === 'friend_request');
    await b.state((s) => s.incoming.length === 1);
    b.send({ t: 'friend_accept', uuid: A.uuid });
    await a.wait((m) => m.t === 'notify' && m.kind === 'friend_accepted');
    const sa = await a.state((s) => s.friends.length === 1);
    assert.equal(sa.friends[0].name, 'Bob');
    assert.equal(sa.friends[0].online, true);

    // Presence shows the server a friend is on.
    b.send({ t: 'presence', server: 'hypixel.net' });
    await a.state((s) => s.friends[0] && s.friends[0].server === 'hypixel.net');

    // Direct messages go to both sides.
    a.send({ t: 'dm', to: B.uuid, text: 'gg' });
    assert.equal((await b.wait((m) => m.t === 'dm')).text, 'gg');
    assert.equal((await a.wait((m) => m.t === 'dm')).from.name, 'Alice');

    // Party: invite, accept, chat, warp, leave.
    a.send({ t: 'party_invite', uuid: B.uuid });
    const invite = await b.wait((m) => m.t === 'notify' && m.kind === 'party_invite');
    b.send({ t: 'party_accept', id: invite.id });
    const party = await a.state((s) => s.party && s.party.members.length === 2);
    assert.equal(party.party.leader, A.uuid);
    b.send({ t: 'party_chat', text: 'ready' });
    assert.equal((await a.wait((m) => m.t === 'party_chat')).text, 'ready');
    a.send({ t: 'party_warp', server: 'mc.example.net' });
    assert.equal((await b.wait((m) => m.t === 'notify' && m.kind === 'party_warp')).server, 'mc.example.net');

    // Only friends can be invited.
    const c = await connect(port, C);
    a.send({ t: 'party_invite', uuid: C.uuid });
    assert.match((await a.wait((m) => m.t === 'error')).message, /only invite friends/);

    // Cosmetics: unknown ids and slots are dropped; real capes you own (free ones here) are shared.
    a.send({ t: 'cosmetics_set', equipped: { cape: 'SOLITUDE', head: 'FOUNDERS_CROWN', back: 'NOPE' } });
    await new Promise((r) => setTimeout(r, 50));
    c.send({ t: 'cosmetics_get', uuids: [A.uuid, B.uuid] });
    const cos = await c.wait((m) => m.t === 'cosmetics');
    // Bob is in game with nothing on: still listed, so his game shows him as a Stellar player.
    assert.deepEqual(cos.players, { [A.uuid]: { cape: 'SOLITUDE' }, [B.uuid]: {} });
    assert.deepEqual(cos.gone, []);

    // The leader leaving hands the party to Bob; Alice going offline tells Bob.
    a.ws.close();
    await b.wait((m) => m.t === 'notify' && m.kind === 'friend_offline');
    const sb = await b.state((s) => s.party && s.party.members.length === 1 && !s.friends[0].online);
    assert.equal(sb.party.leader, B.uuid);
    assert.equal(sb.friends[0].online, false);
    // Once Alice has left Stellar, she shows no cosmetics or badge, even though she still owns her cape.
    c.send({ t: 'cosmetics_get', uuids: [A.uuid] });
    const after = await c.wait((m) => m.t === 'cosmetics');
    assert.deepEqual(after.players, {});
    assert.deepEqual(after.gone, [A.uuid]);
    // Only the launcher open (not the game) doesn't count as playing with Stellar.
    const launcher = await connect(port, A, 'launcher');
    c.send({ t: 'cosmetics_get', uuids: [A.uuid] });
    assert.deepEqual((await c.wait((m) => m.t === 'cosmetics')).gone, [A.uuid]);
    launcher.ws.close();
    b.ws.close();
    c.ws.close();
  } finally {
    await server.close();
  }
});

test('production mode asks Mojang and refuses unverified players', async () => {
  const calls = [];
  const server = createServer({
    dataFile: null,
    verify: async (name, serverId) => {
      calls.push([name, serverId]);
      return name === 'Alice' ? { uuid: A.uuid, name: 'Alice' } : null;
    },
  });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    assert.equal(calls.length, 1);
    a.ws.close();
    await assert.rejects(connect(port, B), /timed out/);
  } finally {
    await server.close();
  }
});

test('newer clients join with a hash of both nonces, never the raw server id', async () => {
  const auth = require('../src/auth');
  const calls = [];
  const server = createServer({
    dataFile: null,
    verify: async (name, serverId) => {
      calls.push(serverId);
      return { uuid: A.uuid, name: 'Alice' };
    },
  });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const ws = new WebSocket(`ws://127.0.0.1:${port}`);
    const got = [];
    ws.on('message', (raw) => got.push(JSON.parse(raw.toString())));
    await new Promise((r) => ws.once('open', r));
    ws.send(JSON.stringify({ t: 'hello', name: A.name, uuid: A.uuid, client: 'launcher' }));
    const until = async (t) => {
      for (let i = 0; i < 100; i++) {
        const m = got.find((x) => x.t === t);
        if (m) return m;
        await new Promise((r) => setTimeout(r, 20));
      }
      throw new Error(`no ${t}`);
    };
    const challenge = await until('challenge');
    assert.match(challenge.nonce, /^[0-9a-f]{32}$/);
    const clientNonce = 'ab'.repeat(16);
    ws.send(JSON.stringify({ t: 'auth', clientNonce }));
    await until('welcome');
    assert.deepStrictEqual(calls, [auth.joinId(challenge.nonce, clientNonce)]);
    assert.notStrictEqual(calls[0], challenge.serverId);
    ws.close();
  } finally {
    await server.close();
  }
});

test('stellar sync and the workshop', async () => {
  const server = createServer({ dev: true, dataFile: null });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);

    // Sync: a private backup per account.
    a.send({ t: 'sync_pull' });
    assert.strictEqual((await a.wait((m) => m.t === 'sync_data')).data, null);
    a.send({ t: 'sync_push', data: { modules: { fps: { enabled: true } }, files: { 'waypoints.json': '{}' } } });
    const saved = await a.wait((m) => m.t === 'sync_saved');
    assert.ok(saved.at > 0);
    a.send({ t: 'sync_pull' });
    const pulled = await a.wait((m) => m.t === 'sync_data');
    assert.deepStrictEqual(pulled.data.modules.fps, { enabled: true });
    b.send({ t: 'sync_pull' });
    assert.strictEqual((await b.wait((m) => m.t === 'sync_data')).data, null, "Bob can't see Alice's backup");
    a.send({ t: 'sync_push', data: { big: 'x'.repeat(300 * 1024) } });
    assert.match((await a.wait((m) => m.t === 'error')).message, /too big/);

    // Workshop: publish, browse, like, download, delete.
    a.send({ t: 'workshop_publish', kind: 'crosshair', name: '  Tiny dot\u0007 ', description: 'Just a dot', data: { crosshair: { settings: { style: 'Dot' } } } });
    const published = (await a.wait((m) => m.t === 'workshop_published')).item;
    assert.strictEqual(published.name, 'Tiny dot');
    assert.strictEqual(published.mine, true);
    a.send({ t: 'workshop_publish', kind: 'nope', name: 'x', data: {} });
    assert.match((await a.wait((m) => m.t === 'error')).message, /Unknown/);

    b.send({ t: 'workshop_list', kind: 'crosshair' });
    const list = await b.wait((m) => m.t === 'workshop_list');
    assert.strictEqual(list.items.length, 1);
    assert.strictEqual(list.items[0].author.name, 'Alice');
    assert.strictEqual(list.items[0].mine, false);
    assert.strictEqual(list.items[0].data, undefined, 'lists leave the data out');

    b.send({ t: 'workshop_like', id: published.id });
    assert.strictEqual((await b.wait((m) => m.t === 'workshop_updated')).item.likes, 1);
    b.send({ t: 'workshop_get', id: published.id });
    const got = await b.wait((m) => m.t === 'workshop_item');
    assert.deepStrictEqual(got.item.data, { crosshair: { settings: { style: 'Dot' } } });
    assert.strictEqual(got.item.downloads, 1);

    b.send({ t: 'workshop_list', query: 'alice' });
    assert.strictEqual((await b.wait((m) => m.t === 'workshop_list')).items.length, 1);

    b.send({ t: 'workshop_delete', id: published.id });
    assert.match((await b.wait((m) => m.t === 'error')).message, /own/);
    a.send({ t: 'workshop_delete', id: published.id });
    await a.wait((m) => m.t === 'ok');
    a.send({ t: 'workshop_list' });
    assert.strictEqual((await a.wait((m) => m.t === 'workshop_list')).items.length, 0);

    a.ws.close();
    b.ws.close();
  } finally {
    await server.close();
  }
});

test('invisible and do not disturb', async () => {
  const server = createServer({ dev: true, dataFile: null });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    a.send({ t: 'friend_add', name: 'Bob' });
    await b.wait((m) => m.t === 'notify' && m.kind === 'friend_request');
    b.send({ t: 'friend_accept', uuid: A.uuid });
    await a.state((s) => s.friends.length === 1 && s.friends[0].online);

    // Do Not Disturb still shows as online, with the status.
    b.send({ t: 'presence', server: 'mc.example.net', status: 'busy' });
    await a.state((s) => s.friends[0] && s.friends[0].status === 'busy' && s.friends[0].online);

    // Going invisible looks like going offline, and hides the server.
    b.send({ t: 'presence', server: 'mc.example.net', status: 'invisible' });
    await a.wait((m) => m.t === 'notify' && m.kind === 'friend_offline');
    const hidden = await a.state((s) => s.friends[0] && !s.friends[0].online);
    assert.equal(hidden.friends[0].server, null);
    assert.equal(hidden.friends[0].status, 'offline');
    a.send({ t: 'dm', to: B.uuid, text: 'there?' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /offline/);

    // Coming back says so; leaving while invisible says nothing.
    b.send({ t: 'presence', server: null, status: 'online' });
    await a.wait((m) => m.t === 'notify' && m.kind === 'friend_online');
    b.send({ t: 'presence', server: null, status: 'invisible' });
    await a.wait((m) => m.t === 'notify' && m.kind === 'friend_offline');
    b.ws.close();
    await new Promise((r) => setTimeout(r, 150));
    assert.equal(a.inbox.filter((m) => m.t === 'notify' && m.kind === 'friend_offline').length, 0);

    // Signing in invisible never announces you.
    const b2 = await connect(port, B, 'mod', 'invisible');
    await new Promise((r) => setTimeout(r, 150));
    assert.equal(a.inbox.filter((m) => m.t === 'notify' && m.kind === 'friend_online').length, 0);
    b2.ws.close();
    a.ws.close();
  } finally {
    await server.close();
  }
});

test('favorites, blocking and reports', async () => {
  const server = createServer({ dev: true, dataFile: null });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    const c = await connect(port, C);
    for (const [x, y, who] of [[a, b, B], [a, c, C]]) {
      x.send({ t: 'friend_add', name: who.name });
      await y.wait((m) => m.t === 'notify' && m.kind === 'friend_request');
      y.send({ t: 'friend_accept', uuid: x === a ? A.uuid : B.uuid });
    }
    await a.state((s) => s.friends.length === 2);

    // A favorite comes first, even before an alphabetically earlier name.
    a.send({ t: 'friend_favorite', uuid: C.uuid, on: true });
    const fav = await a.state((s) => s.friends.length === 2 && s.friends[0].favorite);
    assert.equal(fav.friends[0].name, 'Cara');

    // Blocking ends the friendship on both sides, and requests from them go nowhere.
    a.send({ t: 'block', name: 'Bob' });
    const blocked = await a.state((s) => s.blocked && s.blocked.length === 1);
    assert.equal(blocked.friends.length, 1);
    await b.state((s) => s.friends.length === 0);
    b.send({ t: 'friend_add', name: 'Alice' });
    await b.wait((m) => m.t === 'ok' && /request sent to Alice/.test(m.message));
    await new Promise((r) => setTimeout(r, 100));
    assert.equal(a.inbox.filter((m) => m.t === 'notify' && m.kind === 'friend_request').length, 0);
    a.send({ t: 'friend_add', name: 'Bob' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /Unblock/);
    a.send({ t: 'unblock', uuid: B.uuid });
    await a.state((s) => s.blocked && s.blocked.length === 0);

    // Reports need a reason.
    a.send({ t: 'report', name: 'Bob', reason: '' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /what happened/);
    a.send({ t: 'report', name: 'Bob', reason: 'spam in party chat' });
    assert.match((await a.wait((m) => m.t === 'ok' && /report/.test(m.message))).message, /Bob/);
    a.ws.close();
    b.ws.close();
    c.ws.close();
  } finally {
    await server.close();
  }
});

test('server invites, join requests and party waypoints', async () => {
  const server = createServer({ dev: true, dataFile: null });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const b = await connect(port, B);
    a.send({ t: 'friend_add', name: 'Bob' });
    await b.wait((m) => m.t === 'notify' && m.kind === 'friend_request');
    b.send({ t: 'friend_accept', uuid: A.uuid });
    await a.state((s) => s.friends.length === 1);

    b.send({ t: 'join_request', to: A.uuid });
    assert.equal((await a.wait((m) => m.t === 'notify' && m.kind === 'join_request')).who.name, 'Bob');
    a.send({ t: 'server_invite', to: B.uuid, server: 'play.example.net' });
    assert.equal((await b.wait((m) => m.t === 'notify' && m.kind === 'server_invite')).server, 'play.example.net');

    // Busy friends can't be asked.
    a.send({ t: 'presence', status: 'busy' });
    await b.state((s) => s.friends[0] && s.friends[0].status === 'busy');
    b.send({ t: 'join_request', to: A.uuid });
    assert.match((await b.wait((m) => m.t === 'error')).message, /disturbed/);

    // Party waypoints reach the rest of the party, cleaned up.
    a.send({ t: 'party_invite', uuid: B.uuid });
    const invite = await b.wait((m) => m.t === 'notify' && m.kind === 'party_invite');
    b.send({ t: 'party_accept', id: invite.id });
    await a.state((s) => s.party && s.party.members.length === 2);
    a.send({ t: 'party_waypoint', name: 'Base', x: '120.4', y: 64, z: -340, server: 'play.example.net', dimension: 'minecraft:overworld' });
    const wp = await b.wait((m) => m.t === 'notify' && m.kind === 'party_waypoint');
    assert.deepEqual(wp.point, { name: 'Base', x: 120, y: 64, z: -340, server: 'play.example.net', dimension: 'minecraft:overworld' });
    a.send({ t: 'party_waypoint', name: 'Nowhere' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /no position/);
    a.ws.close();
    b.ws.close();
  } finally {
    await server.close();
  }
});

test('Stardust: daily bonus, playtime, buying and owned capes', async () => {
  const server = createServer({ dev: true, dataFile: null, minuteMs: 40 });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    // Daily bonus on the first sign-in of the day, then the wallet.
    const daily = await a.wait((m) => m.t === 'notify' && m.kind === 'stardust_daily', 'daily bonus');
    assert.equal(daily.amount, 50);
    const w0 = await a.wait((m) => m.t === 'wallet', 'wallet');
    assert.equal(w0.stardust, 50);
    assert.ok(w0.owned.includes('SOLITUDE') && !w0.owned.includes('KOI'));
    // Too poor for an Epic cape, and an unowned cape isn't shown to others.
    a.send({ t: 'shop_buy', id: 'KOI' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /more Stardust/);
    a.send({ t: 'cosmetics_set', equipped: { cape: 'KOI' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, {});
    // Playtime adds up (a "minute" is 40 ms here) until the daily cap.
    const capped = await new Promise((resolve, reject) => {
      const check = () => a.wait((m) => m.t === 'wallet').then((w) => (w.earnedToday >= w.dailyCap ? resolve(w) : check()), reject);
      check();
    });
    assert.equal(capped.stardust, 50 + capped.dailyCap);
    // Now a Rare cape is affordable, and owned once bought.
    a.send({ t: 'shop_buy', id: 'CAPYBARA' });
    const bought = await a.wait((m) => m.t === 'wallet' && m.owned.includes('CAPYBARA'), 'wallet after buying');
    assert.equal(bought.stardust, 50 + capped.dailyCap - 150);
    assert.match((await a.wait((m) => m.t === 'ok')).message, /Bought/);
    a.send({ t: 'shop_buy', id: 'CAPYBARA' });
    assert.match((await a.wait((m) => m.t === 'error')).message, /already own/);
    // Every slot works: a free hat shows, a pet that isn't owned yet doesn't.
    a.send({ t: 'cosmetics_set', equipped: { cape: 'CAPYBARA', hat: 'CAT_EARS', pet: 'SNOWMAN', aura: 'MELODY' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { cape: 'CAPYBARA', hat: 'CAT_EARS', aura: 'MELODY' });
    // Shield skins and armor trims: free ones show, the trim colour comes from a fixed list and needs a trim.
    // A shield skin that no longer exists (from an old saved outfit) is dropped; the rest still shows.
    a.send({ t: 'cosmetics_set', equipped: { shield: 'DOOR_SHIELD', trim: 'TRIM_EDGELINE', trim_color: 'RUBY' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { trim: 'TRIM_EDGELINE', trim_color: 'RUBY' });
    a.send({ t: 'cosmetics_set', equipped: { shield: 'GALAXY_SHIELD', trim: 'TRIM_EDGELINE', trim_color: '<b>red</b>' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { trim: 'TRIM_EDGELINE' });
    a.send({ t: 'cosmetics_set', equipped: { trim: 'TRIM_REGAL', trim_color: 'GOLD' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, {});
    // A second sign-in the same day gets no second bonus.
    a.ws.close();
    const again = await connect(port, A);
    await again.wait((m) => m.t === 'wallet');
    assert.ok(!again.inbox.some((m) => m.kind === 'stardust_daily'));
    again.ws.close();
  } finally {
    await server.close();
  }
});

// ---- Earned capes: First 100 (join order) and Stellar Tester (the testing-period switch) ----

const fs = require('fs');
const os = require('os');
const path = require('path');
const stardust = require('../src/stardust');
const { Store } = require('../src/store');

/** A fresh data file in a temp folder (never server/data). */
function tempData(contents) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-social-test-'));
  const file = path.join(dir, 'users.json');
  if (contents) fs.writeFileSync(file, JSON.stringify(contents));
  return { file, read: () => JSON.parse(fs.readFileSync(file, 'utf8')), remove: () => fs.rmSync(dir, { recursive: true, force: true }) };
}

/** Player n as a name and uuid: 1 -> P1, 00000000-0000-4000-8000-000000000001. */
const player = (n) => ({ name: `P${n}`, uuid: `00000000-0000-4000-8000-${String(n).padStart(12, '0')}` });

/** Signs in, takes the wallet, signs out. */
async function walletOf(port, who, client) {
  const c = await connect(port, who, client);
  const w = await c.wait((m) => m.t === 'wallet', 'wallet');
  c.ws.close();
  return w;
}

test('join order: numbered by first sign-in, kept across reconnects, renames and restarts', async () => {
  const data = tempData();
  let server = createServer({ dev: true, dataFile: data.file });
  let port = await server.listen(0, '127.0.0.1');
  try {
    assert.equal((await walletOf(port, A)).joined, 1);
    assert.equal((await walletOf(port, B)).joined, 2);
    // Reconnecting (from the launcher too, or under a new name) never moves you or takes a new number.
    assert.equal((await walletOf(port, A, 'launcher')).joined, 1);
    assert.equal((await walletOf(port, { ...A, name: 'Alicia' })).joined, 1);
    assert.equal((await walletOf(port, B)).joined, 2);
    assert.equal((await walletOf(port, C)).joined, 3);
    await server.close();
    assert.equal(data.read().joinCount, 3);
    assert.deepEqual(Object.values(data.read().users).map((u) => u.joined), [1, 2, 3]);

    // After a restart the numbers are the same, and the next account carries on from there.
    server = createServer({ dev: true, dataFile: data.file });
    port = await server.listen(0, '127.0.0.1');
    assert.equal((await walletOf(port, C)).joined, 3);
    assert.equal((await walletOf(port, A)).joined, 1);
    assert.equal((await walletOf(port, player(4))).joined, 4);
  } finally {
    await server.close();
    data.remove();
  }
});

test('First 100: the first hundred accounts have it for good, the 101st never does', async () => {
  // A data file from before join numbers existed: 99 accounts, in the order they first signed in.
  const users = {};
  for (let n = 1; n <= 99; n++) users[player(n).uuid] = { name: player(n).name, friends: [], incoming: [], outgoing: [], cosmetics: {}, lastSeen: 1000 + n };
  const data = tempData({ users, workshop: {}, reports: [] });
  let server = createServer({ dev: true, dataFile: data.file });
  let port = await server.listen(0, '127.0.0.1');
  try {
    // Existing accounts keep their place: the 7th in the file is #7.
    const seventh = await walletOf(port, player(7));
    assert.equal(seventh.joined, 7);
    assert.ok(seventh.owned.includes('FIRST_100'));
    assert.deepEqual(seventh.earned.FIRST_100, { note: '#7 of 100' });
    assert.equal((await walletOf(port, player(99))).earned.FIRST_100.note, '#99 of 100');

    // The 100th account ever is the last one in; it signs in after older accounts did, and still gets it.
    const hundredth = await connect(port, player(100));
    const w100 = await hundredth.wait((m) => m.t === 'wallet', 'wallet');
    assert.equal(w100.joined, 100);
    assert.deepEqual(w100.earned.FIRST_100, { note: '#100 of 100' });
    hundredth.send({ t: 'cosmetics_set', equipped: { cape: 'FIRST_100' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(player(100).uuid).cosmetics, { cape: 'FIRST_100' });

    // The 101st doesn't: not owned, not wearable (others never see it), not for sale.
    const late = await connect(port, player(101));
    const w101 = await late.wait((m) => m.t === 'wallet', 'wallet');
    assert.equal(w101.joined, 101);
    assert.ok(!w101.owned.includes('FIRST_100'));
    assert.equal(w101.earned.FIRST_100, undefined);
    late.send({ t: 'cosmetics_set', equipped: { cape: 'FIRST_100' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(player(101).uuid).cosmetics, {});
    late.send({ t: 'shop_buy', id: 'FIRST_100' });
    assert.match((await late.wait((m) => m.t === 'error')).message, /can't be bought/);
    // Reconnecting any number of times changes nothing.
    late.ws.close();
    for (let i = 0; i < 3; i++) assert.ok(!(await walletOf(port, player(101))).owned.includes('FIRST_100'));
    // Someone else sees the 100th player's cape, and nothing on the 101st.
    const viewer = await connect(port, player(1));
    viewer.send({ t: 'cosmetics_get', uuids: [player(100).uuid, player(101).uuid] });
    assert.deepEqual((await viewer.wait((m) => m.t === 'cosmetics')).players[player(100).uuid], { cape: 'FIRST_100' });
    viewer.ws.close();
    hundredth.ws.close();
    await server.close();

    // An account disappearing from the file doesn't free its place: the next new account is #102, not #5.
    const saved = data.read();
    assert.equal(saved.joinCount, 101);
    delete saved.users[player(5).uuid];
    fs.writeFileSync(data.file, JSON.stringify(saved));
    server = createServer({ dev: true, dataFile: data.file });
    port = await server.listen(0, '127.0.0.1');
    const next = await walletOf(port, player(102));
    assert.equal(next.joined, 102);
    assert.ok(!next.owned.includes('FIRST_100'));
    assert.ok(!(await walletOf(port, player(101))).owned.includes('FIRST_100'));
    assert.equal((await walletOf(port, player(100))).earned.FIRST_100.note, '#100 of 100');
    // The removed account coming back is a new account, at the back of the line.
    assert.equal((await walletOf(port, player(5))).joined, 103);
  } finally {
    await server.close();
    data.remove();
  }
});

test('First 100: join numbers survive a data file that already has some', () => {
  // Accounts with numbers keep them; ones without (or with a repeated number) go after the highest.
  const p = (n, joined) => [player(n).uuid, { name: player(n).name, friends: [], incoming: [], outgoing: [], cosmetics: {}, lastSeen: 0, ...(joined ? { joined } : {}) }];
  const data = tempData({ users: Object.fromEntries([p(1, 3), p(2), p(3, 1), p(4, 3), p(5, 120)]), joinCount: 150 });
  try {
    const store = new Store(data.file);
    assert.deepEqual([1, 2, 3, 4, 5].map((n) => store.get(player(n).uuid).joined), [3, 151, 1, 152, 120]);
    assert.equal(store.touch(player(6).uuid, 'P6').joined, 153);
    assert.equal(store.touch(player(6).uuid, 'P6').joined, 153);
    store.flush();
    assert.equal(data.read().joinCount, 153);
    assert.ok(stardust.hasEarned(store.get(player(1).uuid), 'FIRST_100'));
    assert.ok(!stardust.hasEarned(store.get(player(2).uuid), 'FIRST_100'));
    assert.ok(!stardust.hasEarned(store.get(player(5).uuid), 'FIRST_100'));
  } finally {
    data.remove();
  }
});

test('Stellar Tester: given on sign-in while the switch is on, kept after it is turned off', async () => {
  const data = tempData();
  // Testing period (the default): everyone who signs in gets it.
  let server = createServer({ dev: true, dataFile: data.file });
  let port = await server.listen(0, '127.0.0.1');
  try {
    const a = await connect(port, A);
    const wa = await a.wait((m) => m.t === 'wallet', 'wallet');
    assert.ok(wa.owned.includes('STELLAR_TESTER'));
    assert.deepEqual(wa.earned.STELLAR_TESTER, {});
    a.send({ t: 'cosmetics_set', equipped: { cape: 'STELLAR_TESTER' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { cape: 'STELLAR_TESTER' });
    a.ws.close();
    // Signing in again doesn't stack it.
    await walletOf(port, A);
    assert.deepEqual(server.store.get(A.uuid).awards, ['STELLAR_TESTER']);
    await server.close();

    // Public launch: the switch is off. Testers keep theirs; new accounts don't get one and can't wear or buy it.
    server = createServer({ dev: true, dataFile: data.file, testerCape: false });
    port = await server.listen(0, '127.0.0.1');
    const tester = await walletOf(port, A);
    assert.ok(tester.owned.includes('STELLAR_TESTER'));
    const b = await connect(port, B);
    const wb = await b.wait((m) => m.t === 'wallet', 'wallet');
    assert.ok(!wb.owned.includes('STELLAR_TESTER'));
    assert.equal(wb.earned.STELLAR_TESTER, undefined);
    b.send({ t: 'cosmetics_set', equipped: { cape: 'STELLAR_TESTER' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(B.uuid).cosmetics, {});
    b.send({ t: 'shop_buy', id: 'STELLAR_TESTER' });
    assert.match((await b.wait((m) => m.t === 'error')).message, /can't be bought/);
    assert.equal(server.store.get(B.uuid).awards, undefined);
    b.ws.close();
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { cape: 'STELLAR_TESTER' });
  } finally {
    await server.close();
    data.remove();
  }
});

test('earned capes are never for sale, free, or a founder perk', async () => {
  const earned = Object.keys(stardust.EARNED);
  assert.deepEqual(earned.sort(), ['DISCORD_LINKED', 'FIRST_100', 'STELLAR_TESTER', 'SUPPORTER']);
  for (const id of earned) assert.ok(!(id in stardust.PRICES), `${id} has a price`);

  // A founder owns every shop item, but not an earned cape they didn't earn.
  const late = { name: 'Late', joined: 500, wallet: { stardust: 1e6, owned: [], lifetime: 1e6 } };
  for (const id of earned) {
    assert.equal(stardust.owns(late, id, true), false);
    assert.match(stardust.buy(late, id, true).error, /can't be bought/);
    assert.match(stardust.buy(late, id, false).error, /can't be bought/);
  }
  assert.equal(late.wallet.stardust, 1e6);
  assert.deepEqual(late.wallet.owned, []);
  // A client can't talk its way in through the wallet's owned list either.
  late.wallet.owned.push('FIRST_100', 'STELLAR_TESTER');
  assert.equal(stardust.owns(late, 'FIRST_100', false), false);
  assert.equal(stardust.owns(late, 'STELLAR_TESTER', false), false);
  assert.ok(!stardust.view(late, false).owned.some((id) => earned.includes(id)));
  // Only real awards count, and only for earned ids.
  assert.equal(stardust.award(late, 'KOI'), false);
  assert.equal(stardust.award(late, 'STELLAR_TESTER'), true);
  assert.equal(stardust.award(late, 'STELLAR_TESTER'), false);
  assert.equal(stardust.owns(late, 'STELLAR_TESTER', false), true);

  // Through the server: the wallet's prices never list them, with or without the cape.
  const server = createServer({ dev: true, dataFile: null, founders: [A.uuid], testerCape: false });
  const port = await server.listen(0, '127.0.0.1');
  try {
    const w = await walletOf(port, A);
    for (const id of earned) assert.ok(!(id in w.prices));
    // The founder is account #1 here, so First 100 is theirs by join order; Tester isn't (the switch is off).
    assert.ok(w.owned.includes('FIRST_100') && w.owned.includes('KOI'));
    assert.ok(!w.owned.includes('STELLAR_TESTER'));
  } finally {
    await server.close();
  }
});

test('a client claiming developer mode gets nothing extra: others see only what the server allows', async () => {
  const server = createServer({ dev: true, dataFile: null });
  const port = await server.listen(0, '127.0.0.1');
  try {
    // The launcher's developer mode unlocks everything inside that one game only. Whatever a client
    // claims (extra fields on hello, a "dev" flag, an owned list), the server goes by its own records.
    const ws = new WebSocket(`ws://127.0.0.1:${port}`);
    const inbox = [];
    ws.on('message', (raw) => inbox.push(JSON.parse(raw.toString())));
    await new Promise((r) => ws.on('open', r));
    const until = async (fn) => {
      for (let i = 0; i < 100; i++) {
        const m = inbox.find(fn);
        if (m) return m;
        await new Promise((r) => setTimeout(r, 20));
      }
      throw new Error('timed out');
    };
    const send = (m) => ws.send(JSON.stringify(m));
    send({ t: 'hello', name: A.name, uuid: A.uuid, client: 'mod', dev: true, developer: true, owned: ['KOI', 'GALAXY_SHIELD'] });
    await until((m) => m.t === 'challenge');
    send({ t: 'auth', dev: true });
    await until((m) => m.t === 'welcome');
    const wallet = await until((m) => m.t === 'wallet');
    assert.ok(!wallet.owned.includes('KOI') && !wallet.owned.includes('GALAXY_SHIELD'));
    send({ t: 'cosmetics_set', dev: true, equipped: { cape: 'KOI', pet: 'SNOWMAN', head: 'FOUNDERS_CROWN', shield: 'GALAXY_SHIELD' }, owned: ['KOI'] });
    await new Promise((r) => setTimeout(r, 40));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, {});
    // Another player asking sees nothing of it.
    const b = await connect(port, B);
    b.send({ t: 'cosmetics_get', uuids: [A.uuid] });
    const cos = await b.wait((m) => m.t === 'cosmetics');
    assert.deepEqual(cos.players[A.uuid] || {}, {});
    // A free cape still shows as normal.
    send({ t: 'cosmetics_set', dev: true, equipped: { cape: 'SOLITUDE', pet: 'SNOWMAN' } });
    await new Promise((r) => setTimeout(r, 40));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { cape: 'SOLITUDE' });
    ws.close();
    b.ws.close();
  } finally {
    await server.close();
  }
});
