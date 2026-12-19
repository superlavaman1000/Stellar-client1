package com.stellarclient.ui;

import com.stellarclient.StellarClient;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.render.Paint;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.joml.Matrix3x2f;

/**
 * The owner's End-dimension backgrounds for menus outside a world: cover-fit, a slow crossfade between
 * images, a gentle zoom drift and subtle mouse parallax. One shared instance keeps its state across
 * screens, so switching screens doesn't restart the motion.
 *
 * <p>{@link #glass} draws "frosted glass": the pre-blurred low-res copy of the same image, mapped so it
 * lines up with the sharp background behind the panel, plus a dark tint and a hairline rim.
 *
 * <pre>{@code
 * Backdrop bg = Backdrop.shared();
 * bg.draw(g, mouseX, mouseY, width, height, clock.dt);   // in extractBackground
 * bg.glass(g, x, y, w, h, Tokens.R_PANEL);               // a panel over it
 * }</pre>
 */
public final class Backdrop {
	/** An image and its blurred copy (textures/gui/title/bg/blur/). Sizes are the PNG's pixel size. */
	public record Image(String name, Identifier sharp, Identifier blurred, int w, int h, boolean blurOnly) {
		static Image of(String name, int w, int h, boolean blurOnly) {
			return new Image(name, id("textures/gui/title/bg/" + name + ".png"), id("textures/gui/title/bg/blur/" + name + ".png"), w, h, blurOnly);
		}
	}

	/** The rotation. end_grove is low resolution, so it is only ever used blurred (via {@link #GROVE}). */
	public static final List<Image> IMAGES = List.of(
		Image.of("end_forest", 1920, 1080, false),
		Image.of("end_pillars", 1920, 1017, false),
		Image.of("end_storm", 1920, 1080, false));
	public static final Image GROVE = Image.of("end_grove", 739, 415, true);

	/** Seconds each image stays before crossfading to the next, and the crossfade length. */
	public static final float HOLD_S = 25f;
	public static final float FADE_MS = 1600f;
	/** Maximum parallax shift in GUI px. */
	public static final float PARALLAX = 8f;
	/** Darkening over the image for legibility (top and bottom of a vertical gradient). */
	public static final int SHADE_TOP = 0x33000000;
	public static final int SHADE_BOTTOM = 0x8C000000;

	private static final Backdrop SHARED = new Backdrop();

	private int current;
	private int next = -1;
	private final Tween fade = new Tween(0);
	private final Spring px = Spring.slow();
	private final Spring py = Spring.slow();
	private float time;
	private float shown;
	private boolean rotate = true;
	/** The plain gradient background is showing (no image to frost for glass panels). */
	private boolean plain;

	// Where the current image was drawn last frame (screen space), for glass UVs.
	private float imgX;
	private float imgY;
	private float imgW = 1;
	private float imgH = 1;

	public static Backdrop shared() {
		return SHARED;
	}

	/** Shows a given image (index into {@link #IMAGES}) with a crossfade. */
	public void show(int index) {
		index = Math.floorMod(index, IMAGES.size());
		if (index == next || (index == current && next < 0)) return;
		next = index;
		fade.from(0, 1, FADE_MS, Ease.IN_OUT_SINE);
		shown = 0;
	}

	/** Crossfades to the next image in the rotation. */
	public void advance() {
		show((next >= 0 ? next : current) + 1);
	}

	/** Turns the automatic rotation on or off (on by default). */
	public void setRotate(boolean rotate) {
		this.rotate = rotate;
	}

	public Image currentImage() {
		return IMAGES.get(current);
	}

	/** Draws the background over the whole screen. Call from {@code extractBackground}. */
	public void draw(GuiGraphicsExtractor g, float mouseX, float mouseY, int sw, int sh, float dt) {
		boolean motion = Tokens.motion();
		time += dt;
		shown += dt;
		// "Background" on the Customize page: rotate, one fixed scene, or a plain gradient.
		com.stellarclient.settings.CustomizeModule cm = com.stellarclient.module.Modules.CUSTOMIZE;
		String choice = cm.titleBackground.get();
		plain = choice.equals(com.stellarclient.settings.CustomizeModule.BG_PLAIN);
		if (plain) {
			int base = Tokens.SURFACE;
			Paint.rect(g, 0, 0, sw, sh, com.stellarclient.hud.Theme.mix(base, 0xFF000000, 0.45f));
			Paint.gradientV(g, 0, 0, sw, sh, 0, com.stellarclient.hud.Theme.withAlpha(Tokens.accent(), 0x30), 0x00000000);
			Paint.glow(g, sw / 2f, sh * 0.32f, sw * 0.42f, sh * 0.36f, com.stellarclient.hud.Theme.withAlpha(Tokens.accent2(), 0x1C));
			return;
		}
		int fixed = switch (choice) {
			case "Forest" -> 0;
			case "Pillars" -> 1;
			case "Storm" -> 2;
			default -> -1;
		};
		if (fixed >= 0) show(fixed);
		boolean follow = motion && cm.titleParallax.get();
		if (fixed < 0 && rotate && motion && next < 0 && shown > HOLD_S) advance();
		float ox = px.update(follow ? -(mouseX - sw / 2f) / (sw / 2f) * PARALLAX : 0, dt);
		float oy = py.update(follow ? -(mouseY - sh / 2f) / (sh / 2f) * PARALLAX * 0.6f : 0, dt);
		// Overscan so parallax never shows an edge, plus a very slow zoom drift (40 s ping-pong).
		float drift = motion ? 0.025f * (0.5f - 0.5f * (float) Math.cos(time * Math.PI * 2 / 40f)) : 0;
		float zoom = 1f + (motion ? 2.2f * PARALLAX / Math.min(sw, sh) : 0) + drift;
		Paint.rect(g, 0, 0, sw, sh, 0xFF05060A);
		layer(g, IMAGES.get(current), sw, sh, ox, oy, zoom, 1f, true);
		if (next >= 0) {
			float a = fade.update(dt);
			layer(g, IMAGES.get(next), sw, sh, ox, oy, zoom, a, false);
			if (fade.done()) {
				current = next;
				next = -1;
				shown = 0;
			}
		}
		Paint.gradientV(g, 0, 0, sw, sh, 0, SHADE_TOP, SHADE_BOTTOM);
	}

	private void layer(GuiGraphicsExtractor g, Image img, int sw, int sh, float ox, float oy, float zoom, float alpha, boolean remember) {
		float scale = Math.max(sw / (float) img.w(), sh / (float) img.h()) * zoom;
		float w = img.w() * scale;
		float h = img.h() * scale;
		float x = (sw - w) / 2f + ox;
		float y = (sh - h) / 2f + oy;
		if (remember) {
			imgX = x;
			imgY = y;
			imgW = w;
			imgH = h;
		}
		Paint.image(g, img.blurOnly() ? img.blurred() : img.sharp(), x, y, w, h, 0, 0, 0, 1, 1, ARGB.white(alpha));
	}

	/**
	 * A frosted-glass panel: the blurred background behind (x, y, w, h), a dark tint and a 1 px rim.
	 * With "Menu blur" off it is a plain panel. Works inside translated poses.
	 */
	public void glass(GuiGraphicsExtractor g, float x, float y, float w, float h, float r) {
		glass(g, x, y, w, h, r, Tokens.GLASS_TINT);
	}

	public void glass(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int tint) {
		if (!Tokens.menuBlur() || plain) {
			Paint.rect(g, x, y, w, h, r, Tokens.PANEL);
		} else {
			//? if >=1.21.6 || <=1.21.2
			Matrix3x2f m = g.pose();
			//? if >1.21.2 <1.21.6
			/*Matrix3x2f m = com.stellarclient.compat.GuiPose.of(g);*/
			float sx = m.m20() + x;
			float sy = m.m21() + y;
			float u0 = (sx - imgX) / imgW;
			float v0 = (sy - imgY) / imgH;
			float u1 = (sx + w - imgX) / imgW;
			float v1 = (sy + h - imgY) / imgH;
			Image img = IMAGES.get(current);
			Paint.image(g, img.blurred(), x, y, w, h, r, u0, v0, u1, v1, 0xFFFFFFFF);
			if (next >= 0) Paint.image(g, IMAGES.get(next).blurred(), x, y, w, h, r, u0, v0, u1, v1, ARGB.white(fade.value()));
			Paint.rect(g, x, y, w, h, r, tint);
		}
		Paint.outline(g, x, y, w, h, r, 1, Tokens.HAIRLINE);
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path);
	}
}
