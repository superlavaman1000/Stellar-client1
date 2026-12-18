package com.stellarclient.cosmetics.shield;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Every shield skin's look by cosmetic id, and the materials they share. Plain Java, no game classes. */
public final class Looks {
	private static final Map<String, Supplier<ShieldLook>> ALL = new LinkedHashMap<>();

	static {
		ALL.put("DOOR_SHIELD", LooksClassic.Door::new);
		ALL.put("VIKING_SHIELD", LooksClassic.Viking::new);
		ALL.put("OBSIDIAN_SHIELD", LooksMineral.Obsidian::new);
		ALL.put("RIOT_SHIELD", LooksModern.Riot::new);
		ALL.put("CRYSTAL_SHIELD", LooksMineral.Crystal::new);
		ALL.put("FROZEN_SHIELD", LooksMineral.Frozen::new);
		ALL.put("STELLAR_SHIELD", LooksModern.Stellar::new);
		ALL.put("STAINED_GLASS_SHIELD", LooksModern.StainedGlass::new);
		ALL.put("DRAGON_SCALE_SHIELD", LooksClassic.Dragon::new);
		ALL.put("ROYAL_SHIELD", LooksClassic.Royal::new);
		ALL.put("MOLTEN_SHIELD", LooksMineral.Molten::new);
		ALL.put("GALAXY_SHIELD", LooksModern.Galaxy::new);
	}

	private Looks() {
	}

	/** The cosmetic ids that have a look, in catalog order. */
	public static Iterable<String> ids() {
		return ALL.keySet();
	}

	/** A fresh look for the cosmetic id, or null if there isn't one. */
	public static ShieldLook create(String id) {
		Supplier<ShieldLook> s = ALL.get(id);
		return s == null ? null : s.get();
	}

	// ------------------------------------------------------------------ materials

	/** Planks running top to bottom: grain, darker seams and the odd knot. */
	public static int wood(float x, float y, int base, int dark, float plank, int seed) {
		float px = x / plank + 40;
		int p = (int) Math.floor(px);
		float u = px - p;
		float grain = P.fbm(x * 1.7f + p * 9.1f, y * 0.22f + p * 3.3f, 3, seed);
		float fine = P.noise(x * 6.5f + p * 2.7f, y * 0.9f, seed + 5);
		float tone = 0.3f + 0.55f * grain + 0.18f * fine + (P.hash(p, 0, seed) - 0.5f) * 0.22f;
		int c = P.mix(dark, base, tone);
		float[] k = new float[5];
		P.cells(x * 0.28f + p * 1.9f, y * 0.16f, seed + 9, k);
		if (k[2] > 0.72f && k[0] < 0.22f) c = P.mix(c, dark, 0.75f * (1 - k[0] / 0.22f) + 0.2f * (float) Math.sin(k[0] * 90));
		float seam = Math.min(u, 1 - u) * plank;
		if (seam < 0.09f) c = P.mul(c, 0.55f);
		else if (seam < 0.2f) c = P.mul(c, 0.86f);
		return c | 0xFF000000;
	}

	/** Planks running side to side (rails and battens). */
	public static int woodAcross(float x, float y, int base, int dark, int seed) {
		float grain = P.fbm(y * 1.7f, x * 0.22f, 3, seed);
		float fine = P.noise(y * 6.5f, x * 0.9f, seed + 5);
		return P.mix(dark, base, 0.3f + 0.55f * grain + 0.18f * fine) | 0xFF000000;
	}

	/** Brushed metal: fine streaks along y, a few scratches and a soft sheen. */
	public static int metal(float x, float y, int base, int seed) {
		float streak = P.noise(x * 5.5f, y * 0.5f, seed);
		float blotch = P.fbm(x * 0.4f, y * 0.4f, 2, seed + 3);
		float sheen = 0.5f + 0.5f * (float) Math.sin((x * 0.7f - y * 0.45f) + blotch * 2.2f);
		int c = P.mul(base, 0.8f + 0.14f * streak + 0.1f * blotch + 0.12f * sheen);
		if (P.noise(x * 0.9f + 31, y * 7.5f, seed + 11) > 0.86f) c = P.mul(c, 1.14f);
		return c | 0xFF000000;
	}

	/** The side facing the holder, in wood: planks, a darker rim and two battens nailed across. */
	public static int woodBack(float x, float y, float e, int base, int dark) {
		int c = P.mul(wood(x, y, base, dark, 2.4f, 77), 0.86f);
		for (float by : new float[] {-6.6f, 6.6f}) {
			float d = Math.abs(y - by);
			if (d < 0.75f) {
				c = P.mul(woodAcross(x, y, base, dark, 91), d > 0.6f ? 0.7f : 1.02f);
				float nx = Math.abs(Math.abs(x) - 3.3f);
				if (P.len(nx, y - by) < 0.24f) c = 0xFF8D9096;
			} else if (d < 0.95f) {
				c = P.mul(c, 0.66f);
			}
		}
		if (e < 0.5f) c = P.mul(c, 0.62f);
		return c | 0xFF000000;
	}

	/** The side facing the holder, in metal: plain plate, a rim and a strap. */
	public static int metalBack(float x, float y, float e, int base, int strap) {
		int c = P.mul(metal(x, y, base, 55), 0.82f);
		if (e < 0.55f) c = P.mul(c, 1.18f);
		else if (e < 0.7f) c = P.mul(c, 0.7f);
		if (e > 0.7f && (Math.abs(y - 5.2f) < 0.7f || Math.abs(y + 5.2f) < 0.7f)) {
			float s = Math.min(Math.abs(y - 5.2f), Math.abs(y + 5.2f));
			c = P.mul(strap, s > 0.52f ? 0.6f : 0.9f + 0.2f * P.noise(x * 3, y * 3, 3));
		}
		return c | 0xFF000000;
	}

	/** A wrapped grip: slanted bands with a dark seam between them. */
	public static int leatherGrip(float u, float v, int base) {
		float s = v * 8 + u * 0.9f;
		float f = s - (float) Math.floor(s);
		float tone = f < 0.12f ? 0.5f : 0.82f + 0.3f * (float) Math.sin(f * Math.PI);
		tone *= 0.9f + 0.2f * P.noise(u * 22, v * 40, 4);
		if (v < 0.06f || v > 0.94f) tone *= 0.6f;
		return P.mul(base, tone) | 0xFF000000;
	}

	/** A rounded stud or gem seen from the front: a light spot up and to the left, darker round the rim. */
	public static int dome(float dx, float dy, float r, int base) {
		float d = P.len(dx, dy) / r;
		float hl = P.len(dx + r * 0.32f, dy + r * 0.36f) / r;
		int c = P.mul(base, 1.12f - 0.5f * d * d);
		if (hl < 0.38f) c = P.mix(c, 0xFFFFFFFF, 0.75f * (1 - hl / 0.38f));
		return c | 0xFF000000;
	}
}
