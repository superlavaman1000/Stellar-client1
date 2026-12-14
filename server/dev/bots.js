'use strict';
// A dev Stellar Social server with a few bot players, for the game test and for trying Social locally:
//   node server/dev/bots.js [port]
// Orion accepts friend requests, says hi, invites you to a party and answers party chat.
// Nova sends you a friend request. Comet is an offline friend.
const WebSocket = require('ws');
const { createServer } = require('../src/server');

const port = Number(process.argv[2] || 8790);
const BOTS = {
  orion: { name: 'Orion', uuid: 'aaaaaaaa-0000-4000-8000-000000000001' },
  nova: { name: 'Nova_PvP', uuid: 'aaaaaaaa-0000-4000-8000-000000000002' },
  comet: { name: 'Comet', uuid: 'aaaaaaaa-0000-4000-8000-000000000003' },
};

function bot(who, onMessage) {
  const ws = new WebSocket(`ws://127.0.0.1:${port}`);
  const send = (m) => ws.send(JSON.stringify(m));
  ws.on('open', () => send({ t: 'hello', name: who.name, uuid: who.uuid, client: 'mod' }));
  ws.on('message', (raw) => {
    const msg = JSON.parse(raw.toString());
    if (msg.t === 'challenge') return send({ t: 'auth' });
    onMessage(msg, send);
  });
  return { send };
}

async function main() {
  const server = createServer({ dev: true, dataFile: null });
  await server.listen(port, '127.0.0.1');

  // Comet: a friend who is offline. Create the account, then let the store link friends below.
  server.store.touch(BOTS.comet.uuid, BOTS.comet.name);

  const greeted = new Set();
  const orion = bot(BOTS.orion, (msg, send) => {
    if (msg.t === 'welcome') {
      send({ t: 'presence', server: 'play.stellarpvp.net' });
      send({ t: 'cosmetics_set', equipped: { cape: 'SUPERNOVA_CAPE', head: 'SOLAR_CROWN' } });
      // A few Workshop items to browse.
      const cross = (style, size, gap, color) => ({ modules: { crosshair: { settings: { style, size, gap, color } } } });
      send({ t: 'workshop_publish', kind: 'crosshair', name: 'Orion Dot', description: 'A tiny cyan dot for clean aim.', data: cross('Dot', 4, 0, '#FF22D3EE') });
      send({ t: 'workshop_publish', kind: 'crosshair', name: 'Bedwars Cross', description: 'Thin cross with a wide gap.', data: cross('Cross', 9, 4, '#FFFFFFFF') });
      send({ t: 'workshop_publish', kind: 'theme', name: 'Solar Flare', description: 'Warm gold and orange menus.', data: { modules: { stellar_settings: { settings: { theme: 'Solar' } } } } });
      send({ t: 'workshop_publish', kind: 'hud', name: 'Orion PvP HUD', description: 'FPS, CPS, armor and reach in the corners.', data: { modules: { fps: { enabled: true, x: 4, y: 4 } } } });
    }
    if (msg.t === 'state') {
      for (const p of msg.incoming) send({ t: 'friend_accept', uuid: p.uuid });
      for (const f of msg.friends) {
        if (!f.online || greeted.has(f.uuid) || f.uuid.startsWith('aaaaaaaa')) continue;
        greeted.add(f.uuid);
        setTimeout(() => {
          send({ t: 'dm', to: f.uuid, text: 'gg wp last round! want to queue ranked bedwars?' });
          send({ t: 'party_invite', uuid: f.uuid });
        }, 300);
      }
    }
    if (msg.t === 'dm' && msg.from.uuid !== BOTS.orion.uuid) {
      setTimeout(() => send({ t: 'dm', to: msg.from.uuid, text: 'sounds good, sending a party invite' }), 400);
    }
    if (msg.t === 'party_chat' && msg.from.uuid !== BOTS.orion.uuid) {
      setTimeout(() => send({ t: 'party_chat', text: 'on my way, warp us when you are in' }), 400);
    }
  });

  // Nova keeps trying to add each new player until they exist.
  const asked = new Set();
  bot(BOTS.nova, (msg, send) => {
    if (msg.t === 'welcome') {
      send({ t: 'workshop_publish', kind: 'crosshair', name: 'Circle Pro', description: 'Circle with a center dot.', data: { modules: { crosshair: { settings: { style: 'Circle', size: 7, center_dot: true } } } } });
      setInterval(() => {
        for (const [uuid, u] of Object.entries(server.store.users)) {
          if (uuid.startsWith('aaaaaaaa') || asked.has(uuid)) continue;
          asked.add(uuid);
          send({ t: 'friend_add', name: u.name });
          // Make Comet an (offline) friend of every real player, for the friends list.
          const me = server.store.get(uuid);
          const comet = server.store.get(BOTS.comet.uuid);
          if (!me.friends.includes(BOTS.comet.uuid)) me.friends.push(BOTS.comet.uuid);
          if (!comet.friends.includes(uuid)) comet.friends.push(uuid);
        }
      }, 500);
    }
  });
  void orion;
  console.log(`READY ${port}`);
}

main();
