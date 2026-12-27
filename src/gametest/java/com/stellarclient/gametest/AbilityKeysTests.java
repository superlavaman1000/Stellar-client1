package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.chat.AbilityKeysModule;
import com.stellarclient.chat.ChatMacros;
import com.stellarclient.module.Modules;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * STELLAR_GAMETEST_ONLY=abilitykeys: Ability Keys. A Send key, a Cycle key, a Send all key (its commands go one
 * by one), Ctrl + key winning over the same key alone, placeholders, Type opening chat with the command, holding a
 * key sending once, and the editor. Screenshots: stellar-abilitykeys-*.
 */
final class AbilityKeysTests {
	private AbilityKeysTests() {
	}

	private static AbilityKeysModule.Key key(int code, String modifier, String mode, String text) {
		AbilityKeysModule.Key k = Modules.ABILITY_KEYS.keys.add();
		k.setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(code));
		k.modifier = modifier;
		k.mode = mode;
		k.setText(text);
		return k;
	}

	private static void expect(ClientGameTestContext ctx, String what, int count, String last) {
		String got = ctx.computeOnClient(mc -> ChatMacros.sentCount() + " " + ChatMacros.lastSent());
		if (!got.equals(count + " " + last)) throw new AssertionError("Ability Keys, " + what + ": sent " + got + ", wanted " + count + " " + last);
		System.out.println("[abilitykeys] " + what + " ok: " + got);
	}

	static void run(ClientGameTestContext ctx) {
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(40);
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("fill -2 99 -12 8 99 -2 minecraft:smooth_stone");
			world.getServer().runCommand("tp @a 3 100 -7");
			int base = ctx.computeOnClient(mc -> {
				if (Modules.ABILITY_KEYS.enabled) throw new AssertionError("Ability Keys on by default");
				Modules.ABILITY_KEYS.setEnabled(true);
				key(InputConstants.KEY_R, "None", "Send", "/say plain r");
				key(InputConstants.KEY_R, "Ctrl", "Send", "/say ctrl r");
				key(InputConstants.KEY_G, "None", "Cycle", "/say a; /say b");
				key(InputConstants.KEY_H, "None", "Send all", "/say 1; /say 2; /say 3");
				key(InputConstants.KEY_J, "None", "Send", "/say at %x% %z% by %name%");
				key(InputConstants.KEY_K, "None", "Type", "/msg %name% ");
				return ChatMacros.sentCount();
			});
			ctx.waitTicks(2);

			// Send, and holding the key sends once.
			ctx.getInput().holdKey(InputConstants.KEY_R);
			ctx.waitTicks(30);
			ctx.getInput().releaseKey(InputConstants.KEY_R);
			ctx.waitTicks(2);
			expect(ctx, "plain R, held", base + 1, "/say plain r");

			// Ctrl + R: only the Ctrl key runs.
			ctx.waitTicks(12);
			ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
			ctx.waitTicks(2);
			ctx.getInput().pressKey(InputConstants.KEY_R);
			ctx.waitTicks(2);
			ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
			expect(ctx, "Ctrl + R", base + 2, "/say ctrl r");

			// Cycle: a, then b, then a again.
			ctx.getInput().pressKey(InputConstants.KEY_G);
			ctx.waitTicks(12);
			expect(ctx, "cycle 1", base + 3, "/say a");
			ctx.getInput().pressKey(InputConstants.KEY_G);
			ctx.waitTicks(12);
			expect(ctx, "cycle 2", base + 4, "/say b");
			ctx.getInput().pressKey(InputConstants.KEY_G);
			ctx.waitTicks(12);
			expect(ctx, "cycle 3", base + 5, "/say a");

			// Send all: the first at once, the rest half a second apart.
			ctx.getInput().pressKey(InputConstants.KEY_H);
			ctx.waitTicks(2);
			expect(ctx, "send all, first", base + 6, "/say 1");
			ctx.waitTicks(25);
			expect(ctx, "send all, all three", base + 8, "/say 3");

			// Placeholders.
			ctx.getInput().pressKey(InputConstants.KEY_J);
			ctx.waitTicks(2);
			String name = ctx.computeOnClient(mc -> mc.player.getName().getString());
			expect(ctx, "placeholders", base + 9, "/say at 3 -7 by " + name);

			// Type: the chat box opens with the command, nothing is sent.
			ctx.getInput().pressKey(InputConstants.KEY_K);
			ctx.waitTicks(3);
			boolean chat = ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen);
			if (!chat) throw new AssertionError("Ability Keys, Type: the chat box did not open");
			ctx.takeScreenshot("stellar-abilitykeys-1-type");
			expect(ctx, "type sends nothing", base + 9, "/say at 3 -7 by " + name);
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);

			// Off: nothing.
			ctx.runOnClient(mc -> Modules.ABILITY_KEYS.setEnabled(false));
			ctx.waitTicks(12);
			ctx.getInput().pressKey(InputConstants.KEY_R);
			ctx.waitTicks(3);
			expect(ctx, "switched off", base + 9, "/say at 3 -7 by " + name);

			// The editor.
			ctx.setScreen(() -> new com.stellarclient.chat.AbilityKeysScreen(null));
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-abilitykeys-2-editor");
			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> Modules.ABILITY_KEYS.keys.reset());
		}
	}
}
//?}
