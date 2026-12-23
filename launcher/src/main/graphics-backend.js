// Vulkan or OpenGL: from 26.2 on Minecraft takes --graphicsBackend, which wins over its own video setting for
// that start. The profile setting "Start with OpenGL" (from crash help) uses it.
const fs = require('fs');
const AdmZip = require('adm-zip');
const paths = require('./paths');

const known = new Map(); // client jar and its time -> takes the argument?

/** Does this Minecraft version take --graphicsBackend? Read from the installed game itself, false when unsure. */
function takesGraphicsBackend(mcVersion) {
  try {
    const jar = paths.versionFile(mcVersion, 'jar');
    const key = `${jar}|${fs.statSync(jar).mtimeMs}`;
    if (!known.has(key)) known.set(key, Boolean(new AdmZip(jar).getEntry('net/minecraft/client/main/Main.class')?.getData().includes('graphicsBackend')));
    return known.get(key);
  } catch {
    return false;
  }
}

module.exports = { takesGraphicsBackend };
