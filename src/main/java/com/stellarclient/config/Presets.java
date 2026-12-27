package com.stellarclient.config;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import java.util.List;
import java.util.Set;

/** Built-in PvP presets: each switches on the HUD elements and features that matter for that game mode. */
public final class Presets {
	/** Feature modules (besides the HUD) that presets switch on or off. */
	private static final List<String> MANAGED = List.of("crosshair", "toggle_sprint", "overlays");

	public record Preset(String name, String description, Set<String> modules) {
		/** Turns every HUD element and managed feature off, then this preset's on (auto-placed so nothing overlaps). */
		public void apply() {
			for (HudModule m : StellarHud.MODULES) m.setEnabledQuietly(false);
			for (String id : MANAGED) {
				Module m = Modules.byId(id);
				if (m != null) m.setEnabled(false);
			}
			for (HudModule m : StellarHud.MODULES) {
				if (modules.contains(m.id())) {
					m.resetPosition();
					m.setEnabled(true);
				}
			}
			for (String id : MANAGED) {
				Module m = Modules.byId(id);
				if (m != null && modules.contains(id)) m.setEnabled(true);
			}
		}
	}

	private static Preset p(String name, String description, String... ids) {
		return new Preset(name, description, Set.of(ids));
	}

	public static final List<Preset> ALL = List.of(
		p("Sword PvP", "Combo, reach, CPS and keystrokes for sword fights.",
			"fps", "cps", "keystrokes", "combo", "reach", "armor_status", "potion_effects", "attack_cooldown", "crosshair", "toggle_sprint", "overlays"),
		p("Axe PvP", "Attack timing, shield cooldowns and durability.",
			"fps", "cps", "combo", "reach", "armor_status", "attack_cooldown", "cooldowns", "durability_warning", "shield_colors", "crosshair", "toggle_sprint", "overlays"),
		p("Crystal PvP", "Totems, pops, pearls and low-health alerts.",
			"fps", "ping", "totem_counter", "totem_pops", "armor_status", "durability_warning", "pearl_counter", "cooldowns", "low_health", "crosshair", "toggle_sprint", "overlays"),
		p("Mace PvP", "Wind charge cooldowns, totems and reach.",
			"fps", "ping", "combo", "reach", "cooldowns", "armor_status", "totem_counter", "totem_pops", "durability_warning", "crosshair", "toggle_sprint", "overlays"),
		p("Spear PvP", "Reach and attack timing.",
			"fps", "ping", "combo", "reach", "attack_cooldown", "armor_status", "durability_warning", "crosshair", "toggle_sprint"),
		p("Diamond SMP", "Survival multiplayer: position, compass and supplies.",
			"fps", "coordinates", "direction", "armor_status", "potion_effects", "totem_counter", "pearl_counter", "cooldowns", "durability_warning", "clock", "toggle_sprint"),
		p("Netherite SMP", "Diamond SMP plus pops and golden apples.",
			"fps", "coordinates", "direction", "armor_status", "potion_effects", "totem_counter", "totem_pops", "gapple_counter", "pearl_counter", "cooldowns", "durability_warning", "clock", "toggle_sprint"),
		p("UHC", "No natural regen: health, apples and arrows.",
			"fps", "coordinates", "direction", "armor_status", "potion_effects", "gapple_counter", "arrow_counter", "low_health", "toggle_sprint"),
		p("Pot PvP", "Potions left, active effects and pearls.",
			"fps", "cps", "ping", "combo", "potion_effects", "potion_counter", "armor_status", "pearl_counter", "crosshair", "toggle_sprint", "overlays"),
		p("Netherite Pot", "Pot PvP plus durability and golden apples.",
			"fps", "cps", "ping", "combo", "potion_effects", "potion_counter", "armor_status", "pearl_counter", "durability_warning", "gapple_counter", "crosshair", "toggle_sprint", "overlays"),
		p("Bedwars", "Keystrokes, CPS, combo and resources.",
			"fps", "cps", "ping", "keystrokes", "combo", "reach", "armor_status", "potion_effects", "arrow_counter", "pearl_counter", "crosshair", "toggle_sprint"),
		p("Skywars", "Fast fights with bows and pearls.",
			"fps", "cps", "keystrokes", "combo", "reach", "armor_status", "arrow_counter", "pearl_counter", "potion_effects", "crosshair", "toggle_sprint"),
		p("Practice", "Everything for training: combo, reach, timers and streaks.",
			"fps", "cps", "keystrokes", "combo", "reach", "ping", "attack_cooldown", "fight_timer", "kill_streak", "armor_status", "potion_effects", "crosshair", "toggle_sprint", "overlays"),
		p("Vanilla", "Turns the Stellar HUD and PvP features off.")
	);

	private Presets() {
	}
}
