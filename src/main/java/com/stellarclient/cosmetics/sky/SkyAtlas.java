package com.stellarclient.cosmetics.sky;

import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;

/**
 * One sky's texture: its panorama layers as cube maps (six faces each, laid out three by two), then two strips
 * that tile sideways (curtains, cloud bands) and two rows of sprites (stars, streaks, petals, bolts, birds, lanterns...).
 * Every face has a one-texel border painted from the directions just past its edge, so the smooth (linear)
 * filtering joins the faces without a seam. Painted off the render thread.
 *
 * <p>Face layout follows vanilla's End sky cube: face 0 is the floor, 1 north (-z), 2 south (+z), 3 the top,
 * 4 east (+x), 5 west (-x); a face's texture s runs along its local x and t along its local z.
 */
public final class SkyAtlas {
	/** Texels along a cube face's edge. */
	public static final int FACE = 384;
	static final int TILE = FACE + 2;
	public static final int WIDTH = 3 * TILE;
	static final int STRIP = 128;
	static final int SPRITE = 128;
	private static final int PER_ROW = WIDTH / SPRITE, SPRITE_ROWS = 2;
	public static final int SPRITES = PER_ROW * SPRITE_ROWS;

	// sprite slots
	public static final int STAR = 0, STREAK = 1, PETAL = 2, BOLT = 6, WHITE = 8,
		GLOW = 9, RAY = 10, BIRD = 11, LANTERN = 13, BALLOON = 14, PUFF = 15, DUST = 16, BUBBLE = 17;

	final int layers;
	public final int height;
	private final int extrasY;

	SkyAtlas(int layers) {
		this.layers = layers;
		this.extrasY = layers * 2 * TILE;
		this.height = extrasY + 2 * STRIP + SPRITE_ROWS * SPRITE;
	}

	/** A direction on face (a, b from -1 to 1 across it), not normalized: the End sky cube's faces. */
	static float[] faceDir(int face, float a, float b) {
		return switch (face) {
			case 0 -> new float[] {a, -1, b};
			case 1 -> new float[] {a, -b, -1};
			case 2 -> new float[] {a, b, 1};
			case 3 -> new float[] {a, 1, -b};
			case 4 -> new float[] {1, a, b};
			default -> new float[] {-1, -a, b};
		};
	}

	private int tileX(int face) {
		return face % 3 * TILE;
	}

	private int tileY(int layer, int face) {
		return (layer * 2 + face / 3) * TILE;
	}

	/** The atlas uv (0 to 1) of point s, t (0 to 1) on a layer's face. */
	float[] faceUv(int layer, int face, float s, float t) {
		return new float[] {(tileX(face) + 1 + s * FACE) / WIDTH, (tileY(layer, face) + 1 + t * FACE) / (float) height};
	}

	/** A strip's uv rectangle {u0, v0 (top), u1, v1 (bottom)}, a texel in from its edges. */
	float[] strip(int k) {
		float y0 = extrasY + k * STRIP;
		return new float[] {0.5f / WIDTH, (y0 + 1) / height, (WIDTH - 0.5f) / WIDTH, (y0 + STRIP - 1) / height};
	}

	/** A sprite's uv rectangle {u0, v0, u1, v1}. */
	float[] sprite(int k) {
		float x0 = k % PER_ROW * SPRITE, y0 = extrasY + 2 * STRIP + k / PER_ROW * SPRITE;
		return new float[] {(x0 + 1) / WIDTH, (y0 + 1) / height, (x0 + SPRITE - 1) / WIDTH, (y0 + SPRITE - 1) / height};
	}

	/** How opaque a faded layer is at height y: clear at and just below the horizon, so the fog colour shows there. */
	static float horizonFade(float y) {
		return SkyPaint.smooth(-0.045f, 0.1f, y);
	}

	/** Half the cores, at low priority, so painting a sky never stalls the game. */
	private static final ForkJoinPool PAINTERS = new ForkJoinPool(Math.max(1, Runtime.getRuntime().availableProcessors() / 2), pool -> {
		var t = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
		t.setName("Stellar sky painter " + t.getPoolIndex());
		t.setDaemon(true);
		t.setPriority(Thread.NORM_PRIORITY - 2);
		return t;
	}, null, false);

	/** Paints the whole atlas for a sky (ARGB, rows top to bottom), on the sky painters. */
	int[] paint(SkyArt art) {
		return PAINTERS.submit(() -> paintHere(art)).join();
	}

	private int[] paintHere(SkyArt art) {
		int[] px = new int[WIDTH * height];
		// panorama faces, a row of texels at a time
		IntStream.range(0, layers * 2 * TILE).parallel().forEach(row -> {
			int layer = row / (2 * TILE);
			int faceRow = row % (2 * TILE) / TILE;
			int ty = row % TILE;
			boolean fade = art.fades(layer);
			for (int col = 0; col < 3; col++) {
				int face = faceRow * 3 + col;
				for (int tx = 0; tx < TILE; tx++) {
					float s = (tx - 1 + 0.5f) / FACE, t = (ty - 1 + 0.5f) / FACE;
					float[] d = faceDir(face, 2 * s - 1, 2 * t - 1);
					float l = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
					float x = d[0] / l, y = d[1] / l, z = d[2] / l;
					int c = art.paint(layer, x, y, z);
					if (fade) c = SkyPaint.argb(Math.round((c >>> 24) * horizonFade(y)), c);
					px[row * WIDTH + col * TILE + tx] = c;
				}
			}
		});
		// the two strips: u wraps (the art must tile), v from top 0 to bottom 1
		IntStream.range(0, 2 * STRIP).parallel().forEach(r -> {
			int k = r / STRIP;
			float v = (r % STRIP + 0.5f) / STRIP;
			for (int x = 0; x < WIDTH; x++) px[(extrasY + r) * WIDTH + x] = art.strip(k, (x + 0.5f) / WIDTH, v);
		});
		// the sprites, each with a clear border so neighbours never bleed in
		IntStream.range(0, SPRITE_ROWS * SPRITE).parallel().forEach(row -> {
			int r = row % SPRITE, first = row / SPRITE * PER_ROW;
			float v = (r - 1 + 0.5f) / (SPRITE - 2);
			for (int k = first; k < first + PER_ROW; k++)
				for (int x = 0; x < SPRITE; x++) {
					float u = (x - 1 + 0.5f) / (SPRITE - 2);
					boolean edge = x == 0 || r == 0 || x == SPRITE - 1 || r == SPRITE - 1;
					// the border keeps the sprite's colour, clear, so smooth filtering doesn't darken its edge
					int c = art.sprite(k, SkyPaint.sat(u), SkyPaint.sat(v));
					if (edge) c &= 0x00FFFFFF;
					px[(extrasY + 2 * STRIP + row) * WIDTH + (k - first) * SPRITE + x] = c;
				}
		});
		return px;
	}
}
