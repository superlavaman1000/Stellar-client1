// Stellar Diagnostics: when Minecraft crashes, explain the likely cause in plain English and offer a fix.
// Every fix makes a backup in <instance>/stellar-backups/<time>/ before it changes anything.
const fs = require('fs');
const path = require('path');
const os = require('os');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const settings = require('./settings');
const profileSettings = require('./profile-settings');
const modcheck = require('./modcheck');

/** mod id -> jar file name, read from each jar's fabric.mod.json (disabled jars included). */
function modIndex(instanceId) {
  const dir = path.join(instances.dir(instanceId), 'mods');
  const index = {};
  let files = [];
  try {
    files = fs.readdirSync(dir).filter((f) => f.endsWith('.jar'));
  } catch {
    return index;
  }
  for (const file of files) {
    try {
      const entry = new AdmZip(path.join(dir, file)).getEntry('fabric.mod.json');
      if (!entry) continue;
      const meta = JSON.parse(entry.getData().toString('utf8').replace(/^﻿/, ''));
      if (meta.id) index[meta.id] = { file, name: meta.name || meta.id };
    } catch {
      // not a readable mod jar
    }
  }
  return index;
}

/** The newest crash report written since the game started, if any. */
function latestCrashReport(gameDir, since) {
  const dir = path.join(gameDir, 'crash-reports');
  try {
    const reports = fs
      .readdirSync(dir)
      .filter((f) => f.endsWith('.txt'))
      .map((f) => ({ f, t: fs.statSync(path.join(dir, f)).mtimeMs }))
      .filter((r) => r.t >= since - 2000)
      .sort((a, b) => b.t - a.t);
    return reports.length ? path.join(dir, reports[0].f) : null;
  } catch {
    return null;
  }
}

function disableFix(mod, why) {
  return { label: `Turn off ${mod.name}`, action: { type: 'disable-mod', file: mod.file }, why };
}

/**
 * Works out why the game closed. logLines: the last lines of game output. Returns
 * { title, explanation, fix: { label, action } | null, crashReport } or null when nothing stands out.
 */
function analyze(instanceId, logLines, startedAt) {
  const gameDir = instances.dir(instanceId);
  const crashReport = latestCrashReport(gameDir, startedAt);
  let report = '';
  if (crashReport) {
    try {
      report = fs.readFileSync(crashReport, 'utf8');
    } catch {
      // unreadable report: use the log only
    }
  }
  const text = `${logLines.join('\n')}\n${report}`;
  const mods = modIndex(instanceId);
  // What the game really started with: the profile's own settings win over the launcher's.
  const own = instances.get(instanceId).settings || {};
  const used = profileSettings.effective(settings.get(), { settings: own });
  const modName = (id) => (mods[id] ? mods[id].name : id);
  const result = (title, explanation, fix = null) => ({ title, explanation, fix, crashReport });

  // Fabric refused the mod set: a mod is missing, the wrong version, made for another Minecraft version or
  // breaks another one. launch.js runs the mod check (modcheck.js) on the instance and adds its problems and
  // fixes to this result (as `modcheck`), so the player gets the same "Can't start yet" fixes as before a launch.
  if (modcheck.resolverFailed(text)) {
    return {
      ...result(
        'Some mods don\'t work together',
        'Fabric stopped the game because a mod needs another mod, a different version of one, or doesn\'t work with another mod.'
      ),
      resolver: true,
    };
  }

  // Duplicate mods.
  let m = text.match(/[Dd]uplicate mod[^\n]*?['"]?([\w.-]+)['"]?/) || text.match(/found duplicate[^\n]*?([\w.-]+)/i);
  if (m) {
    return result(
      'The same mod is installed twice',
      `There are two copies of ${modName(m[1])} in the mods folder. Remove the older one.`,
      mods[m[1]] ? disableFix(mods[m[1]]) : null
    );
  }

  // Wrong Java version.
  if (/UnsupportedClassVersionError|class file version [\d.]+|requires (?:Java|java) \d+|has been compiled by a more recent version/.test(text)) {
    const custom = used.javaPath;
    return result(
      'Wrong Java version',
      'This version of Minecraft or one of its mods needs a newer Java than the one used.' +
        (custom ? ` You set a custom Java path in ${own.javaPath ? "this profile's Settings" : 'Settings'}.` : ''),
      custom ? { label: 'Use the Java Stellar picks automatically', action: { type: 'reset-java' } } : null
    );
  }

  // Out of memory.
  if (/java\.lang\.OutOfMemoryError|Could not reserve enough space for object heap|GC overhead limit exceeded/.test(text)) {
    const current = used.memoryMb;
    const max = Math.floor((os.totalmem() / 1024 / 1024) * 0.75);
    const next = Math.min(max, current + 2048);
    if (/Could not reserve enough space/.test(text)) {
      // 4 GB is enough for most; a game that asked for no more than that gets half.
      const less = current > 4096 ? 4096 : Math.max(1024, Math.round(current / 2 / 512) * 512);
      return result(
        'Not enough free memory to start',
        `Minecraft asked for ${current} MB but your computer couldn't give it that much.`,
        less < current ? { label: `Lower memory to ${less} MB`, action: { type: 'set-memory', mb: less } } : null
      );
    }
    return result(
      'Minecraft ran out of memory',
      `The game used up all ${current} MB it was given. Big modpacks and high render distances need more.`,
      next > current ? { label: `Give it ${next} MB`, action: { type: 'set-memory', mb: next } } : null
    );
  }

  // A mod's mixin failed: the crash names the mod.
  m = text.match(/Mixin apply (?:for mod |)([\w.-]+) failed/) || text.match(/from mod ([\w.-]+)\]?[^\n]*?(?:failed|InvalidInjectionException|MixinApplyError)/) ||
    text.match(/(?:InvalidInjectionException|MixinApplyError|MixinTransformerError)[\s\S]{0,400}?from mod ([\w.-]+)/);
  if (m && mods[m[1]]) {
    return result(
      `${modName(m[1])} failed to load`,
      `${modName(m[1])} isn't compatible with this Minecraft version or with another mod here.`,
      disableFix(mods[m[1]])
    );
  }

  // Broken config file.
  m = text.match(/(?:JsonSyntaxException|MalformedJsonException|Failed to (?:load|read|parse) config)[^\n]*?((?:config[\\/])[^\s'"]+)/i) ||
    text.match(/((?:config[\\/])[^\s'"]+\.(?:json|json5|toml|properties))[^\n]*?(?:JsonSyntaxException|MalformedJson|ParsingException)/i);
  if (m) {
    return result(
      'A settings file is broken',
      `${m[1]} couldn't be read. Stellar can move it aside so the mod makes a fresh one.`,
      { label: 'Reset that file', action: { type: 'reset-config', file: m[1] } }
    );
  }

  // Shaders: only when one failed to build or Iris itself threw. Iris writes about shader packs in every log, also
  // when none is on, so the word alone says nothing.
  if (/ShaderCompileException|Failed to (?:compile|link) shader|(?:Exception|Error)\b[^\n]*\n\s*at (?:net\.irisshaders|net\.coderbot\.iris)\./i.test(text)) {
    return result(
      'A shader pack crashed the game',
      'The shader pack you picked doesn\'t work with this setup. Stellar can turn shaders off so the game starts.',
      { label: 'Turn shaders off', action: { type: 'disable-shaders' } }
    );
  }

  // Graphics drivers.
  if (/GLFW error 65542|WGL: The driver does not appear to support OpenGL|Pixel format not accelerated|No OpenGL context|OpenGL [\d.]+ is required/i.test(text)) {
    return result(
      'Graphics driver problem',
      'Your graphics card driver couldn\'t start OpenGL. Update your GPU drivers from NVIDIA, AMD or Intel, then try again.'
    );
  }

  // Account/session problems.
  if (/Failed to verify username|Invalid session|InsufficientPrivilegesException|Not authenticated with Minecraft\.net/i.test(text)) {
    return result('Your Minecraft sign-in was refused', 'Sign out and sign in with Microsoft again from the account menu.');
  }

  // Fall back to what Fabric suspects, or the crash description.
  const suspect = report.match(/Suspected Mods?:\s*\n\s*([^\n(]+?)\s*\(([\w.-]+)\)/);
  const description = report.match(/^Description: (.+)$/m);
  if (suspect && mods[suspect[2]] && suspect[2] !== 'minecraft') {
    return result(
      `${suspect[1].trim()} probably caused the crash`,
      `The crash report points at ${suspect[1].trim()}${description ? ` (${description[1]})` : ''}.`,
      disableFix(mods[suspect[2]])
    );
  }
  if (description) return result('Minecraft crashed', `The crash report says: ${description[1]}.`);
  return null;
}

function backupDir(instanceId) {
  const stamp = new Date().toISOString().replace(/[:.]/g, '-');
  const dir = path.join(instances.dir(instanceId), 'stellar-backups', stamp);
  fs.mkdirSync(dir, { recursive: true });
  return dir;
}

function backupFile(instanceId, file, dir) {
  const rel = path.relative(instances.dir(instanceId), file);
  const dest = path.join(dir, rel);
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.copyFileSync(file, dest);
}

/** Applies a recommended fix, backing up whatever it changes. Returns a short message for the user. */
async function applyFix(instanceId, action, deps) {
  const root = instances.dir(instanceId);
  const inside = (rel) => {
    const p = path.resolve(root, rel);
    if (!p.startsWith(path.resolve(root) + path.sep)) throw new Error('That file is outside the instance');
    return p;
  };
  switch (action.type) {
    case 'disable-mod': {
      const file = inside(path.join('mods', path.basename(action.file)));
      if (!fs.existsSync(file)) return 'That mod is already off';
      backupFile(instanceId, file, backupDir(instanceId));
      fs.renameSync(file, `${file}.disabled`);
      return `Turned off ${path.basename(action.file)}. You can turn it back on in the mods list.`;
    }
    case 'install-mod': {
      const added = await deps.installMod(instanceId, action.slug);
      return `Installed ${added.map((a) => a.title).join(', ')}`;
    }
    case 'set-memory': {
      const own = instances.get(instanceId).settings?.memoryMb;
      const before = own ?? settings.get().memoryMb;
      // A profile with its own memory never looks at the launcher's Settings.
      if (own != null) instances.saveSettings(instanceId, { memoryMb: action.mb });
      else settings.save({ memoryMb: action.mb });
      return `Minecraft now gets ${action.mb} MB (was ${before} MB).`;
    }
    case 'reset-java': {
      if (instances.get(instanceId).settings?.javaPath) instances.saveSettings(instanceId, { javaPath: null });
      settings.save({ javaPath: '' });
      return 'Stellar will pick the right Java automatically.';
    }
    case 'reset-config': {
      const file = inside(action.file);
      if (!fs.existsSync(file)) return 'That file is already gone';
      const dir = backupDir(instanceId);
      backupFile(instanceId, file, dir);
      fs.rmSync(file);
      return `Moved ${action.file} to a backup. The mod will make a fresh one.`;
    }
    case 'disable-shaders': {
      const file = inside(path.join('config', 'iris.properties'));
      const dir = backupDir(instanceId);
      let text = '';
      if (fs.existsSync(file)) {
        backupFile(instanceId, file, dir);
        text = fs.readFileSync(file, 'utf8');
      }
      text = /enableShaders=/.test(text) ? text.replace(/enableShaders=\w+/, 'enableShaders=false') : `${text}\nenableShaders=false\n`;
      fs.mkdirSync(path.dirname(file), { recursive: true });
      fs.writeFileSync(file, text);
      return 'Shaders are off. Pick a different shader pack in game.';
    }
    default:
      throw new Error('Unknown fix');
  }
}

module.exports = { analyze, applyFix };
