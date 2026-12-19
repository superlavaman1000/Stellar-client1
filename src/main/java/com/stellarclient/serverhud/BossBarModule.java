package com.stellarclient.serverhud;

import com.stellarclient.mixin.BossHealthOverlayAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;

/**
 * Boss bars (the Ender Dragon, the Wither and server-made bars such as timers), movable and resizable in the
 * HUD editor. Minecraft still draws them; this only moves and scales where they land.
 */
public class BossBarModule extends VanillaHudElement {
	/** Minecraft's bar: 182 wide, the name 9 px above it, one bar every 19 px, starting 12 px down. */
	private static final int BAR_W = 182;
	private static final int FIRST_BAR_Y = 12;
	private static final int ROW = 19;
	private static final int NAME_ABOVE = 9;
	private static final int BAR_H = 5;

	public BossBarModule() {
		super("boss_bar", "Boss Bar", "Boss and server bars at the top of the screen: move or resize them. Turn off to hide them.");
	}

	/** The bars draw their own sprites; there is no background to change. */
	@Override
	public java.util.List<com.stellarclient.setting.Setting<?>> settings() {
		return super.settings().stream().filter(s -> s != background && s != backgroundOpacity).toList();
	}

	private static BossHealthOverlay overlay(Minecraft mc) {
		return mc.gui == null ? null : mc.gui.hud.getBossOverlay();
	}

	/** How many bars Minecraft draws: it stops once the next one would start below a third of the screen. */
	private static int bars(Minecraft mc) {
		BossHealthOverlay overlay = overlay(mc);
		if (overlay == null) return 0;
		int count = ((BossHealthOverlayAccessor) overlay).stellar$events().size();
		int screenH = mc.getWindow().getGuiScaledHeight();
		int shown = 0;
		for (int y = FIRST_BAR_Y; shown < count; y += ROW) {
			shown++;
			if (y + ROW >= screenH / 3) break;
		}
		return shown;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return bars(mc) > 0;
	}

	@Override
	public int width(Minecraft mc) {
		return BAR_W;
	}

	@Override
	public int height(Minecraft mc) {
		int n = bars(mc);
		return n == 0 ? 0 : (n - 1) * ROW + NAME_ABOVE + BAR_H;
	}

	/** Minecraft's place: centred at the top. */
	@Override
	protected int vanillaLeft(Minecraft mc, int screenW, int w) {
		return (screenW - w) / 2;
	}

	@Override
	protected int vanillaTop(Minecraft mc, int screenH, int h) {
		return FIRST_BAR_Y - NAME_ABOVE;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		BossHealthOverlay overlay = overlay(mc);
		if (overlay == null) return;
		// Minecraft draws the bars at its own place; shift them so that place lands on (left, top).
		g.pose().pushMatrix();
		g.pose().translate(left - (g.guiWidth() / 2 - BAR_W / 2), top - (FIRST_BAR_Y - NAME_ABOVE));
		//? if <1.21.2 {
		/*overlay.render(g.raw());
		*///?} else
		overlay.extractRenderState(g);
		g.pose().popMatrix();
	}
}
