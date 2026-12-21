// Discord Rich Presence: "In the Stellar Launcher" while it's open, "In game · 26.3" while a game runs.
// Talks to the Discord app directly over its local IPC pipe (no extra packages). Silent when Discord isn't
// running: it tries again every so often and never logs or throws.
const net = require('net');
const path = require('path');
const settings = require('./settings');

/**
 * The "Application ID" of a Discord application named "Stellar Client" (discord.com/developers/applications).
 * Discord shows the application's name as the game name ("Playing Stellar Client"). Public, not a secret.
 * Empty: Rich Presence is off (and Settings hides its switch). STELLAR_DISCORD_CLIENT_ID overrides it for
 * testing in developer mode.
 */
const DISCORD_CLIENT_ID = '1582024096537903156';

const SITE = require('../../package.json').homepage;
const GET_STELLAR = { label: 'Get Stellar', url: `${SITE}/releases/latest` };
/** Big picture: an uploaded art asset key of the Discord application, or an image URL. */
const LARGE_IMAGE = 'https://raw.githubusercontent.com/superlavaman1000/Stellar-client1/main/launcher/assets/icon.png';

const OP = { HANDSHAKE: 0, FRAME: 1, CLOSE: 2, PING: 3, PONG: 4 };
const RETRY_MS = 20000;
/** Discord turned the client id down (deleted app, typo): don't knock again for a long while. */
const REFUSED_RETRY_MS = 10 * 60 * 1000;

const launcherStart = Date.now();
let socket = null;
let ready = false;
let connecting = false;
let retryTimer = null;
let buffer = Buffer.alloc(0);
let nonce = 0;
/** instance id -> { mcVersion, startedAt, joined } for running games; the newest one is shown. */
const games = new Map();
/** The server the local player shares with their party (from Stellar Social), if any. */
let partyServer = null;

function clientId() {
  return String(require('./devmode').devEnv('STELLAR_DISCORD_CLIENT_ID') || DISCORD_CLIENT_ID).trim();
}

function enabled() {
  return Boolean(clientId()) && settings.get().discordRpc !== false;
}

/** Where Discord listens: a named pipe on Windows, a socket in the runtime/temp folder elsewhere. */
function pipePath(i) {
  if (process.platform === 'win32') return `\\\\?\\pipe\\discord-ipc-${i}`;
  const { XDG_RUNTIME_DIR, TMPDIR, TMP, TEMP } = process.env;
  return path.join(XDG_RUNTIME_DIR || TMPDIR || TMP || TEMP || '/tmp', `discord-ipc-${i}`);
}

/** Also the Flatpak and Snap builds of Discord, which keep the socket in a subfolder. */
function candidates() {
  const out = [];
  for (let i = 0; i < 10; i++) {
    out.push(pipePath(i));
    if (process.platform === 'linux') {
      const dir = path.dirname(pipePath(i));
      out.push(path.join(dir, 'app', 'com.discordapp.Discord', `discord-ipc-${i}`));
      out.push(path.join(dir, 'snap.discord', `discord-ipc-${i}`));
    }
  }
  return out;
}

function frame(op, data) {
  const json = Buffer.from(JSON.stringify(data), 'utf8');
  const header = Buffer.alloc(8);
  header.writeInt32LE(op, 0);
  header.writeInt32LE(json.length, 4);
  return Buffer.concat([header, json]);
}

function write(op, data) {
  if (!socket || socket.destroyed) return;
  try {
    socket.write(frame(op, data));
  } catch {
    // the pipe closed under us; 'close' handles it
  }
}

function scheduleRetry(ms = RETRY_MS) {
  clearTimeout(retryTimer);
  retryTimer = null;
  if (!enabled()) return;
  retryTimer = setTimeout(connect, ms);
  retryTimer.unref?.();
}

function drop(retryMs) {
  const s = socket;
  socket = null;
  ready = false;
  connecting = false;
  buffer = Buffer.alloc(0);
  if (s) {
    s.removeAllListeners();
    s.on('error', () => {});
    s.destroy();
  }
  scheduleRetry(retryMs);
}

/** Opens the first Discord pipe that answers. */
function connect() {
  clearTimeout(retryTimer);
  retryTimer = null;
  if (!enabled() || socket || connecting) return;
  connecting = true;
  const list = candidates();
  const attempt = (i) => {
    if (i >= list.length || !enabled()) {
      connecting = false;
      scheduleRetry();
      return;
    }
    const s = net.createConnection(list[i]);
    s.once('error', () => {
      s.destroy();
      attempt(i + 1);
    });
    s.once('connect', () => {
      s.removeAllListeners('error');
      connecting = false;
      socket = s;
      buffer = Buffer.alloc(0);
      s.on('data', onData);
      s.on('error', () => drop());
      s.on('close', () => {
        if (socket === s) drop();
      });
      write(OP.HANDSHAKE, { v: 1, client_id: clientId() });
    });
  };
  attempt(0);
}

function onData(chunk) {
  buffer = Buffer.concat([buffer, chunk]);
  while (buffer.length >= 8) {
    const op = buffer.readInt32LE(0);
    const len = buffer.readInt32LE(4);
    if (len < 0 || len > 1 << 20) return drop();
    if (buffer.length < 8 + len) return;
    let data = null;
    try {
      data = JSON.parse(buffer.subarray(8, 8 + len).toString('utf8'));
    } catch {
      // ignore a garbled message
    }
    buffer = buffer.subarray(8 + len);
    handle(op, data);
  }
}

function handle(op, data) {
  if (op === OP.PING) return write(OP.PONG, data);
  if (op === OP.CLOSE) {
    // 4000 and up: Discord refused the handshake (usually an unknown client id).
    return drop(data && Number(data.code) >= 4000 ? REFUSED_RETRY_MS : RETRY_MS);
  }
  if (op !== OP.FRAME || !data) return;
  if (data.cmd === 'DISPATCH' && data.evt === 'READY') {
    ready = true;
    update();
  }
}

/** The newest running game, if any. */
function currentGame() {
  let latest = null;
  for (const g of games.values()) if (!latest || g.startedAt > latest.startedAt) latest = g;
  return latest;
}

function activity() {
  const game = currentGame();
  const base = {
    assets: { large_image: LARGE_IMAGE, large_text: 'Stellar Client' },
    buttons: [GET_STELLAR],
    instance: false,
  };
  if (!game) return { ...base, details: 'In the Stellar Launcher', timestamps: { start: launcherStart } };
  const server = partyServer || game.joined;
  const where = !server ? 'Stellar Client' : /^singleplayer$/i.test(server) ? 'Singleplayer' : `On ${server}`;
  return { ...base, details: `In game · ${game.mcVersion}`.slice(0, 128), state: where.slice(0, 128), timestamps: { start: game.startedAt } };
}

/** Sends the current activity (or connects first). */
function update() {
  if (!enabled()) {
    if (socket) drop();
    return;
  }
  if (!socket) return connect();
  if (!ready) return;
  write(OP.FRAME, { cmd: 'SET_ACTIVITY', args: { pid: process.pid, activity: activity() }, nonce: String(++nonce) });
}

/** The server a host:port log line says the game is connecting to. */
const CONNECTING = /\bConnecting to ([A-Za-z0-9.-]+), (\d{1,5})\b/;

module.exports = {
  /** Whether Rich Presence is on (a client id is set and the Settings switch is on). */
  enabled,
  /** Starts showing the launcher on Discord (when enabled and a client id is set). */
  start() {
    update();
  },
  /** After settings change: turns presence on or off. */
  refresh() {
    update();
  },
  /** A game started. joined: the server the launcher sent it to, if any. */
  gameStarted(id, { mcVersion, joined }) {
    games.set(id, { mcVersion: mcVersion || '', startedAt: Date.now(), joined: joined || null });
    update();
  },
  gameStopped(id) {
    if (games.delete(id)) update();
  },
  /** Game output: forgets the launcher's join server once the player connects somewhere else. */
  gameLog(id, line) {
    const game = games.get(id);
    if (!game || !game.joined || !line.includes('Connecting to')) return;
    const m = CONNECTING.exec(line);
    if (!m) return;
    const host = game.joined.split(':')[0].toLowerCase();
    if (m[1].toLowerCase() !== host) {
      game.joined = null;
      update();
    }
  },
  /** Stellar Social changed: what server we share with our party (the mod's presence, privacy settings applied). */
  socialChanged(snap) {
    const me = snap && snap.self && snap.party ? snap.party.members.find((m) => m.uuid === snap.self.uuid) : null;
    const next = me && typeof me.server === 'string' && me.server.trim() ? me.server.trim().slice(0, 80) : null;
    if (next === partyServer) return;
    partyServer = next;
    if (games.size) update();
  },
  /** Clears the activity on quit. */
  stop() {
    clearTimeout(retryTimer);
    retryTimer = null;
    if (socket && ready) write(OP.FRAME, { cmd: 'SET_ACTIVITY', args: { pid: process.pid }, nonce: String(++nonce) });
    const s = socket;
    socket = null;
    ready = false;
    if (s) {
      s.removeAllListeners();
      s.on('error', () => {});
      s.end();
    }
  },
  DISCORD_CLIENT_ID,
  /** Is a Discord application configured? Without one there is nothing to show, so Settings hides the switch. */
  available: () => Boolean(clientId()),
};
