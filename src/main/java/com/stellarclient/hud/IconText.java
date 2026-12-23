package com.stellarclient.hud;

import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** An item icon followed by a short text, e.g. a totem with "x3". Hidden when the text function returns null. */
public class IconText extends HudModule {
	private final Function<Minecraft, ItemStack> icon;
	private final Function<Minecraft, String> text;
	public final BooleanSetting hideWhenEmpty = add(new BooleanSetting("hide_when_empty", "Hide when empty", true));

	public IconText(String id, String name, String description, Category category, int x, int y, boolean right,
		Function<Minecraft, ItemStack> icon, Function<Minecraft, String> text) {
		super(id, name, description, category, false, x, y, right, false);
		this.icon = icon;
		this.text = text;
	}

	/** The text of the drawing going on, worked out once: it may have to look through the whole inventory. */
	private String kept;
	private boolean known;

	@Override
	protected void forget() {
		kept = null;
		known = false;
	}

	private String current(Minecraft mc) {
		if (!holding()) return work(mc);
		if (!known) {
			kept = work(mc);
			known = true;
		}
		return kept;
	}

	private String work(Minecraft mc) {
		if (mc.player == null) return null;
		String t = text.apply(mc);
		return t == null && !hideWhenEmpty.get() ? "0" : t;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return current(mc) != null;
	}

	@Override
	public int width(Minecraft mc) {
		String t = current(mc);
		return 4 + 16 + 3 + (t == null ? 0 : HudText.width(mc.font, t)) + 5 + extraPadding() * 2;
	}

	@Override
	public int height(Minecraft mc) {
		return 20 + extraPadding() * 2;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		String t = current(mc);
		accentPanel(g, left, top, unscaledWidth(mc), unscaledHeight(mc));
		int pad = extraPadding();
		g.item(icon.apply(mc), left + 4 + pad, top + 2 + pad);
		HudText.draw(g, mc.font, t, left + 23 + pad, top + 6 + pad, text(), true);
	}
}
