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
    assert.deepEqual(cos.players, { [A.uuid]: { cape: 'SOLITUDE' } });

    // The leader leaving hands the party to Bob; Alice going offline tells Bob.
    a.ws.close();
    await b.wait((m) => m.t === 'notify' && m.kind === 'friend_offline');
    const sb = await b.state((s) => s.party && s.party.members.length === 1 && !s.friends[0].online);
    assert.equal(sb.party.leader, B.uuid);
    assert.equal(sb.friends[0].online, false);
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
    a.send({ t: 'cosmetics_set', equipped: { shield: 'DOOR_SHIELD', trim: 'TRIM_EDGELINE', trim_color: 'RUBY' } });
    await new Promise((r) => setTimeout(r, 30));
    assert.deepEqual(server.store.get(A.uuid).cosmetics, { shield: 'DOOR_SHIELD', trim: 'TRIM_EDGELINE', trim_color: 'RUBY' });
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
