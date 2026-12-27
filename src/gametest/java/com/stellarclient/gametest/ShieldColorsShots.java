package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.ShieldColorsModule;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * STELLAR_GAMETEST_ONLY=shieldcolors: Shield Colors. Your own shield ready, raising, blocking, disabled, fading
 * back and in grey, a banner shield, the hotbar, third person; and another player's (a server-side bot) shield
 * turning red the moment an axe hit disables it, confirmed by the server, and green again once it works.
 * Screenshots: stellar-shieldcolors-*.
 */
final class ShieldColorsShots {
	private ShieldColorsShots() {
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of("stellar-shieldcolors-" + name).withSize(1280, 720));
	}

	private static int ownTint(Minecraft mc) {
		ShieldColorsModule.beginHand(mc.player.getOffhandItem());
		int t = Modules.SHIELD_COLORS.tint();
		ShieldColorsModule.endHand();
		return t;
	}

	private static int botTint(Minecraft mc) {
		Player p = ShieldFixTests.remote(mc);
		ShieldColorsModule.beginHeld(p.getId(), p.getOffhandItem());
		int t = Modules.SHIELD_COLORS.tint();
		ShieldColorsModule.endHeld();
		return t;
	}

	private static void expect(String what, int got, int want) {
		if (got != want) throw new AssertionError("Shield Colors, " + what + ": " + Integer.toHexString(got) + " instead of " + Integer.toHexString(want));
		System.out.println("[shieldcolors] " + what + " ok " + Integer.toHexString(got));
	}

	static void run(ClientGameTestContext ctx) {
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(40);
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("gamemode survival @a");
			server.runCommand("fill -8 99 -12 8 99 8 minecraft:smooth_stone");
			server.runCommand("fill -8 100 -12 8 110 8 minecraft:air");
			server.runCommand("fill -8 100 -9 8 105 -9 minecraft:light_gray_concrete");
			server.runCommand("effect give @a minecraft:resistance infinite 4 true");
			server.runCommand("tp @a 0.5 100 0.5 180 0");
			server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
			server.runCommand("item replace entity @a hotbar.0 with minecraft:shield");
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> {
				mc.player.setYRot(180);
				mc.player.setXRot(8);
				mc.player.setYHeadRot(180);
				mc.player.getInventory().setSelectedSlot(1);
			});

			// 1. The module: on by default for your own shield, other players' off (a fair-play default).
			String setup = ctx.computeOnClient(mc -> {
				StringBuilder wrong = new StringBuilder();
				ShieldColorsModule m = Modules.SHIELD_COLORS;
				if (Modules.byId("shield_colors") != m) wrong.append("not registered; ");
				if (!m.enabled) wrong.append("not on by default; ");
				if (m.others.defaultValue()) wrong.append("other players' shields on by default; ");
				m.others.set(false); // the test reset turns it on (classic): off for your own shield first
				if (m.category() != com.stellarclient.module.Category.PVP) wrong.append("not in PvP; ");
				if (ShieldColorsModule.EXTERNAL) wrong.append("thinks ShieldStatus is installed; ");
				return wrong.toString();
			});
			if (!setup.isEmpty()) throw new AssertionError("Shield Colors setup: " + setup);

			// 2. Your shield: ready, raising, blocking, disabled.
			ctx.waitTicks(5);
			expect("own ready", ctx.computeOnClient(ShieldColorsShots::ownTint), 0xFF00FF00);
			snap(ctx, "1-own-ready");
			ctx.runOnClient(mc -> {
				Modules.SHIELD_COLORS.raisingOn.set(true);
				Modules.SHIELD_COLORS.blockingOn.set(true);
			});
			ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.waitTicks(2);
			expect("own raising", ctx.computeOnClient(ShieldColorsShots::ownTint), 0xFFFFFF00);
			snap(ctx, "2-own-raising");
			ctx.waitTicks(10);
			expect("own blocking", ctx.computeOnClient(ShieldColorsShots::ownTint), 0xFF3FA9FF);
			snap(ctx, "3-own-blocking");
			ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.runOnClient(mc -> mc.player.getCooldowns().addCooldown(mc.player.getOffhandItem(), 100));
			ctx.waitTicks(2);
			expect("own disabled", ctx.computeOnClient(ShieldColorsShots::ownTint), 0xFFFF0000);
			snap(ctx, "4-own-disabled");

			// 3. Fading back: halfway through the cooldown it is between red and green.
			ctx.runOnClient(mc -> Modules.SHIELD_COLORS.fade.set(true));
			ctx.waitTicks(48);
			int half = ctx.computeOnClient(ShieldColorsShots::ownTint);
			int r = (half >> 16) & 0xFF, g = (half >> 8) & 0xFF;
			if (r < 70 || r > 190 || g < 70 || g > 190) throw new AssertionError("Shield Colors, fade halfway: " + Integer.toHexString(half));
			System.out.println("[shieldcolors] fade halfway ok " + Integer.toHexString(half));
			snap(ctx, "5-own-fading");
			ctx.waitTicks(60);
			expect("own ready again", ctx.computeOnClient(ShieldColorsShots::ownTint), 0xFF00FF00);

			// 4. Grey texture, ready and disabled; the hotbar (slot 1 holds a shield) shows the same.
			ctx.runOnClient(mc -> {
				Modules.SHIELD_COLORS.fade.set(false);
				Modules.SHIELD_COLORS.grey.set(true);
			});
			ctx.waitTicks(3);
			snap(ctx, "6-grey-ready");
			ctx.runOnClient(mc -> mc.player.getCooldowns().addCooldown(mc.player.getOffhandItem(), 200));
			ctx.waitTicks(3);
			snap(ctx, "7-grey-disabled-hotbar");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(5);
			snap(ctx, "8-grey-disabled-third-person");
			ctx.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				Modules.SHIELD_COLORS.grey.set(false);
			});

			// 5. A shield with a banner: the patterns take the colour too.
			server.runCommand("item replace entity @a weapon.offhand with minecraft:shield[minecraft:base_color=\"blue\",minecraft:banner_patterns=[{pattern:\"minecraft:stripe_center\",color:\"white\"},{pattern:\"minecraft:border\",color:\"yellow\"}]]");
			ctx.waitTicks(5);
			snap(ctx, "9-banner-disabled");
			ctx.runOnClient(mc -> mc.player.getCooldowns().removeCooldown(mc.player.getCooldowns().getCooldownGroup(mc.player.getOffhandItem())));
			ctx.waitTicks(3);
			snap(ctx, "10-banner-ready");
			server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
			server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_axe");
			ctx.runOnClient(mc -> {
				Modules.SHIELD_COLORS.raisingOn.set(false);
				Modules.SHIELD_COLORS.blockingOn.set(false);
				Modules.SHIELD_COLORS.others.set(true);
				mc.player.getInventory().setSelectedSlot(0);
			});
			server.runCommand("item replace entity @a hotbar.0 with minecraft:netherite_axe");

			// 6. Another player blocking: green; an axe hit turns it red at once, the server confirms, green again later.
			server.runOnServer(s -> ShieldFixTests.spawnBot(s, new Vec3(0.5, 100, -2.0)));
			ctx.waitTicks(20);
			server.runOnServer(s -> {
				ShieldFixTests.bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
				ShieldFixTests.bot.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			});
			ctx.waitTicks(5);
			server.runOnServer(s -> ShieldFixTests.bot.startUsingItem(InteractionHand.OFF_HAND));
			ctx.waitTicks(30);
			expect("other ready", ctx.computeOnClient(ShieldColorsShots::botTint), 0xFF00FF00);
			snap(ctx, "11-other-blocking-ready");
			String hit = ctx.computeOnClient(mc -> {
				Player p = ShieldFixTests.remote(mc);
				mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition().add(0, -0.4, 0));
				mc.gameMode.attack(mc.player, p);
				return Modules.SHIELD_COLORS.downState(p) + " " + Integer.toHexString(botTint(mc));
			});
			if (!hit.equals("guessed ffff0000")) throw new AssertionError("Shield Colors, other right after the axe hit: " + hit);
			System.out.println("[shieldcolors] other right after the hit ok " + hit);
			ctx.waitTicks(10);
			String confirmed = ctx.computeOnClient(mc -> Modules.SHIELD_COLORS.downState(ShieldFixTests.remote(mc)) + " " + Integer.toHexString(botTint(mc)));
			if (!confirmed.equals("down ffff0000")) throw new AssertionError("Shield Colors, other after the server's answer: " + confirmed);
			System.out.println("[shieldcolors] other confirmed ok " + confirmed);
			snap(ctx, "12-other-disabled");
			ctx.runOnClient(mc -> Modules.SHIELD_COLORS.fade.set(true));
			ctx.waitTicks(40);
			snap(ctx, "13-other-fading");
			ctx.waitTicks(70);
			server.runOnServer(s -> ShieldFixTests.bot.startUsingItem(InteractionHand.OFF_HAND));
			ctx.waitTicks(10);
			String after = ctx.computeOnClient(mc -> Modules.SHIELD_COLORS.downState(ShieldFixTests.remote(mc)) + " " + Integer.toHexString(botTint(mc)));
			if (!after.equals("up ff00ff00")) throw new AssertionError("Shield Colors, other after the cooldown: " + after);
			System.out.println("[shieldcolors] other after the cooldown ok " + after);
			snap(ctx, "14-other-ready-again");

			// 7. Others switched off: their shield stays as it is.
			ctx.runOnClient(mc -> Modules.SHIELD_COLORS.others.set(false));
			expect("other with others off", ctx.computeOnClient(ShieldColorsShots::botTint), -1);
			server.runOnServer(ShieldFixTests::removeBot);
			ctx.waitTicks(5);
		}
	}
}
//?}
