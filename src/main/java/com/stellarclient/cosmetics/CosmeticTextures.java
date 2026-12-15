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
 * Cape textures and a soft white texture for glowing shapes. Painted capes are made in code (the Astral Cape
 * animates); picture capes are built from their art the first time they are shown, at 16x the normal cape
 * texture so the art keeps its detail.
 */
public final class CosmeticTextures {
	public static final Identifier WHITE = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetics/white");
	private static final Map<Cosmetic, Identifier> CAPES = new EnumMap<>(Cosmetic.class);
	private static final Map<Cosmetic, DynamicTexture> CAPE_TEXTURES = new EnumMap<>(Cosmetic.class);
	/** Picture capes are this many times the size of the normal 64 x 32 cape texture. */
	private static final int K = 16;
	private static boolean ready;
	private static long lastAnimated;

	private CosmeticTextures() {
	}

	private static float rand(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0xFFFFFF;
	}

	/** Creates the textures the first time a cosmetic is drawn (must run on the render thread). */
	public static void ensure() {
		if (ready) return;
		ready = true;
		Minecraft mc = Minecraft.getInstance();
		NativeImage white = new NativeImage(4, 4, false);
		for (int x = 0; x < 4; x++) for (int y = 0; y < 4; y++) white.setPixel(x, y, 0xFFFFFFFF);
		mc.getTextureManager().register(WHITE, new DynamicTexture(() -> "stellar white", white));

		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.CAPE || c.art != null) continue;
			NativeImage image = new NativeImage(64, 32, false);
			paintCape(c, image, 0);
			DynamicTexture texture = new DynamicTexture(() -> "stellar " + c.name(), image);
			Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetics/" + c.name().toLowerCase());
			mc.getTextureManager().register(id, texture);
			CAPES.put(c, id);
			CAPE_TEXTURES.put(c, texture);
		}
	}

	public static Identifier cape(Cosmetic c) {
		ensure();
		animate();
		return c.art != null ? pictureCape(c) : CAPES.get(c);
	}

	/** Builds a picture cape's texture from its art the first time it is needed. */
	private static Identifier pictureCape(Cosmetic c) {
		Identifier existing = CAPES.get(c);
		if (existing != null) return existing;
		Minecraft mc = Minecraft.getInstance();
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetics/" + c.name().toLowerCase());
		try (java.io.InputStream in = mc.getResourceManager().getResource(c.artTexture()).orElseThrow().open();
			NativeImage face = NativeImage.read(in)) {
			NativeImage image = new NativeImage(64 * K, 32 * K, false);
			paintPicture(face, image);
			mc.getTextureManager().register(id, new DynamicTexture(() -> "stellar " + c.name(), image));
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Could not load the {} cape art", c.displayName, e);
			id = CAPES.get(Cosmetic.STELLAR_CAPE);
		}
		CAPES.put(c, id);
		return id;
	}

	/**
	 * Lays the art out like a cape texture (64 x 32 at K times the size): the art on the outside face at
	 * (1, 1), a darker mirror of it on the inside face at (12, 1), and the edges in the art's average colour.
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
	}

	/** Re-paints the Astral Cape a few times a second so its stars twinkle. */
	private static void animate() {
		long now = System.currentTimeMillis();
		if (now - lastAnimated < 120) return;
		lastAnimated = now;
		DynamicTexture texture = CAPE_TEXTURES.get(Cosmetic.ASTRAL_CAPE);
		if (texture == null || texture.getPixels() == null) return;
		paintCape(Cosmetic.ASTRAL_CAPE, texture.getPixels(), now);
		texture.upload();
	}

	private static void paintCape(Cosmetic c, NativeImage img, long time) {
		for (int y = 0; y < 32; y++) {
			for (int x = 0; x < 64; x++) {
				float v = y / 31f;
				int color = switch (c) {
					case ASTRAL_CAPE -> {
						// Deep space with nebula clouds.
						float cloud = (float) (0.5 + 0.25 * Math.sin(x * 0.35 + y * 0.2) + 0.25 * Math.sin(x * 0.11 - y * 0.42 + 1.3));
						yield Theme.mix(0xFF0B0B1E, Theme.mix(0xFF4C1D95, 0xFF0E7490, v), cloud * 0.8f);
					}
					case SUPERNOVA_CAPE -> {
						double d = Math.hypot(x % 22 - 11, y - 9) / 14.0;
						yield Theme.mix(0xFFFDE68A, Theme.mix(0xFFEF4444, 0xFF450A0A, (float) Math.min(1, d)), (float) Math.min(1, d * 1.4));
					}
					default -> Theme.mix(0xFF8B5CF6, 0xFF38BDF8, v); // Stellar Cape
				};
				img.setPixel(x, y, color);
			}
		}
		if (c == Cosmetic.ASTRAL_CAPE) {
			for (int i = 0; i < 70; i++) {
				int sx = (int) (rand(i, 1) * 64);
				int sy = (int) (rand(i, 2) * 32);
				float twinkle = (float) (0.5 + 0.5 * Math.sin(time / (300.0 + rand(i, 3) * 500) + i));
				img.setPixel(sx, sy, Theme.mix(0xFF6D6D9C, 0xFFFFFFFF, twinkle));
			}
		}
		if (c == Cosmetic.STELLAR_CAPE) {
			// A small white four-point star on the back panel.
			int cx = 17;
			int cy = 8;
			for (int k = -3; k <= 3; k++) {
				img.setPixel(cx + k, cy, 0xFFFFFFFF);
				img.setPixel(cx, cy + k, 0xFFFFFFFF);
			}
		}
	}
}
