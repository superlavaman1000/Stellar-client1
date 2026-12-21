'use strict';
/**
 * Fabric adds -DFabricMcEmu= net.minecraft.client.main.Main to the Java arguments only so that Discord recognises the
 * game as Minecraft. With Stellar's own Rich Presence on, that would show "Playing Minecraft" instead of Stellar
 * Client, so it is taken out. (Medal finds the game by its window title, which still says Minecraft.)
 */
function dropDiscordGameHint(args) {
  for (let i = args.length - 1; i >= 0; i--) if (/^-DFabricMcEmu=/.test(args[i])) args.splice(i, 1);
  return args;
}

module.exports = { dropDiscordGameHint };
