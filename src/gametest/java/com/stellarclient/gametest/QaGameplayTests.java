package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.CombatTracker;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Gameplay QA for STELLAR_GAMETEST_ONLY=qa: PvP, visuals and camera, movement, death waypoints, the maps and
 * waypoints, and Combat Hub practice, each exercised for real in a world. STELLAR_QA=pvp,visuals,... picks
 * sections. Every check prints "[QA] PASS" or "[QA] FAIL" and the run fails at the end if any check failed.
 */
final class QaGameplayTests {
	private static final List<String> FAILED = new ArrayList<>();

	private QaGameplayTests() {
	}

	static void run(ClientGameTestContext ctx) {
		String only = System.getenv("STELLAR_QA");
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(40);
			if (want(only, "pvp")) section("pvp", () -> pvp(ctx, world));
			if (want(only, "visuals")) section("visuals", () -> visuals(ctx, world));
			if (want(only, "move")) section("move", () -> movement(ctx, world));
			if (want(only, "map")) section("map", () -> maps(ctx, world));
			if (want(only, "death")) section("death", () -> death(ctx, world));
			ctx.runOnClient(StellarClientGameTest::resetAll);
		}
		if (want(only, "practice")) section("practice", () -> practice(ctx));
		System.out.println("[QA] DONE, " + FAILED.size() + " failed: " + FAILED);
		if (!FAILED.isEmpty()) throw new AssertionError("QA failures: " + FAILED);
	}

	private static boolean want(String only, String name) {
		return only == null || only.isBlank() || List.of(only.split(",")).contains(name);
	}

	private static void section(String name, Runnable body) {
		System.out.println("[QA] ===== " + name);
		try {
			body.run();
		} catch (Throwable t) {
			fail(name + " (section aborted)", t.toString());
			t.printStackTrace();
		}
	}

	private static void check(String name, boolean ok, Object detail) {
		if (ok) System.out.println("[QA] PASS " + name + ": " + detail);
		else fail(name, String.valueOf(detail));
	}

	private static void fail(String name, String detail) {
		System.out.println("[QA] FAIL " + name + ": " + detail);
		FAILED.add(name);
	}

	private static boolean waitFor(ClientGameTestContext ctx, BooleanSupplier condition, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return true;
			ctx.waitTick();
		}
		return false;
	}

	private static void arena(TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("effect clear @a");
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("fill -12 99 -16 12 99 12 minecraft:grass_block");
		world.getServer().runCommand("fill -12 100 -16 12 110 12 minecraft:air");
		world.getServer().runCommand("kill @e[type=!minecraft:player]");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
	}

	private static <T extends Entity> T nearest(Minecraft mc, Class<T> type) {
		var list = mc.level.getEntitiesOfClass(type, mc.player.getBoundingBox().inflate(16));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static void attack(ClientGameTestContext ctx) {
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	// ------------------------------------------------------------------ PvP

	private static void pvp(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		ctx.waitTicks(10);

		// Falling or burning isn't a fight: no fight starts, so Insights has nothing to report ("Fight vs ?: 0 hits").
		for (int i = 0; i < 2; i++) {
			world.getServer().runCommand("damage @a 1 minecraft:fall");
			ctx.waitTicks(12);
		}
		boolean fallFight = ctx.computeOnClient(mc -> CombatTracker.inFight());
		check("fall damage starts no fight", !fallFight, "inFight=" + fallFight);

		// Custom Crosshair: every style, then the target colour on a mob.
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR.setEnabled(true);
			mc.player.setXRot(0);
		});
		for (String style : Modules.CROSSHAIR.style.options()) {
			ctx.runOnClient(mc -> Modules.CROSSHAIR.style.set(style));
			ctx.waitTicks(2);
			ctx.takeScreenshot("qa-crosshair-" + style.toLowerCase(java.util.Locale.ROOT));
		}
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR.style.set("Cross");
			Modules.CROSSHAIR.centerDot.set(true);
			Modules.CROSSHAIR.dynamic.set(true);
			Modules.CROSSHAIR.thirdPerson.set(true);
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-crosshair-third-person");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

		world.getServer().runCommand("summon minecraft:zombie 0 100 -2.6 {NoAI:1b,PersistenceRequired:1b,Rotation:[0f,0f],Health:20f,CustomName:'Target',CustomNameVisible:1b}");
		ctx.runOnClient(mc -> mc.player.setXRot(18));
		ctx.waitTicks(10);
		boolean onTarget = ctx.computeOnClient(mc -> mc.crosshairPickEntity instanceof LivingEntity);
		check("crosshair aims at the zombie", onTarget, "crosshairPickEntity");
		ctx.takeScreenshot("qa-crosshair-on-target");

		// A real fight: Crosshair Indicators, Hit Effects, Hit Color, Damage Indicators, Kill Effects all on.
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("effect give @a minecraft:resistance 600 4 true");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR.setEnabled(false);
			Modules.CROSSHAIR_INDICATORS.setEnabled(true);
			Modules.HIT_EFFECTS.setEnabled(true);
			Modules.HIT_EFFECTS.particles.set("Sparks");
			Modules.HIT_COLOR.setEnabled(true);
			Modules.DAMAGE_INDICATORS.setEnabled(true);
			Modules.KILL_EFFECTS.setEnabled(true);
		});
		ctx.waitTicks(25);
		int combo0 = ctx.computeOnClient(mc -> CombatTracker.combo());
		// Something else hurt it just before (like fire): your hit lands inside its invulnerable time, with no new
		// hurt animation, and must still count.
		world.getServer().runCommand("damage @e[type=minecraft:zombie,limit=1] 1 minecraft:on_fire");
		ctx.waitTicks(2);
		attack(ctx);
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-fight-1-hit");
		String afterHit = ctx.computeOnClient(mc -> CombatTracker.combo() + " " + Modules.DAMAGE_INDICATORS.showing() + " " + CombatTracker.lastReach(5000));
		check("hit landed: combo, damage number, reach", afterHit.split(" ")[0].equals(String.valueOf(combo0 + 1))
			&& !afterHit.split(" ")[1].equals("0") && !afterHit.split(" ")[2].startsWith("-"), afterHit);
		check("hit colour tint applied", ctx.computeOnClient(mc -> (Modules.HIT_COLOR.tint() & 0xFFFFFF) == (Modules.HIT_COLOR.color.get() & 0xFFFFFF)), "tint");
		boolean killed = false;
		for (int i = 0; i < 8 && !killed; i++) {
			ctx.waitTicks(13);
			attack(ctx);
			ctx.waitTicks(2);
			killed = ctx.computeOnClient(mc -> {
				var z = nearest(mc, net.minecraft.world.entity.monster.zombie.Zombie.class);
				return z == null || z.isDeadOrDying();
			});
		}
		ctx.waitTicks(2);
		ctx.takeScreenshot("qa-fight-2-kill");
		check("zombie killed by real hits", killed, "after hits");
		int streak = ctx.computeOnClient(mc -> CombatTracker.killStreak());
		check("kill counted (kill streak)", streak >= 1, "streak " + streak);
		ctx.waitTicks(20);

		// Combat Tracker: taking a hit arms the hurt arc and ends the combo.
		waitFor(ctx, () -> !CombatTracker.inFight(), 300); // the fight with the first zombie times out
		world.getServer().runCommand("summon minecraft:zombie 3 100 0 {PersistenceRequired:1b,Silent:1b}");
		boolean hurt = waitFor(ctx, () -> Minecraft.getInstance().player.hurtTime > 0, 200);
		ctx.waitTicks(1);
		ctx.takeScreenshot("qa-fight-3-hurt-arc");
		check("hurt by a zombie: combo reset", hurt && ctx.computeOnClient(mc -> CombatTracker.combo()) == 0, "hurt=" + hurt);
		boolean mobFight = ctx.computeOnClient(mc -> CombatTracker.inFight());
		check("hit by a zombie starts a fight", mobFight, "inFight=" + mobFight);
		world.getServer().runCommand("kill @e[type=minecraft:zombie]");

		// Totem pops on nametags: a mannequin pops a totem; its nametag shows -1.
		world.getServer().runCommand("summon minecraft:mannequin 0 100 -4 {Tags:[\"qa_pop\"],CustomName:'Popper',CustomNameVisible:1b,Rotation:[0f,0f],equipment:{offhand:{id:\"minecraft:totem_of_undying\",count:1}}}");
		ctx.runOnClient(mc -> mc.player.setXRot(-12));
		ctx.waitTicks(10);
		world.getServer().runCommand("damage @e[tag=qa_pop,limit=1] 500 minecraft:generic");
		ctx.waitTicks(10);
		String pops = ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e.entityTags().contains("qa_pop") || e.getType() == net.minecraft.world.entity.EntityTypes.MANNEQUIN) {
					return CombatTracker.totemPops(e) + " " + Modules.NAMETAG_POPS.decorate(e, e.getDisplayName()).getString();
				}
			}
			return "no mannequin";
		});
		ctx.takeScreenshot("qa-nametag-pops");
		check("totem pop counted on nametag", pops.startsWith("1 ") && pops.endsWith("-1"), pops);
		world.getServer().runCommand("kill @e[tag=qa_pop]");

		// Bow Charge as a bar, and nothing once the arrow is gone.
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:bow");
		world.getServer().runCommand("give @a minecraft:arrow 4");
		ctx.runOnClient(mc -> {
			Modules.CROSSHAIR_INDICATORS.setEnabled(false);
			Modules.BOW_CHARGE.style.set("Bar");
			mc.player.setXRot(-5);
		});
		ctx.waitTicks(3);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(12);
		ctx.takeScreenshot("qa-bow-bar-half");
		float half = ctx.computeOnClient(mc -> com.stellarclient.pvp.BowChargeModule.charge(mc.player, 0));
		ctx.waitTicks(14);
		ctx.takeScreenshot("qa-bow-bar-full");
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(3);
		check("bow bar charges", half > 0.2f && half < 1f, half);
		// Crossbow loading counts too.
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:crossbow");
		ctx.runOnClient(mc -> Modules.BOW_CHARGE.style.set("Ring"));
		ctx.waitTicks(3);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(10);
		float xbow = ctx.computeOnClient(mc -> com.stellarclient.pvp.BowChargeModule.charge(mc.player, 0));
		ctx.takeScreenshot("qa-crossbow-ring");
		ctx.waitTicks(20);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(3);
		float loaded = ctx.computeOnClient(mc -> com.stellarclient.pvp.BowChargeModule.charge(mc.player, 0));
		check("crossbow loading shows, loaded shows none", xbow > 0 && xbow < 1 && loaded < 0, xbow + " / " + loaded);

		// PvP Optimizer: your own shield green while ready, red on cooldown; lowered fire; smaller totem pop.
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		ctx.waitTicks(3);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(8);
		ctx.takeScreenshot("qa-shield-ready");
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.runOnClient(mc -> mc.player.getCooldowns().addCooldown(mc.player.getOffhandItem(), 100));
		ctx.waitTicks(2);
		ctx.takeScreenshot("qa-shield-disabled");
		int tint = ctx.computeOnClient(mc -> {
			com.stellarclient.pvp.PvpOptimizerModule.beginHand(mc.player.getOffhandItem());
			int t = Modules.PVP_OPTIMIZER.shieldTint();
			com.stellarclient.pvp.PvpOptimizerModule.endHand();
			return t;
		});
		check("own shield red while disabled", tint == com.stellarclient.pvp.PvpOptimizerModule.DISABLED, Integer.toHexString(tint));

		// Fire (set on the server, Fire Resistance so it doesn't hurt): vanilla height, lowered 30% and 60%.
		world.getServer().runCommand("effect give @a minecraft:fire_resistance 60 0 true");
		ctx.runOnClient(mc -> {
			Modules.PVP_OPTIMIZER.fireLower.set(0.0);
			var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
			mc.getSingleplayerServer().execute(() -> sp.setRemainingFireTicks(400));
		});
		ctx.waitTicks(6);
		// The flames are animated and some frames are much lower than others, so take a few frames per height.
		for (int pct : new int[] {0, 30, 60}) {
			ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.fireLower.set((double) pct));
			for (int frame = 0; frame < 3; frame++) {
				ctx.waitTicks(5);
				ctx.takeScreenshot("qa-fire-" + pct + "-" + frame);
			}
		}
		ctx.runOnClient(mc -> Modules.PVP_OPTIMIZER.fireLower.set(30.0));
		boolean burning = ctx.computeOnClient(mc -> mc.player.isOnFire());
		check("on fire for the fire overlay check", burning, burning);
		ctx.runOnClient(mc -> {
			var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
			mc.getSingleplayerServer().execute(sp::clearFire);
		});
		// Your own totem pop: a lethal hit with a totem in hand, the pop animation at 45%.
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
		world.getServer().runCommand("effect clear @a");
		ctx.waitTicks(25);
		ctx.runOnClient(mc -> {
			var server = mc.getSingleplayerServer();
			var sp = server.getPlayerList().getPlayer(mc.player.getUUID());
			server.execute(() -> sp.hurtServer(sp.level(), sp.damageSources().generic(), 500));
		});
		ctx.waitTicks(12);
		ctx.takeScreenshot("qa-totem-pop-45");
		int myPops = ctx.computeOnClient(mc -> CombatTracker.totemPops(mc.player));
		check("own totem pop counted", myPops == 1, myPops);
		world.getServer().runCommand("effect clear @a");
		world.getServer().runCommand("effect give @a minecraft:resistance 600 4 true");

		// Potion Alerts: a good effect warns, a bad one doesn't with "Only good effects".
		world.getServer().runCommand("effect give @a minecraft:slowness 5 0");
		world.getServer().runCommand("effect give @a minecraft:strength 6 1");
		boolean strength = waitFor(ctx, () -> com.stellarclient.social.Notifications.showing("Strength II is ending"), 80);
		boolean slowness = ctx.computeOnClient(mc -> com.stellarclient.social.Notifications.showing("Slowness"));
		ctx.takeScreenshot("qa-potion-alert");
		check("potion alert for Strength II, none for Slowness", strength && !slowness, strength + " " + slowness);

		// PvP Engine: a preset tunes the others; a hand change makes it Custom.
		ctx.runOnClient(mc -> Modules.PVP_ENGINE.preset.set("Extreme FPS"));
		ctx.waitTicks(3);
		String tuned = ctx.computeOnClient(mc -> Modules.PVP_ENGINE.enabled + " " + Modules.PVP_ENGINE.hitParticles.get() + " " + Modules.PVP_OPTIMIZER.totemPop.get()
			+ " " + Modules.TWEAKS.maxParticles.get());
		ctx.runOnClient(mc -> Modules.PVP_ENGINE.hitParticles.set(60.0));
		ctx.waitTicks(3);
		String custom = ctx.computeOnClient(mc -> Modules.PVP_ENGINE.preset.get());
		check("PvP Engine preset applies and turns Custom on a hand change", tuned.equals("true 0.0 0.0 500.0") && custom.equals("Custom"), tuned + " / " + custom);
		ctx.runOnClient(mc -> {
			Modules.PVP_ENGINE.resetToDefaults();
			Modules.PVP_OPTIMIZER.resetToDefaults();
			Modules.TWEAKS.resetToDefaults();
		});
		ctx.runOnClient(mc -> {
			Modules.HIT_EFFECTS.setEnabled(false);
			Modules.HIT_COLOR.setEnabled(false);
			Modules.DAMAGE_INDICATORS.setEnabled(false);
			Modules.KILL_EFFECTS.setEnabled(false);
			Modules.CROSSHAIR.resetToDefaults();
			Modules.BOW_CHARGE.resetToDefaults();
		});
		world.getServer().runCommand("effect clear @a");
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("gamemode creative @a");
	}

	// ------------------------------------------------------------------ visuals and camera

	private static void visuals(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		ctx.waitTicks(10);
		// Camera: custom FOV, steady FOV while sprinting, strafe roll.
		float base = ctx.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFov());
		ctx.runOnClient(mc -> {
			Modules.CAMERA.setEnabled(true);
			Modules.CAMERA.fov.set(130.0);
		});
		ctx.waitTicks(3);
		float wide = ctx.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFov());
		ctx.takeScreenshot("qa-camera-fov-130");
		check("custom FOV 130", Math.abs(wide - 130) < 2, base + " -> " + wide);
		ctx.runOnClient(mc -> {
			Modules.CAMERA.fov.set(0.0);
			Modules.CAMERA.fovChanges.set("None");
			Modules.CAMERA.roll.set(6.0);
			mc.player.setYRot(180);
		});
		world.getServer().runCommand("effect give @a minecraft:speed 30 3");
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
		ctx.waitTicks(20);
		float sprintFov = ctx.computeOnClient(mc -> mc.gameRenderer.mainCamera().getFov());
		boolean sprinting = ctx.computeOnClient(mc -> mc.player.isSprinting());
		ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		check("FOV changes None keeps FOV steady while sprinting with Speed", sprinting && Math.abs(sprintFov - base) < 0.5, base + " vs " + sprintFov + " sprinting=" + sprinting);
		ctx.getInput().holdKey(InputConstants.KEY_D);
		ctx.waitTicks(10);
		float roll = ctx.computeOnClient(mc -> Modules.CAMERA.rollDegrees());
		ctx.takeScreenshot("qa-camera-roll");
		ctx.getInput().releaseKey(InputConstants.KEY_D);
		check("camera rolls while strafing", Math.abs(roll) > 1, roll);
		world.getServer().runCommand("effect clear @a");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.runOnClient(mc -> Modules.CAMERA.resetToDefaults());
		ctx.waitTicks(10);

		// Zoom with a waypoint marker and damage number in view: markers stay on their spot while zoomed.
		ctx.runOnClient(mc -> {
			Waypoints.add(mc, "QA Zoom", 0, 100, -30);
			mc.player.setXRot(0);
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-zoom-0-marker");
		ctx.getInput().holdKey(InputConstants.KEY_C);
		ctx.waitTicks(15);
		ctx.takeScreenshot("qa-zoom-1-marker-zoomed");
		double z = ctx.computeOnClient(mc -> Modules.ZOOM.current());
		ctx.getInput().releaseKey(InputConstants.KEY_C);
		ctx.waitTicks(10);
		check("zoom reaches 4x", Math.abs(z - 4) < 0.2, z);
		ctx.runOnClient(mc -> Waypoints.remove(mc, "QA Zoom"));

		// Fullbright in a dark, closed room at midnight.
		world.getServer().runCommand("time set midnight");
		world.getServer().runCommand("fill -4 99 -8 4 104 2 minecraft:stone hollow");
		world.getServer().runCommand("setblock 0 100 -6 minecraft:oak_log");
		ctx.waitTicks(20);
		ctx.takeScreenshot("qa-fullbright-off");
		ctx.runOnClient(mc -> Modules.FULLBRIGHT.setEnabled(true));
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-fullbright-100");
		ctx.runOnClient(mc -> Modules.FULLBRIGHT.strength.set(40.0));
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-fullbright-40");
		ctx.runOnClient(mc -> Modules.FULLBRIGHT.resetToDefaults());
		world.getServer().runCommand("fill -4 99 -8 4 104 2 minecraft:air");
		world.getServer().runCommand("fill -12 99 -16 12 99 12 minecraft:grass_block");
		world.getServer().runCommand("time set noon");

		// No Fog: rain at a short render distance, lava and powder snow.
		ctx.runOnClient(mc -> mc.options.renderDistance().set(4));
		world.getServer().runCommand("weather thunder");
		ctx.waitTicks(60);
		ctx.takeScreenshot("qa-nofog-rain-off");
		ctx.runOnClient(mc -> Modules.NO_FOG.setEnabled(true));
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-nofog-rain-on");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("effect give @a minecraft:fire_resistance 120 0 true");
		world.getServer().runCommand("fill -1 98 -1 1 101 1 minecraft:lava");
		world.getServer().runCommand("tp @a 0 99.5 0 180 0");
		ctx.waitTicks(15);
		ctx.takeScreenshot("qa-nofog-lava-on");
		ctx.runOnClient(mc -> Modules.NO_FOG.lava.set(false));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-nofog-lava-off");
		world.getServer().runCommand("fill -1 98 -1 1 101 1 minecraft:powder_snow");
		world.getServer().runCommand("tp @a 0 99.5 0 180 0");
		ctx.waitTicks(15);
		ctx.takeScreenshot("qa-nofog-snow-on");
		world.getServer().runCommand("fill -1 98 -1 1 101 1 minecraft:air");
		world.getServer().runCommand("fill -1 99 -1 1 99 1 minecraft:grass_block");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.runOnClient(mc -> {
			Modules.NO_FOG.resetToDefaults();
			mc.options.renderDistance().set(12);
		});
		world.getServer().runCommand("effect clear @a");

		// Clear Water: in water.
		world.getServer().runCommand("fill -4 96 -7 4 103 3 minecraft:glass hollow");
		world.getServer().runCommand("fill -3 97 -6 3 102 2 minecraft:water");
		world.getServer().runCommand("tp @a 0 99 0 180 10");
		ctx.waitTicks(15);
		ctx.takeScreenshot("qa-water-off");
		ctx.runOnClient(mc -> Modules.CLEAR_WATER.setEnabled(true));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-water-on");
		world.getServer().runCommand("fill -4 96 -7 4 103 3 minecraft:air");
		world.getServer().runCommand("fill -4 99 -7 4 99 3 minecraft:grass_block");
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.runOnClient(mc -> Modules.CLEAR_WATER.resetToDefaults());

		// Clear Overlays: a pumpkin on your head.
		world.getServer().runCommand("item replace entity @a armor.head with minecraft:carved_pumpkin");
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-pumpkin-off");
		ctx.runOnClient(mc -> Modules.OVERLAYS.setEnabled(true));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-pumpkin-on");
		world.getServer().runCommand("item replace entity @a armor.head with minecraft:air");
		ctx.runOnClient(mc -> Modules.OVERLAYS.resetToDefaults());

		// Item View: moved, turned and smaller; swing speed.
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		world.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		ctx.waitTicks(25);
		String hands = ctx.computeOnClient(mc -> mc.player.getMainHandItem() + " / " + mc.player.getOffhandItem() + " " + mc.options.getCameraType());
		System.out.println("[QA] hands: " + hands);
		ctx.takeScreenshot("qa-itemview-off");
		ctx.runOnClient(mc -> {
			Modules.ITEM_VIEW.setEnabled(true);
			Modules.ITEM_VIEW.x.set(-0.1);
			Modules.ITEM_VIEW.y.set(0.1);
			Modules.ITEM_VIEW.size.set(0.7);
			Modules.ITEM_VIEW.rotZ.set(45.0);
			Modules.ITEM_VIEW.shieldMainSize.set(0.5);
			Modules.ITEM_VIEW.shieldOffSize.set(0.5);
			Modules.ITEM_VIEW.swingSpeed.set(0.5);
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-itemview-on");
		int swing = ctx.computeOnClient(mc -> Modules.ITEM_VIEW.swingDuration(6));
		check("slower swing at 0.5x", swing == 12, swing);
		ctx.runOnClient(mc -> Modules.ITEM_VIEW.resetToDefaults());
		world.getServer().runCommand("clear @a");

		// Hunger Overlay: hungry with steak, and full with steak (nothing to eat, so no preview).
		world.getServer().runCommand("gamemode survival @a");
		ctx.runOnClient(mc -> {
			var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
			mc.getSingleplayerServer().execute(() -> {
				sp.getFoodData().setFoodLevel(9);
				sp.getFoodData().setSaturation(3);
			});
		});
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:cooked_beef 8");
		ctx.waitTicks(10);
		ctx.takeScreenshot("qa-hunger-hungry");
		ctx.runOnClient(mc -> {
			var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
			mc.getSingleplayerServer().execute(() -> {
				sp.getFoodData().setFoodLevel(20);
				sp.getFoodData().setSaturation(4);
			});
		});
		ctx.waitTicks(10);
		ctx.takeScreenshot("qa-hunger-full");
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("gamemode creative @a");

		// Freelook: each view, with the mouse turning the camera.
		for (String view : Modules.FREELOOK.view.options()) {
			ctx.runOnClient(mc -> Modules.FREELOOK.view.set(view));
			ctx.getInput().holdKey(InputConstants.KEY_LALT);
			ctx.waitTicks(3);
			for (int i = 0; i < 4; i++) {
				ctx.getInput().moveCursor(60, 10);
				ctx.waitTick();
			}
			ctx.takeScreenshot("qa-freelook-" + view.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
			String st = ctx.computeOnClient(mc -> Modules.FREELOOK.active() + " " + mc.options.getCameraType());
			ctx.getInput().releaseKey(InputConstants.KEY_LALT);
			ctx.waitTicks(3);
			String after = ctx.computeOnClient(mc -> Modules.FREELOOK.active() + " " + mc.options.getCameraType());
			check("freelook " + view, st.startsWith("true") && after.equals("false FIRST_PERSON"), st + " -> " + after);
		}
	}

	// ------------------------------------------------------------------ movement and keys

	private static void movement(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		world.getServer().runCommand("gamemode survival @a");
		ctx.waitTicks(10);
		// Toggle Sprint: tap Ctrl once, then walking sprints with no key held; tap again to stop.
		ctx.runOnClient(mc -> Modules.TOGGLE_SPRINT.setEnabled(true));
		ctx.getInput().pressKey(InputConstants.KEY_LCONTROL);
		ctx.waitTicks(2);
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.waitTicks(10);
		boolean sprint = ctx.computeOnClient(mc -> mc.player.isSprinting());
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		ctx.getInput().pressKey(InputConstants.KEY_LCONTROL);
		ctx.waitTicks(2);
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.waitTicks(10);
		boolean stillSprint = ctx.computeOnClient(mc -> mc.player.isSprinting());
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		check("toggle sprint on, then off", sprint && !stillSprint, sprint + " " + stillSprint);
		// Opening and closing a screen keeps the toggle.
		ctx.getInput().pressKey(InputConstants.KEY_LCONTROL);
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player));
		ctx.waitTicks(3);
		ctx.setScreen(() -> null);
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.waitTicks(10);
		boolean afterScreen = ctx.computeOnClient(mc -> mc.player.isSprinting());
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		check("toggle sprint survives a screen", afterScreen, afterScreen);
		ctx.runOnClient(mc -> Modules.TOGGLE_SPRINT.setEnabled(false));
		ctx.waitTicks(3);

		// Toggle Sneak.
		ctx.runOnClient(mc -> Modules.TOGGLE_SNEAK.setEnabled(true));
		ctx.getInput().pressKey(InputConstants.KEY_LSHIFT);
		ctx.waitTicks(10);
		boolean sneak = ctx.computeOnClient(mc -> mc.player.isShiftKeyDown());
		ctx.takeScreenshot("qa-toggle-sneak");
		ctx.getInput().pressKey(InputConstants.KEY_LSHIFT);
		ctx.waitTicks(10);
		boolean unsneak = ctx.computeOnClient(mc -> mc.player.isShiftKeyDown());
		check("toggle sneak on, then off", sneak && !unsneak, sneak + " " + unsneak);
		ctx.getInput().pressKey(InputConstants.KEY_LSHIFT);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> Modules.TOGGLE_SNEAK.setEnabled(false));
		ctx.waitTicks(3);
		boolean released = ctx.computeOnClient(mc -> !mc.player.isShiftKeyDown());
		check("turning Toggle Sneak off lets go of sneak", released, released);

		// Keybinds page.
		ctx.setScreen(() -> new com.stellarclient.movement.KeybindsScreen(null));
		ctx.waitTicks(10);
		ctx.takeScreenshot("qa-keybinds");
		ctx.setScreen(() -> null);

		// Descriptions follow the real keys: rebind every key-reading module and the map/mark keys.
		String desc = ctx.computeOnClient(mc -> {
			StringBuilder out = new StringBuilder();
			net.minecraft.client.KeyMapping[] keys = {Modules.ZOOM.key, Modules.FREELOOK.key, com.stellarclient.waypoints.TrapAreas.MARK,
				com.stellarclient.StellarClient.OPEN_MAP};
			for (var k : keys) k.setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_F7));
			net.minecraft.client.KeyMapping.resetMapping();
			for (Module m : Modules.all()) out.append(m.id()).append('=').append(m.description()).append('\n');
			for (var k : keys) k.setKey(k.getDefaultKey());
			net.minecraft.client.KeyMapping.resetMapping();
			return out.toString();
		});
		for (String line : desc.split("\n")) {
			String id = line.substring(0, line.indexOf('='));
			if (List.of("zoom", "freelook", "waypoint_markers", "minimap").contains(id)) {
				check("description names the bound key: " + id, line.contains("F7"), line);
			}
			for (String bad : new String[] {"Left Alt", "Right Shift", " press C", "Press C ", "Hold C ", "Press J", "Press M", " M opens"}) {
				if (line.contains(bad)) fail("hardcoded key in " + id, line);
			}
		}
		world.getServer().runCommand("gamemode creative @a");
	}

	// ------------------------------------------------------------------ minimap, world map, waypoints, trap areas

	private static void maps(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		ctx.runOnClient(mc -> mc.player.setXRot(30));
		ctx.waitTicks(60);
		ctx.takeScreenshot("qa-minimap-default");
		var minimap = (com.stellarclient.map.MinimapModule) Modules.byId("minimap");
		ctx.runOnClient(mc -> {
			minimap.shape.set("Circle");
			minimap.rotate.set(false);
			minimap.grid.set(true);
			minimap.time.set(true);
			minimap.stepZoom(-20);
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-minimap-circle-min-zoom");
		double minZoom = ctx.computeOnClient(mc -> minimap.zoom.get());
		ctx.runOnClient(mc -> minimap.stepZoom(20));
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-minimap-max-zoom");
		double maxZoom = ctx.computeOnClient(mc -> minimap.zoom.get());
		check("minimap zoom range", minZoom == 0.125 && maxZoom == 8, minZoom + " .. " + maxZoom);
		ctx.runOnClient(mc -> {
			minimap.resetToDefaults();
			minimap.caves.set("Always");
		});
		ctx.waitTicks(30);
		ctx.takeScreenshot("qa-minimap-caves-always");
		ctx.runOnClient(mc -> minimap.resetToDefaults());

		// Missing map regions are cheap to ask for (the minimap zoomed out and the world map ask every frame).
		long micros = ctx.computeOnClient(mc -> {
			var store = com.stellarclient.map.MapStore.get(mc);
			// the first frame asks the disk, which takes as long as the disk likes; the ones after it must not
			for (int i = 0; i < 50; i++) store.region(1000 + i, 1000, false);
			long t0 = System.nanoTime();
			// the same 50 unexplored regions, 40 frames in a row (what a zoomed-out map asks for)
			for (int i = 0; i < 2000; i++) store.region(1000 + i % 50, 1000, false);
			return (System.nanoTime() - t0) / 1000;
		});
		check("40 frames of 50 unexplored-region lookups take under 5 ms", micros < 5_000, micros + " us");

		// Trap area: grow and shrink it many times between frames (the old crash), then through the editor.
		ctx.runOnClient(mc -> {
			var w = Waypoints.add(mc, "QA Trap", -3, 100, -10);
			w.sizeX = 5;
			w.sizeZ = 4;
			w.color = 0xFFEF4444;
			Waypoints.changed();
			mc.player.setXRot(40);
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-trap-5x4");
		int[][] sizes = {{64, 64}, {1, 1}, {2, 9}, {9, 2}, {0, 0}, {33, 1}, {6, 6}};
		for (int[] s : sizes) {
			ctx.runOnClient(mc -> {
				for (var w : Waypoints.here(mc)) {
					if (w.name.equals("QA Trap")) {
						w.sizeX = s[0];
						w.sizeZ = s[1];
					}
				}
			});
			ctx.waitTicks(1);
		}
		ctx.waitTicks(12);
		ctx.takeScreenshot("qa-trap-6x6");
		int shown = ctx.computeOnClient(mc -> com.stellarclient.waypoints.TrapAreas.areasShown);
		check("trap area drawn after resizes", shown >= 1, shown);
		// The editor: open it, press + on the width a few times (real clicks), save.
		ctx.setScreen(() -> {
			Minecraft mc = Minecraft.getInstance();
			for (var w : Waypoints.here(mc)) if (w.name.equals("QA Trap")) return new com.stellarclient.waypoints.WaypointEditorScreen(null, w);
			return null;
		});
		ctx.waitTicks(10);
		float[] box = ctx.computeOnClient(mc -> {
			try {
				var f = com.stellarclient.waypoints.WaypointEditorScreen.class.getDeclaredField("areaX");
				f.setAccessible(true);
				var n = (com.stellarclient.ui.core.Node) f.get(mc.gui.screen());
				return new float[] {n.x, n.y, n.w, n.h};
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		});
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		for (int i = 0; i < 3; i++) {
			ctx.getInput().setCursorPos((box[0] + box[2] - box[3] / 2) * scale, (box[1] + box[3] / 2) * scale);
			ctx.waitTick();
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(2);
		}
		ctx.takeScreenshot("qa-trap-editor");
		ctx.runOnClient(mc -> {
			try {
				var m = com.stellarclient.waypoints.WaypointEditorScreen.class.getDeclaredMethod("save");
				m.setAccessible(true);
				m.invoke(mc.gui.screen());
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		});
		ctx.waitTicks(15);
		String size = ctx.computeOnClient(mc -> {
			for (var w : Waypoints.here(mc)) if (w.name.equals("QA Trap")) return w.sizeX + "x" + w.sizeZ;
			return "gone";
		});
		ctx.takeScreenshot("qa-trap-9x6");
		check("editor + clicks widen the trap area", size.equals("9x6"), size);

		// Marking a trap area in first person with J and two right-clicks.
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.setXRot(60);
		});
		ctx.getInput().pressKey(InputConstants.KEY_J);
		ctx.waitTicks(3);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.player.setYRot(150));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-trap-marking");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		boolean editor = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.waypoints.WaypointEditorScreen);
		check("marking opens the editor", editor, editor);
		ctx.setScreen(() -> null);

		// The world map: open with M, zoom out all the way and back, then close.
		ctx.getInput().pressKey(InputConstants.KEY_M);
		ctx.waitTicks(10);
		boolean open = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.stellarclient.map.WorldMapScreen);
		check("M opens the world map", open, open);
		ctx.takeScreenshot("qa-worldmap");
		int ww = ctx.computeOnClient(mc -> mc.getWindow().getWidth()), wh = ctx.computeOnClient(mc -> mc.getWindow().getHeight());
		ctx.getInput().setCursorPos(ww * 0.4, wh * 0.5);
		for (int i = 0; i < 12; i++) {
			ctx.getInput().scroll(-1);
			ctx.waitTick();
		}
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-worldmap-zoomed-out");
		for (int i = 0; i < 20; i++) {
			ctx.getInput().scroll(1);
			ctx.waitTick();
		}
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-worldmap-zoomed-in");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> {
			Waypoints.remove(mc, "QA Trap");
			for (var w : new ArrayList<>(Waypoints.here(mc))) if (Waypoints.isArea(w)) Waypoints.remove(mc, w);
		});
	}

	// ------------------------------------------------------------------ death and its waypoint

	private static void death(ClientGameTestContext ctx, TestSingleplayerContext world) {
		arena(world);
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("tp @a 5 100 5 180 0");
		world.getServer().runCommand("gamerule show_death_messages true");
		ctx.waitTicks(10);
		// A kill first, so the death screen has a kill streak to show.
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword");
		world.getServer().runCommand("summon minecraft:zombie 5 100 2.4 {NoAI:1b,PersistenceRequired:1b,Health:4f}");
		ctx.runOnClient(mc -> mc.player.setXRot(18));
		ctx.waitTicks(25);
		attack(ctx);
		ctx.waitTicks(10);
		int streak = ctx.computeOnClient(mc -> CombatTracker.killStreak());
		check("kill before dying", streak >= 1, streak);
		world.getServer().runCommand("kill @a");
		boolean deathScreen = waitFor(ctx, () -> Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen, 100);
		ctx.waitTicks(25);
		ctx.takeScreenshot("qa-death-screen");
		String wp = ctx.computeOnClient(mc -> {
			StringBuilder s = new StringBuilder();
			for (var w : Waypoints.here(mc)) if (Waypoints.isDeath(w)) s.append(w.x).append(',').append(w.y).append(',').append(w.z).append(' ');
			return s.toString().trim();
		});
		check("death screen and Death waypoint where you died", deathScreen && wp.equals("5,100,5"), deathScreen + " [" + wp + "]");
		ctx.runOnClient(mc -> {
			mc.player.respawn();
			mc.gui.setScreen(null);
		});
		waitFor(ctx, () -> Minecraft.getInstance().player.isAlive() && Minecraft.getInstance().gui.screen() == null, 100);
		world.getServer().runCommand("tp @a 5 100 -10 0 15");
		ctx.waitTicks(30);
		ctx.takeScreenshot("qa-death-waypoint-marker");
		// Dying again replaces it (Keep earlier off), or keeps both (Keep earlier on).
		world.getServer().runCommand("kill @a");
		waitFor(ctx, () -> Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen, 100);
		int one = ctx.computeOnClient(mc -> (int) Waypoints.here(mc).stream().filter(Waypoints::isDeath).count());
		ctx.runOnClient(mc -> {
			mc.player.respawn();
			mc.gui.setScreen(null);
			Modules.DEATH_WAYPOINTS.keepOld.set(true);
		});
		waitFor(ctx, () -> Minecraft.getInstance().player.isAlive(), 100);
		world.getServer().runCommand("tp @a -5 100 -5 180 0");
		ctx.waitTicks(10);
		world.getServer().runCommand("kill @a");
		waitFor(ctx, () -> Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen, 100);
		int two = ctx.computeOnClient(mc -> (int) Waypoints.here(mc).stream().filter(Waypoints::isDeath).count());
		check("one Death waypoint, two with Keep earlier", one == 1 && two == 2, one + " then " + two);
		ctx.runOnClient(mc -> {
			mc.player.respawn();
			mc.gui.setScreen(null);
			while (Waypoints.remove(mc, "Death")) {
				// all of them
			}
			Modules.DEATH_WAYPOINTS.resetToDefaults();
		});
		waitFor(ctx, () -> Minecraft.getInstance().player.isAlive(), 100);
		world.getServer().runCommand("gamemode creative @a");
	}

	// ------------------------------------------------------------------ Combat Hub practice

	private static void practice(ClientGameTestContext ctx) {
		ctx.runOnClient(com.stellarclient.practice.PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && com.stellarclient.practice.PracticeWorld.inPracticeWorld(mc);
		}, 12000);
		check("Combat Hub opens", in, in);
		if (!in) return;
		ctx.waitTicks(60);
		ctx.takeScreenshot("qa-practice-hub");
		ctx.setScreen(() -> new com.stellarclient.practice.PracticeScreen(null));
		ctx.waitTicks(15);
		ctx.takeScreenshot("qa-practice-screen-inside");
		ctx.setScreen(() -> null);
		command(ctx, "kits");
		ctx.waitTicks(15);
		ctx.takeScreenshot("qa-practice-kits");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(3);
		command(ctx, "kit 1");
		ctx.waitTicks(10);
		String kit = ctx.computeOnClient(mc -> mc.player.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).count() + " items");
		check("kit 1 loads items", !kit.startsWith("0 "), kit);
		command(ctx, "arena forest");
		ctx.waitTicks(40);
		ctx.takeScreenshot("qa-practice-arena");
		command(ctx, "spawnbot");
		ctx.waitTicks(60);
		boolean bot = ctx.computeOnClient(mc -> mc.level.players().size() > 1);
		ctx.takeScreenshot("qa-practice-bot");
		check("bot spawns in the arena", bot, bot);
		// Let the bot fight for a few seconds, hitting back.
		for (int i = 0; i < 12; i++) {
			ctx.runOnClient(mc -> {
				for (var p : mc.level.players()) {
					if (p != mc.player) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
				}
			});
			ctx.waitTicks(2);
			attack(ctx);
			ctx.waitTicks(10);
		}
		ctx.takeScreenshot("qa-practice-fight");
		command(ctx, "resetarena");
		ctx.waitTicks(20);
		command(ctx, "removebot");
		command(ctx, "hub");
		ctx.waitTicks(30);
		ctx.takeScreenshot("qa-practice-back-at-hub");
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		ctx.waitTicks(20);
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		ctx.waitTicks(5);
	}

	private static void command(ClientGameTestContext ctx, String command) {
		ctx.runOnClient(mc -> mc.player.connection.sendCommand(command));
		ctx.waitTicks(2);
	}
}
//?}
