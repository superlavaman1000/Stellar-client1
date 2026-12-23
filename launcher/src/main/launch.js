// Installs and starts an instance, and tracks running games.
const { spawn } = require('child_process');
const crypto = require('crypto');
const path = require('path');
const instances = require('./instances');
const settings = require('./settings');
const paths = require('./paths');
const { resolveVersion, latestFabricLoader } = require('./versions');
const profileSettings = require('./profile-settings');
const { installVersion } = require('./install');
const { withVerification } = require('./download');
const { rulesAllow } = require('./rules');
const { javaFlags, splitArgs } = require('./jvm-args');
const logConfig = require('./log-config');
const gpuPreference = require('./gpu-preference');
const { takesGraphicsBackend } = require('./graphics-backend');
const runningGames = require('./running-games');
const safeJson = require('./safe-json');
const stellar = require('./stellar');
const stellarAddon = require('./stellar-addon');
const viafabricplus = require('./viafabricplus');
const auth = require('./auth');
const social = require('./social');
const diagnostics = require('./diagnostics');
const modcheck = require('./modcheck');
const { friendly } = require('./friendly');

const OFFLINE_NOTICE = "You're offline: singleplayer works, servers need you back online.";

const LAUNCHER_VERSION = require('../../package.json').version;
const devmode = require('./devmode');
const running = new Map(); // instance id -> child process (anything with kill())
const busy = new Set(); // instance ids being installed

/** Same UUID Minecraft itself gives an offline player of this name. */
function offlineUuid(name) {
  const hash = crypto.createHash('md5').update(`OfflinePlayer:${name}`).digest();
  hash[6] = (hash[6] & 0x0f) | 0x30;
  hash[8] = (hash[8] & 0x3f) | 0x80;
  return hash.toString('hex');
}

function expandArgs(list, vars) {
  const sub = (s) => s.replace(/\$\{([^}]+)\}/g, (match, key) => (key in vars ? vars[key] : match));
  const out = [];
  for (const item of list) {
    if (typeof item === 'string') {
      out.push(sub(item));
    } else if (rulesAllow(item.rules, {})) {
      const values = Array.isArray(item.value) ? item.value : [item.value];
      out.push(...values.map(sub));
    }
  }
  return out;
}

/**
 * Mojang's own Java flags for this version, the "default-user-jvm" list in its version file, or null before 26.1.
 * A Fabric profile's merged version leaves it out, so it's read from the vanilla file saved next to it.
 */
function mojangBlock(version, mcVersion) {
  const own = version.arguments?.['default-user-jvm'];
  if (own) return own;
  try {
    return safeJson.read(paths.versionFile(mcVersion, 'json')).arguments?.['default-user-jvm'] || null;
  } catch {
    return null;
  }
}

/** Game arguments that connect to a server on start: Quick Play on 1.20+, --server/--port before that. */
function joinArgs(version, address) {
  if (JSON.stringify(version.arguments?.game || '').includes('quickPlayMultiplayer')) return ['--quickPlayMultiplayer', address];
  const [host, port] = address.split(':');
  return ['--server', host, '--port', port || '25565'];
}

/**
 * The whole command line after java. extra: jvmArgs (the player's own arguments), javaMajor (the Java it runs on),
 * mojangBlock (for the "mojang" preset) and logArgs (log-config.js).
 */
function buildArgs(version, install, account, gameDir, memoryMb, gcPreset = 'optimized', extra = {}) {
  const vars = {
    auth_player_name: account.name,
    auth_uuid: account.uuid,
    auth_access_token: account.accessToken,
    auth_session: account.accessToken,
    auth_xuid: account.xuid || '',
    clientid: '',
    user_type: account.type,
    user_properties: '{}',
    version_name: version.id,
    version_type: version.type || 'release',
    game_directory: gameDir,
    assets_root: install.assetsRoot,
    game_assets: install.gameAssets,
    assets_index_name: install.assetIndexId,
    natives_directory: install.nativesDir,
    library_directory: paths.libraries(),
    classpath: install.classpath.join(path.delimiter),
    classpath_separator: path.delimiter,
    launcher_name: 'stellar-launcher',
    launcher_version: LAUNCHER_VERSION,
  };

  const jvm = version.arguments?.jvm
    ? expandArgs(version.arguments.jvm, vars)
    : expandArgs(['-Djava.library.path=${natives_directory}', '-cp', '${classpath}'], vars);
  const game = version.arguments?.game
    ? expandArgs(version.arguments.game, vars)
    : expandArgs(String(version.minecraftArguments || '').split(' ').filter(Boolean), vars);

  const flags = javaFlags({
    memoryMb,
    preset: gcPreset,
    javaMajor: extra.javaMajor || version.javaVersion?.majorVersion || 8,
    own: splitArgs(extra.jvmArgs),
    mojangBlock: extra.mojangBlock,
  });
  // The player's own arguments come last: for a repeated flag Java takes the last one.
  return [...flags.launcher, ...jvm, ...(extra.logArgs || []), ...flags.own, version.mainClass, ...game];
}

/**
 * Installs (if needed) and starts an instance.
 * events: onProgress({ stage, done, total }), onLog(line), onState(state, message)
 */
async function launchInstance(id, events, options = {}) {
  await adopting; // a launcher opened again while a game runs finds that out first
  if (running.has(id) || busy.has(id)) throw new Error('This instance is already running');
  if (stellar.isSwitching(id)) throw new Error('Stellar Client is switching Minecraft version. Try again when it is done.');
  busy.add(id);
  try {
    events.onState('installing');
    let instance = instances.get(id);
    const gameDir = instances.dir(id);
    // The launcher's Settings, with this profile's own settings on top (the Settings button on a profile).
    const config = profileSettings.effective(settings.get(), instance);

    // A signed-in Microsoft account is required. Only developer mode or the developer switch (see
    // devmode.js) may play offline without one, under the username from Settings.
    let account;
    let notice = null; // Stellar couldn't be added to this instance (the game starts without it)
    let offlineNotice = null;
    if (auth.isConfigured() && auth.hasAccount()) {
      events.onProgress({ stage: 'Checking your account', done: 0, total: 1 });
      const a = await auth.getLaunchAccount();
      account = { name: a.name, uuid: a.id, accessToken: a.mcToken, xuid: a.xuid, type: 'msa' };
      // Microsoft couldn't be reached and the saved token has run out: play with the saved profile.
      if (a.offline) {
        offlineNotice = OFFLINE_NOTICE;
        events.onLog(`[Stellar] ${OFFLINE_NOTICE}`);
      }
    } else if (auth.offlinePlay() || !auth.isConfigured()) {
      account = { name: config.username, uuid: offlineUuid(config.username), accessToken: '0', type: 'msa' };
    } else {
      throw new Error('Sign in with your Microsoft account to play');
    }

    if (instance.loader === 'fabric' && !instance.loaderVersion) {
      events.onProgress({ stage: 'Finding Fabric loader', done: 0, total: 1 });
      instance = instances.update(id, { loaderVersion: await latestFabricLoader(instance.mcVersion) });
    }

    // Does this game start with the Stellar mod? The Stellar Client profile always does; your own
    // instances do with "Add Stellar" on, when the mod fits their Minecraft version (stellar-addon.js).
    // Stellar goes into every instance whose Minecraft version it supports, not only ones switched on by hand.
    if (!instance.stellar && !options.repair) instance = stellarAddon.ensureOn(id) || instance;
    let withStellar = Boolean(instance.stellar);
    if (instance.stellar) {
      for (const note of await stellar.prepare(id, events.onProgress)) events.onLog(`[Stellar] ${note}`);
      // prepare may have moved the profile to the Minecraft version the new mod is built for
      instance = instances.get(id);
    } else if (instance.addStellar && !options.repair) {
      const added = await stellarAddon.prepare(id, events.onProgress);
      for (const note of added.notes) events.onLog(`[Stellar] ${note}`);
      if (added.notice) {
        events.onLog(`[Stellar] ${added.notice}`);
        notice = added.notice;
      }
      withStellar = added.active;
      // prepare may have updated the Fabric Loader
      instance = instances.get(id);
    }
    // ViaFabricPlus next to Stellar, so Stellar can join servers on older Minecraft versions (viafabricplus.js).
    if (withStellar && !options.repair) {
      for (const note of await viafabricplus.ensure(id, events.onProgress)) events.onLog(`[Stellar] ${note}`);
    }

    events.onProgress({ stage: 'Reading version info', done: 0, total: 1 });
    const version = await resolveVersion(instance);
    // The Java the game will run on (unknown with a custom Java path from Settings).
    const javaMajor = config.javaPath ? null : version.javaVersion?.majorVersion || null;

    // Mods that won't load together (modcheck.js): stop before downloading anything else and hand the
    // problems and their fixes to the window. "Launch anyway" skips this; a failing check never blocks.
    if (instance.loader === 'fabric' && !options.repair) {
      if (options.skipModCheck) {
        modcheck.accept(id);
      } else {
        events.onProgress({ stage: 'Checking your mods', done: 0, total: 1 });
        let check = null;
        try {
          check = await modcheck.precheck(id, { javaMajor, onProgress: (stage) => events.onProgress({ stage, done: 0, total: 1 }) });
        } catch (err) {
          events.onLog(`[Stellar] The mod check didn't finish, launching anyway: ${err?.message || err}`);
        }
        if (check) {
          for (const item of check.items) events.onLog(`[Stellar] Mod check: ${item.text}${item.fix ? ` Fix: ${item.fix.label}.` : ''}`);
          events.onState('blocked');
          return { blocked: true, modcheck: check };
        }
      }
    }

    // Java, the libraries and the assets download together (install.js).
    const java = config.javaPath ? null : version.javaVersion?.component || 'jre-legacy';
    const installing = () => installVersion(version, gameDir, (stage, done, total) => events.onProgress({ stage, done, total }), { java });
    const install = options.repair ? await withVerification(installing) : await installing();
    const javaPath = config.javaPath || install.javaPath;
    if (options.repair) {
      events.onLog(`[Stellar] Checked every game file of ${instance.name}; damaged or missing ones were downloaded again.`);
      events.onState('repaired');
      return;
    }

    const args = buildArgs(version, install, account, gameDir, config.memoryMb, config.gcPreset, {
      jvmArgs: config.jvmArgs,
      // Your own Java can be a different version than the one Minecraft asks for, and the flags depend on it.
      javaMajor: config.javaPath ? await profileSettings.javaMajor(config.javaPath) : null,
      mojangBlock: config.gcPreset === 'mojang' ? mojangBlock(version, instance.mcVersion) : null,
      logArgs: await logConfig.logArgs(version),
    });
    // Discord shows Stellar Client from the launcher's Rich Presence; Fabric's hint would make it say Minecraft instead.
    if (withStellar && require('./discord').enabled()) require('./discord-hint').dropDiscordGameHint(args);
    // Tell Stellar Client where Stellar Social runs.
    if (withStellar && social.enabled() && social.url()) args.unshift(`-Dstellar.social.url=${social.url()}`);
    // Social switched off in the launcher: the game mustn't connect on its own either.
    if (withStellar && !social.enabled()) args.unshift('-Dstellar.social.disabled=true');
    // The Practice button: the mod opens the practice world on the title screen.
    if (withStellar && options.practice) args.unshift('-Dstellar.practice=true');
    // Developer mode: every cosmetic is wearable in this game, locally only (see devmode.gameArgs).
    args.unshift(...devmode.gameArgs(withStellar));
    // Join a server straight away (not with the Practice button): a friend's server from the Join button,
    // else the one from Settings.
    const joinServer = options.practice ? '' : options.join || config.joinServer;
    if (joinServer) args.push(...joinArgs(version, joinServer));
    // The profile's window: its size, and fullscreen.
    args.push(...profileSettings.windowArgs(config.window));
    // OpenGL instead of Vulkan (crash help's "Start with OpenGL"), on versions that know the choice.
    if (config.graphicsBackend && takesGraphicsBackend(instance.mcVersion)) args.push('--graphicsBackend', config.graphicsBackend);

    // Launch hooks: the pre-launch command runs first, and the game only starts if it succeeds.
    const hookEnv = profileSettings.hookEnv(instance, gameDir, javaPath);
    if (config.hooks?.pre) {
      events.onProgress({ stage: 'Running the pre-launch command', done: 0, total: 1 });
      events.onLog(`[Stellar] Pre-launch command: ${config.hooks.pre}`);
      const code = await profileSettings.runHook(config.hooks.pre, { cwd: gameDir, env: hookEnv, log: events.onLog });
      if (code !== 0) throw new Error(`The pre-launch command failed (exit code ${code}), so the game didn't start. Change it in this profile's Settings > Launch hooks.`);
    }

    // Settings > Graphics card: which card Windows runs this Java on.
    try {
      await gpuPreference.apply(javaPath, config.graphicsCard);
    } catch (err) {
      events.onLog(`[Stellar] Windows didn't take the graphics card choice: ${err?.message || err}`);
    }

    events.onProgress({ stage: 'Starting Minecraft', done: 1, total: 1 });
    events.onLog(`[Stellar] Launching ${instance.name} (${version.id}) with ${javaPath}`);
    const startedAt = Date.now();
    const recent = []; // last lines of output, for Stellar Diagnostics
    // The wrapper command (if set) starts Java itself; environment variables from the profile's settings.
    const start = profileSettings.command(config.hooks, javaPath, args);
    if (start.file !== javaPath) events.onLog(`[Stellar] Starting the game through: ${start.file}`);
    const take = (line) => {
      events.onLog(line);
      recent.push(line);
      if (recent.length > 800) recent.shift();
    };
    const pipe = (stream) => {
      let buffer = '';
      // Mojang's safe logging configuration for old versions prints XML: shown as normal lines (log-config.js).
      const plain = logConfig.plainLog(take);
      stream.setEncoding('utf8');
      stream.on('data', (chunk) => {
        buffer += chunk;
        const lines = buffer.split(/\r?\n/);
        buffer = lines.pop();
        for (const line of lines) plain(line);
      });
      stream.on('end', () => {
        if (buffer) plain(buffer);
        plain.end();
      });
    };
    // detached: Windows ends a normal child together with the launcher. This one keeps running when the launcher
    // closes, updates or crashes (its output then goes nowhere, which Java doesn't mind).
    const child = spawn(start.file, start.args, { cwd: gameDir, detached: true, windowsHide: true, env: { ...process.env, ...config.env, ...(config.hooks ? hookEnv : {}) } });
    // First of all its output and its end: a game nobody reads from stops at the next line it logs, and one whose end
    // nobody notices can't be started again. Nothing that can fail may come before this.
    running.set(id, child);
    child.on('error', (err) => {
      if (child.pid) return events.onLog(`[Stellar] ${err.message}`); // it did start: Stop didn't work, and it runs on
      running.delete(id);
      runningGames.forget(id);
      events.onState('error', `Could not start Java: ${err.message}`);
    });
    child.on('exit', async (code) => {
      running.delete(id);
      runningGames.forget(id);
      try {
        instances.addPlayTime(id, Date.now() - startedAt);
      } catch {
        // the instance was deleted meanwhile
      }
      events.onLog(`[Stellar] Minecraft exited with code ${code}`);
      // The post-exit command runs after the game closes, however it closed.
      if (config.hooks?.post) {
        events.onLog(`[Stellar] Post-exit command: ${config.hooks.post}`);
        profileSettings.runHook(config.hooks.post, { cwd: gameDir, env: hookEnv, log: events.onLog }).then((c) => c !== 0 && events.onLog(`[Stellar] The post-exit command ended with exit code ${c}`));
      }
      if (code === 0 || code === null) events.onState('stopped');
      else {
        let diagnosis = null;
        try {
          diagnosis = diagnostics.analyze(id, recent, startedAt);
        } catch (err) {
          events.onLog(`[Stellar] Diagnostics failed: ${err.message}`);
        }
        // Fabric refused the mods: the mod check finds which ones and the fixes.
        if (diagnosis?.resolver) {
          try {
            const check = await modcheck.run(id, { javaMajor });
            if (!check.ok) diagnosis = { ...diagnosis, modcheck: check };
          } catch (err) {
            events.onLog(`[Stellar] The mod check didn't finish: ${err?.message || err}`);
          }
        }
        const message = diagnosis ? `${diagnosis.title}. ${diagnosis.explanation}` : `Minecraft closed unexpectedly (exit code ${code}). Check the log.`;
        events.onState('error', message, diagnosis);
      }
    });
    for (const stream of [child.stdout, child.stderr]) if (stream) pipe(stream);

    if (child.pid) runningGames.remember(id, { pid: child.pid, exe: path.basename(start.file), startedAt });
    try {
      instances.update(id, { lastPlayed: Date.now() });
    } catch (err) {
      events.onLog(`[Stellar] Couldn't save when this profile was last played: ${err?.message || err}`);
    }
    events.onState('running', notice && offlineNotice ? `${offlineNotice} ${notice}` : notice || offlineNotice, null, { mcVersion: instance.mcVersion, joined: joinServer || null });
  } catch (err) {
    // Players see plain words; the technical detail goes to the game log.
    const shown = friendly(err, 'launch');
    if (shown !== err) events.onLog(`[Stellar] ${err?.message || err}${err?.cause?.code ? ` (${err.cause.code})` : ''}`);
    events.onState('error', shown.message);
    throw shown;
  } finally {
    busy.delete(id);
  }
}

let adopting = Promise.resolve();

/**
 * When the launcher opens: games an earlier launcher started that are still running count as running again.
 * eventsFor(id) gives the same events a launch gets. Their output can't be picked up again, but a crash report
 * still opens crash help.
 */
function adoptRunning(eventsFor) {
  adopting = (async () => {
    for (const { id, pid, startedAt } of await runningGames.leftOver()) {
      let instance;
      try {
        instance = instances.get(id);
      } catch {
        runningGames.forget(id); // the profile is gone
        continue;
      }
      const events = eventsFor(id);
      running.set(id, { kill: () => process.kill(pid) });
      events.onLog('[Stellar] This game was started before the launcher was opened again. Its output is in the logs folder (latest.log).');
      events.onState('running', null, null, { mcVersion: instance.mcVersion, joined: null, adopted: true });
      const watch = setInterval(() => {
        if (runningGames.exists(pid)) return;
        clearInterval(watch);
        running.delete(id);
        runningGames.forget(id);
        let diagnosis = null;
        try {
          instances.addPlayTime(id, Date.now() - startedAt);
          diagnosis = diagnostics.analyze(id, [], startedAt);
        } catch {
          // the instance was deleted meanwhile
        }
        if (diagnosis?.crashReport) events.onState('error', `${diagnosis.title}. ${diagnosis.explanation}`, diagnosis);
        else events.onState('stopped');
      }, 3000);
    }
  })().catch((err) => console.warn('[Stellar] Looking for running games failed:', err?.message || err));
  return adopting;
}

function killInstance(id) {
  const child = running.get(id);
  if (child) child.kill();
}

function activeIds() {
  return { running: [...running.keys()], installing: [...busy] };
}

module.exports = { launchInstance, adoptRunning, killInstance, activeIds, joinArgs, buildArgs, mojangBlock };
