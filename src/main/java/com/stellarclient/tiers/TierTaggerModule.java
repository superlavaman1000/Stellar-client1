package com.stellarclient.tiers;

import com.stellarclient.badges.NameCache;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
//? if !=1.21.4 && !=1.21.6 {
import net.minecraft.network.chat.FontDescription;
//?}
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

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
	public final ModeSetting display = add(new ModeSetting("display", "Show the tier as", "Text", "Text", "Icon", "Icon and text"));
	public final BooleanSetting showMode = add(new BooleanSetting("show_mode", "Show the gamemode with Highest", false));
	public final BooleanSetting retired = add(new BooleanSetting("retired", "Count retired tiers", true));
	public final ModeSetting unranked = add(new ModeSetting("unranked", "Unranked players", "Hide", "Hide", "-", "?", "N/A", "Unranked"));

	public static final int RETIRED_COLOR = 0xA2D6FF;
	public static final int UNRANKED_COLOR = 0xAAAAAA;
	/** The tier icons: a crest with the tier's number, drawn by tools/tiers/TierFont.java (U+E100 onwards). */
	//? if !=1.21.4 && !=1.21.6 {
	public static final FontDescription ICONS = new FontDescription.Resource(Identifier.fromNamespaceAndPath("stellar", "tiers"));
	//?} else {
	/*public static final Identifier ICONS = Identifier.fromNamespaceAndPath("stellar", "tiers");
	*///?}

	public TierTaggerModule() {
		super("tier_tagger", "Tier Tagger", "Shows each player's PvP tier from MCTiers (HT1 to LT5) by their name and in the tab list, as text or as an icon. Looks up the names of players you see on mctiers.net.",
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

	/**
	 * The icon for a ranking: gold, silver, bronze, amethyst and stone crests for tiers 1 to 5, bright for a high
	 * tier and dark for a low one, and round ice-blue tiles for retired tiers.
	 */
	public static String glyph(Tiers.Ranking r) {
		int tier = Math.max(1, Math.min(5, r.tier()));
		return String.valueOf((char) (0xE100 + (r.retired() ? 10 : 0) + (tier - 1) * 2 + (r.high() ? 0 : 1)));
	}

	/** A ranking as the Display setting shows it: "HT3", its icon, or both. */
	public MutableComponent label(Tiers.Ranking r) {
		MutableComponent text = Component.literal(r.label()).withStyle(s -> s.withColor(color(r)).withBold(r.tier() == 1 && !r.retired()));
		if (display.is("Text")) return text;
		// The icon carries its own colours, so it is drawn white (untinted).
		MutableComponent icon = Component.literal(glyph(r)).withStyle(s -> s.withFont(ICONS).withColor(0xFFFFFF));
		return display.is("Icon") ? icon : Component.empty().append(icon).append(" ").append(text);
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
		MutableComponent c = label(r);
		if (showMode.get() && modeKey().isEmpty()) c.append(Component.literal(" " + modeLabel(pick.getKey())).withStyle(s -> s.withColor(color(r)).withBold(false)));
		return c;
	}

	/** The settings a tag is made from; a new object when one of them changes. */
	private record Look(String gamemode, String display, String position, String unranked, boolean showMode, boolean retired) {
	}

	/** A player's tag, with what it was made from. */
	private record Tag(Tiers.Result result, Look look, Component text) {
	}

	private Look look;
	private final Map<UUID, Tag> tags = new HashMap<>();
	private final NameCache<Component> decorated = new NameCache<>();

	private Look look() {
		Look l = look;
		if (l == null || l.showMode != showMode.get() || l.retired != retired.get() || !gamemode.is(l.gamemode) || !display.is(l.display)
			|| !position.is(l.position) || !unranked.is(l.unranked)) {
			look = l = new Look(gamemode.get(), display.get(), position.get(), unranked.get(), showMode.get(), retired.get());
		}
		return l;
	}

	/** name with the player's tier tag added, or name unchanged. Only put together again when their tier, a setting or the name changed. */
	public Component decorate(Component name, UUID uuid) {
		if (!enabled || name == null || uuid == null) return name;
		Tiers.Result result = Tiers.get(uuid);
		if (result == null) return name; // still looking them up
		Look look = look();
		Tag tag = tags.get(uuid);
		if (tag == null || tag.result != result || tag.look != look) {
			if (tags.size() >= 1000) tags.clear();
			tags.put(uuid, tag = new Tag(result, look, tag(result)));
		}
		if (tag.text == null) return name;
		Component out = decorated.get(uuid, name, tag);
		if (out == null) {
			Component bar = Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY);
			out = position.is("After name") ? Component.empty().append(name).append(bar).append(tag.text)
				: Component.empty().append(tag.text).append(bar).append(name);
			decorated.put(uuid, name, tag, out);
		}
		return out;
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
				row.append(label(r));
				row.append(Component.literal(" "));
			}
		}
		Tiers.Ranking ret = new Tiers.Ranking(2, true, true);
		row.append(label(ret));
		int rw = mc.font.width(row);
		int cx = x + (w - rw) / 2, cy = y + 10;
		g.fill(cx - 4, cy - 3, cx + rw + 4, cy + 11, 0x66000000);
		g.text(mc.font, row, cx, cy, 0xFFFFFFFF, true);
		String note = "Gamemode: " + gamemode.get() + " · from mctiers.net";
		g.text(mc.font, note, x + (w - mc.font.width(note)) / 2, cy + 18, Theme.TEXT_FAINT, false);
	}
}
