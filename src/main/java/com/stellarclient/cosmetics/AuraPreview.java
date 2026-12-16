package com.stellarclient.cosmetics;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Auras in menus: Minecraft's particle sprites animated around the preview player the way the aura moves in
 * the world (no world needed). Call twice per frame, once before the player (the particles behind it) and
 * once after (the ones in front).
 */
public final class AuraPreview {
	private static final int[] FESTIVE = {0xFFE0283A, 0xFF2ACB55, 0xFFFFD45A, 0xFF4FA8FF};

	private AuraPreview() {
	}

	private static Identifier tex(String name) {
		return Identifier.withDefaultNamespace("textures/particle/" + name + ".png");
	}

	/** One particle: position in blocks around the feet (x right, y up, z toward you), sprite, tint, size in blocks. */
	private static void put(GuiGraphicsExtractor g, int cx, int floorY, int size, boolean back, double x, double y, double z, String sprite, int tint,
		double scale, float alpha) {
		if ((z < 0) != back || alpha <= 0.02f) return;
		int px = (int) Math.round(scale * size);
		px = Math.max(3, px);
		int sx = (int) Math.round(cx + x * size - px / 2.0);
		int sy = (int) Math.round(floorY - y * size + z * size * 0.18 - px / 2.0);
		int a = Math.min(255, (int) (alpha * 255));
		g.blit(RenderPipelines.GUI_TEXTURED, tex(sprite), sx, sy, 0, 0, px, px, 8, 8, 8, 8, a << 24 | (tint & 0xFFFFFF));
	}

	private static double frac(double v) {
		return v - Math.floor(v);
	}

	public static void draw(GuiGraphicsExtractor g, Cosmetic aura, int cx, int floorY, int size, float age, boolean back) {
		double t = age;
		switch (aura) {
			case SNOWFALL -> {
				for (int i = 0; i < 18; i++) {
					double life = frac(t / 90.0 + i * 0.137);
					double a = i * 2.39;
					double r = 0.4 + (i % 5) * 0.22;
					double x = Math.cos(a) * r + Math.sin(t * 0.03 + i) * 0.08, z = Math.sin(a) * r;
					double y = 2.4 - life * 2.4;
					put(g, cx, floorY, size, back, x, y, z, "generic_" + (i % 3 + 1), 0xFFFFFFFF, 0.12 + (i % 3) * 0.03, (float) Math.min(1, (1 - life) * 3));
				}
			}
			case FESTIVE_LIGHTS -> {
				for (int i = 0; i < 4; i++) {
					for (int trail = 0; trail < 6; trail++) {
						double a = (t - trail * 1.2) * 0.12 + i * Math.PI / 2;
						double y = 1.0 + Math.sin((t - trail) * 0.05 + i) * 0.35;
						put(g, cx, floorY, size, back, Math.cos(a) * 0.75, y, Math.sin(a) * 0.75, "generic_2", FESTIVE[i], 0.16 - trail * 0.015,
							1f - trail * 0.15f);
					}
				}
			}
			case TINSEL -> {
				for (int i = 0; i < 28; i++) {
					double a = t * 0.35 - i * 0.42;
					double y = frac(t * 0.0225 - i * 0.036) * 2.0;
					put(g, cx, floorY, size, back, Math.cos(a) * 0.7, y, Math.sin(a) * 0.7, "glitter_" + (i % 8), i % 2 == 0 ? 0xFFFFD45A : 0xFFFFF4C8,
						0.16, 1f - i / 30f);
				}
			}
			case HEARTS -> {
				for (int i = 0; i < 5; i++) {
					double life = frac(t / 60.0 + i * 0.2);
					double x = Math.sin(i * 2.1) * 0.45, z = Math.cos(i * 2.1) * 0.45;
					put(g, cx, floorY, size, back, x, 2.0 + life * 0.9, z, "heart", 0xFFFFFFFF, 0.22, (float) Math.min(1, (1 - life) * 2.5));
				}
			}
			case EMBERS -> {
				for (int i = 0; i < 16; i++) {
					double a = i / 16.0 * Math.PI * 2;
					double life = frac(t / 25.0 + i * 0.31);
					put(g, cx, floorY, size, back, Math.cos(a) * 0.6, 0.08 + life * 0.35, Math.sin(a) * 0.6, "flame", 0xFFFFFFFF, 0.16 * (1 - life * 0.5),
						(float) (1 - life));
				}
			}
			case SOUL_FIRE -> {
				for (int i = 0; i < 22; i++) {
					double a = t * 0.2 - i * 0.35 + (i % 2) * Math.PI;
					double y = 0.2 + frac(t * 0.015 - i * 0.04 + (i % 2) * 0.5) * 1.8;
					put(g, cx, floorY, size, back, Math.cos(a) * 0.65, y, Math.sin(a) * 0.65, "soul_fire_flame", 0xFFFFFFFF, 0.17, 1f - (i % 11) / 13f);
				}
			}
			case CHERRY_BLOSSOM -> {
				for (int i = 0; i < 14; i++) {
					double life = frac(t / 110.0 + i * 0.173);
					double a = i * 2.39;
					double r = 0.3 + (i % 4) * 0.25;
					double x = Math.cos(a) * r + Math.sin(t * 0.05 + i) * 0.15, z = Math.sin(a) * r;
					put(g, cx, floorY, size, back, x, 2.5 - life * 2.5, z, "cherry_" + (i % 12), 0xFFFFFFFF, 0.16, (float) Math.min(1, (1 - life) * 3));
				}
			}
			case ENCHANTED -> {
				String letters = "abcdefghijklmnopqrstuvwxyz";
				for (int i = 0; i < 16; i++) {
					double life = frac(t / 40.0 + i * 0.0625);
					double a = i * 2.2;
					double r = 1.2 * (1 - life);
					double y = 1.0 + 1.0 * (1 - life) * ((i % 3) / 2.0);
					put(g, cx, floorY, size, back, Math.cos(a) * r, y, Math.sin(a) * r, "sga_" + letters.charAt(i % 26), 0xFFFFFFFF, 0.14,
						(float) Math.min(1, life * 4) * (float) (1 - life * 0.3));
				}
			}
			case STARDUST_TRAIL -> {
				for (int i = 0; i < 3; i++) {
					for (int trail = 0; trail < 8; trail++) {
						double a = (t - trail) * 0.16 + i * Math.PI * 2 / 3;
						double y = 1.1 + Math.sin(a * 0.5 + i) * 0.5;
						int col = com.stellarclient.hud.Theme.mix(0xFFB18CF7, 0xFF22D3EE, trail / 8f);
						put(g, cx, floorY, size, back, Math.cos(a) * 0.85, y, Math.sin(a) * 0.85, trail == 0 ? "glitter_0" : "generic_" + Math.min(7, trail),
							col, 0.15, 1f - trail / 9f);
					}
				}
			}
			case MELODY -> {
				int[] cols = {0xFF5BE37A, 0xFFFF5A8A, 0xFF4FA8FF, 0xFFFFD45A};
				for (int i = 0; i < 6; i++) {
					double life = frac(t / 50.0 + i / 6.0);
					double x = Math.sin(i * 1.9) * 0.4, z = Math.cos(i * 1.9) * 0.4;
					put(g, cx, floorY, size, back, x + Math.sin(life * 6) * 0.05, 2.0 + life * 0.8, z, "note", cols[i % 4], 0.2,
						(float) Math.min(1, (1 - life) * 2.5));
				}
			}
			default -> {
			}
		}
	}
}
