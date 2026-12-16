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
 * cape texture so the art keeps its detail.
 */
public final class CosmeticTextures {
	private static final Map<Cosmetic, Identifier> CAPES = new EnumMap<>(Cosmetic.class);
	/** Picture capes are this many times the size of the normal 64 x 32 cape texture. */
	private static final int K = 16;

	private CosmeticTextures() {
	}

	/** The cape's texture, or null if its art couldn't be loaded (must run on the render thread). */
	public static Identifier cape(Cosmetic c) {
		return pictureCape(c);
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
			mc.getTextureManager().register(id, new DynamicTexture(() -> "stellar " + c.name(), image));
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

}
