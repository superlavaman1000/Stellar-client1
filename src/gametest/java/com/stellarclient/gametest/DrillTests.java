package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.practice.PracticeScreen;
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.practice.dojo.DrillScore;
import com.stellarclient.practice.dojo.OrbitDrills;
import com.stellarclient.practice.hub.HubVersions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The Orbit practice drills for STELLAR_GAMETEST_ONLY=drills: the scoring rules (DrillScore), then each drill in
 * the built Combat Hub with real hits on the bot (server side, as the hits would arrive), real clicks for the Aim
 * Trainer (the attack key) and a scripted water clutch. Lunge Swap must be there from 1.21.11 and hidden below.
 * Afterwards the range is empty again and your own gear is back. Screenshots: drills-*. Every check prints
 * "[DRILLS] PASS" or "FAIL".
 */
final class DrillTests {
	private static final List<String> FAILED = new ArrayList<>();

	private DrillTests() {
	}

	static void runDuels(ClientGameTestContext ctx) {
		ctx.runOnClient(PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 12000);
		check("Practice opens the hub", in, in);
		if (in) {
			ctx.waitTicks(60);
			section("kit duels", () -> duels(ctx));
			ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
			waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
			ctx.waitTicks(20);
		}
		finish();
	}

	static void run(ClientGameTestContext ctx) {
		section("scoring", DrillTests::scoring);
		ctx.runOnClient(PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 12000);
		check("Practice opens the hub", in, in);
		if (!in) {
			finish();
			return;
		}
		ctx.waitTicks(60);
		// Your own gear before any drill: it must come back afterwards.
		act(ctx, p -> {
			ItemStack mine = new ItemStack(Items.DIAMOND, 7);
			mine.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Mine"));
			p.getInventory().setItem(5, mine);
		});
		section("versions", () -> versions(ctx));
		section("stun slam", () -> stunSlam(ctx));
		if (OrbitDrills.available("lungeswap")) section("lunge swap", () -> lungeSwap(ctx));
		section("breach swap", () -> breachSwap(ctx));
		section("elytra mace", () -> elytraMace(ctx));
		section("clutch", () -> clutch(ctx));
		section("aim flick", () -> aimFlick(ctx));
		section("aim tracking", () -> aimTracking(ctx));
		section("menu and screen", () -> screens(ctx));
		section("leaving", () -> leaving(ctx));
		section("kit duels", () -> duels(ctx));
		// Out of the world, so the test ends with no server running.
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
		finish();
	}

	// ------------------------------------------------------------------ helpers

	private static void finish() {
		System.out.println("[DRILLS] DONE, " + FAILED.size() + " failed: " + FAILED);
		if (!FAILED.isEmpty()) throw new AssertionError("Drill failures: " + FAILED);
	}

	private static void section(String name, Runnable body) {
		System.out.println("[DRILLS] ===== " + name);
		try {
			body.run();
		} catch (Throwable t) {
			fail(name + " (section aborted)", t.toString());
			t.printStackTrace();
		}
	}

	private static void check(String name, boolean ok, Object detail) {
		if (ok) System.out.println("[DRILLS] PASS " + name + ": " + detail);
		else fail(name, String.valueOf(detail));
	}

	private static void fail(String name, String detail) {
		System.out.println("[DRILLS] FAIL " + name + ": " + detail);
		FAILED.add(name);
	}

	private static boolean waitFor(ClientGameTestContext ctx, BooleanSupplier condition, int tries) {
		for (int i = 0; i < tries; i++) {
			if (ctx.computeOnClient(mc -> condition.getAsBoolean())) return true;
			ctx.waitTick();
		}
		return false;
	}

	private static <T> T server(ClientGameTestContext ctx, Function<ServerPlayer, T> f) {
		MinecraftServer server = ctx.computeOnClient(mc -> mc.getSingleplayerServer());
		UUID id = ctx.computeOnClient(mc -> mc.player.getUUID());
		CompletableFuture<T> done = server.submit(() -> f.apply(server.getPlayerList().getPlayer(id)));
		for (int i = 0; i < 400 && !done.isDone(); i++) ctx.waitTick();
		return done.join();
	}

	private static void act(ClientGameTestContext ctx, Consumer<ServerPlayer> f) {
		server(ctx, p -> {
			f.accept(p);
			return null;
		});
	}

	private static void run(ClientGameTestContext ctx, String cmd, int ticks) {
		act(ctx, p -> p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), cmd));
		ctx.waitTicks(ticks);
	}

	/** The drill's state line as key=value pairs. */
	private static Map<String, String> state(ClientGameTestContext ctx) {
		String line = server(ctx, p -> OrbitDrills.state(p.level().getServer()));
		Map<String, String> m = new HashMap<>();
		for (String part : line.split(" ")) {
			int eq = part.indexOf('=');
			if (eq > 0) m.put(part.substring(0, eq), part.substring(eq + 1));
		}
		m.put("line", line);
		return m;
	}

	private static int num(Map<String, String> m, String key) {
		try {
			return Integer.parseInt(m.getOrDefault(key, "-1"));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static Player bot(ServerPlayer p) {
		return p.level().getEntitiesOfClass(com.stellarclient.practice.dojo.Rival.class, p.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
	}

	private static void go(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
		ServerLevel w = (ServerLevel) p.level();
		w.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
		p.teleportTo(w, x, y, z, Set.of(), yaw, pitch, true);
	}

	/** Turns you (client side) to look at a point. */
	private static void lookAt(ClientGameTestContext ctx, Vec3 at) {
		ctx.runOnClient(mc -> {
			Vec3 d = at.subtract(mc.player.getEyePosition());
			float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
			float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.setYHeadRot(yaw);
		});
	}

	private static void clean(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		ctx.waitTicks(2);
	}

	/** Hits the bot with what is in hotbar slot (server side, the way a hit packet ends up), falling as given. */
	private static void hit(ClientGameTestContext ctx, int slot, double falling) {
		act(ctx, p -> {
			p.getInventory().setSelectedSlot(slot);
			if (falling > 0) {
				p.setOnGround(false);
				p.fallDistance = (float) falling;
			}
			Player b = bot(p);
			if (b != null) p.attack(b);
		});
	}

	// ------------------------------------------------------------------ scoring rules

	private static void scoring() {
		check("stun slam ratings", DrillScore.stunSlam(-1).equals("Too early") && DrillScore.stunSlam(0).equals("Perfect")
			&& DrillScore.stunSlam(3).equals("Good") && DrillScore.stunSlam(8).equals("Late") && DrillScore.stunSlam(11).equals("Too late")
			&& DrillScore.stunHit(10) && !DrillScore.stunHit(11), "-1 0 3 8 11");
		check("lunge swap ratings", DrillScore.lungeSwap(-1).equals("Missed") && DrillScore.lungeSwap(3).equals("Perfect")
			&& DrillScore.lungeSwap(7).equals("Good") && DrillScore.lungeSwap(20).equals("Slow") && DrillScore.lungeSwap(31).equals("Missed"), "-1 3 7 20 31");
		check("breach swap ratings", DrillScore.breachSwap(5, false).equals("Too soon") && DrillScore.breachSwap(15, false).equals("No damage")
			&& DrillScore.breachSwap(12, true).equals("Fast") && DrillScore.breachSwap(18, true).equals("Good") && DrillScore.breachSwap(30, true).equals("Slow"), "ok");
		check("elytra points", DrillScore.elytraPoints(30, 40f) == 460 && DrillScore.elytraPoints(0, 0) == 0, DrillScore.elytraPoints(30, 40f));
		check("flick points", DrillScore.flickPoints(200) == 100 && DrillScore.flickPoints(250) == 100 && DrillScore.flickPoints(650) == 50
			&& DrillScore.flickPoints(5000) == 10, DrillScore.flickPoints(650));
		check("tracking score and percent", DrillScore.trackingScore(1, 2) == 500 && DrillScore.trackingScore(0, 0) == 0
			&& DrillScore.percent(5, 6) == 83 && DrillScore.percent(1, 0) == 0, DrillScore.trackingScore(3, 4));
		// Levels: 4 good of the last 5 raise it, 3 misses lower it, and it stays between 1 and 10.
		check("levels: 4 of 5 good goes up, 3 misses go down, 1..10", DrillScore.levelChange(java.util.List.of(true, true, false, true, true), 3) == 1
			&& DrillScore.levelChange(java.util.List.of(false, true, false, false), 3) == -1
			&& DrillScore.levelChange(java.util.List.of(true, true, true), 3) == 0
			&& DrillScore.levelChange(java.util.List.of(true, true, true, true), 10) == 0
			&& DrillScore.levelChange(java.util.List.of(false, false, false), 1) == 0, "ok");
		boolean harder = true;
		for (int l = 2; l <= DrillScore.MAX_LEVEL; l++) harder &= DrillScore.stunWindow(l) < DrillScore.stunWindow(l - 1)
			&& DrillScore.lungeWindow(l) < DrillScore.lungeWindow(l - 1) && DrillScore.breachWindow(l) < DrillScore.breachWindow(l - 1)
			&& DrillScore.elytraHeight(l) > DrillScore.elytraHeight(l - 1) && DrillScore.flickTimeout(l) < DrillScore.flickTimeout(l - 1)
			&& DrillScore.trackSpeed(l) > DrillScore.trackSpeed(l - 1);
		check("every level is harder than the one before", harder, "ok");
		check("breach window never inside the hurt cooldown", DrillScore.breachWindow(DrillScore.MAX_LEVEL) >= DrillScore.HURT_COOLDOWN + 2, DrillScore.breachWindow(10));
		check("level-window stun slam ratings", DrillScore.stunSlam(3, 2).equals("Too late") && DrillScore.stunSlam(2, 2).equals("Good")
			&& DrillScore.stunSlam(12, 14).equals("Late") && DrillScore.stunHit(14, 14) && !DrillScore.stunHit(3, 2), "ok");
	}

	// ------------------------------------------------------------------ versions

	private static void versions(ClientGameTestContext ctx) {
		boolean spears = HubVersions.compare(HubVersions.running(), "1.21.11") >= 0;
		check("Lunge Swap " + (spears ? "offered" : "left out") + " on " + HubVersions.running(), OrbitDrills.available("lungeswap") == spears, spears);
		if (!spears) {
			run(ctx, "drill lungeswap", 5);
			Map<String, String> s = state(ctx);
			check("/drill lungeswap is refused without spears", !"lungeswap".equals(s.get("drill")), s.get("line"));
		}
		// The Orbit kit chests were rewritten to the MCTiers kits on the first visit.
		String kits = server(ctx, p -> com.stellarclient.practice.dojo.OrbitHub.kitCheck(p.level().getServer()));
		check("every MCTiers kit chest matches its kit", kits.matches("(\\d+)/\\1") && !kits.startsWith("0/"), kits);
	}

	// ------------------------------------------------------------------ stun slam

	private static void stunSlam(ClientGameTestContext ctx) {
		run(ctx, "drill stunslam", 40);
		Map<String, String> s = state(ctx);
		check("/drill stunslam starts it", "stunslam".equals(s.get("drill")), s.get("line"));
		String kit = server(ctx, p -> p.getInventory().getItem(0).getItem() + " " + p.getInventory().getItem(1).getItem() + " " + p.getInventory().getItem(2).getCount());
		check("stun slam kit: axe, mace, wind charges", kit.contains("netherite_axe") && kit.contains("mace") && kit.endsWith("16"), kit);
		boolean shield = server(ctx, p -> bot(p) != null && bot(p).isBlocking());
		check("the bot holds its shield up", shield, shield);
		Vec3 b = server(ctx, p -> bot(p).position());
		lookAt(ctx, b.add(0, 1, 0));
		clean(ctx);
		ctx.takeScreenshot("drills-01-stunslam-ledge");
		// A true stun slam: above the bot and falling, axe then mace in the same tick.
		act(ctx, p -> go(p, b.x, b.y + 2.4, b.z + 1.3, 180, 60));
		ctx.waitTicks(1);
		act(ctx, p -> {
			p.getInventory().setSelectedSlot(0);
			p.setOnGround(false);
			p.fallDistance = 4;
			p.attack(bot(p));
			p.getInventory().setSelectedSlot(1);
			p.fallDistance = 4;
			p.attack(bot(p));
		});
		ctx.waitTicks(3);
		s = state(ctx);
		check("axe then mace in one tick: a stun slam, Perfect", num(s, "wins") == 1 && s.get("last").startsWith("STUN_SLAM") && s.get("last").contains("Perfect"), s.get("line"));
		ctx.waitTicks(4);
		ctx.takeScreenshot("drills-02-stunslam-hit");
		// Too early: the mace into a raised shield.
		ctx.waitTicks(60);
		act(ctx, p -> go(p, b.x, b.y + 2.4, b.z + 1.3, 180, 60));
		ctx.waitTicks(20);
		hit(ctx, 1, 4);
		ctx.waitTicks(3);
		s = state(ctx);
		check("mace into the raised shield: too early", num(s, "tries") == 2 && num(s, "wins") == 1 && s.get("last").startsWith("TOO_EARLY"), s.get("line"));
		run(ctx, "drill level 6", 5);
		s = state(ctx);
		check("/drill level 6 sets the level", num(s, "level") == 6, s.get("line"));
		run(ctx, "drill stunslam", 40);
		s = state(ctx);
		check("the level is kept when the drill starts again", num(s, "level") == 6, s.get("line"));
		run(ctx, "drill level 1", 5);
		s = state(ctx);
		check("/drill level 1 goes back to the easiest", num(s, "level") == 1, s.get("line"));
	}

	// ------------------------------------------------------------------ lunge swap

	private static void lungeSwap(ClientGameTestContext ctx) {
		run(ctx, "drill lungeswap", 30);
		Map<String, String> s = state(ctx);
		check("/drill lungeswap starts it", "lungeswap".equals(s.get("drill")), s.get("line"));
		String spear = server(ctx, p -> p.getInventory().getItem(0).getItem() + " " + p.getInventory().getItem(0).getEnchantments().size());
		check("lunge swap kit: a Lunge spear", spear.contains("spear") && !spear.endsWith(" 0"), spear);
		Vec3 b = server(ctx, p -> bot(p).position());
		lookAt(ctx, b.add(0, 1, 0));
		clean(ctx);
		ctx.takeScreenshot("drills-03-lungeswap-lane");
		// The dash: 1.6 blocks in one tick with the spear in hand.
		Vec3 at = server(ctx, p -> p.position());
		act(ctx, p -> p.getInventory().setSelectedSlot(0));
		ctx.waitTicks(2);
		act(ctx, p -> go(p, at.x, at.y, at.z - 1.6, 180, 0));
		ctx.waitTicks(2);
		s = state(ctx);
		check("a fast dash with the spear counts as the lunge", !s.getOrDefault("lunge", "-1").equals("-1"), s.get("line"));
		act(ctx, p -> {
			p.getInventory().setSelectedSlot(1);
			go(p, b.x, b.y, b.z + 2, 180, 0);
		});
		ctx.waitTicks(2);
		hit(ctx, 1, 0);
		ctx.waitTicks(2);
		s = state(ctx);
		check("sword hit right after the lunge: a lunge swap", num(s, "wins") == 1 && s.get("last").startsWith("LUNGE_SWAP"), s.get("line"));
		ctx.waitTicks(4);
		ctx.takeScreenshot("drills-04-lungeswap-hit");
	}

	// ------------------------------------------------------------------ breach swap

	private static void breachSwap(ClientGameTestContext ctx) {
		run(ctx, "drill breachswap", 30);
		Map<String, String> s = state(ctx);
		check("/drill breachswap starts it", "breachswap".equals(s.get("drill")), s.get("line"));
		String armor = server(ctx, p -> String.valueOf(bot(p).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem()));
		check("the bot wears netherite", armor.contains("netherite"), armor);
		Vec3 b = server(ctx, p -> bot(p).position());
		lookAt(ctx, b.add(0, 1.2, 0));
		clean(ctx);
		ctx.takeScreenshot("drills-05-breachswap");
		hit(ctx, 0, 0);
		ctx.waitTicks(13);
		act(ctx, p -> p.getInventory().setSelectedSlot(1));
		ctx.waitTicks(2);
		hit(ctx, 1, 0);
		ctx.waitTicks(2);
		s = state(ctx);
		check("sword, then the Breach mace after the hurt cooldown: lands", num(s, "wins") == 1 && s.get("last").startsWith("BREACH_HIT"), s.get("line"));
		ctx.takeScreenshot("drills-06-breachswap-hit");
		ctx.waitTicks(25);
		// Too soon: the mace in the same tick as the sword.
		act(ctx, p -> {
			p.getInventory().setSelectedSlot(0);
			p.attack(bot(p));
			p.getInventory().setSelectedSlot(1);
			p.attack(bot(p));
		});
		ctx.waitTicks(2);
		s = state(ctx);
		check("the mace inside the hurt cooldown: too soon", num(s, "tries") == 2 && s.get("last").startsWith("TOO_SOON"), s.get("line"));
	}

	// ------------------------------------------------------------------ elytra mace

	private static void elytraMace(ClientGameTestContext ctx) {
		run(ctx, "drill elytramace", 30);
		Map<String, String> s = state(ctx);
		check("/drill elytramace starts it", "elytramace".equals(s.get("drill")), s.get("line"));
		String worn = server(ctx, p -> String.valueOf(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem()));
		check("elytra mace kit: elytra worn", worn.contains("elytra"), worn);
		Vec3 b = server(ctx, p -> bot(p).position());
		lookAt(ctx, b);
		clean(ctx);
		ctx.takeScreenshot("drills-07-elytra-tower");
		// Off the tower and coming down on the bot, the elytra already swapped off.
		act(ctx, p -> {
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
			go(p, b.x, b.y + 12, b.z + 2, 180, 60);
		});
		ctx.waitTicks(2);
		act(ctx, p -> go(p, b.x, b.y + 2.5, b.z + 1.2, 180, 60));
		hit(ctx, 0, 24);
		ctx.waitTicks(2);
		s = state(ctx);
		check("a smash from 24 blocks scores", num(s, "wins") == 1 && num(s, "points") > 48 && s.get("last").matches("(SMASH|NEW_BEST).*"), s.get("line"));
		ctx.waitTicks(4);
		ctx.takeScreenshot("drills-08-elytra-smash");
		ctx.waitTicks(50);
		// A miss: landing well away from the bot.
		act(ctx, p -> go(p, b.x + 12, b.y + 3, b.z, 90, 30));
		ctx.waitTicks(30);
		s = state(ctx);
		check("landing away from the bot: a miss with how close you got", num(s, "tries") == 2 && s.get("last").startsWith("MISSED"), s.get("line"));
	}

	// ------------------------------------------------------------------ clutch

	private static void clutch(ClientGameTestContext ctx) {
		run(ctx, "drill clutch", 5);
		Map<String, String> s = state(ctx);
		check("/drill clutch starts it", "clutch".equals(s.get("drill")), s.get("line"));
		String kit = server(ctx, p -> p.getInventory().getItem(0).getItem() + " " + p.getInventory().getItem(1).getItem() + " " + p.getInventory().getItem(2).getItem()
			+ " " + p.getInventory().getItem(3).getItem());
		check("clutch kit: water bucket, cobwebs, ladders, wind charges", kit.contains("water_bucket") && kit.contains("cobweb") && kit.contains("ladder") && kit.contains("wind_charge"), kit);
		// Round one: water under you as you come down.
		boolean falling = waitPhase(ctx, 2, 200);
		check("the fall starts after the countdown", falling, state(ctx).get("line"));
		boolean shot = false;
		for (int i = 0; i < 200; i++) {
			s = state(ctx);
			if (num(s, "phase") == 3) break;
			act(ctx, p -> {
				BlockPos q = p.blockPosition();
				if (p.getY() < 64 + 8) p.level().setBlock(new BlockPos(q.getX(), 65, q.getZ()), Blocks.WATER.defaultBlockState(), 3);
			});
			if (!shot && server(ctx, p -> p.getY() < 64 + 10)) {
				ctx.runOnClient(mc -> mc.player.setXRot(80));
				ctx.takeScreenshot("drills-09-clutch-falling");
				shot = true;
			}
			ctx.waitTick();
		}
		s = state(ctx);
		check("landing in water: clutched", num(s, "wins") == 1 && s.get("last").startsWith("CLUTCHED") && s.get("last").contains("Water"), s.get("line"));
		ctx.takeScreenshot("drills-10-clutch-result");
		// Round two: nothing, a hard landing.
		waitPhase(ctx, 2, 200);
		for (int i = 0; i < 200 && num(state(ctx), "phase") != 3; i++) ctx.waitTick();
		s = state(ctx);
		check("no clutch: splat, success rate 1 of 2", num(s, "tries") == 2 && num(s, "wins") == 1 && s.get("last").matches("(SPLAT|MISSED).*"), s.get("line"));
		waitPhase(ctx, 0, 100);
		String water = server(ctx, p -> {
			int n = 0;
			for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) if (p.level().getBlockState(new BlockPos(-1536 + x, 65, 768 + z)).is(Blocks.WATER)) n++;
			return n + "";
		});
		check("the water you placed is gone next round", water.equals("0"), water);
	}

	private static boolean waitPhase(ClientGameTestContext ctx, int phase, int ticks) {
		for (int i = 0; i < ticks; i++) {
			if (num(state(ctx), "phase") == phase) return true;
			ctx.waitTick();
		}
		return false;
	}

	// ------------------------------------------------------------------ aim

	private static void aimFlick(ClientGameTestContext ctx) {
		run(ctx, "drill aim", 20);
		Map<String, String> s = state(ctx);
		check("/drill aim starts a flick round", "aim".equals(s.get("drill")) && "flick".equals(s.get("mode")), s.get("line"));
		clean(ctx);
		for (int i = 0; i < 5; i++) {
			Vec3 at = server(ctx, p -> OrbitDrills.target(p.level().getServer()));
			if (at == null) break;
			lookAt(ctx, at);
			ctx.waitTicks(2);
			if (i == 2) ctx.takeScreenshot("drills-11-aim-flick");
			ctx.getInput().pressKey(o -> o.keyAttack);
			ctx.waitTicks(3);
		}
		// One click at the empty wall.
		Vec3 at = server(ctx, p -> OrbitDrills.target(p.level().getServer()));
		lookAt(ctx, at.add(at.x > -1536 ? -6 : 6, 0, 0));
		ctx.waitTicks(2);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(3);
		s = state(ctx);
		check("five clicks on targets and one off: 5 hits of 6 clicks", num(s, "hits") == 5 && num(s, "clicks") == 6 && num(s, "points") > 0, s.get("line"));
	}

	private static void aimTracking(ClientGameTestContext ctx) {
		run(ctx, "drill aim tracking", 10);
		Map<String, String> s = state(ctx);
		check("/drill aim tracking starts tracking", "aimtracking".equals(s.get("drill")) && "tracking".equals(s.get("mode")), s.get("line"));
		for (int i = 0; i < 80; i++) {
			ctx.runOnClient(mc -> {
				var ball = mc.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, mc.player.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
				if (ball == null) return;
				Vec3 d = ball.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
				mc.player.setYRot((float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90));
				mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
			});
			if (i == 40) {
				clean(ctx);
				ctx.takeScreenshot("drills-12-aim-tracking");
			}
			ctx.waitTick();
		}
		s = state(ctx);
		check("following the target keeps the crosshair on it most of the time", num(s, "on") > 600, s.get("line"));
	}

	// ------------------------------------------------------------------ the menu and the Practice screen

	private static void screens(ClientGameTestContext ctx) {
		run(ctx, "drills", 10);
		ctx.takeScreenshot("drills-13-menu");
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
		ctx.setScreen(() -> new PracticeScreen(null));
		ctx.waitTicks(30);
		ctx.takeScreenshot("drills-14-practice-screen");
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
	}

	private static void leaving(ClientGameTestContext ctx) {
		run(ctx, "hub", 20);
		Map<String, String> s = state(ctx);
		check("/hub ends the drill and clears the range", "none".equals(s.get("drill")) && "0".equals(s.get("journal")), s.get("line"));
		String gear = server(ctx, p -> p.getInventory().getItem(5).getHoverName().getString() + " " + p.getInventory().getItem(5).getCount());
		check("your own gear is back", gear.equals("Mine 7"), gear);
		String range = server(ctx, p -> {
			var w = p.level();
			int solid = 0;
			for (int x = -24; x <= 24; x += 3) for (int y = 64; y <= 100; y += 4) for (int z = -24; z <= 24; z += 3)
				if (!w.getBlockState(new BlockPos(-1536 + x, y, 768 + z)).isAir()) solid++;
			return solid + "";
		});
		check("nothing of the drills is left on the range", range.equals("0"), range);
	}

	// ------------------------------------------------------------------ kit duels against the bot

	private static Map<String, String> duel(ClientGameTestContext ctx) {
		String line = server(ctx, p -> com.stellarclient.practice.dojo.OrbitHub.duelState(p.level().getServer()));
		Map<String, String> m = new HashMap<>();
		for (String part : line.split(" ")) {
			int eq = part.indexOf('=');
			if (eq > 0) m.put(part.substring(0, eq), part.substring(eq + 1));
		}
		m.put("line", line);
		return m;
	}

	private static String id(ItemStack s) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
	}

	/** Waits (up to ticks) until the bot has done something, like "smash"; returns the last state. */
	private static Map<String, String> until(ClientGameTestContext ctx, String what, int ticks) {
		Map<String, String> s = duel(ctx);
		for (int i = 0; i < ticks / 10 && !s.get("used").contains(what + ":"); i++) {
			ctx.waitTicks(10);
			s = duel(ctx);
		}
		return s;
	}

	private static void start(ClientGameTestContext ctx, String mode) {
		run(ctx, "duel " + mode, 5);
		// Resistance V: the bot can't win the round while the test watches it fight.
		act(ctx, p -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, -1, 4)));
		ctx.waitTicks(75);
	}

	private static void duels(ClientGameTestContext ctx) {
		start(ctx, "mace");
		Map<String, String> s = duel(ctx);
		check("/duel mace: arena, Mace kit, the bot spawns with it", "mace".equals(s.get("mode")) && !"none".equals(s.get("bot")) && !"-1".equals(s.get("area")), s.get("line"));
		String kit = server(ctx, p -> {
			Player b = bot(p);
			return id(p.getInventory().getItem(7)) + " " + (b == null ? "-" : id(b.getInventory().getItem(4)) + " " + id(b.getInventory().getItem(7)));
		});
		String tag = ctx.computeOnClient(mc -> mc.level.players().stream().filter(p -> p != mc.player)
			.map(p -> com.stellarclient.practice.BotLook.health(p, p.getDisplayName()).getString()).findFirst().orElse("none"));
		String named = server(ctx, p -> { Player b = bot(p); return b == null ? "none" : b.getName().getString(); });
		check("the trainer is KremyryTheTrainer (name tag and chat)", tag.startsWith("KremyryTheTrainer") && named.equals("KremyryTheTrainer"), tag + " / " + named);
		check("you and the bot both carry the Mace kit", kit.equals("minecraft:mace minecraft:wind_charge minecraft:mace"), kit);
		double top = 0;
		for (int i = 0; i < 50 && !s.get("used").contains("smash:"); i++) {
			ctx.waitTicks(10);
			s = duel(ctx);
			try { top = Math.max(top, Double.parseDouble(s.getOrDefault("y", "0"))); } catch (NumberFormatException e) { }
		}
		check("the Mace bot jumps with a wind charge", s.get("used").contains("wind:"), s.get("line") + " top y " + top);
		check("and smashes you with the mace on the way down", s.get("used").contains("smash:"), s.get("line") + " top y " + top);

		// A round: the bot dies, you win 1-0, it is one step harder, and the next round starts by itself.
		String before = duel(ctx).get("skill");
		act(ctx, p -> { Player b = bot(p); if (b != null) b.setHealth(0); });
		ctx.waitTicks(10);
		s = duel(ctx);
		check("killing the bot wins the round 1-0", "1-0".equals(s.get("set")) && "none".equals(s.get("bot")) && num(s, "next") > 0, s.get("line"));
		check("a round win makes the bot one step harder", Double.parseDouble(s.get("skill")) == Double.parseDouble(before) + 1, before + " -> " + s.get("skill"));
		ctx.waitTicks(75);
		s = duel(ctx);
		check("the next round starts by itself", !"none".equals(s.get("bot")) && "mace".equals(s.get("mode")), s.get("line"));
		// You lose a round: back in the arena with a fresh kit, 1-1, one step easier again.
		act(ctx, p -> { p.setHealth(0); p.die(p.damageSources().genericKill()); });
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> { if (mc.player != null && !mc.player.isAlive()) mc.player.respawn(); });
		waitFor(ctx, () -> Minecraft.getInstance().player != null && Minecraft.getInstance().player.isAlive(), 200);
		ctx.waitTicks(10);
		s = duel(ctx);
		String mace = server(ctx, p -> id(p.getInventory().getItem(7)));
		check("losing a round puts you back in the arena, 1-1, with the kit", "1-1".equals(s.get("set")) && !"-1".equals(s.get("area")) && mace.equals("minecraft:mace"), s.get("line") + " slot 8 " + mace);
		check("a round loss makes it one step easier", Double.parseDouble(s.get("skill")) == Double.parseDouble(before), before + " -> " + s.get("skill"));

		// Pot: low on health, it throws Healing II at its feet.
		start(ctx, "pot");
		act(ctx, p -> { Player b = bot(p); if (b != null) b.setHealth(5); });
		s = until(ctx, "pot", 60);
		check("the Pot bot splashes Healing II when it's low", s.get("used").contains("pot:"), s.get("line"));

		// UHC: it shoots from range at the start, eats a golden apple when it's low.
		start(ctx, "uhc");
		s = until(ctx, "arrow", 120);
		check("the UHC bot shoots its crossbow from range", s.get("used").contains("arrow:"), s.get("line"));
		act(ctx, p -> { Player b = bot(p); if (b != null) { b.setHealth(6); go(p, b.getX() + 8, b.getY(), b.getZ(), 90, 0); } });
		s = until(ctx, "gapple", 80);
		check("the UHC bot eats a golden apple when it's low", s.get("used").contains("gapple:"), s.get("line"));

		// Crystal: obsidian beside you, a crystal on it, popped.
		start(ctx, "crystal");
		s = until(ctx, "crystal", 400);
		check("the Crystal bot places and pops crystals next to you", s.get("used").contains("crystal:"), s.get("line"));

		// Axe: your shield up, it switches to the axe and disables it.
		start(ctx, "axe");
		act(ctx, p -> { Player b = bot(p); if (b != null) go(p, b.getX(), b.getY(), b.getZ() + 2.5, 180, 0); });
		// Hold the shield up the way you would: the use key down.
		ctx.runOnClient(mc -> mc.options.keyUse.setDown(true));
		for (int i = 0; i < 30 && !duel(ctx).get("used").contains("axe:"); i++) ctx.waitTicks(5);
		s = duel(ctx);
		String blocked = server(ctx, p -> p.isBlocking() + " cooldown " + p.getCooldowns().isOnCooldown(p.getOffhandItem()));
		ctx.runOnClient(mc -> mc.options.keyUse.setDown(false));
		check("the Axe bot breaks your shield with the axe", s.get("used").contains("axe:"), s.get("line") + " blocking " + blocked);

		run(ctx, "hub", 20);
		s = duel(ctx);
		check("/hub ends the duel", "none".equals(s.get("mode")) && "-1".equals(s.get("area")), s.get("line"));
	}
}
//?}
