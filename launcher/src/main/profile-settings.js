// Per-profile settings: the Settings button on a profile, like the Modrinth App's instance settings.
// Each setting is off (null) until switched on for that profile, and then wins over the launcher's
// Settings for that profile only: window size, Java, memory, Java arguments, environment variables and
// launch hooks (commands run before the game, around it, and after it closes).
const { spawn } = require('child_process');
const { PRESETS: GC } = require('./jvm-args');

const MAX_TEXT = 1000;

const EMPTY = { window: null, javaPath: null, memoryMb: null, gcPreset: null, javaArgs: null, env: null, hooks: null, graphicsBackend: null };

/** Java arguments the way Settings takes them: each one starts with "-". */
function cleanArgs(value) {
  const text = String(value ?? '').trim().replace(/\s+/g, ' ');
  const bad = text.split(' ').find((a) => a && !a.startsWith('-'));
  if (bad) throw new Error(`Java arguments must each start with "-" ("${bad}" doesn't)`);
  if (text.length > MAX_TEXT) throw new Error('Java arguments are too long');
  return text;
}

/** "KEY=value" lines (or an object) into { KEY: 'value' }. */
function cleanEnv(value) {
  const out = {};
  const pairs = typeof value === 'string'
    ? value.split(/\r?\n/).map((l) => l.trim()).filter(Boolean).map((l) => {
        const eq = l.indexOf('=');
        if (eq < 1) throw new Error(`Environment variables are KEY=value, one per line ("${l}" isn't)`);
        return [l.slice(0, eq).trim(), l.slice(eq + 1)];
      })
    : Object.entries(value || {});
  if (pairs.length > 50) throw new Error('Too many environment variables (50 at most)');
  for (const [k, v] of pairs) {
    if (!/^[A-Za-z_][A-Za-z0-9_]*$/.test(k)) throw new Error(`"${k}" can't be an environment variable name`);
    out[k] = String(v).slice(0, MAX_TEXT);
  }
  return out;
}

function cleanCommand(value) {
  const text = String(value ?? '').trim();
  if (text.length > MAX_TEXT) throw new Error('That command is too long');
  return text;
}

/** Whole pixels between min and max. */
function size(value, min, max, name) {
  const n = Math.round(Number(value));
  if (!Number.isFinite(n) || n < min || n > max) throw new Error(`${name} must be between ${min} and ${max}`);
  return n;
}

/**
 * Applies a change to a profile's settings and returns them cleaned. A group set to null goes back to the
 * launcher's Settings. Throws with plain words on a bad value, and changes nothing then.
 */
function apply(current, patch) {
  const next = { ...EMPTY, ...(current || {}) };
  for (const [key, value] of Object.entries(patch || {})) {
    if (!(key in EMPTY)) continue;
    if (value === null) {
      next[key] = null;
      continue;
    }
    if (key === 'window') {
      next.window = {
        fullscreen: Boolean(value.fullscreen),
        width: size(value.width ?? 854, 320, 7680, 'Width'),
        height: size(value.height ?? 480, 240, 4320, 'Height'),
      };
    } else if (key === 'javaPath') {
      const p = String(value).trim().replace(/^"(.*)"$/, '$1');
      if (!p) throw new Error('Pick the Java to use (java.exe or javaw.exe)');
      if (p.length > 400) throw new Error('That Java path is too long');
      next.javaPath = p;
    } else if (key === 'memoryMb') {
      next.memoryMb = Math.max(1024, Math.min(65536, Math.round(Number(value) || 4096)));
    } else if (key === 'gcPreset') {
      next.gcPreset = GC.includes(value) ? value : 'optimized';
    } else if (key === 'graphicsBackend') {
      // Anything but OpenGL is the game's own choice (its video settings).
      next.graphicsBackend = value === 'opengl' ? 'opengl' : null;
    } else if (key === 'javaArgs') {
      next.javaArgs = cleanArgs(value);
    } else if (key === 'env') {
      next.env = cleanEnv(value);
    } else if (key === 'hooks') {
      next.hooks = { pre: cleanCommand(value.pre), wrapper: cleanCommand(value.wrapper), post: cleanCommand(value.post) };
    }
  }
  return next;
}

/** The launcher's Settings with this profile's own settings on top: what the game starts with. */
function effective(global, instance) {
  const own = { ...EMPTY, ...(instance?.settings || {}) };
  return {
    ...global,
    memoryMb: own.memoryMb ?? global.memoryMb,
    javaPath: own.javaPath ?? global.javaPath,
    gcPreset: own.gcPreset ?? global.gcPreset,
    jvmArgs: own.javaArgs ?? global.jvmArgs,
    env: own.env || {},
    window: own.window,
    hooks: own.hooks,
    ...(own.graphicsBackend ? { graphicsBackend: own.graphicsBackend } : {}),
  };
}

/** Game arguments for the window: its size, and fullscreen. */
function windowArgs(window) {
  if (!window) return [];
  return ['--width', String(window.width), '--height', String(window.height), ...(window.fullscreen ? ['--fullscreen'] : [])];
}

/** Splits a command line into words, keeping "quoted parts" together. */
function words(line) {
  const out = [];
  const re = /"([^"]*)"|'([^']*)'|(\S+)/g;
  let m;
  while ((m = re.exec(String(line || '')))) out.push(m[1] ?? m[2] ?? m[3]);
  return out;
}

/** The program to start: Java itself, or the wrapper command with Java and its arguments after it. */
function command(hooks, javaPath, args) {
  const wrapper = words(hooks?.wrapper);
  if (!wrapper.length) return { file: javaPath, args };
  return { file: wrapper[0], args: [...wrapper.slice(1), javaPath, ...args] };
}

/** Variables every hook gets, the same names the Modrinth App uses. */
function hookEnv(instance, gameDir, javaPath) {
  return { INST_NAME: instance.name, INST_ID: instance.id, INST_DIR: gameDir, INST_MC_DIR: gameDir, INST_JAVA: javaPath || '' };
}

/**
 * Runs a hook command in the profile's folder (through the system shell, so it can be a script or a
 * whole command line). Resolves with its exit code; each line it prints goes to log.
 */
function runHook(line, { cwd, env, log = () => {}, spawnFn = spawn } = {}) {
  return new Promise((resolve) => {
    let child;
    try {
      child = spawnFn(line, { cwd, env: { ...process.env, ...env }, shell: true, windowsHide: true });
    } catch (err) {
      log(`[Stellar] The command couldn't start: ${err.message}`);
      resolve(-1);
      return;
    }
    const pipe = (s) => s && s.setEncoding && (s.setEncoding('utf8'), s.on('data', (d) => String(d).split(/\r?\n/).filter(Boolean).forEach(log)));
    pipe(child.stdout);
    pipe(child.stderr);
    child.on('error', (err) => {
      log(`[Stellar] The command couldn't start: ${err.message}`);
      resolve(-1);
    });
    child.on('exit', (code) => resolve(code ?? -1));
  });
}

/** "Java 21.0.5 (64-bit)" for a java.exe, or throws when it isn't one that runs. */
function testJava(javaPath, spawnFn = spawn) {
  return new Promise((resolve, reject) => {
    let out = '';
    let child;
    try {
      child = spawnFn(javaPath, ['-version'], { windowsHide: true });
    } catch (err) {
      reject(new Error(`That isn't a Java that runs: ${err.message}`));
      return;
    }
    const timer = setTimeout(() => {
      child.kill();
      reject(new Error('Java took too long to answer'));
    }, 15000);
    for (const s of [child.stdout, child.stderr]) if (s) s.on('data', (d) => (out += d));
    child.on('error', (err) => {
      clearTimeout(timer);
      reject(new Error(`That isn't a Java that runs: ${err.code === 'ENOENT' ? 'no file there' : err.message}`));
    });
    child.on('exit', (code) => {
      clearTimeout(timer);
      const version = /version "([^"]+)"/.exec(out)?.[1];
      if (code !== 0 || !version) return reject(new Error("That file didn't answer like Java does"));
      resolve(`Java ${version}${/64-Bit/i.test(out) ? ' (64-bit)' : ''}`);
    });
  });
}

const majors = new Map(); // java path and its time -> major version

/** 21 for a Java 21, 8 for "1.8.0", or null when it can't be told. Remembered until the file changes. */
async function javaMajor(javaPath, test = testJava) {
  let key = String(javaPath);
  try {
    key += `|${require('fs').statSync(javaPath).mtimeMs}`;
  } catch {
    // a name found through PATH
  }
  if (!majors.has(key)) {
    const version = await test(javaPath).catch(() => '');
    const m = /^Java (?:1\.)?(\d+)/.exec(version);
    if (!m) return null;
    majors.set(key, Number(m[1]));
  }
  return majors.get(key);
}

/**
 * Folders where Java is usually found on this PC: the launcher's own downloads, Minecraft's, the Modrinth App's,
 * and JDKs installed in Program Files or named by JAVA_HOME. Each is searched a few levels deep for bin\javaw.
 */
function javaPlaces(env = process.env) {
  const path = require('path');
  const out = [];
  const add = (...parts) => parts.every(Boolean) && out.push(path.join(...parts));
  try {
    add(require('./paths').runtimes());
  } catch {
    // no launcher folder (tests)
  }
  add(env.APPDATA, '.minecraft', 'runtime');
  add(env.APPDATA, 'ModrinthApp', 'meta', 'java_versions');
  add(env.LOCALAPPDATA, 'Packages', 'Microsoft.4297127D64EC6_8wekyb3d8bbwe', 'LocalCache', 'Local', 'runtime');
  for (const base of [env.ProgramFiles, env['ProgramFiles(x86)']]) {
    for (const vendor of ['Java', 'Eclipse Adoptium', 'Zulu', 'Microsoft', 'Amazon Corretto', 'BellSoft', 'Semeru']) add(base, vendor);
  }
  if (env.JAVA_HOME) out.push(env.JAVA_HOME);
  return out;
}

/** Every java(w) found under these folders (up to 5 levels down), each once. */
function findJavas(places, fsImpl = require('fs')) {
  const path = require('path');
  const exe = process.platform === 'win32' ? 'javaw.exe' : 'java';
  const found = new Set();
  const walk = (dir, depth) => {
    const candidate = path.join(dir, 'bin', exe);
    try {
      if (fsImpl.statSync(candidate).isFile()) {
        found.add(candidate);
        return;
      }
    } catch {
      // not here
    }
    if (depth <= 0) return;
    let entries = [];
    try {
      entries = fsImpl.readdirSync(dir, { withFileTypes: true });
    } catch {
      return;
    }
    for (const e of entries) if (e.isDirectory()) walk(path.join(dir, e.name), depth - 1);
  };
  for (const place of places) walk(place, 5);
  return [...found];
}

/** The Javas on this PC that run, with their versions, newest first: [{ path, version }]. */
async function detectJavas({ places = javaPlaces(), test = testJava } = {}) {
  const results = await Promise.all(
    findJavas(places).slice(0, 24).map(async (p) => {
      try {
        return { path: p, version: await test(p) };
      } catch {
        return null;
      }
    })
  );
  const major = (v) => Number(/Java (\d+)/.exec(v)?.[1] || 0);
  return results.filter(Boolean).sort((a, b) => major(b.version) - major(a.version));
}

module.exports = { EMPTY, apply, effective, windowArgs, words, command, hookEnv, runHook, testJava, javaMajor, javaPlaces, findJavas, detectJavas };
