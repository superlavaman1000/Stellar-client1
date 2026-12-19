package com.stellarclient.map;

import com.stellarclient.map.MapStore.Raw;
import com.stellarclient.map.MapStore.Region;

/**
 * Turns what the scanner saw into the picture you look at. Runs on the map worker thread.
 *
 * Open land is drawn as a relief map lit from the north-west: slopes are shaded smoothly from the lie of the
 * land (near and wide, so both steps and whole hillsides show), higher things cast a short shadow (trees,
 * cliffs, walls), hollows and cliff feet are a little darker, high ground a little lighter, with faint contour
 * lines. Water gets darker with depth and lighter along the shore; lava glows. Caves and roofed dimensions are
 * drawn by layer: floors fade with depth below you, solid rock is dark with a light rim.
 */
final class MapShader {
	/** Columns read around each one (wide slope, shadows, hollows). */
	private static final int PAD = 7;
	/** How strong the relief is, 0..1.5 (1 = normal). */
	static volatile float relief = 1f;
	static volatile boolean contours = true;

	private static final int ROCK_FILL = 0xFF17181F, ROCK_RIM = 0xFF434653;
	/** Never explored, and beyond the edge of what is in memory right now. */
	private static final byte NONE = 100, UNKNOWN = 101;

	private static short[] heightsBuf = new short[0];
	private static byte[] kindsBuf = new byte[0];

	private MapShader() {
	}

	/** Redraws a region's stale chunks, then the smaller copies over them. */
	static void shade(MapStore store, Region r) {
		Raw raw = r.raw;
		if (raw == null) return;
		int[] rows = r.takeStale();
		if (r.shaded[0] == null) {
			// First picture of this region (or its big pictures were let go): draw all of it.
			java.util.Arrays.fill(rows, -1);
		}
		for (int l = 0; l < MapStore.LEVELS; l++) {
			if (r.shaded[l] == null) r.shaded[l] = new int[(MapStore.REGION >> l) * (MapStore.REGION >> l)];
		}
		for (int cz = 0; cz < 32; cz++) {
			int bits = rows[cz];
			int cx = 0;
			while (cx < 32) {
				if ((bits >>> cx & 1) == 0) {
					cx++;
					continue;
				}
				int start = cx;
				while (cx < 32 && (bits >>> cx & 1) != 0) cx++;
				rect(store, r, raw, start << 4, cz << 4, cx << 4, (cz + 1) << 4);
				mips(r, start << 4, cz << 4, cx << 4, (cz + 1) << 4);
			}
		}
	}

	/** Copies heights and kinds around a rectangle (reaching into neighbouring regions) into the work buffers. */
	private static void gather(MapStore store, Region r, Raw raw, int x0, int z0, int w, int h) {
		if (heightsBuf.length < w * h) {
			heightsBuf = new short[w * h];
			kindsBuf = new byte[w * h];
		}
		Raw[] around = new Raw[9];
		byte[] absent = new byte[9];
		for (int j = 0; j < h; j++) {
			int z = z0 + j;
			int nz = z < 0 ? -1 : z >= MapStore.REGION ? 1 : 0;
			int lz = z & (MapStore.REGION - 1);
			for (int i = 0; i < w; i++) {
				int x = x0 + i;
				int nx = x < 0 ? -1 : x >= MapStore.REGION ? 1 : 0;
				Raw src = raw;
				if (nx != 0 || nz != 0) {
					int slot = (nz + 1) * 3 + nx + 1;
					src = around[slot];
					if (src == null && absent[slot] == 0) {
						Region n = store.loaded(r.rx + nx, r.rz + nz);
						src = n == null ? null : n.raw;
						around[slot] = src;
						if (src == null) absent[slot] = store.unexplored(r.rx + nx, r.rz + nz) ? NONE : UNKNOWN;
					}
					if (src == null) {
						// Nothing in memory beyond this edge: carry on as if the land continued level.
						heightsBuf[j * w + i] = MapStore.NO_HEIGHT;
						kindsBuf[j * w + i] = absent[slot];
						continue;
					}
				}
				int k = lz * MapStore.REGION + (x & (MapStore.REGION - 1));
				heightsBuf[j * w + i] = src.heights[k];
				kindsBuf[j * w + i] = src.colors[k] == 0 ? NONE : src.kinds[k];
			}
		}
	}

	private static void rect(MapStore store, Region r, Raw raw, int x0, int z0, int x1, int z1) {
		int w = x1 - x0 + PAD * 2, h = z1 - z0 + PAD * 2;
		gather(store, r, raw, x0 - PAD, z0 - PAD, w, h);
		short[] H = heightsBuf;
		byte[] K = kindsBuf;
		int[] out = r.shaded[0];
		boolean cave = store.cave;
		int layer = store.cave ? store.layerY : 64;
		float strength = relief;
		boolean lines = contours;
		boolean lava = false;
		for (int i = 0, n = w * h; i < n; i++) {
			if (K[i] == MapStore.LAVA) {
				lava = true;
				break;
			}
		}
		for (int z = z0; z < z1; z++) {
			for (int x = x0; x < x1; x++) {
				int ri = z * MapStore.REGION + x;
				int c = raw.colors[ri];
				if (c == 0) {
					out[ri] = 0;
					continue;
				}
				int i = (z - z0 + PAD) * w + (x - x0 + PAD);
				int hh = H[i];
				int kind = K[i];
				float red = (c >> 16) & 255, green = (c >> 8) & 255, blue = c & 255;
				if (hh == MapStore.NO_HEIGHT) {
					out[ri] = pack(red, green, blue, 255);
					continue;
				}
				float light = 1f, shadow = 0f;
				if (kind == MapStore.ROCK) {
					// Solid rock: dark, with a lighter rim where it meets open space.
					boolean rim = open(K[i - 1]) || open(K[i + 1]) || open(K[i - w]) || open(K[i + w]);
					boolean near = !rim && (open(K[i - 2]) || open(K[i + 2]) || open(K[i - 2 * w]) || open(K[i + 2 * w])
						|| open(K[i - w - 1]) || open(K[i - w + 1]) || open(K[i + w - 1]) || open(K[i + w + 1]));
					int rock = rim ? ROCK_RIM : near ? 0xFF24262F : ROCK_FILL;
					red = (rock >> 16) & 255;
					green = (rock >> 8) & 255;
					blue = rock & 255;
				} else if (kind == MapStore.LAVA) {
					// Glowing: brighter in the middle of a lake, never shaded.
					int around = (K[i - 1] == MapStore.LAVA ? 1 : 0) + (K[i + 1] == MapStore.LAVA ? 1 : 0) + (K[i - w] == MapStore.LAVA ? 1 : 0) + (K[i + w] == MapStore.LAVA ? 1 : 0);
					float f = 0.86f + around * 0.05f + noise(r, x, z) * 0.05f;
					red *= f;
					green *= f * (0.9f + around * 0.035f);
					blue *= f;
				} else if (kind == MapStore.WATER || kind == MapStore.ICE && raw.depth[ri] != 0) {
					int depth = raw.depth[ri] & 255;
					// Deeper is darker; the scanner already let the floor show through the shallows.
					light = 1.04f - 0.46f * (1f - (float) Math.exp(-depth / 10f));
					// A lighter edge along the shore.
					boolean shore = land(K[i - 1]) || land(K[i + 1]) || land(K[i - w]) || land(K[i + w]);
					if (shore) light += 0.14f;
					else if (land(K[i - 2]) || land(K[i + 2]) || land(K[i - 2 * w]) || land(K[i + 2 * w])
						|| land(K[i - w - 1]) || land(K[i - w + 1]) || land(K[i + w - 1]) || land(K[i + w + 1])) light += 0.06f;
					shadow = cast(H, i, w, hh) * 0.6f;
				} else {
					float soft = kind == MapStore.LEAVES ? 0.6f : 1f;
					// Slope of the land, from the columns right around (Sobel) and from further out.
					int hl = at(H, i - 1, hh), hr = at(H, i + 1, hh), hu = at(H, i - w, hh), hd = at(H, i + w, hh);
					float gx = ((at(H, i - w + 1, hh) + 2 * hr + at(H, i + w + 1, hh)) - (at(H, i - w - 1, hh) + 2 * hl + at(H, i + w - 1, hh))) / 8f;
					float gz = ((at(H, i + w - 1, hh) + 2 * hd + at(H, i + w + 1, hh)) - (at(H, i - w - 1, hh) + 2 * hu + at(H, i - w + 1, hh))) / 8f;
					float wx = (at(H, i + 3, hh) - at(H, i - 3, hh)) / 6f, wz = (at(H, i + 3 * w, hh) - at(H, i - 3 * w, hh)) / 6f;
					gx = clamp(gx, -2.5f, 2.5f) * 0.55f + clamp(wx, -2.5f, 2.5f) * 0.45f;
					gz = clamp(gz, -2.5f, 2.5f) * 0.55f + clamp(wz, -2.5f, 2.5f) * 0.45f;
					gx *= soft;
					gz *= soft;
					if (cave) {
						gx *= 0.5f;
						gz *= 0.5f;
					}
					// Lit from the north-west, 45 degrees up; 1 on level ground.
					float lit = (0.5f * gx + 0.5f * gz + 0.7071f) / (float) Math.sqrt(gx * gx + gz * gz + 1f) / 0.7071f;
					light = 1f + (lit - 1f) * 0.62f * strength;
					// Hollows and the feet of cliffs: darker the further below the land around.
					float m3 = (at(H, i - 3, hh) + at(H, i + 3, hh) + at(H, i - 3 * w, hh) + at(H, i + 3 * w, hh)
						+ at(H, i - 2 * w - 2, hh) + at(H, i - 2 * w + 2, hh) + at(H, i + 2 * w - 2, hh) + at(H, i + 2 * w + 2, hh)) / 8f;
					float m6 = (at(H, i - 6, hh) + at(H, i + 6, hh) + at(H, i - 6 * w, hh) + at(H, i + 6 * w, hh)
						+ at(H, i - 4 * w - 4, hh) + at(H, i - 4 * w + 4, hh) + at(H, i + 4 * w - 4, hh) + at(H, i + 4 * w + 4, hh)) / 8f;
					float hollow = clamp((m3 - hh) * 0.03f + (m6 - hh) * 0.018f, -0.07f, 0.26f) * (kind == MapStore.LEAVES ? 0.5f : 1f);
					light -= hollow * strength;
					if (cave) {
						// By layer: floors fade the further they are below (or above) the level the map is drawn for.
						float below = layer - hh;
						light *= clamp(1.06f - (below > 0 ? below * 0.024f : -below * 0.012f), 0.4f, 1.1f);
						if (lines && Math.floorDiv(hh, 6) > Math.floorDiv(Math.min(hr, hd), 6) && kind != MapStore.LEAVES) light *= 0.9f;
					} else {
						shadow = cast(H, i, w, hh);
						// High ground a little lighter, low ground a little darker.
						light *= 1f + clamp((hh - 64) * 0.0016f, -0.09f, 0.14f) * strength;
						if (lines && kind != MapStore.LEAVES && K[i + 1] != MapStore.LEAVES && K[i + w] != MapStore.LEAVES) {
							int low = Math.min(hr, hd);
							if (Math.floorDiv(hh, 8) > Math.floorDiv(low, 8)) light *= Math.floorDiv(hh, 32) > Math.floorDiv(low, 32) ? 0.86f : 0.93f;
						}
						if (kind == MapStore.LEAVES) light *= 1f + noise(r, x, z) * 0.05f;
					}
				}
				light -= shadow * 0.3f * strength;
				if (light < 1f) {
					// Shade leans a little blue, like shadow under an open sky.
					float d = 1f - Math.max(light, 0.3f);
					red *= 1f - d * 1.06f;
					green *= 1f - d;
					blue *= 1f - d * 0.86f;
				} else {
					// Bright colours (snow, sand) have little room left: bring them up gently so they don't burn out.
					float room = 255f - Math.max(red, Math.max(green, blue));
					float gain = Math.min(light - 1f, 0.4f) * Math.min(1f, room / 60f + 0.25f);
					red += red * gain;
					green += green * gain;
					blue += blue * gain * 0.92f;
				}
				if (lava && kind != MapStore.LAVA) {
					// Lava lights up what is next to it.
					float glow = 0;
					for (int dz = -2; dz <= 2; dz++) {
						for (int dx = -2; dx <= 2; dx++) {
							if (K[i + dz * w + dx] == MapStore.LAVA) glow = Math.max(glow, 1f - (Math.abs(dx) + Math.abs(dz)) / 4.5f);
						}
					}
					if (glow > 0) {
						red += (255 - red) * glow * 0.42f;
						green += (150 - green) * glow * 0.2f;
					}
				}
				// The edge of what you've explored fades out instead of ending in a hard line.
				int alpha = 255;
				if (K[i - 1] == NONE || K[i + 1] == NONE || K[i - w] == NONE || K[i + w] == NONE) alpha = 150;
				else if (K[i - 2] == NONE || K[i + 2] == NONE || K[i - 2 * w] == NONE || K[i + 2 * w] == NONE) alpha = 215;
				out[ri] = pack(red, green, blue, alpha);
			}
		}
	}

	/** How much a column is in the shadow of something higher to its north-west (0..1). */
	private static float cast(short[] H, int i, int w, int hh) {
		float shadow = 0;
		for (int d = 1; d <= 6; d++) {
			int other = H[i - d * w - d];
			if (other == MapStore.NO_HEIGHT) continue;
			float over = other - hh - d * 0.85f;
			if (over > 0) shadow = Math.max(shadow, Math.min(1f, over / 2.5f) * (1f - (d - 1) / 9f));
		}
		return shadow;
	}

	private static int at(short[] H, int i, int self) {
		int v = H[i];
		return v == MapStore.NO_HEIGHT ? self : v;
	}

	private static boolean open(byte kind) {
		return kind != MapStore.ROCK && kind < NONE;
	}

	private static boolean land(byte kind) {
		return kind != MapStore.WATER && kind < NONE && kind != MapStore.ICE;
	}

	private static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : v > hi ? hi : v;
	}

	/** A steady -1..1 value per block, for a little grain in tree tops and lava. */
	private static float noise(Region r, int x, int z) {
		int n = (r.rx * 512 + x) * 73856093 ^ (r.rz * 512 + z) * 19349663;
		n = (n ^ n >>> 13) * 1274126177;
		return ((n >>> 16) & 255) / 127.5f - 1f;
	}

	private static int pack(float r, float g, float b, int a) {
		int ri = r <= 0 ? 0 : r >= 255 ? 255 : (int) r, gi = g <= 0 ? 0 : g >= 255 ? 255 : (int) g, bi = b <= 0 ? 0 : b >= 255 ? 255 : (int) b;
		return a << 24 | bi << 16 | gi << 8 | ri;
	}

	/** Rebuilds the half, quarter... size pictures over a rectangle of the full one. */
	private static void mips(Region r, int x0, int z0, int x1, int z1) {
		for (int l = 1; l < MapStore.LEVELS; l++) {
			int[] src = r.shaded[l - 1], dst = r.shaded[l];
			int sw = MapStore.REGION >> (l - 1), dw = MapStore.REGION >> l;
			int ax = x0 >> l, az = z0 >> l, bx = (x1 - 1 >> l) + 1, bz = (z1 - 1 >> l) + 1;
			for (int z = az; z < bz; z++) {
				for (int x = ax; x < bx; x++) {
					int s = z * 2 * sw + x * 2;
					int p0 = src[s], p1 = src[s + 1], p2 = src[s + sw], p3 = src[s + sw + 1];
					int a0 = p0 >>> 24, a1 = p1 >>> 24, a2 = p2 >>> 24, a3 = p3 >>> 24;
					int at = a0 + a1 + a2 + a3;
					if (at == 0) {
						dst[z * dw + x] = 0;
						continue;
					}
					int c0 = ((p0 & 255) * a0 + (p1 & 255) * a1 + (p2 & 255) * a2 + (p3 & 255) * a3) / at;
					int c1 = ((p0 >> 8 & 255) * a0 + (p1 >> 8 & 255) * a1 + (p2 >> 8 & 255) * a2 + (p3 >> 8 & 255) * a3) / at;
					int c2 = ((p0 >> 16 & 255) * a0 + (p1 >> 16 & 255) * a1 + (p2 >> 16 & 255) * a2 + (p3 >> 16 & 255) * a3) / at;
					dst[z * dw + x] = Math.min(255, at / 3) << 24 | c2 << 16 | c1 << 8 | c0;
				}
			}
		}
	}
}
