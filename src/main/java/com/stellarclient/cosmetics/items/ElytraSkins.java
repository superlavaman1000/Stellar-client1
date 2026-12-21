package com.stellarclient.cosmetics.items;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.hud.Theme;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

/**
 * Elytra skins: the wings of someone wearing elytra are painted with their skin instead of vanilla's grey (or
 * their cape's picture). The art is painted here into the elytra's texture layout, cut to the vanilla wing's
 * shape, and handed to the game as the player's elytra texture (see AvatarRendererMixin), so it flies, folds
 * and keeps its enchantment glint exactly like vanilla's. Moving skins are painted as a loop of frames once
 * and shown one after another; skins that glow have a second, full-bright texture of just the glowing parts,
 * drawn over the wings by WingsLayerMixin.
 */
public final class ElytraSkins {
	/** The texture is 64 x 32; each wing face is 10 x 20 at (24, 2) and (36, 2), one seen from each side. */
	private static final int W = 64, H = 32, FACE_W = 10, FACE_H = 20;
	private static final long FRAME_MS = 100;
	private static final Map<Cosmetic, Skin> SKINS = new EnumMap<>(Cosmetic.class);
	/** Each frame's glow texture, by its base texture. */
	private static final Map<Identifier, Identifier> GLOWS = new HashMap<>();
	private static int[] vanilla;

	private ElytraSkins() {
	}

	/** One skin's art: base(u, v, t) and glow(u, v, t) colours for a point of a wing face (u across, v down, 0..1). */
	private interface Painter {
		int base(int x, int y, double t);

		default int glow(int x, int y, double t) {
			return 0;
		}

		default int frames() {
			return 1;
		}

		default boolean glows() {
			return false;
		}
	}

	private static final class Skin {
		final Painter painter;
		Identifier[] frames;

		Skin(Painter painter) {
			this.painter = painter;
		}
	}

	// ------------------------------------------------------------------ whose wings

	/** The elytra texture for someone's wings, or null to leave them as they are. */
	public static Identifier wings(Entity entity, boolean wearingElytra) {
		if (!wearingElytra) return null;
		Cosmetic c = ItemSkins.worn(entity, Cosmetic.Slot.ELYTRA);
		return c == null ? null : texture(c);
	}

	/** The skin's texture as it looks right now (its current frame), or null if it isn't an elytra skin. */
	public static Identifier texture(Cosmetic c) {
		Skin s = skin(c);
		if (s == null) return null;
		if (s.frames == null) build(c, s);
		int n = s.frames.length;
		return s.frames[n == 1 ? 0 : (int) ((System.currentTimeMillis() / FRAME_MS) % n)];
	}

	/** The full-bright glow drawn over a skin's frame, or null. */
	public static Identifier glow(Identifier frame) {
		return frame == null ? null : GLOWS.get(frame);
	}

	/** A player skin with these wings, keeping its cape. */
	//? if >=1.21.9 {
	public static net.minecraft.world.entity.player.PlayerSkin withWings(net.minecraft.world.entity.player.PlayerSkin skin, Identifier wings) {
		return new net.minecraft.world.entity.player.PlayerSkin(skin.body(), skin.cape(), new net.minecraft.core.ClientAsset.ResourceTexture(wings, wings), skin.model(), skin.secure());
	}
	//?} else {
	/*public static net.minecraft.client.resources.PlayerSkin withWings(net.minecraft.client.resources.PlayerSkin skin, Identifier wings) {
		return new net.minecraft.client.resources.PlayerSkin(skin.texture(), skin.textureUrl(), skin.capeTexture(), wings, skin.model(), skin.secure());
	}
	*///?}

	// ------------------------------------------------------------------ painting

	private static Skin skin(Cosmetic c) {
		if (c == null || c.slot != Cosmetic.Slot.ELYTRA) return null;
		return SKINS.computeIfAbsent(c, k -> new Skin(painter(k)));
	}

	private static Painter painter(Cosmetic c) {
		return switch (c) {
			case STARGAZER_ELYTRA -> new Stargazer();
			case EMBER_PLUME_ELYTRA -> new EmberPlume();
			case AURORA_ELYTRA -> new Aurora();
			default -> new Raven();
		};
	}

	/** The vanilla elytra texture (ARGB, 64 x 32): its alpha gives the wing's shape. */
	private static synchronized int[] vanilla() {
		if (vanilla != null) return vanilla;
		int[] px = new int[W * H];
		//? if >=1.21.2 {
		Identifier id = Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png");
		//?} else
		/*Identifier id = Identifier.withDefaultNamespace("textures/entity/elytra.png");*/
		try (InputStream in = Minecraft.getInstance().getResourceManager().getResource(id).orElseThrow().open(); NativeImage img = NativeImage.read(in)) {
			int w = img.getWidth(), h = img.getHeight();
			for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) px[y * W + x] = img.getPixel(x * w / W, y * h / H);
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Could not read the vanilla elytra texture for elytra skins", e);
			// a plain wing shape: both faces and their edges
			for (int y = 0; y < 22; y++) for (int x = 22; x < 46; x++) px[y * W + x] = 0xFF808080;
		}
		return vanilla = px;
	}

	/**
	 * Paints one frame: every pixel the vanilla wing has (on either face, mirrored so both sides match, and the
	 * thin edges in the skin's edge colour), as base colours or glow.
	 */
	static int[] paint(Painter p, double t, boolean glow) {
		int[] v = vanilla();
		int[] out = new int[W * H];
		for (int y = 0; y < 22; y++) {
			for (int x = 22; x < 46; x++) {
				// the face pixel this one shows: (36..45, 2..21) as is, (24..33) mirrored onto it
				int sx = x >= 36 ? x : x >= 24 && x < 34 ? 69 - x : -1;
				int shape = sx >= 0 ? v[y * W + sx] : v[y * W + x];
				if ((shape >>> 24) < 16 && (sx < 0 || (v[y * W + x] >>> 24) < 16)) continue;
				int fx, fy;
				if (sx >= 0 && y >= 2) {
					fx = sx - 36;
					fy = y - 2;
				} else {
					// an edge: the colour of the nearest face pixel, darker
					fx = Math.max(0, Math.min(FACE_W - 1, x >= 34 ? 9 : x - 24));
					fy = Math.max(0, Math.min(FACE_H - 1, y - 2));
				}
				int c = glow ? p.glow(fx, fy, t) : p.base(fx, fy, t);
				if (!glow && (sx < 0 || y < 2)) c = Theme.mix(c | 0xFF000000, 0xFF000000, 0.35f);
				out[y * W + x] = glow ? c : c | 0xFF000000;
			}
		}
		return out;
	}

	private static void build(Cosmetic c, Skin s) {
		int n = Math.max(1, s.painter.frames());
		s.frames = new Identifier[n];
		String name = c.name().toLowerCase(java.util.Locale.ROOT);
		for (int i = 0; i < n; i++) {
			double t = (double) i / n;
			Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "elytra_skins/" + name + "/" + i);
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "stellar elytra " + name, image(paint(s.painter, t, false))));
			if (s.painter.glows()) {
				Identifier g = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "elytra_skins/" + name + "/" + i + "_glow");
				Minecraft.getInstance().getTextureManager().register(g, new DynamicTexture(() -> "stellar elytra glow " + name, image(paint(s.painter, t, true))));
				GLOWS.put(id, g);
			}
			s.frames[i] = id;
		}
	}

	private static NativeImage image(int[] px) {
		NativeImage image = new NativeImage(W, H, true);
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) image.setPixel(x, y, px[y * W + x]);
		return image;
	}

	// ------------------------------------------------------------------ the shop picture

	/**
	 * A picture of the skin for cards (ARGB, size x size): both wings spread as seen from behind, glow added
	 * on top, at the first frame.
	 */
	public static int[] icon(Cosmetic c, int size) {
		Skin s = skin(c);
		if (s == null) return null;
		int[] base = paint(s.painter, 0, false), glow = s.painter.glows() ? paint(s.painter, 0, true) : null;
		int ss = 3, big = size * ss;
		int[] acc = new int[big * big];
		double scale = big / 27.0; // texture pixels -> picture pixels
		double spread = Math.toRadians(28);
		for (int side = 0; side < 2; side++) {
			double dir = side == 0 ? -1 : 1;
			double cos = Math.cos(spread * dir), sin = Math.sin(spread * dir);
			// the wing's top corner by the spine, near the middle top of the picture
			double ox = big / 2.0 + dir * scale * 0.6, oy = big * 0.17;
			for (int py = 0; py < big; py++) {
				for (int px = 0; px < big; px++) {
					// picture -> wing face (x across from the spine outwards, y down)
					double dx = (px + 0.5 - ox) / scale, dy = (py + 0.5 - oy) / scale;
					double wx = (dx * cos + dy * sin) * dir, wy = -dx * sin + dy * cos;
					if (wx < 0 || wy < 0 || wx >= FACE_W || wy >= FACE_H) continue;
					// the face pixel: column 45 is by the spine on one side, so read it from there outwards
					int tx = 45 - (int) wx, ty = 2 + (int) wy;
					int col = base[ty * W + tx];
					if ((col >>> 24) < 16) continue;
					if (glow != null) {
						int g = glow[ty * W + tx];
						col = Theme.mix(col, g | 0xFF000000, ((g >>> 24) & 255) / 255f * 0.8f);
					}
					// the far wing a touch darker, for depth
					acc[py * big + px] = side == 0 ? col : Theme.mix(col, 0xFF000000, 0.12f);
				}
			}
		}
		int[] out = new int[size * size];
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int a = 0, r = 0, g = 0, b = 0;
				for (int j = 0; j < ss; j++) for (int i = 0; i < ss; i++) {
					int p = acc[(y * ss + j) * big + x * ss + i];
					int pa = p >>> 24;
					a += pa;
					r += ((p >> 16) & 255) * pa;
					g += ((p >> 8) & 255) * pa;
					b += (p & 255) * pa;
				}
				out[y * size + x] = a == 0 ? 0 : (a / (ss * ss)) << 24 | (r / a) << 16 | (g / a) << 8 | (b / a);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ the skins

	private static double hash(int x, int y, int seed) {
		int h = x * 374761393 + y * 668265263 + seed * 144269504;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0x7FFFFFFF) / (double) 0x7FFFFFFF;
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	/** Value noise in 0..1. */
	private static double noise(double x, double y, int seed) {
		int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
		double fx = smooth(x - x0), fy = smooth(y - y0);
		double a = hash(x0, y0, seed), b = hash(x0 + 1, y0, seed), c = hash(x0, y0 + 1, seed), d = hash(x0 + 1, y0 + 1, seed);
		return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
	}

	private static double fbm(double x, double y, int seed) {
		return (noise(x, y, seed) * 0.5 + noise(x * 2, y * 2, seed + 7) * 0.3 + noise(x * 4, y * 4, seed + 13) * 0.2);
	}

	private static int mix(int a, int b, double t) {
		return Theme.mix(a, b, (float) Math.max(0, Math.min(1, t)));
	}

	private static int ramp(double t, int... stops) {
		t = Math.max(0, Math.min(1, t));
		double p = t * (stops.length - 1);
		int i = Math.min(stops.length - 2, (int) p);
		return mix(stops[i], stops[i + 1], p - i);
	}

	private static int alpha(int c, double a) {
		return ((int) Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | (c & 0xFFFFFF);
	}

	/**
	 * Feather shading for wing face pixel (x, y): small covert feathers in rows at the top, long flight feathers
	 * below with staggered tips. Returns 0 (a gap or the line between feathers) to 1 (a feather's middle).
	 */
	private static double feather(int x, int y) {
		if (y < 8) {
			// coverts: rows of rounded feathers, each row offset by half a feather
			int row = y / 3;
			int fx = (x + (row % 2) * 1) % 3;
			int fy = y % 3;
			return fy == 2 && fx != 1 ? 0.35 : fx == 0 ? 0.7 : 1;
		}
		int f = x / 2;
		int tip = 17 + (f % 2) + f / 2; // flight feathers get longer outwards
		if (y > tip) return 0.25;
		return x % 2 == 0 ? 1 : 0.72;
	}

	/** Night sky: a drifting nebula, twinkling stars and a shooting star now and then. */
	private static final class Stargazer implements Painter {
		@Override
		public int frames() {
			return 32;
		}

		@Override
		public boolean glows() {
			return true;
		}

		private double nebula(int x, int y, double t, int seed) {
			double a = t * Math.PI * 2;
			return fbm(x * 0.28 + Math.cos(a) * 0.6, y * 0.2 + Math.sin(a) * 0.6, seed);
		}

		private double star(int x, int y, double t) {
			double h = hash(x, y, 5);
			if (h < 0.86) return 0;
			return 0.35 + 0.65 * (0.5 + 0.5 * Math.sin((t * 2 + hash(x, y, 6)) * Math.PI * 2));
		}

		private double shooting(int x, int y, double t) {
			// one streak across the wing, in the middle of the loop
			double head = (t - 0.3) * 60; // moves 60 px a loop: crosses in about a quarter of it
			double along = x + y * 0.5;
			double d = head - along;
			if (d < 0 || d > 5 || Math.abs(y - (along * 0.6 + 1)) > 0.8) return 0;
			return 1 - d / 5;
		}

		@Override
		public int base(int x, int y, double t) {
			int c = ramp(y / 19.0, 0xFF070B22, 0xFF141A4A, 0xFF2B1660, 0xFF3D1A6E);
			double n = nebula(x, y, t, 3), m = nebula(x + 20, y, t, 11);
			c = mix(c, 0xFFB43CC8, Math.max(0, n - 0.5) * 1.6);
			c = mix(c, 0xFF2AA8D8, Math.max(0, m - 0.55) * 1.6);
			double s = Math.max(star(x, y, t), shooting(x, y, t));
			return mix(c, 0xFFFFFFFF, s);
		}

		@Override
		public int glow(int x, int y, double t) {
			double s = Math.max(star(x, y, t), shooting(x, y, t));
			if (s > 0) return alpha(mix(0xFFBFE4FF, 0xFFFFFFFF, s), 0.5 + s * 0.5);
			double n = nebula(x, y, t, 3);
			return n > 0.62 ? alpha(0xFFE070F0, (n - 0.62) * 1.5) : 0;
		}
	}

	/** Feathers of fire: crimson at the shoulder to white-hot tips that flicker. */
	private static final class EmberPlume implements Painter {
		@Override
		public int frames() {
			return 24;
		}

		@Override
		public boolean glows() {
			return true;
		}

		private double heat(int x, int y, double t) {
			double a = t * Math.PI * 2;
			double flick = noise(x * 0.7 + Math.cos(a) * 1.5, y * 0.35 - t * 6 + Math.sin(a), 21);
			return y / 19.0 * 0.85 + (flick - 0.5) * 0.35;
		}

		@Override
		public int base(int x, int y, double t) {
			double f = feather(x, y);
			int c = ramp(heat(x, y, t), 0xFF2A0705, 0xFF7A140A, 0xFFC8320E, 0xFFFF7A1A, 0xFFFFD25A, 0xFFFFF4C8);
			return mix(0xFF140303, c, 0.35 + 0.65 * f);
		}

		@Override
		public int glow(int x, int y, double t) {
			double h = heat(x, y, t);
			if (h < 0.55 || feather(x, y) < 0.5) return 0;
			return alpha(ramp((h - 0.55) / 0.45, 0xFFFF6A10, 0xFFFFC040, 0xFFFFF0B0), (h - 0.55) * 1.9);
		}
	}

	/** Ribbons of green and violet light rippling across dark wings. */
	private static final class Aurora implements Painter {
		@Override
		public int frames() {
			return 32;
		}

		@Override
		public boolean glows() {
			return true;
		}

		/** The light at a point: green and violet amounts. */
		private double[] light(int x, int y, double t) {
			double a = t * Math.PI * 2;
			double u = x / 9.0, v = y / 19.0;
			double c1 = 0.32 + 0.1 * Math.sin(a + u * 4.2) + 0.04 * Math.sin(a * 2 - u * 7);
			double c2 = 0.62 + 0.08 * Math.sin(-a + u * 3.1 + 1.3);
			double rays = 0.65 + 0.35 * Math.sin(u * 19 + a * 2 + Math.sin(a + u * 5));
			double g = Math.exp(-Math.pow((v - c1) / 0.09, 2)) * rays;
			double p = Math.exp(-Math.pow((v - c2) / 0.07, 2)) * (0.7 + 0.3 * Math.sin(u * 13 - a * 3));
			// the green curtain hangs down a little below its band
			if (v > c1) g = Math.max(g, Math.exp(-(v - c1) / 0.14) * 0.45 * rays);
			return new double[] {g, p};
		}

		@Override
		public int base(int x, int y, double t) {
			double f = feather(x, y);
			int c = mix(0xFF050913, 0xFF0F1A33, f);
			double[] l = light(x, y, t);
			c = mix(c, 0xFF3DFFA0, l[0] * 0.85);
			c = mix(c, 0xFFB46BFF, l[1] * 0.85);
			if (hash(x, y, 9) > 0.94 && l[0] + l[1] < 0.3) c = mix(c, 0xFFFFFFFF, 0.7);
			return c;
		}

		@Override
		public int glow(int x, int y, double t) {
			double[] l = light(x, y, t);
			double k = Math.max(l[0], l[1]);
			if (k < 0.12) return 0;
			int c = l[0] >= l[1] ? 0xFF5CFFB0 : 0xFFC48BFF;
			return alpha(c, k * 0.85);
		}
	}

	/** Glossy black feathers with a blue-green sheen. */
	private static final class Raven implements Painter {
		@Override
		public int base(int x, int y, double t) {
			double f = feather(x, y);
			int c = mix(0xFF060609, 0xFF17171F, f);
			// iridescence: blue-green across the top, purple towards the tips, on the lit parts of each feather
			double sheen = f > 0.9 ? 0.55 : f > 0.6 ? 0.25 : 0;
			int hue = mix(0xFF1E7A7A, 0xFF4A3290, y / 19.0 + (x % 4) * 0.05);
			return mix(c, hue, sheen * (0.45 + 0.25 * Math.sin(x * 0.9 + y * 0.45)));
		}
	}
}
