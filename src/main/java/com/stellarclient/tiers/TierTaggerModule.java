package com.stellarclient.tiers;

import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Tier Tagger: each player's PvP tier from MCTiers as a coloured tag by their name, on nametags and in the
 * tab list ("HT3 | Steve"). The tag is only ever the tier (and optionally the gamemode), never a name, so
 * Streamer Mode's name hiding still holds.
 */
public class TierTaggerModule extends Module {
	/** Menu labels and MCTiers' gamemode keys, in menu order. */
	private static final String[][] MODES = {
		{"Highest", ""}, {"Crystal", "vanilla"}, {"Sword", "sword"}, {"Axe", "axe"}, {"Mace", "mace"}, {"UHC", "uhc"},
		{"Pot", "pot"}, {"NethPot", "nethop"}, {"SMP", "smp"}, {"Spear", "spear"}};

	public final ModeSetting gamemode = add(new ModeSetting("gamemode", "Gamemode", "Highest",
		"Highest", "Crystal", "Sword", "Axe", "Mace", "UHC", "Pot", "NethPot", "SMP", "Spear"));
	public final BooleanSetting nametags = add(new BooleanSetting("nametags", "On nametags", true));
	public final BooleanSetting tab = add(new BooleanSetting("tab", "In the tab list", true));
	public final ModeSetting position = add(new ModeSetting("position", "Position", "Before name", "Before name", "After name"));
	public final BooleanSetting showMode = add(new BooleanSetting("show_mode", "Show the gamemode with Highest", false));
	public final BooleanSetting retired = add(new BooleanSetting("retired", "Count retired tiers", true));
	public final ModeSetting unranked = add(new ModeSetting("unranked", "Unranked players", "Hide", "Hide", "-", "?", "N/A", "Unranked"));

	public static final int RETIRED_COLOR = 0xA2D6FF;
	public static final int UNRANKED_COLOR = 0xAAAAAA;

	public TierTaggerModule() {
		super("tier_tagger", "Tier Tagger", "Shows each player's PvP tier from MCTiers (HT1 to LT5) by their name and in the tab list. Looks up the names of players you see on mctiers.net.",
			Category.PVP, false);
	}

	/** The colour MCTiers players know for each tier. */
	public static int color(Tiers.Ranking r) {
		if (r.retired()) return RETIRED_COLOR;
		return switch (r.tier()) {
			case 1 -> r.high() ? 0xE8BA3A : 0xD5B355;
			case 2 -> r.high() ? 0xC4D3E7 : 0xA0A7B2;
			case 3 -> r.high() ? 0xF89F5A : 0xC67B42;
			case 4 -> r.high() ? 0x81749A : 0x655B79;
			default -> r.high() ? 0x8F82A8 : 0x655B79;
		};
	}

	/** The gamemode key for the chosen setting, or "" for Highest. */
	public String modeKey() {
		for (String[] m : MODES) if (gamemode.is(m[0])) return m[1];
		return "";
	}

	private static String modeLabel(String key) {
		for (String[] m : MODES) if (m[1].equals(key)) return m[0];
		return key.isEmpty() ? key : Character.toUpperCase(key.charAt(0)) + key.substring(1);
	}

	/** The ranking to show for this result under the current settings (with its gamemode key), or null. */
	public Map.Entry<String, Tiers.Ranking> pick(Tiers.Result result) {
		if (result == null || !result.ranked()) return null;
		String key = modeKey();
		if (!key.isEmpty()) {
			Tiers.Ranking r = result.rankings().get(key);
			return r == null || (r.retired() && !retired.get()) ? null : Map.entry(key, r);
		}
		Map.Entry<String, Tiers.Ranking> best = null;
		for (Map.Entry<String, Tiers.Ranking> e : result.rankings().entrySet()) {
			Tiers.Ranking r = e.getValue();
			if (r.retired() && !retired.get()) continue;
			if (best == null || better(r, best.getValue())) best = e;
		}
		return best;
	}

	/** More points wins; on a tie an active tier beats a retired one. */
	private static boolean better(Tiers.Ranking a, Tiers.Ranking b) {
		if (a.points() != b.points()) return a.points() > b.points();
		return !a.retired() && b.retired();
	}

	/** The coloured tag for this result ("HT3", the unranked text, or null when nothing should show). */
	public Component tag(Tiers.Result result) {
		if (result == null) return null; // still looking them up
		Map.Entry<String, Tiers.Ranking> pick = pick(result);
		if (pick == null) {
			if (unranked.is("Hide")) return null;
			return Component.literal(unranked.get()).withColor(UNRANKED_COLOR);
		}
		Tiers.Ranking r = pick.getValue();
		MutableComponent c = Component.literal(r.label()).withStyle(s -> s.withColor(color(r)).withBold(r.tier() == 1 && !r.retired()));
		if (showMode.get() && modeKey().isEmpty()) c.append(Component.literal(" " + modeLabel(pick.getKey())).withStyle(s -> s.withColor(color(r)).withBold(false)));
		return c;
	}

	/** name with the player's tier tag added, or name unchanged. */
	public Component decorate(Component name, UUID uuid) {
		if (!enabled || name == null || uuid == null) return name;
		Component tag = tag(Tiers.get(uuid));
		if (tag == null) return name;
		Component bar = Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY);
		if (position.is("After name")) return Component.empty().append(name).append(bar).append(tag);
		return Component.empty().append(tag).append(bar).append(name);
	}

	public Component decorateNametag(Component name, UUID uuid) {
		return nametags.get() ? decorate(name, uuid) : name;
	}

	public Component decorateTab(Component name, UUID uuid) {
		return tab.get() ? decorate(name, uuid) : name;
	}

	@Override
	public int previewHeight() {
		return 46;
	}

	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		MutableComponent row = Component.empty();
		for (int tier = 1; tier <= 5; tier++) {
			for (boolean high : new boolean[] {true, false}) {
				Tiers.Ranking r = new Tiers.Ranking(tier, high, false);
				row.append(Component.literal(r.label()).withStyle(s -> s.withColor(color(r)).withBold(r.tier() == 1)));
				row.append(Component.literal(" "));
			}
		}
		Tiers.Ranking ret = new Tiers.Ranking(2, true, true);
		row.append(Component.literal(ret.label()).withColor(color(ret)));
		int rw = mc.font.width(row);
		int cx = x + (w - rw) / 2, cy = y + 10;
		g.fill(cx - 4, cy - 3, cx + rw + 4, cy + 11, 0x66000000);
		g.text(mc.font, row, cx, cy, 0xFFFFFFFF, true);
		String note = "Gamemode: " + gamemode.get() + " · from mctiers.net";
		g.text(mc.font, note, x + (w - mc.font.width(note)) / 2, cy + 18, Theme.TEXT_FAINT, false);
	}
}
