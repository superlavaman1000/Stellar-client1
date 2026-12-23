package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.google.gson.JsonParser;
import com.stellarclient.badges.Badges;
import com.stellarclient.chat.ChatTabs;
import com.stellarclient.data.SaveQueue;
import com.stellarclient.map.MapStore;
import com.stellarclient.module.Modules;
import com.stellarclient.stats.StellarStats;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * STELLAR_GAMETEST_ONLY=records: what Stellar remembers in the background. The map follows a changed block without
 * being told to look, and is on disk once you have left the world; statistics are written behind the game's back;
 * and the things that are kept between frames (badges, hidden names, chat lines) still follow every change.
 */
final class RecordsTests {
	private RecordsTests() {
	}

	/** In a world, standing on the ground. */
	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		map(ctx, world);
		badges(ctx);
		streamer(ctx);
		chat(ctx);
		statistics(ctx);
		rules(ctx);
	}

	private static void map(ClientGameTestContext ctx, TestSingleplayerContext world) {
		waitFor(ctx, () -> under() != 0, "the map to scan where you stand", 200);
		int before = ctx.computeOnClient(mc -> under());
		// A big enough patch that the block under the picked column changes whatever the ground is.
		world.getServer().runCommand("execute at @a run fill ~-2 ~-1 ~-2 ~2 ~-1 ~2 minecraft:gold_block");
		waitFor(ctx, () -> under() != before && under() != 0, "the map to show the new blocks", 100);
		System.out.println("[Stellar] ok: the map follows a changed block");
	}

	/** After the world was left: everything seen is on disk and no half-written file is left behind. */
	static void afterLeaving(ClientGameTestContext ctx) {
		// The game waits for its saves on the tick after you left.
		waitFor(ctx, () -> !com.stellarclient.map.MapStore.saving(), "the map to be saved after leaving", 100);
		Path maps = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("maps");
		try (Stream<Path> files = Files.walk(maps)) {
			List<String> names = files.map(p -> p.getFileName().toString()).toList();
			check(names.stream().anyMatch(n -> n.endsWith(".dat")), "the map is saved when you leave");
			check(names.stream().noneMatch(n -> n.endsWith(".tmp")), "no half-written map files are left");
		} catch (IOException e) {
			throw new AssertionError("Couldn't look at the saved maps", e);
		}
	}

	/** A server's rules hold against HUD layouts and No Fog, and your own settings come back afterwards. */
	private static void rules(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			com.stellarclient.module.Module map = Modules.byId("minimap");
			boolean mapWas = map.enabled, fogWas = Modules.NO_FOG.enabled, lavaWas = Modules.NO_FOG.lava.get();
			map.setEnabledQuietly(true);
			Modules.NO_FOG.setEnabledQuietly(true);
			Modules.NO_FOG.lava.set(true);
			com.google.gson.JsonObject withMap = com.stellarclient.hud.HudLayouts.capture();
			check(Modules.NO_FOG.clearsLava(), "No Fog clears lava where nothing forbids it");
			com.stellarclient.data.ServerRules.read(JsonParser.parseString(
				"{\"servers\":[{\"name\":\"Strict\",\"match\":[\"strict.example\"],\"off\":[\"minimap\",\"clear_lava\"]}]}").getAsJsonObject());
			com.stellarclient.data.ServerRules.apply("strict.example", false);
			check(!map.enabled && !Modules.NO_FOG.clearsLava(), "the rules switch the minimap and clear lava off");
			check(com.stellarclient.hud.HudLayouts.capture().getAsJsonObject("minimap").get("enabled").getAsBoolean(), "a layout saved there keeps your minimap on");
			com.stellarclient.hud.HudLayouts.apply(withMap);
			check(!map.enabled, "a loaded layout can't bring a forbidden minimap back");
			com.stellarclient.data.ServerRules.apply("", false);
			check(map.enabled && Modules.NO_FOG.clearsLava(), "both come back after leaving");
			com.stellarclient.data.ServerRules.read(com.stellarclient.data.StellarData.bundled("server-rules.json"));
			map.setEnabledQuietly(mapWas);
			Modules.NO_FOG.setEnabledQuietly(fogWas);
			Modules.NO_FOG.lava.set(lavaWas);
		});
		System.out.println("[Stellar] ok: server rules hold against layouts and No Fog");
	}

	private static void badges(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			String me = mc.getUser().getName();
			Component name = Component.literal("Me");
			rank(me, "\"rank\":\"owner\",\"badges\":[\"founder\"]");
			Component first = Badges.decorate(name, mc.player.getUUID(), me);
			check(first.getString().endsWith(" Me") && first.getString().length() == 5, "a star and a badge stand before your name");
			check(Badges.decorate(name, mc.player.getUUID(), me) == first, "the same name isn't built twice");
			Modules.BADGES.special.set(false);
			check(Badges.decorate(name, mc.player.getUUID(), me).getString().length() == 4, "switching special badges off shows at once");
			Modules.BADGES.special.set(true);
			rank(me, "\"rank\":\"owner\"");
			check(Badges.decorate(name, mc.player.getUUID(), me).getString().length() == 4, "a new badge list shows at once");
			check(Badges.decorate(Component.literal("Other"), mc.player.getUUID(), me).getString().endsWith(" Other"), "a new name shows at once");
			Modules.BADGES.setEnabled(false);
			check(Badges.decorate(name, mc.player.getUUID(), me) == name, "no badges with the module off");
			Modules.BADGES.setEnabled(true);
			Badges.load();
		});
	}

	private static void rank(String player, String entry) {
		Badges.read(JsonParser.parseString("{\"players\":{\"" + player + "\":{" + entry + "}}}").getAsJsonObject());
	}

	private static void streamer(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			String me = mc.getUser().getName();
			var module = Modules.STREAMER;
			module.setEnabled(true);
			module.names.set("Only mine");
			check(module.clean("<" + me + "> hi").equals("<You> hi"), "Streamer Mode hides your name");
			check(module.clean("x" + me + "x").equals("x" + me + "x"), "only whole names are hidden");
			module.names.set("Off");
			check(module.clean("<" + me + "> hi").equals("<" + me + "> hi"), "names are back as soon as the setting is off");
			module.resetToDefaults();
			module.setEnabled(false);
		});
	}

	private static void chat(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Stellar line before"));
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Stellar repeat"));
			int lines = ChatTabs.lineCount;
			for (int i = 0; i < 3; i++) mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Stellar repeat"));
			check(ChatTabs.lineCount == lines, "repeats take the place of the message before (" + lines + " lines, now " + ChatTabs.lineCount + ")");
			check(com.stellarclient.chat.StellarChat.HISTORY.stream().filter(l -> l.text().getString().contains("Stellar repeat")).count() == 1, "the chat history holds the repeated message once");
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Stellar line after"));
			check(ChatTabs.lineCount == lines + 1, "the next message gets its own line");
		});
	}

	private static void statistics(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			Path file = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("queue-test.json");
			for (int i = 0; i <= 50; i++) {
				String text = "{\"n\":" + i + "}";
				SaveQueue.write(file, () -> text);
			}
			check(SaveQueue.flush(5000), "waiting files are written in time");
			try {
				check(Files.readString(file).equals("{\"n\":50}"), "the newest save is the one on disk");
				Files.delete(file);
			} catch (IOException e) {
				throw new AssertionError("Couldn't read the saved file", e);
			}
			StellarStats.save();
		});
	}

	/** The scanned colour of the column you stand on. */
	private static int under() {
		Minecraft mc = Minecraft.getInstance();
		MapStore store = MapStore.get(mc);
		return store == null ? 0 : store.color(mc.player.getBlockX(), mc.player.getBlockZ());
	}

	private static void waitFor(ClientGameTestContext ctx, BooleanSupplier condition, String what, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return;
			ctx.waitTicks(2);
		}
		throw new AssertionError("Timed out waiting for " + what);
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Records: " + what);
		System.out.println("[Stellar] ok: " + what);
	}
}
//?}
