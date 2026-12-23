package com.stellarclient.stats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.stellarclient.StellarClient;
import com.stellarclient.config.Profiles;
import com.stellarclient.data.SaveQueue;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.module.Modules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/**
 * Stellar Statistics: counts your fights, playtime and performance, all-time and per session.
 *
 * Everything is measured on this computer from what the client can see. Nothing is sent anywhere.
 */
public final class StellarStats {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("statistics.json");
	private static final long SAVE_EVERY_MS = 60_000;

	/** What's saved to disk. */
	private static final class Data {
		StatBlock total = new StatBlock();
		Map<String, Long> daily = new LinkedHashMap<>();
		Map<String, Long> servers = new LinkedHashMap<>();

		Data copy() {
			Data d = new Data();
			d.total = total.copy();
			d.daily = new LinkedHashMap<>(daily);
			d.servers = new LinkedHashMap<>(servers);
			return d;
		}
	}

	private static Data data;
	private static StatBlock session = new StatBlock();
	private static StatBlock lastSession;
	private static String sessionServer = "";
	private static boolean inWorld;
	private static long lastTickAt;
	private static long lastSaveAt;
	private static double lastX, lastY, lastZ;
	private static boolean hasPos;
	private static float lastHealth = -1;
	private static int sampleTicks;
	/** A summary waiting for the menus to settle after leaving. */
	private static boolean summaryPending;

	private StellarStats() {
	}

	public static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && tracking() && entity instanceof LivingEntity target && target.isAlive()) {
				total().attacks++;
				session.attacks++;
			}
			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() && tracking() && player.getItemInHand(hand).is(Items.ENDER_PEARL) && !player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) {
				total().pearlsThrown++;
				session.pearlsThrown++;
			}
			//? if <1.21.2 {
			/*return net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
			*///?} else
			return InteractionResult.PASS;
		});
		SaveQueue.beforeStop(() -> {
			if (data != null && tracking()) saveSoon();
		});
	}

	private static boolean tracking() {
		return Modules.STATISTICS.track.get();
	}

	private static Data data() {
		if (data == null) {
			try {
				if (Files.exists(FILE)) data = GSON.fromJson(Files.readString(FILE), Data.class);
			} catch (Exception e) {
				StellarClient.LOGGER.warn("Couldn't read statistics, starting fresh", e);
			}
			if (data == null) data = new Data();
			if (data.total == null) data.total = new StatBlock();
			if (data.daily == null) data.daily = new LinkedHashMap<>();
			if (data.servers == null) data.servers = new LinkedHashMap<>();
		}
		return data;
	}

	public static StatBlock total() {
		return data().total;
	}

	public static StatBlock session() {
		return session;
	}

	/** The session that just ended, for the summary screen. */
	public static StatBlock lastSession() {
		return lastSession;
	}

	public static Map<String, Long> daily() {
		return data().daily;
	}

	public static Map<String, Long> servers() {
		return data().servers;
	}

	/** Saves and waits for it: for Stellar Sync, which reads the file straight after. */
	public static void save() {
		saveSoon();
		SaveQueue.flush(2000);
	}

	/** Saves the numbers as they are now, in the background. */
	private static void saveSoon() {
		Data now = data().copy();
		SaveQueue.write(FILE, () -> GSON.toJson(now));
	}

	/** Reads the file again on next use (after Stellar Sync restores it). */
	public static void reload() {
		data = null;
	}

	public static void reset() {
		data = new Data();
		session = new StatBlock();
		saveSoon();
	}

	// ---------- hooks from the combat tracker ----------

	public static void onHit(int combo) {
		if (!tracking()) return;
		for (StatBlock b : new StatBlock[] {total(), session}) {
			b.hits++;
			b.longestCombo = Math.max(b.longestCombo, combo);
		}
	}

	public static void onKill(int streak) {
		if (!tracking()) return;
		for (StatBlock b : new StatBlock[] {total(), session}) {
			b.kills++;
			b.highestStreak = Math.max(b.highestStreak, streak);
		}
	}

	public static void onDeath() {
		if (!tracking()) return;
		total().deaths++;
		session.deaths++;
	}

	public static void onTotemPop() {
		if (!tracking()) return;
		total().totemsPopped++;
		session.totemsPopped++;
	}

	public static void onFightEnd(long ms) {
		if (!tracking() || ms < 1000) return;
		for (StatBlock b : new StatBlock[] {total(), session}) {
			b.fights++;
			b.fightMs += ms;
		}
	}

	// ---------- every tick ----------

	public static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		boolean nowInWorld = mc.level != null && mc.player != null;
		if (nowInWorld && !inWorld) startSession(mc);
		if (!nowInWorld && inWorld) endSession(mc);
		inWorld = nowInWorld;
		if (summaryPending && !nowInWorld && settled(mc.gui.screen())) {
			summaryPending = false;
			mc.gui.setScreen(new SessionSummaryScreen(mc.gui.screen(), lastSession));
		}
		if (!nowInWorld || !tracking()) {
			lastTickAt = now;
			return;
		}

		long dt = Math.min(1000, Math.max(0, now - lastTickAt));
		lastTickAt = now;
		if (!mc.isPaused()) {
			StatBlock total = total();
			total.playMs += dt;
			session.playMs += dt;
			data().daily.merge(LocalDate.now().toString(), dt, Long::sum);
			data().servers.merge(sessionServer, dt, Long::sum);
		}

		var p = mc.player;
		if (hasPos && p.isAlive()) {
			double dx = p.getX() - lastX, dy = p.getY() - lastY, dz = p.getZ() - lastZ;
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d < 12) { // bigger jumps are teleports
				total().distance += d;
				session.distance += d;
			}
		}
		lastX = p.getX();
		lastY = p.getY();
		lastZ = p.getZ();
		hasPos = true;

		float health = p.getHealth();
		if (lastHealth >= 0 && health < lastHealth && p.isAlive()) {
			total().damageTaken += lastHealth - health;
			session.damageTaken += lastHealth - health;
		}
		lastHealth = health;

		int cps = StellarHud.LEFT_CLICKS.cps();
		if (cps > session.highestCps && cps < 40) {
			session.highestCps = cps;
			total().highestCps = Math.max(total().highestCps, cps);
		}

		if (++sampleTicks >= 20 && !mc.isPaused()) {
			sampleTicks = 0;
			int fps = mc.getFps();
			for (StatBlock b : new StatBlock[] {total(), session}) {
				b.fpsSum += fps;
				b.fpsSamples++;
			}
			int ping = ping(mc);
			if (ping > 0) {
				for (StatBlock b : new StatBlock[] {total(), session}) {
					b.pingSum += ping;
					b.pingSamples++;
				}
			}
		}

		if (now - lastSaveAt > SAVE_EVERY_MS) {
			lastSaveAt = now;
			saveSoon();
		}
	}

	private static int ping(Minecraft mc) {
		if (mc.getConnection() == null || mc.hasSingleplayerServer()) return 0;
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? 0 : info.getLatency();
	}

	/** Leaving goes through "Saving world" screens; the summary waits for the menu that comes after. */
	private static boolean settled(net.minecraft.client.gui.screens.Screen screen) {
		return screen instanceof net.minecraft.client.gui.screens.TitleScreen
			|| screen instanceof com.stellarclient.gui.StellarTitleScreen
			|| screen instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
			|| screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen;
	}

	private static void startSession(Minecraft mc) {
		summaryPending = false;
		session = new StatBlock();
		String key = Profiles.currentKey(mc);
		sessionServer = key == null ? "Singleplayer" : key;
		hasPos = false;
		lastHealth = -1;
		lastTickAt = System.currentTimeMillis();
	}

	private static void endSession(Minecraft mc) {
		saveSoon();
		if (!tracking() || session.playMs < 30_000) return;
		lastSession = session;
		summaryPending = Modules.STATISTICS.summary.get();
	}

	/** Seven most recent days, oldest first, as date and milliseconds played. */
	public static long[] lastWeek() {
		long[] out = new long[7];
		LocalDate today = LocalDate.now();
		for (int i = 0; i < 7; i++) out[i] = data().daily.getOrDefault(today.minusDays(6 - i).toString(), 0L);
		return out;
	}
}
