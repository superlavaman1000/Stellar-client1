package com.stellarclient.insights;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.stellarclient.StellarClient;
import com.stellarclient.data.SaveQueue;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Stellar Insights: records each fight against another player as it happens and keeps the last few for
 * the Insights screen. Fights with mobs aren't kept. The combat tracker calls in here; everything is what
 * the client can see.
 */
public final class StellarInsights {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("insights.json");
	private static final int KEEP = 25;

	private static List<Fight> fights;
	private static Fight current;
	private static long swingsAtStart;
	private static int lastSlot = -1;
	private static LivingEntity opponent;
	/** Whether another player took part in the current fight; fights with only mobs are dropped. */
	private static boolean vsPlayer;
	private static int frameTicks;
	/** Five samples a second, for two minutes at most. */
	private static final int FRAME_EVERY = 4;
	private static final int MAX_FRAMES = 600;

	private StellarInsights() {
	}

	public static List<Fight> fights() {
		if (fights == null) {
			try {
				if (Files.exists(FILE)) fights = GSON.fromJson(Files.readString(FILE), new TypeToken<List<Fight>>() {}.getType());
			} catch (Exception e) {
				StellarClient.LOGGER.warn("Couldn't read insights", e);
			}
			if (fights == null) fights = new ArrayList<>();
		}
		return fights;
	}

	/** Saves in the background. A fight never changes once it is in the list, so a copy of the list is enough. */
	private static void save() {
		List<Fight> now = new ArrayList<>(fights());
		SaveQueue.write(FILE, () -> GSON.toJson(now));
	}

	private static boolean on() {
		return Modules.INSIGHTS.record.get();
	}

	private static long now() {
		return current == null ? 0 : System.currentTimeMillis() - current.startedAt;
	}

	// ---------- hooks from the combat tracker ----------

	/** A fight starts with your hit landing (yourHit) or with someone hitting you. */
	public static void onFightStart(Minecraft mc, boolean yourHit) {
		if (!on()) return;
		current = new Fight();
		current.startedAt = System.currentTimeMillis();
		swingsAtStart = StellarHud.LEFT_CLICKS.total() - (yourHit ? 1 : 0); // count the click that started it
		lastSlot = mc.player == null ? -1 : mc.player.getInventory().getSelectedSlot();
		opponent = playerOrNull(com.stellarclient.pvp.CombatTracker.recentTarget());
		vsPlayer = opponent != null;
		frameTicks = 0;
	}

	private static LivingEntity playerOrNull(LivingEntity e) {
		return e instanceof Player ? e : null;
	}

	public static void onAttack(LivingEntity target, boolean crit) {
		if (current == null || !(target instanceof Player)) return;
		vsPlayer = true;
		current.attacks++;
		if (current.opponent.isEmpty()) current.opponent = target.getName().getString();
		if (opponent == null) opponent = target;
	}

	public static void onHit(LivingEntity target, int combo, boolean crit, float damage) {
		if (current == null || !(target instanceof Player)) return;
		current.hits++;
		if (crit) current.crits++;
		current.longestCombo = Math.max(current.longestCombo, combo);
		current.damageDealt += Math.max(0, damage);
		current.events.add(new Fight.Event(now(), crit ? "crit" : "hit", damage));
	}

	public static void onDamageTaken(float damage) {
		if (current != null) current.damageTaken += Math.max(0, damage);
	}

	public static void onHurt(int comboLost, LivingEntity attacker) {
		// Only players count: a mob hitting you mid-fight isn't part of the report.
		if (current == null || !(attacker instanceof Player)) return;
		vsPlayer = true;
		if (attacker != null && current.opponent.isEmpty()) current.opponent = attacker.getName().getString();
		if (attacker != null && opponent == null) opponent = attacker;
		current.events.add(new Fight.Event(now(), "hurt", 0));
		if (comboLost >= 3) {
			current.combosLost++;
			current.events.add(new Fight.Event(now(), "combo_lost", comboLost));
		}
	}

	public static void onKill() {
		if (current != null) current.result = "win";
	}

	public static void onDeath() {
		if (current != null) current.result = "loss";
	}

	public static void onFightEnd(long durationMs) {
		Fight f = current;
		boolean player = vsPlayer;
		current = null;
		opponent = null;
		vsPlayer = false;
		if (f == null || !player || durationMs < Modules.INSIGHTS.minSeconds.get() * 1000 || f.hits + f.events.size() < 2) return;
		// You never landed a hit and never saw who you fought: nothing worth a report.
		if (f.hits == 0 && f.opponent.isEmpty()) return;
		f.durationMs = durationMs;
		f.swings = (int) Math.max(f.hits, StellarHud.LEFT_CLICKS.total() - swingsAtStart);
		fights().add(0, f);
		while (fights().size() > KEEP) fights().remove(fights().size() - 1);
		save();
		if (Modules.INSIGHTS.report.get()) announce(f);
	}

	/** Counts hotbar switches during a fight. */
	public static void tick(Minecraft mc) {
		if (current == null || mc.player == null) return;
		int slot = mc.player.getInventory().getSelectedSlot();
		if (lastSlot >= 0 && slot != lastSlot) current.hotbarSwitches++;
		lastSlot = slot;
		if (frameTicks++ % FRAME_EVERY == 0 && current.frames.size() < MAX_FRAMES) {
			if (opponent != null && opponent.isRemoved()) opponent = null;
			if (opponent == null) opponent = playerOrNull(com.stellarclient.pvp.CombatTracker.recentTarget());
			var p = mc.player;
			float ox = opponent == null ? Fight.NONE : round(opponent.getX()), oz = opponent == null ? Fight.NONE : round(opponent.getZ());
			current.frames.add(new float[] {now(), round(p.getX()), round(p.getZ()), Math.round(p.getYRot()), ox, oz});
		}
	}

	private static float round(double v) {
		return Math.round(v * 10) / 10f;
	}

	private static void announce(Fight f) {
		String outcome = f.result.equals("win") ? "Won" : f.result.equals("loss") ? "Lost" : "Fight";
		String summary = String.format(Locale.ROOT, "%s vs %s: %d hits, %d%% accuracy, best combo %d", outcome,
			f.opponent.isEmpty() ? "?" : f.opponent, f.hits, Math.round(f.accuracy() * 100), f.longestCombo);
		Notifications.chat(Component.literal(summary + " ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal("[Insights]").withStyle(Style.EMPTY.withColor(ChatFormatting.LIGHT_PURPLE)
				.withClickEvent(new ClickEvent.RunCommand("/stellar insights"))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Open the fight report"))))));
	}

	/** Averages over earlier fights, for "compared to usual". */
	public static Fight average(Fight except) {
		Fight avg = new Fight();
		int n = 0;
		for (Fight f : fights()) {
			if (f == except) continue;
			avg.hits += f.hits;
			avg.swings += f.swings;
			avg.crits += f.crits;
			avg.longestCombo += f.longestCombo;
			avg.combosLost += f.combosLost;
			avg.damageDealt += f.damageDealt;
			avg.damageTaken += f.damageTaken;
			avg.hotbarSwitches += f.hotbarSwitches;
			avg.durationMs += f.durationMs;
			n++;
		}
		if (n == 0) return null;
		avg.hits /= n;
		avg.swings /= n;
		avg.crits /= n;
		avg.longestCombo /= n;
		avg.combosLost /= n;
		avg.damageDealt /= n;
		avg.damageTaken /= n;
		avg.hotbarSwitches /= n;
		avg.durationMs /= n;
		return avg;
	}

	/** A few plain tips from what happened. */
	public static List<String> tips(Fight f) {
		List<String> tips = new ArrayList<>();
		if (f.swings >= 8 && f.accuracy() < 0.45) tips.add("Under half your swings landed. Wait for them to come into reach instead of spam-clicking.");
		if (f.combosLost > 0) tips.add("You lost " + f.combosLost + (f.combosLost == 1 ? " combo" : " combos")
			+ " to a counter-hit. After 3 or 4 hits, strafe out before they turn it around.");
		if (f.hits >= 6 && f.critRate() < 0.1 && !f.opponent.isEmpty()) tips.add("Almost no critical hits. Jump before swinging when you have the space.");
		if (f.damageTaken > f.damageDealt * 1.5 && f.damageTaken > 6) tips.add("You took much more damage than you dealt. Back off and reset when you fall behind.");
		if (f.switchesPerMinute() > 40) tips.add("Lots of hotbar switching. Keep your main weapon in one slot you can reach without looking.");
		if (f.longestCombo >= 5) tips.add("A " + f.longestCombo + "-hit combo. Nice spacing!");
		if (tips.isEmpty()) tips.add("A clean fight. Keep it up!");
		return tips;
	}
}
