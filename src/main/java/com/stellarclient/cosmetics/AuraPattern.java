package com.stellarclient.cosmetics;

import static com.stellarclient.cosmetics.AuraSprites.BULB;
import static com.stellarclient.cosmetics.AuraSprites.DOT;
import static com.stellarclient.cosmetics.AuraSprites.FLAKE;
import static com.stellarclient.cosmetics.AuraSprites.FLAME;
import static com.stellarclient.cosmetics.AuraSprites.HEART;
import static com.stellarclient.cosmetics.AuraSprites.NOTE;
import static com.stellarclient.cosmetics.AuraSprites.NOTES;
import static com.stellarclient.cosmetics.AuraSprites.ORB;
import static com.stellarclient.cosmetics.AuraSprites.PETAL;
import static com.stellarclient.cosmetics.AuraSprites.RUNE;
import static com.stellarclient.cosmetics.AuraSprites.SNOWFLAKE;
import static com.stellarclient.cosmetics.AuraSprites.SOUL_FLAME;
import static com.stellarclient.cosmetics.AuraSprites.SPARK;
import static com.stellarclient.cosmetics.AuraSprites.STAR;
import static com.stellarclient.cosmetics.AuraSprites.TINSEL;

/**
 * What each aura looks like at a moment in time: a list of sprites placed around the wearer's feet. Every
 * aura is worked out from the time alone (no particles to spawn or keep), so it moves with its wearer, looks
 * the same in the world, the Wardrobe and the shop, and costs nothing when nobody wears one.
 * <p>
 * Positions are in blocks from the feet: y up, x and z across. {@code density} (0..2) scales how many
 * sprites there are.
 */
public final class AuraPattern {
	@FunctionalInterface
	public interface Sink {
		/** One sprite: centre, sprite index, tint (ARGB), size in blocks, opacity and turn in radians. */
		void sprite(double x, double y, double z, int sprite, int tint, double size, float alpha, float rot);
	}

	static final int[] FESTIVE = {0xFFFF3B4E, 0xFF3BE36B, 0xFFFFD45A, 0xFF5AB4FF};
	static final int GOLD = 0xFFFFD45A, PALE_GOLD = 0xFFFFF1B8;
	static final double SCALE = 1.45;

	private AuraPattern() {
	}

	static double frac(double v) {
		return v - Math.floor(v);
	}

	/** Fades in over the first {@code in} of a life and out over the last {@code out}. */
	static float fade(double life, double in, double out) {
		return (float) Math.max(0, Math.min(1, Math.min(life / in, (1 - life) / out)));
	}

	/** A stable pseudo-random number 0..1 for i and a salt. */
	static double rand(int i, int salt) {
		long h = i * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 29;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 32;
		return (h & 0xFFFFFF) / (double) 0x1000000;
	}

	static int count(int base, double density) {
		return Math.max(1, (int) Math.round(base * density));
	}

	/**
	 * Lays out an aura at time {@code t} (ticks). {@code move} is how fast the wearer walks (0..1) and vx, vz
	 * their speed in blocks per tick (for trails).
	 */
	public static void emit(Cosmetic aura, double t, double move, double vx, double vz, double density, Sink out) {
		// sizes below are the sprites' art size; they read best a bit larger
		Sink s = (x, y, z, sprite, tint, size, alpha, rot) -> out.sprite(x, y, z, sprite, tint, size * SCALE, alpha, rot);
		switch (aura) {
			case SNOWFALL -> snowfall(t, density, s);
			case FESTIVE_LIGHTS -> festiveLights(t, density, s);
			case TINSEL -> tinsel(t, density, s);
			case HEARTS -> hearts(t, density, s);
			case EMBERS -> embers(t, density, s);
			case SOUL_FIRE -> soulFire(t, density, s);
			case CHERRY_BLOSSOM -> cherryBlossom(t, density, s);
			case ENCHANTED -> enchanted(t, density, s);
			case STARDUST_TRAIL -> stardust(t, move, vx, vz, density, s);
			case MELODY -> melody(t, move, density, s);
			default -> {
			}
		}
	}

	/** Big and small flakes drifting down in a loose column, swaying and turning. */
	static void snowfall(double t, double density, Sink s) {
		int n = count(22, density);
		for (int i = 0; i < n; i++) {
			double life = frac(t / (95 + rand(i, 1) * 40) + rand(i, 2));
			double a = rand(i, 3) * Math.PI * 2 + t * 0.004;
			double r = 0.35 + rand(i, 4) * 0.75;
			double sway = Math.sin(t * 0.045 + i * 1.7) * 0.12;
			double x = Math.cos(a) * r + sway, z = Math.sin(a) * r + Math.cos(t * 0.04 + i) * 0.06;
			double y = 2.55 - life * 2.55;
			boolean big = i % 3 == 0;
			s.sprite(x, y, z, big ? SNOWFLAKE : FLAKE, 0xFFFFFFFF, big ? 0.17 : 0.12, fade(life, 0.12, 0.2) * 0.95f,
				(float) (t * 0.02 * (i % 2 == 0 ? 1 : -1) + i));
		}
	}

	/** A garland of twinkling bulbs in two wavy loops, turning slowly in opposite directions. */
	static void festiveLights(double t, double density, Sink s) {
		int per = count(10, density);
		for (int k = 0; k < 2; k++) {
			double dir = k == 0 ? 1 : -1;
			double r = k == 0 ? 0.78 : 0.62;
			double base = k == 0 ? 0.75 : 1.45;
			for (int j = 0; j < per; j++) {
				double a = t * 0.025 * dir + j * Math.PI * 2 / per + k * 0.3;
				double y = base + Math.sin(a * 2 + k) * 0.12;
				// the wire: small dim dots between bulbs
				double am = a + Math.PI / per;
				s.sprite(Math.cos(am) * r, base + Math.sin(am * 2 + k) * 0.12 + 0.03, Math.sin(am) * r, DOT, 0xFF2E7D3A, 0.07, 0.8f, 0);
				int c = FESTIVE[(j + k * 2) % FESTIVE.length];
				double tw = Math.sin(t * 0.18 + j * 1.9 + k * 3.1);
				float alpha = (float) (0.7 + 0.3 * tw * tw);
				s.sprite(Math.cos(a) * r, y, Math.sin(a) * r, ORB, c, 0.32, 0.28f * alpha, 0);
				s.sprite(Math.cos(a) * r, y - 0.02, Math.sin(a) * r, BULB, c, 0.15, alpha, 0);
			}
		}
	}

	/** Two golden strands spiralling up around you, with the odd bright glint. */
	static void tinsel(double t, double density, Sink s) {
		int per = count(15, density);
		for (int strand = 0; strand < 2; strand++) {
			for (int i = 0; i < per; i++) {
				double life = frac(t * 0.011 + i / (double) per);
				double a = t * 0.14 + strand * Math.PI + life * Math.PI * 4;
				double r = 0.6 + Math.sin(life * Math.PI) * 0.12;
				double y = life * 2.3;
				boolean glint = i % 3 == 0;
				float tw = (float) (0.75 + 0.25 * Math.sin(t * 0.3 + i * 2.3));
				s.sprite(Math.cos(a) * r, y, Math.sin(a) * r, glint ? SPARK : TINSEL, glint ? PALE_GOLD : GOLD, glint ? 0.16 : 0.12,
					fade(life, 0.15, 0.25) * tw, 0);
			}
		}
		// a bright flash somewhere every so often
		int cycle = (int) Math.floor(t / 16);
		double life = frac(t / 16);
		double a = rand(cycle, 7) * Math.PI * 2, y = 0.3 + rand(cycle, 8) * 1.7;
		s.sprite(Math.cos(a) * 0.7, y, Math.sin(a) * 0.7, SPARK, 0xFFFFFFFF, 0.28 * Math.sin(life * Math.PI), (float) Math.sin(life * Math.PI), 0);
	}

	/** Hearts that pop in above your head, float up swaying and fade away. */
	static void hearts(double t, double density, Sink s) {
		int n = count(6, density);
		for (int i = 0; i < n; i++) {
			double life = frac(t / 70.0 + i / (double) n);
			double a = i * 2.4;
			double x = Math.cos(a) * 0.5 + Math.sin(t * 0.05 + i) * 0.07, z = Math.sin(a) * 0.5;
			double y = 1.55 + life * 1.05;
			// pops in with a little overshoot
			double pop = life < 0.12 ? Math.sin(life / 0.12 * Math.PI * 0.75) / Math.sin(Math.PI * 0.75) : 1;
			s.sprite(x, y, z, HEART, 0xFFFFFFFF, 0.17 * Math.min(1.25, pop), fade(life, 0.05, 0.3), (float) (Math.sin(t * 0.08 + i) * 0.25));
		}
	}

	/** A ring of flickering flames at your feet, sparks rising off it. */
	static void embers(double t, double density, Sink s) {
		int n = count(12, density);
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n + Math.sin(t * 0.02) * 0.1;
			double size = 0.2 + 0.04 * Math.sin(t * 0.21 + i * 1.3);
			int frame = (int) Math.floorMod((long) Math.floor(t / 3.0) + i, 4);
			s.sprite(Math.cos(a) * 0.62, size * 0.45, Math.sin(a) * 0.62, FLAME + frame, 0xFFFFFFFF, size, 0.95f, 0);
		}
		int sparks = count(12, density);
		for (int i = 0; i < sparks; i++) {
			double life = frac(t / (34 + rand(i, 1) * 20) + rand(i, 2));
			double a = rand(i, 3) * Math.PI * 2;
			double r = 0.62 + life * 0.25;
			int c = life < 0.5 ? 0xFFFFD27A : 0xFFFF6A2A;
			s.sprite(Math.cos(a) * r, 0.15 + life * 1.5, Math.sin(a) * r, DOT, c, 0.06, fade(life, 0.1, 0.45), 0);
		}
	}

	/** Two streams of blue soul flames spiralling up and around. */
	static void soulFire(double t, double density, Sink s) {
		int per = count(10, density);
		for (int k = 0; k < 2; k++) {
			for (int i = 0; i < per; i++) {
				double life = frac(t * 0.009 + i / (double) per + k * 0.5);
				double a = t * 0.09 + k * Math.PI + life * Math.PI * 3;
				double r = 0.66 - life * 0.18;
				int frame = (int) Math.floorMod((long) Math.floor(t / 3.0) + i + k * 2, 4);
				double size = 0.2 * (1 - life * 0.45);
				s.sprite(Math.cos(a) * r, 0.1 + life * 2.0, Math.sin(a) * r, SOUL_FLAME + frame, 0xFFFFFFFF, size, fade(life, 0.08, 0.3), 0);
			}
		}
		int wisps = count(8, density);
		for (int i = 0; i < wisps; i++) {
			double life = frac(t / 60.0 + rand(i, 4));
			double a = rand(i, 5) * Math.PI * 2;
			s.sprite(Math.cos(a) * 0.4, life * 2.2, Math.sin(a) * 0.4, DOT, 0xFF7FE8FF, 0.05, fade(life, 0.15, 0.4) * 0.8f, 0);
		}
	}

	/** Sakura petals tumbling down around you. */
	static void cherryBlossom(double t, double density, Sink s) {
		int n = count(16, density);
		for (int i = 0; i < n; i++) {
			double life = frac(t / (110 + rand(i, 1) * 40) + rand(i, 2));
			double a = rand(i, 3) * Math.PI * 2 + t * 0.005;
			double r = 0.3 + rand(i, 4) * 0.8;
			double x = Math.cos(a) * r + Math.sin(t * 0.05 + i) * 0.18, z = Math.sin(a) * r + Math.cos(t * 0.04 + i) * 0.1;
			s.sprite(x, 2.65 - life * 2.65, z, i % 2 == 0 ? PETAL : PETAL + 1, 0xFFFFFFFF, 0.14, fade(life, 0.1, 0.18),
				(float) (t * 0.05 * (i % 2 == 0 ? 1 : -1) + i * 1.3));
		}
	}

	/** Two rings of runes turning opposite ways, glowing in turn, with sparkles rising between them. */
	static void enchanted(double t, double density, Sink s) {
		int per = count(8, density);
		for (int k = 0; k < 2; k++) {
			double r = k == 0 ? 0.82 : 0.66, y0 = k == 0 ? 0.55 : 1.5;
			for (int i = 0; i < per; i++) {
				double a = t * 0.03 * (k == 0 ? 1 : -1) + i * Math.PI * 2 / per;
				double glowWave = Math.sin(t * 0.08 - i * 0.8 + k * 2);
				float alpha = (float) (0.75 + 0.25 * Math.max(0, glowWave));
				int c = (i + k) % 2 == 0 ? 0xFFC9A6FF : 0xFF8FE7FF;
				s.sprite(Math.cos(a) * r, y0 + Math.sin(t * 0.06 + i) * 0.05, Math.sin(a) * r, RUNE + (i + k) % 4, c, 0.14, alpha, 0);
			}
		}
		int sparks = count(10, density);
		for (int i = 0; i < sparks; i++) {
			double life = frac(t / 45.0 + rand(i, 6));
			double a = rand(i, 7) * Math.PI * 2 + life * 2;
			double r = 0.3 + rand(i, 8) * 0.35;
			s.sprite(Math.cos(a) * r, 0.2 + life * 1.9, Math.sin(a) * r, i % 2 == 0 ? SPARK : DOT, 0xFFD9C2FF, i % 2 == 0 ? 0.1 : 0.06,
				fade(life, 0.15, 0.35), 0);
		}
	}

	/** Three stars on tilted orbits with comet tails; glittering dust trails behind you while you move. */
	static void stardust(double t, double move, double vx, double vz, double density, Sink s) {
		int tail = count(9, density);
		for (int k = 0; k < 3; k++) {
			double tilt = 0.35 * Math.sin(k * 2.1 + 0.5);
			for (int j = tail; j >= 0; j--) {
				double a = (t - j * 1.1) * 0.09 + k * Math.PI * 2 / 3;
				double y = 1.05 + Math.sin(a + k) * tilt + k * 0.12;
				double x = Math.cos(a) * 0.85, z = Math.sin(a) * 0.85;
				if (j == 0) {
					s.sprite(x, y, z, STAR, 0xFFFFFFFF, 0.17, 1f, (float) (t * 0.05));
					s.sprite(x, y, z, ORB, 0xFFB18CF7, 0.34, 0.35f, 0);
				} else {
					float f = j / (float) (tail + 1);
					int c = mix(0xFFC4A8FF, 0xFF22D3EE, f);
					s.sprite(x, y, z, DOT, c, 0.09 * (1 - f * 0.6), 1 - f, 0);
				}
			}
		}
		// twinkles
		int tw = count(6, density);
		for (int i = 0; i < tw; i++) {
			double life = frac(t / 30.0 + rand(i, 9));
			double a = rand(i + (int) Math.floor(t / 30.0 + rand(i, 9)) * 17, 10) * Math.PI * 2;
			double y = 0.2 + rand(i, 11) * 1.8;
			s.sprite(Math.cos(a) * 0.95, y, Math.sin(a) * 0.95, SPARK, 0xFFE9DDFF, 0.12 * Math.sin(life * Math.PI), (float) Math.sin(life * Math.PI), 0);
		}
		// a trail of dust behind you while you move
		double speed = Math.hypot(vx, vz);
		if (speed > 0.02) {
			double dx = -vx / speed, dz = -vz / speed;
			int dust = count(10, density);
			for (int i = 0; i < dust; i++) {
				double f = (i + frac(t * 0.25)) / dust;
				double side = (rand(i, 12) - 0.5) * 0.5;
				double x = dx * f * 1.6 + dz * side, z = dz * f * 1.6 - dx * side;
				int c = mix(0xFFFFFFFF, 0xFF8B5CF6, (float) f);
				s.sprite(x, 0.15 + rand(i, 13) * 0.5 + f * 0.15, z, i % 3 == 0 ? SPARK : DOT, c, 0.08, (float) ((1 - f) * Math.min(1, move * 1.5)), 0);
			}
		}
	}

	/** Colourful notes bouncing up from above your head. */
	static void melody(double t, double move, double density, Sink s) {
		int[] cols = {0xFF5BE37A, 0xFFFF5A8A, 0xFF4FA8FF, 0xFFFFD45A, 0xFFB18CF7};
		int n = count(6, density);
		for (int i = 0; i < n; i++) {
			double life = frac(t / 55.0 + i / (double) n);
			double a = i * 2.2;
			double hop = Math.abs(Math.sin(life * Math.PI * 3)) * 0.1;
			double x = Math.cos(a) * 0.45 + Math.sin(life * 6 + i) * 0.06, z = Math.sin(a) * 0.45;
			s.sprite(x, 1.9 + life * 0.85 + hop, z, i % 3 == 0 ? NOTES : NOTE, cols[i % cols.length], 0.17, fade(life, 0.08, 0.3),
				(float) (Math.sin(t * 0.1 + i) * 0.2));
		}
	}

	static int mix(int a, int b, float f) {
		f = Math.max(0, Math.min(1, f));
		int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * f);
		int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * f);
		int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * f);
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}
}
