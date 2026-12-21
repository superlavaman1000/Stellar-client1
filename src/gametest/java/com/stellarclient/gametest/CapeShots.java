package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.cosmetics.CapeAnimations;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Stardust;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * Capes on your player from behind, for STELLAR_GAMETEST_ONLY=capes: every cape added since Golden Hour and
 * every animated one (STELLAR_CAPES=first_100,molten picks some, by enum name in any case). Animated capes get
 * a second picture a moment later, and it has to differ from the first. Then one animated cape on elytra wings,
 * the earned capes in the wardrobe and the store (not yours, then yours), and animated capes switched off.
 */
final class CapeShots {
	private CapeShots() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("fill -12 99 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 110 12 minecraft:air");
		server.runCommand("tp @a 0 100 0 180 0");
		ctx.runOnClient(mc -> {
			mc.options.fov().set(30);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
		});
		ctx.waitTicks(40);
		String only = System.getenv("STELLAR_CAPES");
		Set<String> pick = only == null || only.isBlank() ? null : Set.of(only.toUpperCase(java.util.Locale.ROOT).split(","));
		List<Cosmetic> capes = new ArrayList<>();
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.CAPE) continue;
			boolean animated = ctx.computeOnClient(mc -> CapeAnimations.animated(c));
			if (pick != null ? pick.contains(c.name()) : animated || c.ordinal() > Cosmetic.GOLDEN_HOUR.ordinal()) capes.add(c);
		}
		if (capes.isEmpty()) throw new AssertionError("No capes to photograph");
		for (Cosmetic c : capes) {
			String name = "cape-" + c.name().toLowerCase(java.util.Locale.ROOT);
			wear(ctx, world, c);
			view(ctx, 180, 14);
			boolean animated = ctx.computeOnClient(mc -> CapeAnimations.animated(c));
			int before = animated ? faceHash(ctx, c) : 0;
			snap(ctx, name + "-back");
			if (animated) {
				ctx.waitTicks(30);
				snap(ctx, name + "-back-later");
				if (faceHash(ctx, c) == before) throw new AssertionError(c.name() + " is animated but its texture didn't change");
			}
			view(ctx, 215, 14);
			snap(ctx, name + "-side");
		}
		// An animated cape on elytra: the wings carry the moving picture too.
		Cosmetic winged = capes.stream().filter(c -> ctx.computeOnClient(mc -> CapeAnimations.animated(c))).findFirst().orElse(null);
		if (winged != null) {
			wear(ctx, world, winged);
			server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
			ctx.waitTicks(6);
			view(ctx, 180, 14);
			snap(ctx, "cape-elytra-" + winged.name().toLowerCase(java.util.Locale.ROOT));
			ctx.waitTicks(30);
			snap(ctx, "cape-elytra-" + winged.name().toLowerCase(java.util.Locale.ROOT) + "-later");
			server.runCommand("clear @a");
			// Switched off, an animated cape holds still.
			ctx.runOnClient(mc -> Modules.COSMETICS.animatedCapes.set(false));
			ctx.waitTicks(4);
			int still = faceHash(ctx, winged);
			ctx.waitTicks(20);
			if (faceHash(ctx, winged) != still) throw new AssertionError("Animated capes are off but " + winged.name() + " still moves");
			snap(ctx, "cape-still-" + winged.name().toLowerCase(java.util.Locale.ROOT));
			ctx.runOnClient(mc -> Modules.COSMETICS.animatedCapes.set(true));
		}
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			mc.options.fov().set(55);
		});
		// Earned capes in the wardrobe and the store: locked with how they're earned, then yours with your number.
		String none = "{\"t\":\"wallet\",\"stardust\":420,\"owned\":[\"SOLITUDE\"],\"earned\":{},\"prices\":{}}";
		String mine = "{\"t\":\"wallet\",\"stardust\":420,\"owned\":[\"SOLITUDE\",\"FIRST_100\",\"STELLAR_TESTER\",\"SUPPORTER\",\"DISCORD_LINKED\"],"
			+ "\"earned\":{\"FIRST_100\":{\"note\":\"#7 of 100\"},\"STELLAR_TESTER\":{},\"SUPPORTER\":{},\"DISCORD_LINKED\":{}},\"prices\":{}}";
		for (String[] step : new String[][] {{"locked", none}, {"mine", mine}}) {
			ctx.runOnClient(mc -> Stardust.receiveForTest(step[1]));
			boolean owned = step[0].equals("mine");
			if (ctx.computeOnClient(mc -> Stardust.owns(Cosmetic.FIRST_100)) != owned) throw new AssertionError("First 100 owned should be " + owned);
			if (ctx.computeOnClient(mc -> Stardust.buy(Cosmetic.FIRST_100))) throw new AssertionError("An earned cape must not be buyable");
			String line = ctx.computeOnClient(mc -> Stardust.earnedLine(Cosmetic.FIRST_100));
			if (!line.startsWith("Earned: ") || line.contains("#7 of 100") != owned) throw new AssertionError("Earned line: " + line);
			for (Cosmetic c : new Cosmetic[] {Cosmetic.FIRST_100, Cosmetic.STELLAR_TESTER, Cosmetic.SUPPORTER, Cosmetic.DISCORD_LINKED}) {
				String id = c.name().toLowerCase(java.util.Locale.ROOT);
				ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(Cosmetic.Slot.CAPE).spin(165));
				ctx.waitTicks(4);
				ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
				ctx.waitTicks(12);
				ctx.takeScreenshot("cape-wardrobe-" + step[0] + "-" + id);
				ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
				ctx.waitTicks(12);
				ctx.takeScreenshot("cape-shop-" + step[0] + "-" + id);
			}
		}
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			Modules.FREELOOK.viewForTest(false, 0, 0);
			Wardrobe.clear();
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(2);
	}

	/** A fingerprint of the cape texture's outside face as it is now. */
	private static int faceHash(ClientGameTestContext ctx, Cosmetic c) {
		return ctx.computeOnClient(mc -> com.stellarclient.cosmetics.CosmeticTextures.faceHashForTest(c));
	}

	private static void wear(ClientGameTestContext ctx, TestSingleplayerContext world, Cosmetic c) {
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			Wardrobe.toggle(c);
		});
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.setYHeadRot(180);
			mc.player.setYBodyRot(180);
			mc.player.yBodyRotO = 180;
		});
		ctx.waitTicks(4);
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, yaw, pitch));
		ctx.waitTicks(6);
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 960));
	}
}
//?}
