const test = require('node:test');
const assert = require('node:assert');
const { dropDiscordGameHint } = require('../src/main/discord-hint');

test("Fabric's Discord hint is taken out so Discord shows Stellar Client's Rich Presence", () => {
  const args = ['-Xmx4096M', '-DFabricMcEmu= net.minecraft.client.main.Main ', '-cp', 'a.jar', 'net.fabricmc.loader.impl.launch.knot.KnotClient', '--username', 'x'];
  assert.deepStrictEqual(dropDiscordGameHint(args), ['-Xmx4096M', '-cp', 'a.jar', 'net.fabricmc.loader.impl.launch.knot.KnotClient', '--username', 'x']);
});

test('Arguments without the hint are left alone', () => {
  const args = ['-Xmx2G', '-cp', 'a.jar', 'net.minecraft.client.main.Main'];
  assert.deepStrictEqual(dropDiscordGameHint([...args]), args);
});
