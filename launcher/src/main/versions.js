// Minecraft and Fabric version metadata.
const path = require('path');
const paths = require('./paths');
const { cachedJson, readSaved } = require('./download');

const MANIFEST_URL = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
const FABRIC_META = 'https://meta.fabricmc.net/v2';

/** Version lists are asked for often (every picker): a copy this young is new enough. */
const LIST_MAX_AGE_MS = 10 * 60 * 1000;

async function getManifest(options = { maxAge: LIST_MAX_AGE_MS }) {
  return cachedJson(MANIFEST_URL, path.join(paths.meta(), 'version_manifest_v2.json'), options);
}

/** All Minecraft versions, newest first: [{ id, type, releaseTime }]. */
async function listVersions() {
  const manifest = await getManifest();
  return manifest.versions.map((v) => ({ id: v.id, type: v.type, releaseTime: v.releaseTime }));
}

async function getVanillaVersion(id) {
  // The version's own file, once saved, is all a launch needs: the list is only for finding it the first time.
  const file = paths.versionFile(id, 'json');
  const isIt = (version) => version?.id === id && Array.isArray(version.libraries);
  const saved = await readSaved(file, isIt);
  if (saved) return saved.data;
  const find = (manifest) => manifest.versions.find((v) => v.id === id);
  // Not in the saved list: it may have come out since, so ask Mojang.
  const entry = find(await getManifest()) || find(await getManifest({}));
  if (!entry) throw new Error(`Minecraft ${id} was not found in Mojang's version list`);
  // A saved file that is broken or something else is written over, never used.
  return cachedJson(entry.url, file, { immutable: true, valid: isIt });
}

/** Minecraft versions Fabric supports. */
async function getFabricGameVersions() {
  const list = await cachedJson(`${FABRIC_META}/versions/game`, path.join(paths.meta(), 'fabric-game.json'), { maxAge: LIST_MAX_AGE_MS });
  return list.map((v) => v.version);
}

/** Every Fabric loader for a Minecraft version, newest first: [{ loader: { version, stable } }]. */
async function fabricLoaders(mcVersion) {
  return cachedJson(
    `${FABRIC_META}/versions/loader/${encodeURIComponent(mcVersion)}`,
    path.join(paths.meta(), `fabric-loader-${paths.versionName(mcVersion)}.json`),
    { maxAge: LIST_MAX_AGE_MS }
  );
}

async function latestFabricLoader(mcVersion) {
  const list = await fabricLoaders(mcVersion);
  if (!list.length) throw new Error(`Fabric doesn't support Minecraft ${mcVersion} yet`);
  return (list.find((e) => e.loader.stable) || list[0]).loader.version;
}

async function getFabricProfile(mcVersion, loaderVersion) {
  const id = `fabric-loader-${paths.versionName(loaderVersion)}-${paths.versionName(mcVersion)}`;
  return cachedJson(
    `${FABRIC_META}/versions/loader/${encodeURIComponent(mcVersion)}/${encodeURIComponent(loaderVersion)}/profile/json`,
    paths.versionFile(id, 'json'),
    { immutable: true }
  );
}

/** Library identity without its version, so Fabric's copy of a library replaces vanilla's. */
function libraryKey(lib) {
  const [group, artifact, , classifier] = (lib.name || '').split('@')[0].split(':');
  return `${group}:${artifact}:${classifier || ''}`;
}

/** Combines a vanilla version with a mod loader profile that "inheritsFrom" it. */
function mergeVersions(vanilla, child) {
  const childKeys = new Set((child.libraries || []).map(libraryKey));
  const libraries = [
    ...(child.libraries || []),
    ...(vanilla.libraries || []).filter((lib) => !childKeys.has(libraryKey(lib))),
  ];
  return {
    ...vanilla,
    id: child.id,
    jar: vanilla.id,
    mainClass: child.mainClass || vanilla.mainClass,
    libraries,
    arguments: vanilla.arguments
      ? {
          game: [...(vanilla.arguments.game || []), ...(child.arguments?.game || [])],
          jvm: [...(vanilla.arguments.jvm || []), ...(child.arguments?.jvm || [])],
        }
      : undefined,
    minecraftArguments: child.minecraftArguments || vanilla.minecraftArguments,
  };
}

/** The full launch description for an instance, with its mod loader applied. */
async function resolveVersion(instance) {
  const [vanilla, fabric] = await Promise.all([
    getVanillaVersion(instance.mcVersion),
    instance.loader === 'fabric' ? getFabricProfile(instance.mcVersion, instance.loaderVersion) : null,
  ]);
  if (!fabric) return { ...vanilla, jar: vanilla.id };
  return mergeVersions(vanilla, fabric);
}

module.exports = { listVersions, getFabricGameVersions, latestFabricLoader, fabricLoaders, resolveVersion };
