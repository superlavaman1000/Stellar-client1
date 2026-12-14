package com.stellarclient.pvp;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

/**
 * Recolors the tint entities flash when they take damage.
 *
 * Minecraft paints that flash from the top half of a small overlay texture; this repaints those pixels.
 */
public class HitColorModule extends Module {
	/** Vanilla's tint: red at 70% strength. */
	private static final int VANILLA = 0xB2FF0000;

	public final ColorSetting color = add(new ColorSetting("color", "Hit color", 0xFF8B5CF6));
	public final NumberSetting strength = add(new NumberSetting("strength", "Strength", 70, 10, 100, 5, "%"));

	private static DynamicTexture texture;
	private int applied = VANILLA;

	public HitColorModule() {
		super("hit_color", "Hit Color", "Change the color entities flash when they get hit.", Category.PVP, false);
	}

	public static void attach(DynamicTexture overlay) {
		texture = overlay;
	}

	/** The tint now in use, with alpha. */
	public int tint() {
		if (!enabled) return VANILLA;
		int alpha = (int) Math.round(strength.get() / 100.0 * 255);
		return alpha << 24 | (color.get() & 0xFFFFFF);
	}

	@Override
	public void tick(Minecraft mc) {
		int want = tint();
		if (want != applied && texture != null) {
			paint(want);
			applied = want;
		}
	}

	private static void paint(int argb) {
		NativeImage pixels = texture.getPixels();
		if (pixels == null) return;
		for (int y = 0; y < 8; y++) {
			for (int x = 0; x < 16; x++) pixels.setPixel(x, y, argb);
		}
		texture.upload();
	}
}
