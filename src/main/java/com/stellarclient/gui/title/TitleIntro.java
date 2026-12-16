package com.stellarclient.gui.title;

import com.stellarclient.gui.StellarSounds;
import com.stellarclient.gui.Starfield;
import com.stellarclient.gui.Ui;
import com.stellarclient.gui.VoxelLogo;
import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The opening sequence, played once when the game first reaches the title screen (about 2.9 s, any click or key
 * skips ahead). We drop out of hyperspace, the voxel S builds itself cube by cube and lands with a flash, it
 * slides into place as the STELLAR wordmark is revealed, and then the wordmark glides up to its spot in the menu
 * while the dark backdrop fades and the menu flies in behind it.
 */
public final class TitleIntro {
	/** When things happen, in ms from the start. */
	private static final int LOGO_IN = 150;
	private static final int LAND = 1020;
	private static final int MORPH = 1250;
	private static final int MORPH_LEN = 520;
	private static final int REVEAL = 1450;
	private static final int REVEAL_LEN = 520;
	private static final int TAGLINE = 1750;
	private static final int HANDOFF = 2250;
	private static final int HANDOFF_LEN = 650;
	/** When the menu starts flying in, relative to the start. */
	public static final int MENU_START = 2380;
	public static final int LENGTH = HANDOFF + HANDOFF_LEN;
	private static final String TAGLINE_TEXT = "LIGHT YEARS AHEAD";

	private long start;
	private boolean whoosh, chime, revealSound;

	public TitleIntro(long now) {
		this.start = now;
	}

	public long elapsed(long now) {
		return now - start;
	}

	public boolean done(long now) {
		return now - start >= LENGTH;
	}

	/** When the menu's own entrance should start. */
	public long menuStart() {
		return start + MENU_START;
	}

	/** True while the backdrop still hides the whole menu, so the screen can skip drawing it. */
	public boolean hidesMenu(long now) {
		return now - start < HANDOFF;
	}

	/** Jump to the hand-off: the wordmark is shown and immediately starts gliding to the menu. */
	public void skip(long now) {
		if (now - start < HANDOFF) {
			start = now - HANDOFF;
			revealSound = true; // the chime still plays, but not a second whoosh on top of it
		}
	}

	/**
	 * Draws the intro on top of everything. (tx, ty, tw, th) is where the menu draws the wordmark, so the
	 * hand-off lands exactly on it.
	 */
	public void draw(GuiGraphicsExtractor g, Font font, int w, int h, long now, Identifier wordmark, int wmTexW, int wmTexH,
		float tx, float ty, float tw, float th) {
		int e = (int) (now - start);
		sounds(e);

		// Backdrop: midnight with the stars streaking past, slowing as we drop out of warp.
		float backdrop = 1 - Motion.inOutCubic((e - HANDOFF) / (float) (HANDOFF_LEN - 100));
		if (backdrop > 0.005f) {
			g.fill(0, 0, w, h, Motion.fade(TitleSky.MIDNIGHT, backdrop));
			// The nebula swims up out of the dark as we slow down.
			TitleSky.nebula(g, w, h, backdrop * Motion.outCubic(e / 1800f) * 0.8f);
			float speed = 1 - Motion.outCubic(e / 1600f);
			float travel = (1 - (float) Math.pow(1 - Motion.clamp01(e / 1600f), 3)) * 0.9f + e / 1000f * 0.04f;
			Starfield.drawWarp(g, w, h, w / 2f, h * 0.45f, travel, Math.max(0.04f, speed), backdrop * Math.min(1, e / 250f));
		}

		// The hero wordmark: centred, and where its S sits.
		float hw = Math.min(w * 0.6f, 340f);
		float hh = hw * wmTexH / wmTexW;
		float hx = (w - hw) / 2;
		float hy = h * 0.43f - hh / 2;
		// Measured from wordmark.png: the S's front face is centred at (0.115, 0.573) and 0.42 of the height tall,
		// a little narrower than it is tall, with its depth going down and to the left.
		float sCx = hx + hw * 0.115f;
		float sCy = hy + hh * 0.573f;
		float sSize = hh * 0.084f;
		float sYaw = -0.53f;
		float sTilt = 0.04f;

		// Voxel S: builds in the middle, then slides and shrinks onto the wordmark's S and fades into it.
		float build = Motion.clamp01((e - LOGO_IN) / 900f);
		float morph = Motion.inOutCubic((e - MORPH) / (float) MORPH_LEN);
		float logoFade = 1 - Motion.clamp01((e - (MORPH + MORPH_LEN - 120)) / 260f);
		if (build > 0 && logoFade > 0) {
			float bigSize = Math.max(6f, h * 0.05f);
			float size = Motion.lerp(bigSize, sSize, morph);
			float turn = Motion.outBack((e - LOGO_IN) / 1100f);
			float yaw = Motion.lerp(-1.15f, 0.32f, turn) + (float) Math.sin(e / 520.0) * 0.12f * (1 - morph);
			yaw = Motion.lerp(yaw, sYaw, morph);
			float tilt = Motion.lerp(0.42f, sTilt, morph);
			// VoxelLogo centres front plus depth; aim the front face itself at the wordmark's S.
			float dx = size * (float) Math.sin(yaw) * 0.9f;
			float dy = -size * tilt;
			float cx = Motion.lerp(w / 2f, sCx + dx / 2, morph);
			float cy = Motion.lerp(h * 0.43f, sCy + dy / 2, morph);
			float glint = (e - LAND) / 520f;
			// Landing flash behind the logo.
			float flash = 1 - Motion.clamp01((e - LAND) / 500f);
			if (e >= LAND && flash > 0) Ui.glow(g, Math.round(cx), Math.round(cy), Math.round(size * 7), Math.round(size * 5), 0xFFFFFFFF, Math.round(0x50 * flash));
			VoxelLogo.draw(g, cx, cy, size, yaw, tilt, build, glint, logoFade);
			if (e >= LAND) ring(g, cx, cy, (e - LAND) / 650f, h * 0.5f);
		}

		// The wordmark: revealed left to right behind a bright scan line, then handed off to the menu.
		float reveal = Motion.inOutCubic((e - REVEAL) / (float) REVEAL_LEN);
		if (reveal > 0) {
			float hand = Motion.inOutCubic((e - HANDOFF) / (float) HANDOFF_LEN);
			float x = Motion.lerp(hx, tx, hand);
			float y = Motion.lerp(hy, ty, hand);
			float ww = Motion.lerp(hw, tw, hand);
			float wh = Motion.lerp(hh, th, hand);
			int clip = Math.round(x + ww * reveal) + 1;
			if (reveal < 1) g.enableScissor(0, 0, clip, h);
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(ww / wmTexW, wh / wmTexH);
			g.blit(RenderPipelines.GUI_TEXTURED, wordmark, 0, 0, 0, 0, wmTexW, wmTexH, wmTexW, wmTexH, wmTexW, wmTexH, 0xFFFFFFFF);
			g.pose().popMatrix();
			if (reveal < 1) {
				g.disableScissor();
				int line = Math.round(255 * (float) Math.sin(reveal * Math.PI));
				g.fillGradient(clip - 1, Math.round(y), clip, Math.round(y + wh), Theme.withAlpha(Theme.CYAN, line / 3), Theme.withAlpha(0xFFFFFFFF, line));
				Ui.glow(g, clip, Math.round(y + wh / 2), 10, Math.round(wh / 2), Theme.CYAN, line / 4);
			}
			// The tagline spreads out under the hero wordmark and fades away as the menu takes over.
			float tag = Motion.outCubic((e - TAGLINE) / 500f) * (1 - Motion.clamp01((e - HANDOFF) / 220f));
			if (tag > 0.03f) tagline(g, font, w / 2f, hy + hh + 6, tag);
		}
	}

	private void sounds(int e) {
		if (!whoosh) {
			whoosh = true;
			StellarSounds.play(StellarSounds.WHOOSH, 0.72f, 0.45f);
		}
		if (!chime && e >= LAND - 60) {
			chime = true;
			StellarSounds.play(StellarSounds.STARTUP, 1.0f, 0.7f);
		}
		if (!revealSound && e >= REVEAL) {
			revealSound = true;
			StellarSounds.play(StellarSounds.WHOOSH, 1.35f, 0.22f);
		}
	}

	/** A thin shock ring spreading from the landing point. */
	private static void ring(GuiGraphicsExtractor g, float cx, float cy, float t, float max) {
		if (t >= 1) return;
		float r = 4 + Motion.outCubic(t) * max;
		int a = Math.round(200 * (1 - t) * (1 - t));
		int color = Theme.withAlpha(t < 0.4f ? 0xFFFFFFFF : Theme.CYAN, a);
		int points = Math.min(96, Math.max(24, Math.round(r * 0.9f)));
		for (int i = 0; i < points; i++) {
			double ang = Math.PI * 2 * i / points;
			int x = Math.round(cx + (float) Math.cos(ang) * r);
			int y = Math.round(cy + (float) Math.sin(ang) * r * 0.62f);
			g.fill(x, y, x + 2, y + 1, color);
		}
	}

	private static void tagline(GuiGraphicsExtractor g, Font font, float cx, float y, float t) {
		float spacing = Motion.lerp(7f, 3f, t);
		float total = 0;
		for (int i = 0; i < TAGLINE_TEXT.length(); i++) total += font.width(String.valueOf(TAGLINE_TEXT.charAt(i))) + spacing;
		total -= spacing;
		float x = cx - total / 2;
		int color = Motion.fade(0xFFC4B5FD, t);
		if ((color >>> 24) < 8) return;
		for (int i = 0; i < TAGLINE_TEXT.length(); i++) {
			String ch = String.valueOf(TAGLINE_TEXT.charAt(i));
			g.text(font, ch, Math.round(x), Math.round(y), color, false);
			x += font.width(ch) + spacing;
		}
	}
}
