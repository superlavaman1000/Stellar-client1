package com.stellarclient.badges;

import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Shows Stellar badges in front of player names. */
public class BadgesModule extends Module {
	public final BooleanSetting nametags = add(new BooleanSetting("nametags", "On nametags", true));
	public final BooleanSetting tab = add(new BooleanSetting("tab", "In the tab list", true));
	public final BooleanSetting ownNametag = add(new BooleanSetting("own_nametag", "Your own nametag in third person", true));
	public final BooleanSetting special = add(new BooleanSetting("special", "Special badges (Founder, Developer, ...)", true));

	public BadgesModule() {
		super("badges", "Stellar Badges", "A star before the names of Stellar players, in their rank's colour.", Category.COSMETICS, true);
	}

	@Override
	public String description() {
		Badges.Entry e = mine();
		if (e == null) return super.description();
		String extra = e.badges().isEmpty() ? "" : ", " + e.badges().get(0).label;
		return "You: " + e.rank().label + extra + ". A star before the names of Stellar players.";
	}

	private static Badges.Entry mine() {
		Minecraft mc = Minecraft.getInstance();
		UUID id = mc.player != null ? mc.player.getUUID() : mc.getUser().getProfileId();
		return Badges.of(id, mc.getUser().getName());
	}

	@Override
	public int previewHeight() {
		return 46;
	}

	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		Badges.Entry e = mine();
		Component icons = Component.empty()
			.append(Component.literal(Badges.Badge.STELLAR.glyph()).withStyle(s -> s.withFont(Badges.FONT).withColor(e.rank().color)));
		if (special.get() && !e.badges().isEmpty()) {
			icons = Component.empty().append(icons)
				.append(Component.literal(e.badges().get(0).glyph()).withStyle(s -> s.withFont(Badges.FONT).withColor(0xFFFFFF)));
		}
		Component line = Component.empty().append(icons).append(Component.literal(" ").withStyle(s -> s.withFont(Badges.FONT)))
			.append(Component.literal(mc.getUser().getName()));
		int lw = mc.font.width(line);
		int cx = x + (w - lw) / 2, cy = y + 10;
		g.fill(cx - 4, cy - 3, cx + lw + 4, cy + 11, 0x66000000);
		g.text(mc.font, line, cx, cy, 0xFFFFFFFF, true);
		String rank = e.rank().label + (e.badges().isEmpty() ? "" : " · " + String.join(", ", e.badges().stream().map(b -> b.label).toList()));
		g.text(mc.font, rank, x + (w - mc.font.width(rank)) / 2, cy + 18, Theme.TEXT_FAINT, false);
	}
}
