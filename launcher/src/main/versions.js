// Minecraft and Fabric version metadata.
const fs = require('fs');
const path = require('path');
const paths = require('./paths');
const { cachedJson } = require('./download');

const MANIFEST_URL = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
const FABRIC_META = 'https://meta.fabricmc.net/v2';

async function getManifest() {
  return cachedJson(MANIFEST_URL, path.join(paths.meta(), 'version_manifest_v2.json'));
}

/** All Minecraft versions, newest first: [{ id, type, releaseTime }]. */
async function listVersions() {
  const manifest = await getManifest();
  return manifest.versions.map((v) => ({ id: v.id, type: v.type, releaseTime: v.releaseTime }));
}

async function getVanillaVersion(id) {
  // Already on this PC: it never changes, so there is no need to wait for Mojang's version list.
  const file = path.join(paths.versions(), id, `${id}.json`);
  try {
    return JSON.parse(await fs.promises.readFile(file, 'utf8'));
  } catch {
    // not here yet, or damaged: get it below
  }
  const manifest = await getManifest();
  const entry = manifest.versions.find((v) => v.id === id);
  if (!entry) throw new Error(`Minecraft ${id} was not found in Mojang's version list`);
  return cachedJson(entry.url, file);
}

/** Minecraft versions Fabric supports. */
async function getFabricGameVersions() {
  const list = await cachedJson(`${FABRIC_META}/versions/game`, path.join(paths.meta(), 'fabric-game.json'));
  return list.map((v) => v.version);
}

/** Every Fabric loader for a Minecraft version, newest first: [{ loader: { version, stable } }]. */
async function fabricLoaders(mcVersion) {
  return cachedJson(
    `${FABRIC_META}/versions/loader/${encodeURIComponent(mcVersion)}`,
    path.join(paths.meta(), `fabric-loader-${mcVersion}.json`)
  );
}

async function latestFabricLoader(mcVersion) {
  const list = await fabricLoaders(mcVersion);
  if (!list.length) throw new Error(`Fabric doesn't support Minecraft ${mcVersion} yet`);
  return (list.find((e) => e.loader.stable) || list[0]).loader.version;
}

async function getFabricProfile(mcVersion, loaderVersion) {
  const id = `fabric-loader-${loaderVersion}-${mcVersion}`;
  return cachedJson(
    `${FABRIC_META}/versions/loader/${encodeURIComponent(mcVersion)}/${encodeURIComponent(loaderVersion)}/profile/json`,
    path.join(paths.versions(), id, `${id}.json`),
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
  const vanilla = await getVanillaVersion(instance.mcVersion);
  if (instance.loader !== 'fabric') return { ...vanilla, jar: vanilla.id };
  const fabric = await getFabricProfile(instance.mcVersion, instance.loaderVersion);
  return mergeVersions(vanilla, fabric);
}

module.exports = { listVersions, getFabricGameVersions, latestFabricLoader, fabricLoaders, resolveVersion };
