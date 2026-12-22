package com.stellarclient.cosmetics.sky;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Pictures of the skies for shop and wardrobe cards (square) and the stage behind your player (tall), drawn from
 * each sky's own texture and geometry off the render thread, one sky at a time. Until a picture is ready its
 * card shows a placeholder.
 */
public final class SkyIcons {
	/** Card pictures (square) and the stage backdrop (tall). */
	public static final int CARD = 160, STAGE_W = 240, STAGE_H = 360;
	private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar sky pictures");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	private static final Map<Cosmetic, Identifier> CARDS = new EnumMap<>(Cosmetic.class), STAGES = new EnumMap<>(Cosmetic.class);
	private static final Map<Cosmetic, CompletableFuture<int[][]>> PENDING = new EnumMap<>(Cosmetic.class);

	private SkyIcons() {
	}

	/** A sky's card picture (CARD square), or null while it's being drawn. Render thread. */
	public static Identifier card(Cosmetic c) {
		return ready(c) ? CARDS.get(c) : null;
	}

	/** A sky's stage backdrop (STAGE_W x STAGE_H), or null while it's being drawn. Render thread. */
	public static Identifier stage(Cosmetic c) {
		return ready(c) ? STAGES.get(c) : null;
	}

	private static boolean ready(Cosmetic c) {
		if (CARDS.containsKey(c)) return true;
		SkyArt art = Skies.art(c);
		if (art == null) return false;
		CompletableFuture<int[][]> job = PENDING.get(c);
		if (job == null) {
			PENDING.put(c, CompletableFuture.supplyAsync(() -> {
				Prepared p = prepare(art);
				return new int[][] {p.render(CARD, CARD, 64), p.render(STAGE_W, STAGE_H, 78)};
			}, PAINTER));
			return false;
		}
		if (!job.isDone()) return false;
		PENDING.remove(c);
		int[][] px;
		try {
			px = job.join();
		} catch (RuntimeException e) {
			StellarClient.LOGGER.warn("Couldn't draw the picture of {}", c, e);
			px = new int[][] {new int[CARD * CARD], new int[STAGE_W * STAGE_H]};
		}
		String name = c.name().toLowerCase(java.util.Locale.ROOT);
		CARDS.put(c, register("sky_icons/" + name, px[0], CARD, CARD));
		STAGES.put(c, register("sky_icons/" + name + "_stage", px[1], STAGE_W, STAGE_H));
		return true;
	}

	private static Identifier register(String path, int[] px, int w, int h) {
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "stellar " + path, image(px, w, h)));
		return id;
	}

	static NativeImage image(int[] px, int w, int h) {
		NativeImage img = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++)
			for (int x = 0; x < w; x++) img.setPixel(x, y, px[y * w + x]);
		return img;
	}

	/** A sky's texture and geometry, painted, ready for pictures. */
	private record Prepared(SkyArt art, SkyAtlas atlas, SkyMesh mesh, int[] tex) {
		/** A picture at w x h with a vertical field of view (degrees). */
		int[] render(int w, int h, float fov) {
			return SkyPicture.render(art, mesh, atlas, tex, w, h, fov);
		}
	}

	private static Prepared prepare(SkyArt art) {
		SkyAtlas atlas = new SkyAtlas(art.layers());
		SkyMesh mesh = new SkyMesh(atlas);
		for (int l = 0; l < art.layers(); l++) mesh.cube(l);
		art.mesh(mesh);
		mesh.bake();
		return new Prepared(art, atlas, mesh, atlas.paint(art));
	}

	/** The square picture for the launcher's shop (size x size, rounded corners), drawn now. */
	public static NativeImage export(Cosmetic c, int size) {
		SkyArt art = Skies.art(c);
		if (art == null) return null;
		int[] px = prepare(art).render(size, size, 64);
		SkyPicture.roundCorners(px, size, size, size * 0.09f);
		NativeImage img = new NativeImage(size, size, true);
		for (int y = 0; y < size; y++)
			for (int x = 0; x < size; x++) img.setPixel(x, y, px[y * size + x]);
		return img;
	}
}
