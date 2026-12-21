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
	/** The player's own picture is showing ("Custom" background, {@link com.stellarclient.gui.title.CustomBackgrounds}). */
	private com.stellarclient.gui.title.CustomBackgrounds.Picture custom;
	/** The custom picture on screen, and the one fading out behind it (slideshow or a new pick). */
	private String customName;
	private String customPrev;
	private final Tween customFade = new Tween(1);
	private float customShown;

	// Where the current image was drawn last frame (screen space), for glass UVs.
	private float imgX;
	private float imgY;
	private float imgW = 1;
	private float imgH = 1;

	/** The player's own picture being drawn in the last frame (for tests), or null for the scenes. */
	public String pictureForTest() {
		return custom == null ? null : custom.name;
	}

	/** Where the cursor is from the middle, -1 to 1; a cursor reported outside the window counts as at its edge. */
	private static float pull(float mouse, int size) {
		return Math.max(-1f, Math.min(1f, (mouse - size / 2f) / (size / 2f)));
	}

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
		custom = null;
		if (choice.equals(com.stellarclient.settings.CustomizeModule.BG_CUSTOM) && drawCustom(g, mouseX, mouseY, sw, sh, dt, cm, motion)) return;
		int fixed = switch (choice) {
			case "Forest" -> 0;
			case "Pillars" -> 1;
			case "Storm" -> 2;
			default -> -1;
		};
		if (fixed >= 0) show(fixed);
		boolean follow = motion && cm.titleParallax.get();
		if (fixed < 0 && rotate && motion && next < 0 && shown > HOLD_S) advance();
		float ox = px.update(follow ? -pull(mouseX, sw) * PARALLAX : 0, dt);
		float oy = py.update(follow ? -pull(mouseY, sh) * PARALLAX * 0.6f : 0, dt);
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

	/**
	 * The player's own picture (or a slideshow of the folder), with the same parallax and drift as the scenes, the
	 * Blur and Darken options, and a crossfade when it changes. False (draw the default instead) while there is no
	 * usable picture: none picked, the file is gone or broken, or it is still loading.
	 */
	private boolean drawCustom(GuiGraphicsExtractor g, float mouseX, float mouseY, int sw, int sh, float dt,
			com.stellarclient.settings.CustomizeModule cm, boolean motion) {
		List<String> files = com.stellarclient.gui.title.CustomBackgrounds.list();
		String want = cm.titleCustomImage.get();
		if (want.isEmpty() || !files.contains(want)) want = cm.titleCustomSlideshow.get() && !files.isEmpty() ? files.get(0) : null;
		if (want == null) return false;
		if (cm.titleCustomSlideshow.get() && files.size() > 1) {
			if (customName == null || !files.contains(customName)) customName = want;
			customShown += dt;
			String upNext = files.get((files.indexOf(customName) + 1) % files.size());
			var nextPic = com.stellarclient.gui.title.CustomBackgrounds.get(upNext); // starts loading ahead of time
			if (customShown > cm.titleCustomSeconds.get().floatValue() && nextPic != null && nextPic.ready() && customFade.done()) {
				crossfadeTo(upNext, motion);
			} else if (customShown > cm.titleCustomSeconds.get().floatValue() && nextPic != null && nextPic.broken()) {
				customName = upNext; // skip a broken file
				customShown = 0;
			}
		} else if (!want.equals(customName)) {
			crossfadeTo(want, motion);
		}
		var pic = com.stellarclient.gui.title.CustomBackgrounds.get(customName);
		var prev = com.stellarclient.gui.title.CustomBackgrounds.peek(customPrev);
		boolean prevOk = prev != null && prev.ready();
		if (pic != null && pic.broken()) {
			// not a picture after all: the default scenes, not the last good picture
			customPrev = null;
			return false;
		}
		if (pic == null || !pic.ready()) {
			if (!prevOk) return false;
			pic = prev; // keep the last picture up while the new one loads
			prevOk = false;
		}
		boolean follow = motion && cm.titleParallax.get();
		float ox = px.update(follow ? -pull(mouseX, sw) * PARALLAX : 0, dt);
		float oy = py.update(follow ? -pull(mouseY, sh) * PARALLAX * 0.6f : 0, dt);
		float drift = motion ? 0.025f * (0.5f - 0.5f * (float) Math.cos(time * Math.PI * 2 / 40f)) : 0;
		float zoom = 1f + (motion ? 2.2f * PARALLAX / Math.min(sw, sh) : 0) + drift;
		float blur = cm.titleCustomBlur.get().floatValue() / 100f;
		Paint.rect(g, 0, 0, sw, sh, 0xFF05060A);
		float a = customFade.update(dt);
		if (prevOk && a < 1f) customLayer(g, prev, sw, sh, ox, oy, zoom, 1f, blur, false);
		customLayer(g, pic, sw, sh, ox, oy, zoom, prevOk && a < 1f ? a : 1f, blur, true);
		if (customFade.done()) customPrev = null;
		custom = pic;
		int dim = Math.round(cm.titleCustomDim.get().floatValue() / 100f * 255f);
		if (dim > 0) Paint.rect(g, 0, 0, sw, sh, dim << 24);
		Paint.gradientV(g, 0, 0, sw, sh, 0, SHADE_TOP, SHADE_BOTTOM);
		return true;
	}

	private void crossfadeTo(String name, boolean motion) {
		customPrev = customName;
		customName = name;
		customShown = 0;
		if (customPrev != null && motion) customFade.from(0, 1, FADE_MS, Ease.IN_OUT_SINE);
		else customFade.set(1);
	}

	private void customLayer(GuiGraphicsExtractor g, com.stellarclient.gui.title.CustomBackgrounds.Picture pic, int sw, int sh,
			float ox, float oy, float zoom, float alpha, float blur, boolean remember) {
		float scale = Math.max(sw / (float) pic.w, sh / (float) pic.h) * zoom;
		float w = pic.w * scale;
		float h = pic.h * scale;
		float x = (sw - w) / 2f + ox;
		float y = (sh - h) / 2f + oy;
		if (remember) {
			imgX = x;
			imgY = y;
			imgW = w;
			imgH = h;
		}
		if (blur < 1f) Paint.image(g, pic.sharp(), x, y, w, h, 0, 0, 0, 1, 1, ARGB.white(alpha));
		if (blur > 0f) Paint.image(g, pic.blurred(), x, y, w, h, 0, 0, 0, 1, 1, ARGB.white(alpha * (blur < 1f ? blur : 1f)));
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
			//? if !=1.21.5
			Matrix3x2f m = g.pose();
			//? if =1.21.5
			/*Matrix3x2f m = com.stellarclient.compat.GuiPose.of(g);*/
			float sx = m.m20() + x;
			float sy = m.m21() + y;
			float u0 = (sx - imgX) / imgW;
			float v0 = (sy - imgY) / imgH;
			float u1 = (sx + w - imgX) / imgW;
			float v1 = (sy + h - imgY) / imgH;
			if (custom != null) {
				Paint.image(g, custom.blurred(), x, y, w, h, r, u0, v0, u1, v1, 0xFFFFFFFF);
				Paint.rect(g, x, y, w, h, r, tint);
				Paint.outline(g, x, y, w, h, r, 1, Tokens.HAIRLINE);
				return;
			}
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
