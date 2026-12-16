package com.stellarclient.cosmetics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Auras in menus: the same {@link AuraPattern} and sprites as in the world, drawn flat around the preview
 * player (no world needed). Call twice per frame, once before the player (the sprites behind it) and once
 * after (the ones in front).
 */
public final class AuraPreview {
	private AuraPreview() {
	}

	private record Placed(double depth, int sx, int sy, int px, int sprite, int argb) {
	}

	/**
	 * Draws the half of the aura behind ({@code back}) or in front of the player. {@code cx, floorY} is the
	 * point between the feet, {@code size} pixels per block, {@code age} the time in ticks.
	 */
	public static void draw(GuiGraphicsExtractor g, Cosmetic aura, int cx, int floorY, int size, float age, boolean back) {
		List<Placed> list = new ArrayList<>();
		// Seen from the front and a little above: z toward you, so negative z is behind the player.
		AuraPattern.emit(aura, age, 0, 0, 0, 1.0, (x, y, z, sprite, tint, sz, alpha, rot) -> {
			if ((z < 0) != back || alpha <= 0.02f) return;
			int px = Math.max(3, (int) Math.round(sz * size));
			int sx = (int) Math.round(cx + x * size - px / 2.0);
			int sy = (int) Math.round(floorY - y * size + z * size * 0.18 - px / 2.0);
			int a = Math.min(255, (int) (alpha * ((tint >>> 24) & 255)));
			list.add(new Placed(z, sx, sy, px, sprite, a << 24 | (tint & 0xFFFFFF)));
		});
		list.sort((a, b) -> Double.compare(a.depth, b.depth));
		var atlas = Auras.atlas();
		for (Placed p : list) {
			int col = p.sprite % AuraSprites.COLS, row = p.sprite / AuraSprites.COLS;
			g.blit(RenderPipelines.GUI_TEXTURED, atlas, p.sx, p.sy, col * AuraSprites.CELL, row * AuraSprites.CELL, p.px, p.px,
				AuraSprites.CELL, AuraSprites.CELL, AuraSprites.WIDTH, AuraSprites.HEIGHT, p.argb);
		}
	}
}
