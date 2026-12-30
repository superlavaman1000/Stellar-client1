package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.qol.AutoWalkModule;
import com.stellarclient.qol.BreakReminderModule;
import com.stellarclient.qol.DeathTimerModule;
import com.stellarclient.qol.ItemPickupsModule;
import com.stellarclient.qol.LookAtModule;
import com.stellarclient.qol.SkyClockModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/**
 * STELLAR_GAMETEST_ONLY=qol: Look At, Item Pickups, Inventory Full, Air Timer, Death Timer, World Clock, Light
 * Overlay, Auto Walk, Copy Coordinates, Break Reminder, Background Volume and the anvil line in tooltips. Pictures
 * are qol-*.png. (Copy Coordinates' key isn't pressed: that would replace what is on this computer's clipboard.)
 */
final class QolTests {
	private QolTests() {
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("qol: " + what);
		System.out.println("[Stellar] qol ok: " + what);
	}

	private static void on(ClientGameTestContext ctx, String... ids) {
		ctx.runOnClient(mc -> {
			for (Module m : Modules.all()) if (m instanceof HudModule) m.setEnabledQuietly(false);
			for (String id : ids) Modules.byId(id).setEnabled(true);
		});
	}

	/** Without the toasts for new recipes and advancements, which cover the corner. */
	private static void shot(ClientGameTestContext ctx, String name) {
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		ctx.waitTicks(3);
		ctx.takeScreenshot("qol-" + name);
	}

	private static List<String> look(ClientGameTestContext ctx) {
		ctx.waitTicks(6);
		return ctx.computeOnClient(mc -> ((LookAtModule) Modules.byId("look_at")).textForTest(mc));
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		for (String c : new String[] {"gamemode survival @a", "difficulty peaceful", "time set noon", "weather clear",
			"fill -12 119 -12 12 119 12 minecraft:stone", "fill -12 120 -12 12 126 12 minecraft:air", "tp @a 0.5 120 0.5 180 0", "clear @a"}) server.runCommand(c);
		ctx.waitTicks(30);
		lookAt(ctx, world);
		items(ctx, world);
		light(ctx, world);
		walk(ctx, world);
		texts(ctx);
		sound(ctx);
		air(ctx, world);
		death(ctx, world);
		together(ctx, world);
	}

	private static void lookAt(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		on(ctx, "look_at");
		server.runCommand("setblock 0 121 -2 minecraft:diamond_ore");
		List<String> bare = look(ctx);
		check(bare.equals(List.of("Diamond Ore", "✘ Pickaxe, iron or better")), "a bare hand is the wrong tool: " + bare);
		shot(ctx, "look-ore-hand");
		server.runCommand("give @a minecraft:iron_pickaxe");
		List<String> right = look(ctx);
		check(right.equals(List.of("Diamond Ore", "✔ Pickaxe, iron or better")), "an iron pickaxe is the right one: " + right);
		shot(ctx, "look-ore-pickaxe");
		server.runCommand("setblock 0 121 -2 minecraft:infested_stone");
		check(look(ctx).get(0).equals("Stone"), "an infested block isn't given away");
		server.runCommand("setblock 0 120 -2 minecraft:farmland");
		server.runCommand("setblock 0 121 -2 minecraft:wheat[age=4]");
		ctx.runOnClient(mc -> mc.player.setXRot(12));
		List<String> wheat = look(ctx);
		check(wheat.contains("Grown 57%"), "how far wheat has grown: " + wheat);
		shot(ctx, "look-wheat");
		server.runCommand("setblock 0 121 -2 minecraft:air");
		server.runCommand("setblock 0 120 -2 minecraft:air");
		server.runCommand("summon minecraft:horse 0.5 120 -1.5 {NoAI:1b,Tame:1b,attributes:[{id:\"" + "minecraft:movement_speed"
			+ "\",base:0.25d},{id:\"" + "minecraft:jump_strength" + "\",base:0.7d}]}");
		ctx.runOnClient(mc -> mc.player.setXRot(5));
		ctx.waitTicks(20);
		List<String> horse = look(ctx);
		check(horse.get(0).equals("Horse") && horse.stream().anyMatch(l -> l.endsWith("♥")) && horse.contains("Speed 10.5 blocks/s") && horse.contains("Jump 2.9 blocks"),
			"a horse's health, speed and jump: " + horse);
		shot(ctx, "look-horse");
		server.runCommand("kill @e[type=horse]");
		ctx.waitTicks(5);
		server.runCommand("kill @e[type=item]"); // its leather
		ctx.runOnClient(mc -> mc.player.setXRot(-60));
		check(look(ctx).isEmpty(), "nothing shows when looking at the sky");
	}

	private static void items(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("clear @a");
		on(ctx, "item_pickups", "inventory_full");
		ctx.waitTicks(10);
		server.runCommand("give @a minecraft:dirt 3");
		ctx.waitTicks(10);
		server.runCommand("give @a minecraft:dirt 5");
		server.runCommand("give @a minecraft:golden_apple 2");
		ctx.waitTicks(10);
		List<String> got = ctx.computeOnClient(mc -> ((ItemPickupsModule) Modules.byId("item_pickups")).textForTest());
		check(got.equals(List.of("+8 Dirt", "+2 Golden Apple")), "pickups add up: " + got);
		shot(ctx, "pickups");
		for (int i = 0; i < 9; i++) server.runCommand("item replace entity @a hotbar." + i + " with minecraft:stone");
		for (int i = 0; i < 26; i++) server.runCommand("item replace entity @a inventory." + i + " with minecraft:stone");
		ctx.waitTicks(10);
		var full = (HudModule) Modules.byId("inventory_full");
		check(!ctx.computeOnClient(full::shouldRender), "one free slot is no warning");
		server.runCommand("item replace entity @a inventory.26 with minecraft:stone");
		ctx.waitTicks(10);
		check(ctx.computeOnClient(full::shouldRender), "a full inventory warns");
		shot(ctx, "inventory-full");
		server.runCommand("clear @a");
		ctx.waitTicks(5);
		check(!ctx.computeOnClient(full::shouldRender), "and stops when there's room");
	}

	private static void light(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		on(ctx);
		server.runCommand("fill -12 123 -12 -4 123 12 minecraft:stone"); // a roof on one side
		server.runCommand("setblock 9 120 -9 minecraft:torch");
		ctx.runOnClient(mc -> {
			mc.player.setXRot(35);
			Modules.LIGHT_OVERLAY.setEnabled(true);
		});
		ctx.waitTicks(40);
		int[] day = ctx.computeOnClient(mc -> Modules.LIGHT_OVERLAY.countForTest());
		shot(ctx, "light-day");
		server.runCommand("time set midnight");
		ctx.waitTicks(60);
		int[] night = ctx.computeOnClient(mc -> Modules.LIGHT_OVERLAY.countForTest());
		shot(ctx, "light-night");
		System.out.println("[Stellar] light overlay: day " + day[0] + " now, " + day[1] + " at night; midnight " + night[0] + " now, " + night[1] + " at night");
		check(day[1] > 100, "by day the open floor is marked as spawnable at night");
		check(night[1] == 0 && night[0] >= day[1], "at midnight it is all marked as spawnable now");
		ctx.runOnClient(mc -> Modules.LIGHT_OVERLAY.setEnabled(false));
		server.runCommand("time set noon");
		server.runCommand("fill -12 123 -12 -4 123 12 minecraft:air");
		server.runCommand("setblock 9 120 -9 minecraft:air");
	}

	private static void walk(ClientGameTestContext ctx, TestSingleplayerContext world) {
		AutoWalkModule walk = Modules.AUTO_WALK;
		check(ctx.computeOnClient(mc -> walk.description()).contains("no") && ctx.computeOnClient(mc -> walk.bind().unbound()), "Auto Walk has no key until you set one");
		world.getServer().runCommand("tp @a 0.5 120 10.5 180 0");
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> walk.bind().setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_G)));
		check(ctx.computeOnClient(mc -> walk.description()).startsWith("Press G "), "the description names the key that is set");
		double from = ctx.computeOnClient(mc -> mc.player.getZ());
		ctx.getInput().pressKey(InputConstants.KEY_G);
		ctx.waitTicks(30);
		double to = ctx.computeOnClient(mc -> mc.player.getZ());
		check(from - to > 3, "it walks by itself (" + (from - to) + " blocks)");
		shot(ctx, "auto-walk");
		ctx.getInput().pressKey(InputConstants.KEY_G);
		ctx.waitTicks(10);
		double stop = ctx.computeOnClient(mc -> mc.player.getZ());
		ctx.waitTicks(10);
		check(Math.abs(stop - ctx.computeOnClient(mc -> mc.player.getZ())) < 0.01 && !walk.walking(), "and stops");
		ctx.runOnClient(mc -> walk.bind().setKey(InputConstants.UNKNOWN));
	}

	private static void texts(ClientGameTestContext ctx) {
		check(SkyClockModule.clock(0, true).equals("06:00") && SkyClockModule.clock(18000, true).equals("00:00") && SkyClockModule.clock(6000, false).equals("12:00 PM"), "the world's clock");
		check(SkyClockModule.until(12542 - 200).equals("night in 0:10") && SkyClockModule.until(23460 - 1300).equals("morning in 1:05") && SkyClockModule.until(23999).equals("night in 10:27"), "until night and morning");
		check(SkyClockModule.moon(0).equals("Full moon") && SkyClockModule.moon(4 * 24000L + 5).equals("New moon"), "the moon's phase");
		check(BreakReminderModule.length(45 * 60).equals("45 minutes") && BreakReminderModule.length(3600).equals("1 hour") && BreakReminderModule.length(8100).equals("2 hours 15 minutes"), "how long you've played");
		String at = ctx.computeOnClient(mc -> Modules.COPY_COORDINATES.text(mc) + "|" + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ());
		check(at.split("\\|")[0].equals(at.split("\\|")[1]), "the coordinates to copy: " + at);
		boolean anvil = ctx.computeOnClient(mc -> {
			var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
			boolean fresh = tooltip(mc, stack).stream().noneMatch(l -> l.startsWith("Anvil:"));
			stack.set(net.minecraft.core.component.DataComponents.REPAIR_COST, 7);
			return fresh && tooltip(mc, stack).contains("Anvil: +7 levels from earlier work");
		});
		check(anvil, "what earlier anvil work costs, in the tooltip");
	}

	private static List<String> tooltip(Minecraft mc, net.minecraft.world.item.ItemStack stack) {
		return net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, stack).stream().map(net.minecraft.network.chat.Component::getString).toList();
	}

	private static void sound(ClientGameTestContext ctx) {
		String gains = ctx.computeOnClient(mc -> {
			if (org.lwjgl.openal.ALC10.alcGetCurrentContext() == 0) return null; // no sound on this computer
			var m = Modules.BACKGROUND_VOLUME;
			float before = org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN);
			for (int i = 0; i < 12; i++) m.step(mc, 0.2f);
			float quiet = org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN);
			for (int i = 0; i < 12; i++) m.step(mc, 1);
			float after = org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN);
			if (Math.abs(before - after) > 0.001f || Math.abs(quiet - before * 0.2f) > 0.001f) throw new AssertionError("volume " + before + " -> " + quiet + " -> " + after);
			return before + " -> " + quiet + " -> " + after;
		});
		check(true, "the volume goes down and comes back: " + gains);
	}

	private static void air(ClientGameTestContext ctx, TestSingleplayerContext world) {
		on(ctx, "air_timer");
		var timer = (HudModule) Modules.byId("air_timer");
		check(!ctx.computeOnClient(timer::shouldRender), "no air timer on land");
		world.getServer().runCommand("fill -1 120 7 1 123 9 minecraft:glass hollow");
		world.getServer().runCommand("fill 0 120 8 0 122 8 minecraft:water");
		world.getServer().runCommand("tp @a 0.5 120 8.5 180 0");
		ctx.waitTicks(50);
		check(ctx.computeOnClient(timer::shouldRender), "it counts under water");
		shot(ctx, "air");
		world.getServer().runCommand("fill -1 120 7 1 123 9 minecraft:air");
		world.getServer().runCommand("tp @a 0.5 120 0.5 180 0");
		ctx.waitTicks(20);
	}

	private static void death(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		on(ctx, "death_timer");
		server.runCommand("spawnpoint @a 10 120 10"); // away from where it dies
		DeathTimerModule timer = (DeathTimerModule) Modules.byId("death_timer");
		server.runCommand("clear @a");
		ctx.waitTicks(10);
		die(ctx, server);
		check(timer.ticksLeft() == 0, "dying with nothing starts no timer");
		server.runCommand("tp @a 0.5 120 0.5 180 0");
		server.runCommand("give @a minecraft:diamond 5");
		ctx.waitTicks(20);
		die(ctx, server);
		int left = timer.ticksLeft();
		check(left > 5500 && left < DeathTimerModule.LIFE, "dying with items does: " + left);
		server.runCommand("tp @a 0.5 120 11.5 180 0");
		server.runCommand("give @a minecraft:compass");
		ctx.waitTicks(10);
		check(timer.ticksLeft() > 0, "a starter item doesn't end it");
		shot(ctx, "death-timer");
		server.runCommand("tp @a 0.5 120 1.5 180 0");
		ctx.waitTicks(90);
		check(timer.ticksLeft() == 0, "it's done once you're back at the spot");
		// kept (or handed back) your things: nothing to go back for
		server.runCommand("clear @a");
		server.runCommand("give @a minecraft:diamond 5");
		ctx.waitTicks(10);
		server.runCommand("kill @a");
		ctx.waitTicks(15);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(5);
		server.runCommand("give @a minecraft:diamond 5");
		ctx.waitTicks(20);
		check(timer.ticksLeft() == 0, "no timer when you still have items after respawning");
		server.runCommand("tp @a 0.5 120 0.5 180 0");
		ctx.waitTicks(20);
	}

	private static void die(ClientGameTestContext ctx, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server) {
		server.runCommand("kill @a");
		ctx.waitTicks(15);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(60);
		ctx.setScreen(() -> null);
	}

	/** Everything at once, as a player would have it, and the menu's cards. */
	private static void together(ClientGameTestContext ctx, TestSingleplayerContext world) {
		on(ctx, "fps", "look_at", "item_pickups", "sky_clock", "inventory_full", "death_timer");
		world.getServer().runCommand("setblock 0 121 -2 minecraft:gold_ore");
		ctx.runOnClient(mc -> {
			mc.player.setXRot(0);
			((SkyClockModule) Modules.byId("sky_clock")).moon.set(true);
		});
		ctx.waitTicks(10);
		world.getServer().runCommand("give @a minecraft:oak_log 12");
		world.getServer().runCommand("give @a minecraft:ender_pearl 3");
		ctx.waitTicks(10);
		shot(ctx, "together");
		ctx.setScreen(() -> new com.stellarclient.gui.StellarMenuScreen(Modules.byId("look_at")));
		ctx.waitTicks(20);
		shot(ctx, "menu-look-at");
		ctx.setScreen(() -> new com.stellarclient.gui.StellarMenuScreen(null).openGroup("alerts"));
		ctx.waitTicks(20);
		shot(ctx, "menu-alerts");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
	}
}
//?} else {
/*final class QolTests {
}
*///?}
