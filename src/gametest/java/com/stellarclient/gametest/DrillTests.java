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
 * The holds in the air (Stun Slam, Lunge Swap, Breach Swap, Elytra Mace): you stay exactly in place without
 * corrections, real key presses let go where they should, you are put back after each attempt, no fall damage.
 * Then the /drills menu and its settings pages (real clicks), ping practice (measured), the info text panel, and
 * dying or quitting mid-drill. Afterwards the range is empty again and your own gear is back. Screenshots:
 * drills-*. Every check prints "[DRILLS] PASS" or "FAIL".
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
		// Every drill at its default settings, ping practice off, the info text above the hotbar.
		act(ctx, p -> {
			OrbitDrills.defaults(p.level().getServer());
			OrbitDrills.prefs(p.level().getServer(), 0, 0);
			// The drills' own slots, so the checks below know where each item is (the layout has its own section).
			OrbitDrills.layoutMode(p.level().getServer(), "off");
		});
		section("versions", () -> versions(ctx));
		section("stun slam", () -> stunSlam(ctx));
		section("stun slam starts and heights", () -> stunSlamMixed(ctx));
		section("your layout", () -> layout(ctx));
		section("mace smash", () -> maceSmash(ctx));
		section("mace mix", () -> maceMix(ctx));
		if (OrbitDrills.available("lungeswap")) section("lunge swap", () -> lungeSwap(ctx));
		section("breach swap", () -> breachSwap(ctx));
		section("elytra mace", () -> elytraMace(ctx));
		section("clutch", () -> clutch(ctx));
		section("aim flick", () -> aimFlick(ctx));
		section("aim tracking", () -> aimTracking(ctx));
		section("menu and screen", () -> screens(ctx));
		section("ping practice and info text", () -> practicePrefs(ctx));
		section("leaving", () -> leaving(ctx));
		section("dying mid-drill", () -> dying(ctx));
		section("quitting mid-drill", () -> quitting(ctx));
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

	// ------------------------------------------------------------------ holding you in the air

	private static MinecraftServer srv(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.getSingleplayerServer());
	}

	/** Where the drill holds you (server side), or null. */
	private static Vec3 anchor(ClientGameTestContext ctx) {
		return server(ctx, p -> OrbitDrills.anchor(p.level().getServer()));
	}

	private static Vec3 clientPos(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.player.position());
	}

	/**
	 * The hold: you are where the drill holds you, and 20 ticks later still exactly there (no gravity, no drift),
	 * without a single correction from the server, and the client really skips your movement.
	 */
	private static void checkHeld(ClientGameTestContext ctx, String what) {
		Vec3 at = anchor(ctx);
		check(what + ": held in the air", at != null && at.y > 64 + 2.5, at);
		if (at == null) return;
		ctx.waitTicks(3);
		Vec3 a = clientPos(ctx);
		boolean holding = ctx.computeOnClient(mc -> com.stellarclient.practice.DrillHoldClient.holds(mc.player));
		ctx.waitTicks(20);
		Vec3 b = clientPos(ctx);
		Vec3 v = ctx.computeOnClient(mc -> mc.player.getDeltaMovement());
		check(what + ": still in place 20 ticks later (no fall, no drift)", holding && a.distanceTo(b) < 0.001 && a.distanceTo(at) < 0.05 && v.lengthSqr() < 1e-6,
			"anchor " + at + " then " + a + " then " + b + " motion " + v);
	}

	/** The bot held in the air: above the floor and not moving. */
	private static void checkBotHeld(ClientGameTestContext ctx, String what) {
		Vec3 a = server(ctx, p -> bot(p).position());
		ctx.waitTicks(20);
		Vec3 b = server(ctx, p -> bot(p).position());
		check(what + ": the bot is held in the air too", a.y > 64 + 2.5 && a.distanceTo(b) < 0.001, a + " then " + b);
	}

	/** No fall damage on the range: you landed, and nothing hurt you. */
	private static void checkNoFall(ClientGameTestContext ctx, String what) {
		String src = server(ctx, p -> {
			var s = p.getLastDamageSource();
			return s == null ? "none" : s.getMsgId();
		});
		check(what + ": no fall damage", !src.equals("fall"), src);
	}

	// ------------------------------------------------------------------ stun slam

	private static void stunSlam(ClientGameTestContext ctx) {
		// Held at 6 blocks (the defaults are Mixed starts at random heights: see stunSlamMixed).
		act(ctx, p -> {
			OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 0);
			OrbitDrills.setting(p.level().getServer(), "stunslam", "height", 1);
		});
		run(ctx, "drill stunslam", 40);
		Map<String, String> s = state(ctx);
		check("/drill stunslam starts it", "stunslam".equals(s.get("drill")), s.get("line"));
		String kit = server(ctx, p -> p.getInventory().getItem(0).getItem() + " " + p.getInventory().getItem(1).getItem() + " " + p.getInventory().getItem(2).getCount());
		check("stun slam kit: axe, mace, wind charges", kit.contains("netherite_axe") && kit.contains("mace") && kit.endsWith("16"), kit);
		boolean shield = server(ctx, p -> bot(p) != null && bot(p).isBlocking());
		check("the bot holds its shield up", shield, shield);
		String opts = server(ctx, p -> OrbitDrills.options(p.level().getServer(), "stunslam"));
		boolean spears = OrbitDrills.available("lungeswap");
		check("stun slam settings: start, height, window, bot" + (spears ? ", spear" : " (no spear option without spears)"),
			opts.contains("start=0") && opts.contains("height=") && opts.contains("window=") && opts.contains("bot=") && opts.contains("spear=") == spears, opts);
		checkHeld(ctx, "stun slam");
		Vec3 b = server(ctx, p -> bot(p).position());
		clean(ctx);
		ctx.takeScreenshot("drills-01-stunslam-held");
		Vec3 start = anchor(ctx);
		// Any input lets you drop: a real jump key press.
		ctx.getInput().pressKey(o -> o.keyJump);
		ctx.waitTicks(4);
		s = state(ctx);
		Vec3 now = clientPos(ctx);
		check("a jump lets go of the hold and you drop", "true".equals(s.get("released")) && "false".equals(s.get("held")) && start != null && now.y < start.y - 0.05, s.get("line") + " y " + now.y);
		// A true stun slam on the way down: axe then mace in the same tick.
		act(ctx, p -> {
			go(p, b.x, b.y + 2.4, b.z + 1.3, 180, 60);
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
		ctx.waitTicks(40);
		checkNoFall(ctx, "after the stun slam drop");
		checkHeld(ctx, "back at the start after the verdict");
		// Too early: the mace into a raised shield (let go with the forward key this time).
		ctx.getInput().pressKey(o -> o.keyUp);
		ctx.waitTicks(3);
		act(ctx, p -> go(p, b.x, b.y + 2.4, b.z + 1.3, 180, 60));
		ctx.waitTicks(2);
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
		// The ledge start (a setting) still works: the drill starts over with it.
		act(ctx, p -> OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 2));
		ctx.waitTicks(10);
		s = state(ctx);
		Vec3 ledge = clientPos(ctx);
		check("Start: Ledge drop restarts the drill on the ledge, not held", "stunslam".equals(s.get("drill")) && num(s, "tries") == 0 && anchor(ctx) == null && ledge.y > 64 + 5.5, s.get("line") + " " + ledge);
		act(ctx, p -> OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 0));
		ctx.waitTicks(5);
	}

	/** Stun Slam's defaults: a new start (held, wind charge, elytra dive) and height every attempt; the elytra dive itself. */
	private static void stunSlamMixed(ClientGameTestContext ctx) {
		act(ctx, p -> {
			OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 4);
			OrbitDrills.setting(p.level().getServer(), "stunslam", "height", 6);
		});
		String opts = server(ctx, p -> OrbitDrills.options(p.level().getServer(), "stunslam"));
		check("stun slam defaults: Mixed starts, Random height", opts.contains("start=4") && opts.contains("height=6"), opts);
		run(ctx, "drill stunslam", 40);
		java.util.Set<String> starts = new java.util.TreeSet<>(), heights = new java.util.TreeSet<>();
		for (int i = 0; i < 14; i++) {
			Map<String, String> s = state(ctx);
			starts.add(s.get("start"));
			heights.add(s.get("height"));
			run(ctx, "drill reset", 25);
		}
		check("Mixed: more than one start comes up", starts.size() >= 2, starts);
		check("Random height: more than one height comes up", heights.size() >= 2, heights);
		// The elytra dive: held high, wearing the elytra, the chestplate on the hotbar.
		act(ctx, p -> OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 3));
		ctx.waitTicks(30);
		Map<String, String> s = state(ctx);
		String gear = server(ctx, p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem() + " " + p.getInventory().countItem(Items.NETHERITE_CHESTPLATE));
		Vec3 at = anchor(ctx);
		check("Elytra dive: held at least 15 blocks up wearing the elytra, a chestplate to swap to", "3".equals(s.get("start")) && at != null && at.y >= 64 + 15 && gear.contains("elytra") && gear.endsWith(" 1"), s.get("line") + " " + gear + " " + at);
		ctx.takeScreenshot("drills-03-stunslam-elytra");
		// Gliding into the bot: the mace hit doesn't count while you glide.
		ctx.getInput().pressKey(o -> o.keyJump);
		ctx.waitTicks(3);
		Vec3 b = server(ctx, p -> bot(p).position());
		act(ctx, p -> {
			go(p, b.x, b.y + 2.4, b.z + 1.3, 180, 60);
			p.getInventory().setSelectedSlot(0);
			p.setOnGround(false);
			p.fallDistance = 6;
			p.attack(bot(p));
			p.startFallFlying();
			p.getInventory().setSelectedSlot(1);
			p.fallDistance = 6;
			p.attack(bot(p));
		});
		ctx.waitTicks(3);
		s = state(ctx);
		check("a mace hit while still gliding: Still gliding", s.get("last").startsWith("STILL_GLIDING"), s.get("line"));
		act(ctx, p -> {
			p.stopFallFlying();
			OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 4);
		});
		ctx.waitTicks(10);
	}

	/** Drill kits in your layout: where you move something is where it goes from then on; /drill layout off undoes it. */
	private static void layout(ClientGameTestContext ctx) {
		act(ctx, p -> {
			OrbitDrills.layoutMode(p.level().getServer(), "kit");
			OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 0);
		});
		run(ctx, "drill stunslam", 40);
		String kinds = server(ctx, p -> {
			var inv = p.getInventory();
			int axe = -1, mace = -1, wind = -1;
			for (int i = 0; i < 36; i++) {
				if (inv.getItem(i).is(Items.NETHERITE_AXE)) axe = i;
				if (inv.getItem(i).is(Items.MACE)) mace = i;
				if (inv.getItem(i).is(Items.WIND_CHARGE)) wind = i;
			}
			return axe + " " + mace + " " + wind + " " + p.getInventory().getSelectedSlot();
		});
		String[] k = kinds.split(" ");
		check("in your layout: axe, mace and wind charges all there, the axe in your hand", !k[0].equals("-1") && !k[1].equals("-1") && !k[2].equals("-1") && (k[0].equals(k[3]) || Integer.parseInt(k[0]) >= 9), kinds);
		// Move the mace to another hotbar slot: the drill learns it.
		int from = Integer.parseInt(k[1]);
		int to = from == 8 ? 7 : 8;
		act(ctx, p -> {
			var inv = p.getInventory();
			ItemStack mace = inv.getItem(from).copy();
			ItemStack there = inv.getItem(to).copy();
			inv.setItem(to, mace);
			inv.setItem(from, there);
		});
		ctx.waitTicks(25);
		run(ctx, "drill stunslam", 40);
		String mace = server(ctx, p -> p.getInventory().getItem(to).getItem().toString());
		check("moved the mace to slot " + (to + 1) + ": the next kit puts it there", mace.contains("mace"), mace);
		boolean file = server(ctx, p -> java.nio.file.Files.isRegularFile(p.level().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("drill_layout.txt")));
		check("the layout is saved in drill_layout.txt", file, file);
		run(ctx, "drill layout off", 5);
		String own = server(ctx, p -> p.getInventory().getItem(0).getItem() + " " + p.getInventory().getItem(1).getItem());
		check("/drill layout off: the drill's own slots (axe 1, mace 2)", own.contains("axe") && own.contains("mace"), own);
		run(ctx, "drill layout reset", 5);
		act(ctx, p -> {
			OrbitDrills.layoutMode(p.level().getServer(), "off");
			OrbitDrills.setting(p.level().getServer(), "stunslam", "start", 4);
		});
		run(ctx, "hub", 20);
	}

	/** Mace Smash: held above a bot without a shield; the mace from high enough scores, anything else is a miss. */
	private static void maceSmash(ClientGameTestContext ctx) {
		act(ctx, p -> {
			OrbitDrills.setting(p.level().getServer(), "smash", "start", 0);
			OrbitDrills.setting(p.level().getServer(), "smash", "height", 1);
			OrbitDrills.setting(p.level().getServer(), "smash", "bot", 0);
		});
		run(ctx, "drill smash", 40);
		Map<String, String> s = state(ctx);
		check("/drill smash starts it", "smash".equals(s.get("drill")), s.get("line"));
		String kit = server(ctx, p -> p.getInventory().getItem(0).getItem() + " " + p.getInventory().getItem(1).getItem() + " " + (bot(p) != null && bot(p).isBlocking()));
		check("mace smash kit: mace, wind charges; the bot has no shield up", kit.contains("mace") && kit.contains("wind_charge") && kit.endsWith("false"), kit);
		checkHeld(ctx, "mace smash");
		ctx.takeScreenshot("drills-17-smash-held");
		Vec3 b = server(ctx, p -> bot(p).position());
		act(ctx, p -> go(p, b.x, b.y + 2.5, b.z + 1.2, 180, 60));
		hit(ctx, 0, 10);
		ctx.waitTicks(3);
		s = state(ctx);
		check("a mace smash from 10 blocks scores", num(s, "wins") == 1 && s.get("last").matches("(SMASH|NEW_BEST).*"), s.get("line"));
		ctx.waitTicks(40);
		checkHeld(ctx, "held above the bot again");
		act(ctx, p -> go(p, b.x, b.y + 2.5, b.z + 1.2, 180, 60));
		hit(ctx, 2, 10);
		ctx.waitTicks(3);
		s = state(ctx);
		check("the sword instead of the mace: No mace", num(s, "tries") == 2 && s.get("last").startsWith("NO_MACE"), s.get("line"));
		act(ctx, p -> {
			OrbitDrills.setting(p.level().getServer(), "smash", "start", 2);
			OrbitDrills.setting(p.level().getServer(), "smash", "height", 4);
			OrbitDrills.setting(p.level().getServer(), "smash", "bot", 3);
		});
		ctx.waitTicks(10);
	}

	/** Mace Mix: a different mace drill every attempt; a verdict counts for Mix and the next round swaps in. */
	private static void maceMix(ClientGameTestContext ctx) {
		run(ctx, "drills mace", 40);
		Map<String, String> s = state(ctx);
		check("/drills mace starts Mace Mix", "mace".equals(s.get("drill")) && !"none".equals(s.get("round")), s.get("line"));
		ctx.takeScreenshot("drills-18-mace-mix");
		java.util.Set<String> rounds = new java.util.TreeSet<>();
		String last = null;
		boolean changed = true;
		for (int i = 0; i < 6; i++) {
			s = state(ctx);
			String round = s.get("round");
			rounds.add(round);
			if (last != null && last.equals(round)) changed = false;
			last = round;
			int before = num(s, "tries");
			// Any mace hit from above gets a verdict in every round (a stun slam's raised shield: axe, then mace).
			act(ctx, p -> {
				Player b = bot(p);
				if (b == null) return;
				go(p, b.getX(), b.getY() + 2.4, b.getZ() + 1.3, 180, 60);
				var inv = p.getInventory();
				int axe = -1, mace = -1;
				for (int j = 0; j < 9; j++) {
					if (inv.getItem(j).getItem().toString().endsWith("_axe")) axe = j;
					if (inv.getItem(j).is(Items.MACE)) mace = j;
				}
				p.setOnGround(false);
				if (axe >= 0 && b.isBlocking()) {
					p.getInventory().setSelectedSlot(axe);
					p.fallDistance = 12;
					p.attack(b);
				}
				if (mace >= 0) p.getInventory().setSelectedSlot(mace);
				p.fallDistance = 12;
				p.attack(b);
			});
			ctx.waitTicks(3);
			s = state(ctx);
			check("Mace Mix round " + (i + 1) + " (" + round + "): the hit gets a verdict", num(s, "tries") == before + 1, s.get("line"));
			ctx.waitTicks(45);
		}
		check("every verdict brings a different drill", changed, rounds);
		check("several mace drills come up", rounds.size() >= 3, rounds);
		run(ctx, "hub", 20);
	}

	// ------------------------------------------------------------------ lunge swap

	private static void lungeSwap(ClientGameTestContext ctx) {
		run(ctx, "drill lungeswap", 30);
		Map<String, String> s = state(ctx);
		check("/drill lungeswap starts it", "lungeswap".equals(s.get("drill")), s.get("line"));
		String spear = server(ctx, p -> p.getInventory().getItem(0).getItem() + " " + p.getInventory().getItem(0).getEnchantments().size());
		check("lunge swap kit: a Lunge spear", spear.contains("spear") && !spear.endsWith(" 0"), spear);
		checkHeld(ctx, "lunge swap");
		checkBotHeld(ctx, "lunge swap");
		Vec3 at = anchor(ctx);
		clean(ctx);
		ctx.takeScreenshot("drills-03-lungeswap-held");
		// The real jab: the attack key with the spear in hand (fully charged).
		ctx.waitTicks(30);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(3);
		s = state(ctx);
		check("the spear jab is seen as the lunge", !s.getOrDefault("lunge", "-1").equals("-1"), s.get("line"));
		Vec3 after = clientPos(ctx);
		check("held still: the lunge doesn't move you", at != null && after.distanceTo(at) < 0.05, after + " vs " + at);
		act(ctx, p -> {
			p.getInventory().setSelectedSlot(1);
			p.attack(bot(p));
		});
		ctx.waitTicks(2);
		s = state(ctx);
		check("sword hit right after the lunge: a lunge swap", num(s, "wins") == 1 && s.get("last").startsWith("LUNGE_SWAP"), s.get("line"));
		ctx.waitTicks(4);
		ctx.takeScreenshot("drills-04-lungeswap-hit");
		ctx.waitTicks(35);
		int slot = server(ctx, p -> p.getInventory().getSelectedSlot());
		check("reset: still held, the spear back in hand", slot == 0 && anchor(ctx) != null && clientPos(ctx).distanceTo(at) < 0.05, slot);
		// No lunge first: the swap hit alone is a miss.
		act(ctx, p -> {
			p.getInventory().setSelectedSlot(1);
			p.attack(bot(p));
		});
		ctx.waitTicks(2);
		s = state(ctx);
		check("a sword hit without the lunge: no lunge", num(s, "tries") == 2 && s.get("last").startsWith("NO_LUNGE"), s.get("line"));
		// Lunge moves you (a setting): the jab lets go and the dash carries you.
		act(ctx, p -> OrbitDrills.setting(p.level().getServer(), "lungeswap", "moves", 1));
		ctx.waitTicks(40);
		Vec3 far = anchor(ctx);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(4);
		Vec3 moved = clientPos(ctx);
		s = state(ctx);
		check("Lunge moves you: the jab lets go and dashes you at the bot", far != null && anchor(ctx) == null && moved.z < far.z - 0.5, far + " -> " + moved + " " + s.get("line"));
		act(ctx, p -> OrbitDrills.setting(p.level().getServer(), "lungeswap", "moves", 0));
		ctx.waitTicks(5);
	}

	// ------------------------------------------------------------------ breach swap

	private static void breachSwap(ClientGameTestContext ctx) {
		run(ctx, "drill breachswap", 30);
		Map<String, String> s = state(ctx);
		check("/drill breachswap starts it", "breachswap".equals(s.get("drill")), s.get("line"));
		String armor = server(ctx, p -> String.valueOf(bot(p).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem()));
		check("the bot wears netherite", armor.contains("netherite"), armor);
		checkHeld(ctx, "breach swap");
		checkBotHeld(ctx, "breach swap");
		Vec3 at = anchor(ctx);
		clean(ctx);
		ctx.takeScreenshot("drills-05-breachswap-held");
		// The breach swap: the sword in hand for a tick, then the mace and the hit together (one tick's packets).
		act(ctx, p -> p.getInventory().setSelectedSlot(0));
		ctx.waitTicks(3);
		act(ctx, p -> {
			p.getInventory().setSelectedSlot(1);
			p.attack(bot(p));
		});
		ctx.waitTicks(2);
		s = state(ctx);
		check("swap to the Breach mace on the hit: a breach swap", num(s, "wins") == 1 && s.get("last").startsWith("BREACH_SWAP"), s.get("line"));
		ctx.takeScreenshot("drills-06-breachswap-hit");
		ctx.waitTicks(35);
		int slot = server(ctx, p -> p.getInventory().getSelectedSlot());
		check("after the hit: back on the sword, still held in place", slot == 0 && clientPos(ctx).distanceTo(at) < 0.01, slot + " " + clientPos(ctx));
		// Too slow: the mace already in hand before the hit.
		act(ctx, p -> p.getInventory().setSelectedSlot(1));
		ctx.waitTicks(3);
		hit(ctx, 1, 0);
		ctx.waitTicks(2);
		s = state(ctx);
		check("the mace held before the hit: too slow", num(s, "tries") == 2 && s.get("last").startsWith("TOO_SLOW"), s.get("line"));
		ctx.waitTicks(35);
		// No swap: a plain sword hit.
		act(ctx, p -> p.getInventory().setSelectedSlot(0));
		ctx.waitTicks(3);
		hit(ctx, 0, 0);
		ctx.waitTicks(2);
		s = state(ctx);
		check("a plain sword hit: no swap, 1 of 3", num(s, "tries") == 3 && num(s, "wins") == 1 && s.get("last").startsWith("NO_SWAP"), s.get("line"));
		checkBotHeld(ctx, "after three hits");
	}

	// ------------------------------------------------------------------ elytra mace

	private static void elytraMace(ClientGameTestContext ctx) {
		run(ctx, "drill elytramace", 30);
		Map<String, String> s = state(ctx);
		check("/drill elytramace starts it", "elytramace".equals(s.get("drill")), s.get("line"));
		String worn = server(ctx, p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem() + " " + p.getInventory().getItem(1).getItem());
		check("elytra mace kit: the chestplate on, the elytra on the hotbar", worn.contains("chestplate") && worn.contains("elytra"), worn);
		checkHeld(ctx, "elytra mace");
		Vec3 at = anchor(ctx);
		Vec3 b = server(ctx, p -> bot(p).position());
		clean(ctx);
		ctx.takeScreenshot("drills-07-elytra-held");
		// Any input lets go: the forward key.
		ctx.getInput().pressKey(o -> o.keyUp);
		ctx.waitTicks(6);
		s = state(ctx);
		Vec3 now = clientPos(ctx);
		check("forward lets go: you fall", "true".equals(s.get("out")) && "false".equals(s.get("held")) && at != null && now.y < at.y - 0.3, s.get("line") + " y " + now.y);
		// Coming down on the bot, the chestplate on.
		act(ctx, p -> go(p, b.x, b.y + 2.5, b.z + 1.2, 180, 60));
		hit(ctx, 0, 24);
		ctx.waitTicks(2);
		s = state(ctx);
		check("a smash from 24 blocks scores", num(s, "wins") == 1 && num(s, "points") > 48 && s.get("last").matches("(SMASH|NEW_BEST).*"), s.get("line"));
		ctx.waitTicks(4);
		ctx.takeScreenshot("drills-08-elytra-smash");
		ctx.waitTicks(40);
		checkNoFall(ctx, "after the smash");
		checkHeld(ctx, "held at the start again after the hit");
		// A miss: let go and land well away from the bot.
		ctx.getInput().pressKey(o -> o.keyJump);
		ctx.waitTicks(3);
		act(ctx, p -> go(p, b.x + 12, b.y + 3, b.z, 90, 30));
		ctx.waitTicks(30);
		s = state(ctx);
		check("landing away from the bot: a miss with how close you got", num(s, "tries") == 2 && s.get("last").startsWith("MISSED"), s.get("line"));
		checkNoFall(ctx, "after the landing");
		// The time limit: 5 s (a setting), kept up with levitation so you don't land first.
		act(ctx, p -> OrbitDrills.setting(p.level().getServer(), "elytramace", "timer", 0));
		ctx.waitTicks(20);
		ctx.getInput().pressKey(o -> o.keyJump);
		ctx.waitTicks(2);
		act(ctx, p -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.LEVITATION, 140, 0)));
		ctx.waitTicks(112);
		s = state(ctx);
		check("5 s after letting go: out of time", s.get("last").startsWith("TIME"), s.get("line"));
		act(ctx, p -> p.removeEffect(net.minecraft.world.effect.MobEffects.LEVITATION));
		// The bot's shield (a setting): a mace into it ends the attempt as blocked.
		act(ctx, p -> {
			OrbitDrills.setting(p.level().getServer(), "elytramace", "timer", 1);
			OrbitDrills.setting(p.level().getServer(), "elytramace", "shield", 1);
		});
		ctx.waitTicks(30);
		String axe = server(ctx, p -> p.getInventory().getItem(4).getItem() + " " + (bot(p) != null && bot(p).isBlocking()));
		check("Bot shield: up, and an axe in your kit", axe.contains("axe") && axe.endsWith("true"), axe);
		ctx.getInput().pressKey(o -> o.keyUp);
		ctx.waitTicks(3);
		Vec3 b2 = server(ctx, p -> bot(p).position());
		act(ctx, p -> go(p, b2.x, b2.y + 2.5, b2.z + 1.2, 180, 60));
		hit(ctx, 0, 10);
		ctx.waitTicks(2);
		s = state(ctx);
		check("the mace into the bot's shield: blocked", s.get("last").startsWith("BLOCKED"), s.get("line"));
		act(ctx, p -> OrbitDrills.setting(p.level().getServer(), "elytramace", "shield", 0));
		ctx.waitTicks(5);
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
				// Early and a little wide, so your client has the water before you reach it (where it's air: not the pillar).
				if (p.getY() < 64 + 14) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
					BlockPos w = new BlockPos(q.getX() + x, 65, q.getZ() + z);
					if (p.level().getBlockState(w).isAir()) p.level().setBlock(w, Blocks.WATER.defaultBlockState(), 3);
				}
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

	// ------------------------------------------------------------------ the menu, settings and the Practice screen

	private static void click(ClientGameTestContext ctx, int slot, int button) {
		act(ctx, p -> p.containerMenu.clicked(slot, button, net.minecraft.world.inventory.ContainerInput.PICKUP, p));
		ctx.waitTicks(3);
	}

	private static void screens(ClientGameTestContext ctx) {
		run(ctx, "drills", 10);
		ctx.takeScreenshot("drills-13-menu");
		// Stun Slam's settings: the comparator under its tile, then a setting clicked forward and back.
		click(ctx, 19, 0);
		ctx.takeScreenshot("drills-14-settings-page");
		click(ctx, 11, 0);
		String opts = server(ctx, p -> OrbitDrills.options(p.level().getServer(), "stunslam"));
		check("menu: a click moves Drop height to the next value (Random to 4 blocks)", opts.contains("height=0"), opts);
		click(ctx, 11, 1);
		opts = server(ctx, p -> OrbitDrills.options(p.level().getServer(), "stunslam"));
		check("menu: a right click moves it back", opts.contains("height=6"), opts);
		boolean file = server(ctx, p -> java.nio.file.Files.isRegularFile(p.level().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("drill_settings.txt")));
		check("settings back at the defaults leave no settings file", !file, file);
		// Back to the list, then the practice settings page.
		click(ctx, 27, 0);
		click(ctx, 30, 0);
		ctx.takeScreenshot("drills-15-practice-settings");
		click(ctx, 12, 0);
		int ping = ctx.computeOnClient(mc -> com.stellarclient.practice.dojo.OrbitPrefs.pingMs(mc.getSingleplayerServer()));
		check("practice settings: a click on Ping practice sets 25 ms", ping == 25, ping);
		click(ctx, 12, 1);
		click(ctx, 14, 0);
		int info = ctx.computeOnClient(mc -> com.stellarclient.practice.dojo.OrbitPrefs.info(mc.getSingleplayerServer()));
		check("practice settings: a click on Info text makes it a side panel", info == com.stellarclient.practice.dojo.OrbitPrefs.PANEL, info);
		click(ctx, 14, 1);
		act(ctx, ServerPlayer::closeContainer);
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
		ctx.setScreen(() -> new PracticeScreen(null));
		ctx.waitTicks(30);
		ctx.takeScreenshot("drills-16-practice-screen");
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------ ping practice and the info text

	/** How long a command from your game takes to change the world (ms): it sets the info text. */
	private static long commandDelay(ClientGameTestContext ctx, String mode, int want) {
		long t0 = System.nanoTime();
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("orbitsettings info " + mode));
		for (int i = 0; i < 100; i++) {
			if (ctx.computeOnClient(mc -> com.stellarclient.practice.dojo.OrbitPrefs.info(mc.getSingleplayerServer())) == want) break;
			ctx.waitTick();
		}
		return (System.nanoTime() - t0) / 1_000_000L;
	}

	private static void practicePrefs(ClientGameTestContext ctx) {
		long fast = commandDelay(ctx, "off", com.stellarclient.practice.dojo.OrbitPrefs.OFF);
		act(ctx, p -> OrbitDrills.prefs(p.level().getServer(), 200, -1));
		ctx.waitTicks(5);
		int ms = ctx.computeOnClient(mc -> com.stellarclient.practice.PingPractice.ms());
		long slow = commandDelay(ctx, "panel", com.stellarclient.practice.dojo.OrbitPrefs.PANEL);
		check("ping practice 200 ms: what you send arrives 200 ms late", ms == 200 && slow >= 190 && slow > fast + 120, "ping " + ms + ", " + fast + " ms without, " + slow + " ms with");
		act(ctx, p -> OrbitDrills.prefs(p.level().getServer(), 0, -1));
		ctx.waitTicks(5);
		long back = commandDelay(ctx, "off", com.stellarclient.practice.dojo.OrbitPrefs.OFF);
		check("ping practice off: no delay again", ctx.computeOnClient(mc -> com.stellarclient.practice.PingPractice.ms()) == 0 && back < fast + 120, back + " ms");
		// The info text as a side panel: a drill shows its name and stats there.
		act(ctx, p -> OrbitDrills.prefs(p.level().getServer(), -1, com.stellarclient.practice.dojo.OrbitPrefs.PANEL));
		run(ctx, "drill aim", 50);
		String panel = ctx.computeOnClient(mc -> {
			var x = com.stellarclient.practice.dojo.OrbitPrefs.panel(mc.getSingleplayerServer());
			if (x == null) return "none";
			StringBuilder b = new StringBuilder();
			for (var c : x.top()) b.append(c.getString()).append('|');
			return b.toString();
		});
		check("Info text: Side panel shows the drill on the right", panel.startsWith("Aim Trainer|") && panel.contains("Score"), panel);
		clean(ctx);
		ctx.takeScreenshot("drills-17-side-panel");
		act(ctx, p -> OrbitDrills.prefs(p.level().getServer(), -1, com.stellarclient.practice.dojo.OrbitPrefs.OFF));
		ctx.waitTicks(5);
		boolean none = ctx.computeOnClient(mc -> com.stellarclient.practice.dojo.OrbitPrefs.panel(mc.getSingleplayerServer()) == null);
		check("Info text: Off shows no panel", none, none);
		act(ctx, p -> OrbitDrills.prefs(p.level().getServer(), 0, com.stellarclient.practice.dojo.OrbitPrefs.BAR));
		ctx.waitTicks(2);
	}

	// ------------------------------------------------------------------ dying, leaving and coming back

	private static String gear(ClientGameTestContext ctx) {
		return server(ctx, p -> p.getInventory().getItem(5).getHoverName().getString() + " " + p.getInventory().getItem(5).getCount());
	}

	private static void dying(ClientGameTestContext ctx) {
		run(ctx, "drill breachswap", 30);
		check("held before dying", anchor(ctx) != null, anchor(ctx));
		act(ctx, p -> p.level().getServer().getCommands().performPrefixedCommand(p.level().getServer().createCommandSourceStack(), "kill " + p.getScoreboardName()));
		Object before = ctx.computeOnClient(mc -> mc.player);
		// The death screen, or straight back (the world may respawn you at once).
		boolean dead = waitFor(ctx, () -> Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen || Minecraft.getInstance().player != before, 100);
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen) {
				mc.player.respawn();
				mc.gui.setScreen(null);
			}
		});
		ctx.waitTicks(60);
		Map<String, String> s = state(ctx);
		boolean holding = ctx.computeOnClient(mc -> com.stellarclient.practice.dojo.DrillHold.holding(mc.getSingleplayerServer()));
		check("dying mid-drill: back at the hub, not held, the range cleared", dead && "none".equals(s.get("drill")) && "0".equals(s.get("journal")) && !holding, dead + " " + s.get("line") + " holding " + holding);
		check("dying mid-drill: your own gear is back", gear(ctx).equals("Mine 7"), gear(ctx));
	}

	private static void quitting(ClientGameTestContext ctx) {
		run(ctx, "drill elytramace", 30);
		check("held before quitting", anchor(ctx) != null, anchor(ctx));
		ctx.runOnClient(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		waitFor(ctx, () -> Minecraft.getInstance().getSingleplayerServer() == null, 600);
		ctx.waitTicks(20);
		ctx.runOnClient(PracticeWorld::open);
		boolean in = waitFor(ctx, () -> {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc);
		}, 12000);
		ctx.waitTicks(80);
		Map<String, String> s = in ? state(ctx) : Map.of("line", "not in");
		boolean holding = in && ctx.computeOnClient(mc -> com.stellarclient.practice.dojo.DrillHold.holding(mc.getSingleplayerServer()));
		Vec3 at = in ? clientPos(ctx) : Vec3.ZERO;
		check("quitting mid-drill and coming back: at the hub, not held, the range cleared", in && "none".equals(s.get("drill")) && "0".equals(s.get("journal")) && !holding
			&& Math.abs(at.x) < 40, s.get("line") + " holding " + holding + " at " + at);
		check("quitting mid-drill: your own gear is back", in && gear(ctx).equals("Mine 7"), in ? gear(ctx) : "");
	}

	private static void leaving(ClientGameTestContext ctx) {
		run(ctx, "drill stunslam", 30);
		run(ctx, "hub", 20);
		Map<String, String> s = state(ctx);
		check("/hub ends the drill and clears the range", "none".equals(s.get("drill")) && "0".equals(s.get("journal")), s.get("line"));
		check("your own gear is back", gear(ctx).equals("Mine 7"), gear(ctx));
		boolean held = ctx.computeOnClient(mc -> com.stellarclient.practice.dojo.DrillHold.holding(mc.getSingleplayerServer()));
		check("no hold left after /hub", !held, held);
		boolean file = server(ctx, p -> java.nio.file.Files.isRegularFile(p.level().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("drill_gear.json")));
		check("the gear file is gone once your gear is back", !file, file);
		String range = server(ctx, p -> {
			var w = p.level();
			int solid = 0;
			for (int x = -34; x <= 34; x += 3) for (int y = 64; y <= 112; y += 4) for (int z = -34; z <= 34; z += 3)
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
		check("the duel bot is FixzyTheBot (name tag and chat)", tag.startsWith("FixzyTheBot") && named.equals("FixzyTheBot"), tag + " / " + named);
		check("you and the bot both carry the Mace kit", kit.equals("minecraft:mace minecraft:wind_charge minecraft:mace"), kit);
		double top = 0;
		// It needs about 5 s at 2 to 5.5 blocks first, and it often stands closer: give it time.
		for (int i = 0; i < 120 && !s.get("used").contains("smash:"); i++) {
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

		human(ctx);

		run(ctx, "hub", 20);
		s = duel(ctx);
		check("/hub ends the duel", "none".equals(s.get("mode")) && "-1".equals(s.get("area")), s.get("line"));
	}
	private static int count(Map<String, String> s, String what) {
		for (String part : s.get("used").split(",")) if (part.startsWith(what + ":")) return Integer.parseInt(part.substring(what.length() + 1));
		return 0;
	}

	/** Watches the Sword bot fight you for a while (you hit it whenever you can); returns its strafe spells. */
	private static List<Integer> watch(ClientGameTestContext ctx, int ticks) {
		List<Integer> spells = new ArrayList<>();
		int key = 0, len = 0;
		for (int t = 0; t < ticks; t++) {
			final int tick = t;
			int now = server(ctx, p -> {
				Player b = bot(p);
				if (b == null) return 9;
				b.setHealth(b.getMaxHealth());
				// You swing whenever it's in reach (3 blocks to its hitbox) and your sword is charged.
				if (p.getAttackStrengthScale(.5f) > .95f && p.getEyePosition().distanceTo(b.getBoundingBox().getCenter()) < 3.4) { p.attack(b); p.resetAttackStrengthTicker(); }
				return b.xxa > .1f ? 1 : b.xxa < -.1f ? -1 : 0;
			});
			if (now == 9) break;
			if (now == key) len++;
			else { if (key != 0 && len > 0) spells.add(len); key = now; len = 1; }
			ctx.waitTick();
		}
		return spells;
	}

	/** The bot plays like a person: varied strafes, W-taps, jump resets; a weak bot makes beginner's mistakes. */
	private static void human(ClientGameTestContext ctx) {
		start(ctx, "sword");
		act(ctx, p -> com.stellarclient.practice.dojo.OrbitHub.botSkill(p.level().getServer(), 9));
		act(ctx, p -> { Player b = bot(p); if (b != null) go(p, b.getX(), b.getY(), b.getZ() + 5, 180, 0); });
		List<Integer> spells = watch(ctx, 400);
		Map<String, String> s = duel(ctx);
		long lengths = spells.stream().distinct().count();
		check("a skill 9 bot lands hits", count(s, "hit") >= 4, s.get("line"));
		check("it strafes in spells of different lengths, not one rhythm", spells.size() >= 6 && lengths >= 4, spells);
		check("it lets go of W after a sprint hit (W-tap or S-tap)", count(s, "wtap") + count(s, "stap") >= 1, s.get("line"));
		check("it jumps to reset your knockback", count(s, "jumpreset") >= 1, s.get("line"));
		check("it flips its strafe when you hit it", count(s, "switch") >= 1, s.get("line"));
		check("it makes no beginner's mistakes", count(s, "whiff") + count(s, "hesitate") == 0, s.get("line"));

		start(ctx, "sword");
		act(ctx, p -> com.stellarclient.practice.dojo.OrbitHub.botSkill(p.level().getServer(), 1));
		act(ctx, p -> { Player b = bot(p); if (b != null) go(p, b.getX(), b.getY(), b.getZ() + 5, 180, 0); });
		watch(ctx, 400);
		Map<String, String> w = duel(ctx);
		check("a skill 1 bot messes up: stops to think or swings at the air", count(w, "hesitate") + count(w, "whiff") >= 1, w.get("line"));
		check("and does fewer W-taps and jump resets than skill 9",
			count(w, "wtap") + count(w, "stap") + count(w, "jumpreset") < count(s, "wtap") + count(s, "stap") + count(s, "jumpreset"), w.get("line") + " vs " + s.get("line"));
	}
}
//?}
