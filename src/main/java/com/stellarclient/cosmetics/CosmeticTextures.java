package com.stellarclient.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Cape textures. Each picture cape is built from its art the first time it is shown, at 16x the normal
 * cape texture so the art keeps its detail. Animated capes ({@link CapeAnimations}) repaint the art's part
 * of that texture as they are drawn: the outside, the darker inside, and the elytra wings while someone
 * wears them.
 */
public final class CosmeticTextures {
	private static final Map<Cosmetic, Identifier> CAPES = new EnumMap<>(Cosmetic.class);
	/** Picture capes are this many times the size of the normal 64 x 32 cape texture. */
	private static final int K = 16;
	private static final Map<com.stellarclient.cosmetics.voxel.Sheet, Identifier> SHEETS = new java.util.IdentityHashMap<>();
	/** The capes that move, and what each needs to repaint its texture. */
	private static final Map<Cosmetic, Moving> MOVING = new EnumMap<>(Cosmetic.class);

	private CosmeticTextures() {
	}

	/** The cape's texture, or null if its art couldn't be loaded (must run on the render thread). */
	public static Identifier cape(Cosmetic c) {
		return cape(c, false);
	}

	/**
	 * The cape's texture, moved on to now if it's animated. {@code wings}: it is about to be drawn on elytra
	 * wings, so their part of the texture has to move too.
	 */
	public static Identifier cape(Cosmetic c, boolean wings) {
		Identifier id = pictureCape(c);
		Moving moving = id == null ? null : MOVING.get(c);
		if (moving != null) moving.update(wings);
		return id;
	}

	/** For tests: a fingerprint of the picture an animated cape shows right now (0 for a still cape). */
	public static int faceHashForTest(Cosmetic c) {
		cape(c);
		Moving moving = MOVING.get(c);
		return moving == null ? 0 : java.util.Arrays.hashCode(moving.showsStill ? moving.still : moving.frame);
	}

	/** The texture of a 3D model's slices, uploaded the first time the model is drawn (must run on the render thread). */
	static Identifier sheet(com.stellarclient.cosmetics.voxel.Sheet sheet) {
		Identifier id = SHEETS.get(sheet);
		if (id != null) return id;
		id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetics/sheet_" + SHEETS.size());
		NativeImage image = new NativeImage(sheet.width, sheet.height, false);
		int[] pixels = sheet.takePixels();
		for (int y = 0; y < sheet.height; y++) for (int x = 0; x < sheet.width; x++) image.setPixel(x, y, pixels[y * sheet.width + x]);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "stellar cosmetic model", image));
		SHEETS.put(sheet, id);
		return id;
	}

	/** Builds a picture cape's texture from its art the first time it is needed. */
	private static Identifier pictureCape(Cosmetic c) {
		Identifier existing = CAPES.get(c);
		if (existing != null || CAPES.containsKey(c)) return existing;
		Minecraft mc = Minecraft.getInstance();
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetics/" + c.name().toLowerCase());
		try (java.io.InputStream in = mc.getResourceManager().getResource(c.artTexture()).orElseThrow().open();
			NativeImage face = NativeImage.read(in)) {
			NativeImage image = new NativeImage(64 * K, 32 * K, false);
			paintPicture(face, image);
			paintWings(mc, face, image);
			DynamicTexture texture = new DynamicTexture(() -> "stellar " + c.name(), image);
			mc.getTextureManager().register(id, texture);
			CapeAnimations animation = CapeAnimations.of(c.art);
			if (animation != null && face.getWidth() == CapeAnimations.W && face.getHeight() == CapeAnimations.H) {
				MOVING.put(c, new Moving(animation, texture, image, face.getPixelsABGR()));
			}
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Could not load the {} cape art", c.displayName, e);
			id = null;
		}
		CAPES.put(c, id);
		return id;
	}

	/**
	 * The elytra reads its texture from the cape's, but from the wing area (22, 0 to 46, 22), which a picture
	 * cape otherwise leaves as one flat colour. Paint the art onto both faces of the wing there, cut to the
	 * vanilla elytra's wing shape so it keeps its outline.
	 */
	private static void paintWings(Minecraft mc, NativeImage face, NativeImage img) {
		NativeImage mask = null;
		try (java.io.InputStream in = mc.getResourceManager()
			.getResource(Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png")).orElseThrow().open()) {
			mask = NativeImage.read(in);
		} catch (Exception e) {
			StellarClient.LOGGER.debug("No elytra shape to cut the wings with: {}", e.toString());
		}
		try {
			int fw = face.getWidth(), fh = face.getHeight();
			for (int y = 0; y < 22 * K; y++) {
				for (int x = 22 * K; x < 46 * K; x++) {
					if (mask != null) {
						int mx = x * mask.getWidth() / (64 * K), my = y * mask.getHeight() / (32 * K);
						if (((mask.getPixel(mx, my) >>> 24) & 0xFF) < 16) {
							img.setPixel(x, y, 0); // outside the wing: see-through
							continue;
						}
					}
					int u = x / K, v = y / K;
					if (v < 2) continue; // top and bottom edges keep the edge colour
					if (u >= 24 && u < 34) {
						// The wing's outer face: the art, stretched over 10 x 20.
						int ax = (x - 24 * K) * fw / (10 * K), ay = (y - 2 * K) * fh / (20 * K);
						img.setPixel(x, y, face.getPixel(Math.min(fw - 1, ax), Math.min(fh - 1, ay)) | 0xFF000000);
					} else if (u >= 36 && u < 46) {
						// The inner face: the art mirrored and darker, like the cape's inside.
						int ax = (46 * K - 1 - x) * fw / (10 * K), ay = (y - 2 * K) * fh / (20 * K);
						img.setPixel(x, y, Theme.mix(face.getPixel(Math.min(fw - 1, ax), Math.min(fh - 1, ay)) | 0xFF000000, 0xFF000000, 0.45f));
					}
				}
			}
		} finally {
			if (mask != null) mask.close();
		}
	}

	/**
	 * Lays the art out like a cape texture (64 x 32 at K times the size): the art on the outside face at
	 * (1, 1), a darker mirror of it on the inside face at (12, 1), and edges that carry on the art's border.
	 */
	private static void paintPicture(NativeImage face, NativeImage img) {
		int fw = face.getWidth(), fh = face.getHeight();
		long r = 0, g = 0, b = 0;
		for (int y = 0; y < fh; y++) {
			for (int x = 0; x < fw; x++) {
				int p = face.getPixel(x, y);
				r += (p >> 16) & 255;
				g += (p >> 8) & 255;
				b += p & 255;
			}
		}
		int n = fw * fh;
		int average = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
		int edge = Theme.mix(average, 0xFF000000, 0.35f);
		for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) img.setPixel(x, y, edge);
		int w = 10 * K, h = 16 * K;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int p = face.getPixel(x * fw / w, y * fh / h) | 0xFF000000;
				img.setPixel(K + x, K + y, p);
				img.setPixel(12 * K + (w - 1 - x), K + y, Theme.mix(p, 0xFF000000, 0.45f));
			}
		}
		// The cloth's thickness: each edge carries on the art's own border, a little darker, so the sides,
		// hem and shoulders look like the same cloth rather than a flat strip.
		for (int y = 0; y < h; y++) {
			int right = Theme.mix(face.getPixel(0, y * fh / h) | 0xFF000000, 0xFF000000, 0.18f);
			int left = Theme.mix(face.getPixel(fw - 1, y * fh / h) | 0xFF000000, 0xFF000000, 0.18f);
			for (int i = 0; i < K; i++) {
				img.setPixel(i, K + y, right); // (0, 1): the side next to the art's left column
				img.setPixel(11 * K + i, K + y, left); // (11, 1): the side next to its right column
			}
		}
		for (int x = 0; x < w; x++) {
			int top = Theme.mix(face.getPixel(x * fw / w, 0) | 0xFF000000, 0xFF000000, 0.18f);
			int hem = Theme.mix(face.getPixel(x * fw / w, fh - 1) | 0xFF000000, 0xFF000000, 0.18f);
			for (int i = 0; i < K; i++) {
				img.setPixel(K + x, i, top); // (1, 0): the shoulders
				img.setPixel(11 * K + x, i, hem); // (11, 0): the hem
			}
		}
	}

	/**
	 * One animated cape: its texture and the two pieces of it that are repainted, the cape's faces (0, 0 to
	 * 22, 17) and, while they are worn, the elytra wings (22, 0 to 46, 22). Only those pieces are sent to the
	 * graphics card again, never the whole texture.
	 */
	private static final class Moving {
		private static final int W = CapeAnimations.W, H = CapeAnimations.H;
		private static final int FACES_W = 22 * K, FACES_H = 17 * K, WINGS_X = 22 * K, WINGS_W = 24 * K, WINGS_H = 22 * K;
		private final CapeAnimations animation;
		private final DynamicTexture texture;
		/** The still picture, shown while animated capes are turned off. */
		private final int[] still;
		private final int[] frame = new int[W * H];
		private final int[] row = new int[W];
		private final NativeImage faces = new NativeImage(FACES_W, FACES_H, false);
		private final NativeImage wings = new NativeImage(WINGS_W, WINGS_H, false);
		/**
		 * For each pixel of the wings piece: which art pixel it shows, with DARK set on the inner face, or -1
		 * for the pixels the art doesn't reach (outside the wing's shape, its edges).
		 */
		private final int[] wingArt = new int[WINGS_W * WINGS_H];
		private static final int DARK = 1 << 30;
		private double lastFrame = -1, wingsWanted = -10;
		private boolean showsStill = true, wingsStale;

		Moving(CapeAnimations animation, DynamicTexture texture, NativeImage whole, int[] still) {
			this.animation = animation;
			this.texture = texture;
			this.still = still;
			// Start both pieces as the finished still texture: the edges and the wings' outline stay as they are.
			whole.copyRect(faces, 0, 0, 0, 0, FACES_W, FACES_H, false, false);
			whole.copyRect(wings, WINGS_X, 0, 0, 0, WINGS_W, WINGS_H, false, false);
			for (int y = 0; y < WINGS_H; y++) {
				for (int x = 0; x < WINGS_W; x++) {
					int u = (WINGS_X + x) / K, v = y / K;
					int art = -1;
					// the same layout as paintWings: the outer face at (24, 2), the inner one mirrored at (36, 2), 10 x 20 each
					if (v >= 2 && (whole.getPixel(WINGS_X + x, y) >>> 24) != 0) {
						int ay = Math.min(H - 1, (y - 2 * K) * H / (20 * K));
						if (u >= 24 && u < 34) art = ay * W + Math.min(W - 1, (WINGS_X + x - 24 * K) * W / (10 * K));
						else if (u >= 36 && u < 46) art = (ay * W + Math.min(W - 1, (46 * K - 1 - (WINGS_X + x)) * W / (10 * K))) | DARK;
					}
					wingArt[y * WINGS_W + x] = art;
				}
			}
		}

		void update(boolean wearingWings) {
			double now = CapeAnimations.now();
			if (wearingWings) wingsWanted = now;
			boolean withWings = now - wingsWanted < 1;
			if (!com.stellarclient.module.Modules.COSMETICS.animatedCapes.get()) {
				// Turned off: back to the still picture, once.
				if (!showsStill || wingsStale && withWings) paint(still, withWings);
				showsStill = true;
				return;
			}
			if (!showsStill && now - lastFrame < animation.frameTime) return;
			lastFrame = now;
			showsStill = false;
			animation.frame(now, frame);
			paint(frame, withWings);
		}

		/** Puts this picture of the art on the cape's faces (and the wings), and sends those pieces to the texture. */
		private void paint(int[] art, boolean withWings) {
			//? if !=1.21.4 {
			java.nio.IntBuffer out = org.lwjgl.system.MemoryUtil.memIntBuffer(faces.getPointer(), FACES_W * FACES_H);
			//?}
			for (int y = 0; y < H; y++) {
				//? if !=1.21.4 {
				int at = (K + y) * FACES_W;
				out.put(at + K, art, y * W, W); // the outside, at (1, 1)
				for (int x = 0; x < W; x++) row[W - 1 - x] = darker(art[y * W + x]);
				out.put(at + 12 * K, row, 0, W); // the inside at (12, 1): mirrored and darker
				//?} else {
				/*for (int x = 0; x < W; x++) {
					faces.setPixel(K + x, K + y, net.minecraft.util.ARGB.fromABGR(art[y * W + x]));
					faces.setPixel(12 * K + x, K + y, net.minecraft.util.ARGB.fromABGR(darker(art[y * W + W - 1 - x])));
				*///?}
			}
			//? if !=1.21.4 {
			var encoder = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
			//? if >=26.4 {
			/*faces.writeToGpuTexture(encoder, texture.getTexture(), 0, 0, 0, 0);
			*///?} elif !=26.1 {
			encoder.writeToTexture(texture.getTexture(), faces, 0, 0, 0, 0);
			//?} else
			/*encoder.writeToTexture(texture.getTexture(), faces, 0, 0, 0, 0, faces.getWidth(), faces.getHeight(), 0, 0);*/
			//?} else {
			/*}
			com.stellarclient.compat.Textures.write(texture, faces, 0, 0);
			*///?}
			wingsStale = !withWings;
			if (!withWings) return;
			//? if !=1.21.4 {
			java.nio.IntBuffer wing = org.lwjgl.system.MemoryUtil.memIntBuffer(wings.getPointer(), WINGS_W * WINGS_H);
			//?}
			for (int i = 0; i < wingArt.length; i++) {
				int a = wingArt[i];
				if (a < 0) continue;
				//? if !=1.21.4 {
				wing.put(i, (a & DARK) != 0 ? darker(art[a & ~DARK]) : art[a]);
				//?} else {
				/*wings.setPixel(i % WINGS_W, i / WINGS_W, net.minecraft.util.ARGB.fromABGR((a & DARK) != 0 ? darker(art[a & ~DARK]) : art[a]));
				*///?}
			}
			//? if !=1.21.4 {
			//? if >=26.4 {
			/*wings.writeToGpuTexture(encoder, texture.getTexture(), 0, 0, WINGS_X, 0);
			*///?} elif !=26.1 {
			encoder.writeToTexture(texture.getTexture(), wings, 0, 0, WINGS_X, 0);
			//?} else
			/*encoder.writeToTexture(texture.getTexture(), wings, 0, 0, WINGS_X, 0, wings.getWidth(), wings.getHeight(), 0, 0);*/
			//?} else {
			/*com.stellarclient.compat.Textures.write(texture, wings, WINGS_X, 0);
			*///?}
		}

		/** The inside of the cloth: 55% as bright (what Theme.mix(p, black, 0.45f) gives the still). */
		private static int darker(int p) {
			return 0xFF000000 | ((p & 0xFF00FF) * 141 >>> 8 & 0xFF00FF) | ((p & 0x00FF00) * 141 >>> 8 & 0x00FF00);
		}
	}
}
