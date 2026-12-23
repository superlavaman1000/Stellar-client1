// Evaluates the "rules" blocks in Mojang's version files (which OS a library or argument applies to).
const os = require('os');

function osName() {
  if (process.platform === 'win32') return 'windows';
  if (process.platform === 'darwin') return 'osx';
  return 'linux';
}

function osArch() {
  return process.arch === 'ia32' ? 'x86' : process.arch;
}

/** "10.0.17134" against another version, number by number: below 0, 0 or above 0. */
function compareVersions(a, b) {
  const parts = (v) => (String(v).match(/\d+/g) || []).map(Number);
  const [x, y] = [parts(a), parts(b)];
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const diff = (x[i] || 0) - (y[i] || 0);
    if (diff) return diff;
  }
  return 0;
}

/**
 * Is a system version inside a rule's { min, max }? From min up to, but not including, max: Mojang gives the
 * entry for new systems and the one for old systems the same boundary, and only one of them may apply on it.
 */
function inVersionRange(version, { min, max }) {
  if (min != null && compareVersions(version, min) < 0) return false;
  if (max != null && compareVersions(version, max) >= 0) return false;
  return true;
}

/** sys: the system to check for, this one unless a test says otherwise. */
function rulesAllow(rules, features = {}, sys = {}) {
  const { name = osName(), arch = osArch(), version = os.release() } = sys;
  if (!rules || rules.length === 0) return true;
  let allowed = false;
  for (const rule of rules) {
    let matches = true;
    if (rule.os) {
      if (rule.os.name && rule.os.name !== name) matches = false;
      if (rule.os.arch && rule.os.arch !== arch) matches = false;
      if (rule.os.version && !new RegExp(rule.os.version).test(version)) matches = false;
      if (rule.os.versionRange && !inVersionRange(version, rule.os.versionRange)) matches = false;
    }
    if (rule.features) {
      for (const [key, value] of Object.entries(rule.features)) {
        if (Boolean(features[key]) !== value) matches = false;
      }
    }
    if (matches) allowed = rule.action === 'allow';
  }
  return allowed;
}

module.exports = { osName, osArch, rulesAllow };
