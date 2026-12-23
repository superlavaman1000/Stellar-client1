package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.Remembered;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Flashes a warning, and optionally reddens the screen edges, when your health drops low. */
public class LowHealthModule extends HudModule {
	private final NumberSetting threshold = add(new NumberSetting("threshold", "Warn at hearts", 3, 0.5, 10, 0.5, " ♥"));
	private final BooleanSetting edgeGlow = add(new BooleanSetting("edge_glow", "Red screen edges", true));
	/** One low note as your health drops below the line; off unless you turn it on. Also on the Sounds page. */
	public final BooleanSetting sound = add(new BooleanSetting("sound", "Warning sound", false));
	/** The setting above, for the Sounds page (set when the module is made). */
	public static BooleanSetting SOUND;
	private boolean wasLow;
	private final Remembered.Decimal hearts = new Remembered.Decimal(1, " ♥");

	public LowHealthModule() {
		super("low_health", "Low Health Warning", "A flashing alert when your health is low.", Category.PVP, false, 0, 60, false, true);
		SOUND = sound;
	}

	@Override
	public void tick(Minecraft mc) {
		boolean low = enabled && low(mc);
		if (low && !wasLow && sound.get()) playSound();
		wasLow = low;
	}

	/** The warning note (also the Sounds page's preview). */
	public static void playSound() {
		com.stellarclient.sound.StellarAudio.play(com.stellarclient.sound.StellarAudio.Kind.ALERTS,
			net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 0.6f);
	}

	private float health(Minecraft mc) {
		return mc.player == null ? 20 : mc.player.getHealth() + mc.player.getAbsorptionAmount();
	}

	private boolean low(Minecraft mc) {
		return mc.player != null && mc.player.isAlive() && health(mc) <= threshold.get() * 2;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return low(mc);
	}

	private String line(Minecraft mc) {
		return "LOW HEALTH  " + hearts.of(health(mc) / 2);
	}

	@Override
	public int width(Minecraft mc) {
		return HudText.width(mc.font, line(mc)) + 12;
	}

	@Override
	public int height(Minecraft mc) {
		return 15;
	}

	private static float pulse() {
		return (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 120.0));
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		int alpha = 0x90 + Math.round(0x60 * pulse());
		Theme.panel(g, left, top, unscaledWidth(mc), unscaledHeight(mc), (alpha << 24) | 0x7F1D1D);
		HudText.draw(g, mc.font, line(mc), left + 6, top + 4, Theme.TEXT, true);
	}

	@Override
	public void renderScreenOverlay(GuiGraphicsExtractor g, Minecraft mc) {
		if (!edgeGlow.get() || !low(mc)) return;
		int a = Math.round(0x50 * (0.4f + 0.6f * pulse()));
		int red = (a << 24) | 0xDC2626;
		int w = g.guiWidth();
		int h = g.guiHeight();
		int d = Math.max(16, Math.min(w, h) / 8);
		g.fillGradient(0, 0, w, d, red, 0);
		g.fillGradient(0, h - d, w, h, 0, red);
	}

	/** Centered at the bottom, above the hotbar, unless moved. */
	@Override
	public int screenLeft(Minecraft mc, int screenW) {
		return x == 0 && anchorBottom && !anchorRight ? (screenW - screenWidth(mc)) / 2 : super.screenLeft(mc, screenW);
	}
}
