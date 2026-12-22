// The Minecraft versions Stellar Client is offered for, and which Stellar jar (one per "family") each one uses.
// Keep FAMILIES in step with versions/<family>/gradle.properties in the mod (stellar.mc_versions), see
// docs/MULTIVERSION.md. The mod's jars are named stellar-client-<mod version>+mc<family>.jar; jars from
// before there were families have no "+mc" part and are for 26.3.

/**
 * Newest first. built: false while the mod has no jar for the family yet (stellar.ported=false). id: the family (its versions/ folder); versions: every Minecraft version that jar runs on.
 */
const FAMILIES = [
  { id: '26.4', versions: ['26.4.1', '26.4'] },
  { id: '26.3', versions: ['26.3'] },
  { id: '26.2', versions: ['26.2'] },
  { id: '26.1', versions: ['26.1.2', '26.1.1', '26.1'] },
  { id: '1.21.11', versions: ['1.21.11'] },
  { id: '1.21.9', versions: ['1.21.10', '1.21.9'] },
  { id: '1.21.6', versions: ['1.21.8', '1.21.7', '1.21.6'], built: false },
  { id: '1.21.5', versions: ['1.21.5'] },
  { id: '1.21.4', versions: ['1.21.4'] },
  { id: '1.21.2', versions: ['1.21.3', '1.21.2'] },
  { id: '1.21', versions: ['1.21.1', '1.21'] },
];

/** The version a new Stellar profile starts on, and the family of jars named without "+mc". */
const DEFAULT_VERSION = '26.3';
const UNSUFFIXED_FAMILY = '26.3';

/** Every Minecraft version Stellar is offered for, newest first. */
function allVersions() {
  return FAMILIES.flatMap((f) => f.versions);
}

/** The Minecraft versions there is a Stellar jar for, newest first. */
function builtVersions() {
  return FAMILIES.filter((f) => f.built !== false).flatMap((f) => f.versions);
}

/** The family id a Minecraft version belongs to, or null when Stellar isn't offered for it. */
function familyOf(mcVersion) {
  const v = String(mcVersion || '').trim();
  const family = FAMILIES.find((f) => f.versions.includes(v));
  return family ? family.id : null;
}

/** The family a Stellar jar file name says it is for: "...+mc26.4.jar" gives 26.4, a name without "+mc" 26.3. */
function familyOfJarName(name) {
  const base = String(name || '').split(/[\\/]/).pop();
  if (!/^stellar-client-.*\.jar$/i.test(base) || /-sources\.jar$/i.test(base)) return null;
  const m = /\+mc([\w.-]+?)\.jar$/i.exec(base);
  return m ? m[1] : UNSUFFIXED_FAMILY;
}

/** Older than (-1), the same as (0) or newer than (1): "1.21.10" > "1.21.9", "26.1" > "1.21.11". */
function compareMinecraft(a, b) {
  const x = String(a).split('.').map(Number);
  const y = String(b).split('.').map(Number);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] || 0) - (y[i] || 0);
    if (d) return d < 0 ? -1 : 1;
  }
  return 0;
}

module.exports = { FAMILIES, DEFAULT_VERSION, UNSUFFIXED_FAMILY, allVersions, builtVersions, familyOf, familyOfJarName, compareMinecraft };
