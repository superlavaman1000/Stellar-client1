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
const checkedFiles = require('./checked-files');
const { ensureJava } = require('./java');
const { rulesAllow } = require('./rules');
const stellar = require('./stellar');
const stellarAddon = require('./stellar-addon');
const viafabricplus = require('./viafabricplus');
const auth = require('./auth');
const social = require('./social');
const gpuPreference = require('./gpu-preference');
const diagnostics = require('./diagnostics');
const modcheck = require('./modcheck');
const { friendly } = require('./friendly');

const OFFLINE_NOTICE = "You're offline: singleplayer works, servers need you back online.";

const LAUNCHER_VERSION = require('../../package.json').version;
const devmode = require('./devmode');
const running = new Map(); // instance id -> child process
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
 * Garbage collector flags. "optimized" tunes G1 for short pauses (fewer stutters in fights);
 * "lowlatency" uses ZGC on Java 17+; "default" leaves Java alone.
 *
 * G1: a small minimum for new objects lets it keep to the pause goal while a world loads. Holding at least 20% of
 * the memory for them (the old setting) froze a simulated client for 350-400 ms at the start, 5% for about 35.
 * 8 MB regions give a 4 GB heap 512 pieces to choose from instead of 128.
 */
function performanceFlags(preset, javaMajor) {
  const g1 = [
    '-XX:+UseG1GC',
    '-XX:+UnlockExperimentalVMOptions',
    '-XX:G1NewSizePercent=5',
    '-XX:G1ReservePercent=20',
    '-XX:MaxGCPauseMillis=15',
    '-XX:G1HeapRegionSize=8M',
    '-XX:+ParallelRefProcEnabled',
    '-XX:+DisableExplicitGC',
  ];
  if (preset === 'default') return [];
  // Smaller objects (Java 25 and newer): less memory used, so less to clean up. A custom Java that is older skips it.
  const compact = javaMajor >= 25 ? ['-XX:+IgnoreUnrecognizedVMOptions', '-XX:+UseCompactObjectHeaders'] : [];
  if (preset === 'lowlatency' && javaMajor >= 17) {
    // Java 21 and 22 only sort young objects from old ones when asked; from 23 on ZGC always does.
    const generational = javaMajor === 21 || javaMajor === 22 ? ['-XX:+ZGenerational'] : [];
    return ['-XX:+UseZGC', ...generational, '-XX:+DisableExplicitGC', '-XX:+AlwaysPreTouch', ...compact];
  }
  return [...g1, ...compact];
}

/** Game arguments that connect to a server on start: Quick Play on 1.20+, --server/--port before that. */
function joinArgs(version, address) {
  if (JSON.stringify(version.arguments?.game || '').includes('quickPlayMultiplayer')) return ['--quickPlayMultiplayer', address];
  const [host, port] = address.split(':');
  return ['--server', host, '--port', port || '25565'];
}

function buildArgs(version, install, account, gameDir, memoryMb, gcPreset = 'optimized') {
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

  const flags = performanceFlags(gcPreset, version.javaVersion?.majorVersion || 8);
  return [`-Xmx${memoryMb}M`, '-Xms512M', ...flags, ...jvm, version.mainClass, ...game];
}

/**
 * Installs (if needed) and starts an instance.
 * events: onProgress({ stage, done, total }), onLog(line), onState(state, message)
 */
async function launchInstance(id, events, options = {}) {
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

    let javaPath = config.javaPath;
    if (!javaPath) {
      const component = version.javaVersion?.component || 'jre-legacy';
      javaPath = await ensureJava(component, (done, total) =>
        events.onProgress({ stage: 'Downloading Java', done, total })
      );
    }

    const installing = () => installVersion(version, gameDir, (stage, done, total) => events.onProgress({ stage, done, total }));
    const install = options.repair ? await withVerification(installing) : await installing();
    if (options.repair) {
      events.onLog(`[Stellar] Checked every game file of ${instance.name}; damaged or missing ones were downloaded again.`);
      events.onState('repaired');
      return;
    }

    const args = buildArgs(version, install, account, gameDir, config.memoryMb, config.gcPreset);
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
    // Your own JVM arguments go before the main class with the rest.
    if (config.jvmArgs) args.unshift(...config.jvmArgs.split(' ').filter(Boolean));
    // Join a server straight away (not with the Practice button): a friend's server from the Join button,
    // else the one from Settings.
    const joinServer = options.practice ? '' : options.join || config.joinServer;
    if (joinServer) args.push(...joinArgs(version, joinServer));
    // The profile's window: its size, and fullscreen.
    args.push(...profileSettings.windowArgs(config.window));

    // Launch hooks: the pre-launch command runs first, and the game only starts if it succeeds.
    const hookEnv = profileSettings.hookEnv(instance, gameDir, javaPath);
    if (config.hooks?.pre) {
      events.onProgress({ stage: 'Running the pre-launch command', done: 0, total: 1 });
      events.onLog(`[Stellar] Pre-launch command: ${config.hooks.pre}`);
      const code = await profileSettings.runHook(config.hooks.pre, { cwd: gameDir, env: hookEnv, log: events.onLog });
      if (code !== 0) throw new Error(`The pre-launch command failed (exit code ${code}), so the game didn't start. Change it in this profile's Settings > Launch hooks.`);
    }

    const gpuNote = await gpuPreference.apply(javaPath, config.fastGpu !== false);
    if (gpuNote) events.onLog(`[Stellar] ${gpuNote}`);

    events.onProgress({ stage: 'Starting Minecraft', done: 1, total: 1 });
    events.onLog(`[Stellar] Launching ${instance.name} (${version.id}) with ${javaPath}`);
    const startedAt = Date.now();
    const recent = []; // last lines of output, for Stellar Diagnostics
    // The wrapper command (if set) starts Java itself; environment variables from the profile's settings.
    const start = profileSettings.command(config.hooks, javaPath, args);
    if (start.file !== javaPath) events.onLog(`[Stellar] Starting the game through: ${start.file}`);
    const child = spawn(start.file, start.args, { cwd: gameDir, windowsHide: true, env: { ...process.env, ...config.env, ...(config.hooks ? hookEnv : {}) } });
    running.set(id, child);
    instances.update(id, { lastPlayed: Date.now() });
    events.onState('running', notice && offlineNotice ? `${offlineNotice} ${notice}` : notice || offlineNotice, null, { mcVersion: instance.mcVersion, joined: joinServer || null });

    const pipe = (stream) => {
      let buffer = '';
      stream.setEncoding('utf8');
      stream.on('data', (chunk) => {
        buffer += chunk;
        const lines = buffer.split(/\r?\n/);
        buffer = lines.pop();
        for (const line of lines) {
          events.onLog(line);
          recent.push(line);
          if (recent.length > 800) recent.shift();
        }
      });
      stream.on('end', () => buffer && events.onLog(buffer));
    };
    pipe(child.stdout);
    pipe(child.stderr);

    child.on('error', (err) => {
      running.delete(id);
      events.onState('error', `Could not start Java: ${err.message}`);
    });
    child.on('exit', async (code) => {
      running.delete(id);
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
        checkedFiles.forgetAll();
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

function killInstance(id) {
  const child = running.get(id);
  if (child) child.kill();
}

function activeIds() {
  return { running: [...running.keys()], installing: [...busy] };
}

module.exports = { launchInstance, killInstance, activeIds, joinArgs, performanceFlags };
