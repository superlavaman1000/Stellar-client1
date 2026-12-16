package com.stellarclient.gui.title;

import com.stellarclient.StellarClient;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The title screen's sky, back to front: midnight, two drifting nebula layers (white cloud textures tinted with
 * the theme's colours, so every theme gets its own nebula), the starfield, the planet's glowing curve, a soft light
 * under the pointer, then a vignette. The layers shift with the mouse by different amounts for parallax.
 * About 300 draw calls a frame; the textures do the heavy lifting (tools/title/make_nebula.py renders them).
 */
public final class TitleSky {
	private static final Identifier NEBULA_FAR = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/title/nebula_far.png");
	private static final Identifier NEBULA_NEAR = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/title/nebula_near.png");
	private static final Identifier VIGNETTE = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/title/vignette.png");
	private static final int NEB_W = 512;
	private static final int NEB_H = 288;
	private static final int VIG_W = 256;
	private static final int VIG_H = 144;
	public static final int MIDNIGHT = 0xFF05040C;

	private float px, py;
	private long last = System.currentTimeMillis();

	/** Call once a frame before draw: eases the parallax toward the pointer. */
	public void update(int mouseX, int mouseY, int w, int h, boolean animate) {
		long now = System.currentTimeMillis();
		float dt = Math.min(100f, now - last);
		last = now;
		float tx = animate ? Math.max(-1, Math.min(1, (mouseX - w / 2f) / Math.max(1f, w / 2f))) : 0;
		float ty = animate ? Math.max(-1, Math.min(1, (mouseY - h / 2f) / Math.max(1f, h / 2f))) : 0;
		px = Motion.follow(px, tx, dt, animate ? 900f : 0f);
		py = Motion.follow(py, ty, dt, animate ? 900f : 0f);
	}

	/**
	 * warp 0..1 is the jump when leaving the screen: the sky pushes in and the stars stream out from the middle.
	 * warpTravel is how far those stars have flown (grows while warping).
	 */
	public void draw(GuiGraphicsExtractor g, int w, int h, int mouseX, int mouseY, boolean animate, boolean stars,
		float warp, float warpTravel) {
		double t = animate ? System.currentTimeMillis() / 1000.0 : 0;
		g.fill(0, 0, w, h, MIDNIGHT);

		boolean zoom = warp > 0.001f;
		if (zoom) {
			float s = 1 + 0.07f * warp;
			g.pose().pushMatrix();
			g.pose().translate(w / 2f, h / 2f);
			g.pose().scale(s, s);
			g.pose().translate(-w / 2f, -h / 2f);
		}

		// Nebula: the far layer moves least, the near one most, drifting slowly in opposite directions.
		float breathe = 0.9f + 0.1f * (float) Math.sin(t / 6);
		texture(g, NEBULA_FAR, NEB_W, NEB_H, w, h, 1.14f,
			-px * 8 + (float) Math.sin(t / 31) * 7, -py * 5 + (float) Math.cos(t / 37) * 4,
			Motion.fade(Theme.PRIMARY, 0.62f * breathe));
		texture(g, NEBULA_NEAR, NEB_W, NEB_H, w, h, 1.22f,
			-px * 16 - (float) Math.sin(t / 27) * 9, -py * 10 - (float) Math.cos(t / 33) * 5,
			Motion.fade(Theme.SECONDARY, 0.5f * (1.9f - breathe)));

		if (stars) Starfield.draw(g, w, h, 1f, -px * 10, -py * 7);
		if (stars && zoom) Starfield.drawWarp(g, w, h, w / 2f, h / 2f, warpTravel, warp, warp);

		planet(g, w, h, t, -px * 14, -py * 6);

		// A faint light that follows the pointer, so the sky feels alive under your hand.
		if (animate && !zoom) Ui.glow(g, mouseX, mouseY, 64, 42, Theme.LAVENDER, 0x12);

		if (zoom) g.pose().popMatrix();

		texture(g, VIGNETTE, VIG_W, VIG_H, w, h, 1f, 0, 0, 0xFFFFFFFF);
		// Darken the left side so the menu reads cleanly over the nebula.
		int shade = Math.min(w / 2, 260);
		Ui.hGradient(g, 0, 0, shade, h, 0xC805040C, 0x8005040C, 0x0005040C);
	}

	/** Both nebula layers, centred and still, at the given strength (the intro uses this behind the warp). */
	public static void nebula(GuiGraphicsExtractor g, int w, int h, float alpha) {
		if (alpha <= 0.01f) return;
		texture(g, NEBULA_FAR, NEB_W, NEB_H, w, h, 1.14f, 0, 0, Motion.fade(Theme.PRIMARY, 0.62f * alpha));
		texture(g, NEBULA_NEAR, NEB_W, NEB_H, w, h, 1.22f, 0, 0, Motion.fade(Theme.SECONDARY, 0.5f * alpha));
	}

	/** A texture stretched over the screen times scale, centred, then shifted by (ox, oy). */
	private static void texture(GuiGraphicsExtractor g, Identifier id, int tw, int th, int w, int h, float scale,
		float ox, float oy, int color) {
		if ((color >>> 24) == 0) return;
		float bw = w * scale;
		float bh = h * scale;
		g.pose().pushMatrix();
		g.pose().translate((w - bw) / 2f + ox, (h - bh) / 2f + oy);
		g.pose().scale(bw / tw, bh / th);
		g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, tw, th, tw, th, tw, th, color);
		g.pose().popMatrix();
	}

	/** The planet's curve along the bottom with a glowing rim and a slow glint travelling along it. */
	private static void planet(GuiGraphicsExtractor g, int w, int h, double t, float ox, float oy) {
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		int pr = w * 6 / 10;
		int py = h + pr - h / 7;
		int rim = py - pr;
		Ui.glow(g, w / 2, rim, w * 7 / 10, h / 7, Theme.PRIMARY, 0x40);
		int bottom = h + 16;
		int top = Theme.mix(0xFF3B2A8A, Theme.PRIMARY, 0.25f);
		for (int y = rim; y < bottom;) {
			// 1 px rows at the very top where the curve is steep, 2 px rows below where it can't be seen.
			int step = y - rim < 6 ? 1 : 2;
			double k = (y - py) / (double) pr;
			int half = (int) Math.round(pr * Math.sqrt(Math.max(0, 1 - k * k)));
			float depth = (y - rim) / (float) Math.max(1, h - rim);
			g.fill(w / 2 - half, y, w / 2 + half, y + step, Theme.mix(top, 0xFF120C30, Math.min(1, depth * 1.6f)));
			y += step;
		}
		int rimHalf = (int) Math.round(pr * 0.98);
		g.fill(w / 2 - rimHalf / 2, rim, w / 2 + rimHalf / 2, rim + 1, Theme.withAlpha(Theme.LAVENDER, 0xC0));
		float glint = 0.5f + (float) Math.sin(t / 9) * 0.25f;
		int gx = w / 2 - rimHalf / 2 + Math.round(glint * rimHalf);
		Ui.glow(g, gx, rim, 70, 18, 0xFFE0F7FF, 0x50);
		Ui.hGradient(g, gx - 60, rim, 120, 1, Theme.withAlpha(0xFFFFFF, 0), 0xFFFFFFFF, Theme.withAlpha(0xFFFFFF, 0));
		g.pose().popMatrix();
	}
}
