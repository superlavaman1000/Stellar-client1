package com.stellarclient.emotes;

import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.voxel.Mesh;
import com.stellarclient.cosmetics.voxel.Voxels;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * The voxel props of the emotes in {@link ShowProps}: built once on a worker thread the first time one is
 * needed, the same way as the 3D cosmetics. Each is in the author frame (pixels, +x left, +y up, +z forward)
 * around its own origin, given with each piece.
 */
final class ShowModels {
	/** Every prop. */
	enum Piece {
		/** The shadow beast from the waist up, rising from a smoky tail; origin on the ground under it, facing +z. */
		BEAST(ShowModels::beast),
		/** Its right arm, hanging from the shoulder (the origin). */
		BEAST_ARM_R(() -> beastArm(-1)),
		BEAST_ARM_L(() -> beastArm(1)),
		/** The spoked wheel that floats over its head, upright and facing +z, centred on the origin. */
		WHEEL(ShowModels::wheel),
		/** Golden spiky hair, in the head's frame. */
		HAIR_GOLD(ShowModels::goldHair),
		/** Puffy cloud hair, in the head's frame. */
		HAIR_CLOUD(ShowModels::cloudHair),
		/** A ring of cloud round the neck, in the body's frame. */
		CLOUD_SCARF(ShowModels::cloudScarf),
		/** Green flames round a figure (the Jackpot Dance's picture), origin on the ground in the middle. */
		LUCK_AURA(ShowModels::luckAura),
		/** A laughing face (shut eyes, a wide grin), in the head's frame on the front of the face. */
		LAUGH_FACE(ShowModels::laughFace),
		/** The dragon's head, its neck joint at the origin, snout toward +z. */
		DRAGON_HEAD(ShowModels::dragonHead),
		/** Its clawed legs, hip at the origin. */
		DRAGON_LEG_R(() -> dragonLeg(-1)),
		DRAGON_LEG_L(() -> dragonLeg(1)),
		/** The toy spaceship, the seat at the origin, nose toward +z. */
		SPACESHIP(ShowModels::spaceship),
		/** A phone, 3 by 5.5, its screen facing +z at z = 0, centred on the origin. */
		PHONE(ShowModels::phone),
		/** A striped popcorn bucket, origin at the middle of its base. */
		POPCORN_BUCKET(ShowModels::popcornBucket);

		final Supplier<Voxels> build;

		Piece(Supplier<Voxels> build) {
			this.build = build;
		}
	}

	/** The dragon's body, segment by segment from behind the head to the tail tip (each along z, centred). */
	static final int DRAGON_SEGMENTS = 22;

	private static final Map<Piece, Voxels> VOXELS = new EnumMap<>(Piece.class);
	private static final Map<Piece, Mesh> MESHES = new EnumMap<>(Piece.class);
	private static final Mesh[] SEGMENTS = new Mesh[DRAGON_SEGMENTS];
	private static final Voxels[] SEGMENT_VOXELS = new Voxels[DRAGON_SEGMENTS];
	private static CompletableFuture<Void> building;
	private static volatile boolean ready;

	private ShowModels() {
	}

	/** Starts building every prop on a worker thread. */
	static synchronized void prepare() {
		if (building != null) return;
		building = CompletableFuture.runAsync(() -> {
			long start = System.nanoTime();
			try {
				for (Piece p : Piece.values()) {
					Voxels v = p.build.get();
					Mesh m = v.bake();
					synchronized (MESHES) {
						VOXELS.put(p, v);
						MESHES.put(p, m);
					}
				}
				for (int i = 0; i < DRAGON_SEGMENTS; i++) {
					Voxels v = dragonSegment(i);
					Mesh m = v.bake();
					synchronized (MESHES) {
						SEGMENT_VOXELS[i] = v;
						SEGMENTS[i] = m;
					}
				}
				ready = true;
			} catch (Exception e) {
				StellarClient.LOGGER.error("Could not build the emote props", e);
			}
			StellarClient.LOGGER.info("Built the emote props in {} ms", (System.nanoTime() - start) / 1_000_000);
		}, com.stellarclient.cosmetics.CosmeticModels::inBackground);
	}

	/** True once every prop is built. */
	static boolean ready() {
		prepare();
		return ready;
	}

	/** Waits for the props (the emote pictures need them). */
	static void await() {
		prepare();
		building.join();
	}

	static Mesh mesh(Piece p) {
		synchronized (MESHES) {
			return MESHES.get(p);
		}
	}

	static Voxels voxels(Piece p) {
		synchronized (MESHES) {
			return VOXELS.get(p);
		}
	}

	/** The voxels a prop's mesh was built from (emote pictures are drawn from voxels). */
	static Voxels voxelsOf(Mesh m) {
		synchronized (MESHES) {
			for (Map.Entry<Piece, Mesh> e : MESHES.entrySet()) if (e.getValue() == m) return VOXELS.get(e.getKey());
			for (int i = 0; i < DRAGON_SEGMENTS; i++) if (SEGMENTS[i] == m) return SEGMENT_VOXELS[i];
		}
		return null;
	}

	static Mesh segment(int i) {
		synchronized (MESHES) {
			return SEGMENTS[i];
		}
	}

	static Voxels segmentVoxels(int i) {
		synchronized (MESHES) {
			return SEGMENT_VOXELS[i];
		}
	}

	private static float clamp(double v) {
		return (float) Math.max(0, Math.min(1, v));
	}

	private static Voxels.Paint speckled(int c, float amount, int salt) {
		return (x, y, z) -> shade(c, 1 - amount / 2 + hash(x, y, z, salt) * amount);
	}

	// ------------------------------------------------------------------ the shadow beast

	private static final int BEAST_DARK = 0xFF120D1C, BEAST_SKIN = 0xFF241B38, BEAST_RIM = 0xFF3D2E5E, BEAST_BONE = 0xFFB9AED3;
	private static final int BEAST_EYE = 0xFFF0DDFF, BEAST_RUNE = 0xFFA772FF;

	private static Voxels.Paint hide(int salt) {
		return (x, y, z) -> {
			int c = mix(BEAST_DARK, BEAST_SKIN, clamp((y - 4) / 22.0));
			// a faint violet sheen on the upper back and shoulders
			if (y > 30 && z < -3) c = mix(c, BEAST_RIM, 0.35f);
			return shade(c, 0.88f + hash(x, y, z, salt) * 0.22f);
		};
	}

	private static Voxels beast() {
		Voxels v = new Voxels(1f);
		// The smoky tail it rises out of: widening up to the waist, ragged at the edge.
		for (int y = 0; y <= 17; y++) {
			double r = 4.5 + y * 0.32;
			for (int x = -12; x <= 12; x++)
				for (int z = -12; z <= 12; z++) {
					double d = Math.hypot(x, z * 1.15 + 1);
					if (d > r) continue;
					if (d > r - 1.6 && hash(x, y, z, 11) < 0.45f) continue;
					v.set(x, y, z, shade(mix(0xFF07050C, BEAST_DARK, y / 17f), 0.85f + hash(x, y, z, 12) * 0.25f));
				}
		}
		// Torso, chest and a hunched back.
		v.ellipsoid(0, 26, -1, 11.5, 11, 7.5, hide(1));
		v.ellipsoid(0, 32, 1.5, 10.5, 6.5, 6.5, hide(2));
		v.ellipsoid(0, 36, -5, 9, 7, 5.5, hide(3));
		// Shoulders.
		for (int s = -1; s <= 1; s += 2) v.sphere(s * 12, 35, -1, 6, hide(4));
		// Neck and head, thrust forward; a heavy brow and jaw.
		v.ellipsoid(0, 42, 2, 5, 4.5, 4.8, hide(5));
		v.ellipsoid(0, 47, 4, 5.6, 5.4, 5.6, hide(6));
		v.ellipsoid(0, 44.5, 8.5, 4.2, 2.8, 3.2, hide(7));
		v.box(-5, 49, 6, 4, 50, 9, (x, y, z) -> shade(BEAST_DARK, 0.9f + hash(x, y, z, 8) * 0.2f));
		// The eyes: two narrow glowing slits under the brow, and a glowing seam of a mouth.
		for (int s = -1; s <= 1; s += 2) {
			int x0 = s < 0 ? -4 : 1;
			v.box(x0, 47, 9, x0 + 2, 47, 9, glow(BEAST_EYE));
			v.set(s < 0 ? -2 : 1, 48, 9, glow(0xFFC9A6FF));
		}
		v.box(-2, 43, 11, 1, 43, 11, glow(0xFF8A5CFF));
		// Horns sweeping back.
		for (int s = -1; s <= 1; s += 2) {
			int side = s;
			v.sweep(t -> new double[] {side * (3.5 + 5 * t), 51 + 6 * t - 3 * t * t, 3 - 11 * t}, t -> 1.9 - 1.4 * t, 30,
				(t, x, y, z) -> shade(mix(BEAST_BONE, 0xFF5B4C7A, (float) t), 0.92f + hash(x, y, z, 9) * 0.12f));
		}
		// Spines down the back.
		for (int i = 0; i < 6; i++) {
			double y = 42 - i * 4, z = -7 - Math.min(i, 2) * 1.0;
			v.tube(0, y, z, 0, y + 2.5, z - 4.5, 1.4, 0.35, (x, yy, zz) -> shade(0xFF4C3A74, 0.9f + hash(x, yy, zz, 10) * 0.15f));
		}
		// Glowing markings on the chest: a ring with lines out from it.
		for (int i = 0; i < 40; i++) {
			double a = i / 40.0 * Math.PI * 2;
			int x = (int) Math.round(Math.cos(a) * 4.2), y = 30 + (int) Math.round(Math.sin(a) * 4.2);
			mark(v, x, y);
		}
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 4 + i * Math.PI / 2;
			for (int r = 5; r <= 8; r++) mark(v, (int) Math.round(Math.cos(a) * r), 30 + (int) Math.round(Math.sin(a) * r));
		}
		return v.light(3, 1.1f, null);
	}

	/** A glowing rune voxel on the front of the chest at x, y (on whatever voxel is foremost there). */
	private static void mark(Voxels v, int x, int y) {
		for (int z = 14; z >= 0; z--) {
			if (v.has(x, y, z)) {
				v.set(x, y, z, glow(BEAST_RUNE));
				return;
			}
		}
	}

	private static Voxels beastArm(int side) {
		Voxels v = new Voxels(1f);
		double s = side;
		v.tube(0, 0, 0, s * 1.5, -11, 2, 4.2, 3.4, hide(21));
		v.tube(s * 1.5, -11, 2, s * 1, -19, 7, 3.5, 4.0, hide(22));
		v.ellipsoid(s * 1, -21, 8.5, 3.6, 3.2, 3.4, hide(23));
		// claws
		for (int i = -1; i <= 1; i++) {
			double x = s * 1 + i * 1.8;
			v.tube(x, -22.5, 10, x + i * 0.6, -26, 13.5, 0.95, 0.3, (xx, y, z) -> shade(BEAST_BONE, 0.9f + hash(xx, y, z, 24) * 0.12f));
		}
		v.tube(s * -2.4, -21, 9.5, s * -4, -24.5, 11.5, 0.9, 0.3, (xx, y, z) -> shade(BEAST_BONE, 0.9f + hash(xx, y, z, 25) * 0.12f));
		return v.light(3, 1.1f, null);
	}

	private static Voxels wheel() {
		Voxels v = new Voxels(0.5f);
		int gold = 0xFFC9A54E, deep = 0xFF7C5E24, bright = 0xFFF3D98A;
		for (int x = -27; x <= 27; x++)
			for (int y = -27; y <= 27; y++) {
				double d = Math.hypot(x + 0.5, y + 0.5);
				double a = Math.atan2(y + 0.5, x + 0.5);
				// eight spokes, running on past the rim as handles
				double spoke = Math.abs(Math.sin(4 * a)) * d;
				boolean onSpoke = spoke < 1.3 && d < 25;
				boolean rim = d >= 16.5 && d <= 20;
				boolean hub = d <= 5;
				if (!onSpoke && !rim && !hub) continue;
				int depth = hub ? 3 : rim ? 2 : 1;
				for (int z = -depth; z < depth; z++) {
					int c;
					if (hub) c = d <= 2.2 ? glow(0xFFFFE9A6) : shade(gold, 1.05f);
					else if (rim) c = d > 19.3 || d < 17.2 ? deep : gold;
					else c = d > 20 ? bright : gold;
					v.set(x, y, z, shade(c, 0.9f + hash(x, y, z, 31) * 0.16f));
				}
			}
		// knobs on the handle ends
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			v.sphere(Math.cos(a) * 25 - 0.5, Math.sin(a) * 25 - 0.5, -0.5, 2.3, (x, y, z) -> shade(bright, 0.88f + hash(x, y, z, 32) * 0.16f));
		}
		return v.light(2, 0.8f, null);
	}

	// ------------------------------------------------------------------ hair

	/** The head under hair, for lighting (the head fills -8..7 across, 0..15 up, -8..7 deep in half pixels). */
	private static final Voxels.Solid HEAD = (x, y, z) -> x >= -8 && x <= 7 && y >= 0 && y <= 15 && z >= -8 && z <= 7;

	private static Voxels goldHair() {
		Voxels v = new Voxels(0.5f);
		int root = 0xFFE8A41A, mid = 0xFFFFCB2E, tip = 0xFFFFF2A8;
		// A cap over the top and back of the head.
		for (int x = -9; x <= 8; x++)
			for (int y = 5; y <= 17; y++)
				for (int z = -9; z <= 8; z++) {
					if (HEAD.at(x, y, z)) continue;
					// sideburns reach down past the ears, so the gold hides the hair underneath
					boolean top = y >= 16, back = z == -9 && y >= 5, sides = (x == -9 || x == 8) && (y >= 10 && z <= 5 || y >= 5 && z <= 1), fringe = z == 8 && y >= 14;
					if (top || back || sides || fringe) v.set(x, y, z, shade(mid, 0.9f + hash(x, y, z, 41) * 0.15f));
				}
		// Spikes standing up and swept back, each from its root on the cap out to a glowing tip.
		double[][] spikes = {
			{0, 17, 1, 0, 33, -5, 3.2}, {-5, 17, 0, -9, 30, -5, 2.8}, {5, 17, 0, 9, 30, -5, 2.8},
			{-2, 17, 5, -3, 28, 3, 2.4}, {3, 17, 5, 4, 27, 3, 2.3},
			{0, 16, -6, 0, 26, -17, 3.0}, {-6, 15, -5, -13, 23, -13, 2.7}, {6, 15, -5, 13, 23, -13, 2.7},
			{-8, 12, -2, -16, 17, -5, 2.4}, {8, 12, -2, 16, 17, -5, 2.4},
			{-4, 11, -8, -7, 13, -19, 2.4}, {4, 11, -8, 7, 13, -19, 2.4}, {0, 9, -8, 0, 7, -18, 2.4},
		};
		for (double[] s : spikes) {
			v.sweep(t -> new double[] {s[0] + (s[3] - s[0]) * t, s[1] + (s[4] - s[1]) * t + Math.sin(t * Math.PI) * 1.2, s[2] + (s[5] - s[2]) * t},
				t -> s[6] * (1 - t) + 0.4, 30,
				(t, x, y, z) -> t > 0.55 ? glow(mix(mid, tip, (float) ((t - 0.55) / 0.45))) : shade(mix(root, mid, (float) (t / 0.55)), 0.92f + hash(x, y, z, 42) * 0.12f));
		}
		// Bangs falling over the brow.
		double[][] bangs = {{-5, 16, 8, -7, 10, 10, 1.7}, {0, 16, 8, 1, 9, 10.5, 1.9}, {5, 16, 8, 6, 11, 10, 1.6}};
		for (double[] s : bangs) {
			v.sweep(t -> new double[] {s[0] + (s[3] - s[0]) * t, s[1] + (s[4] - s[1]) * t, s[2] + (s[5] - s[2]) * t}, t -> s[6] * (1 - t) + 0.4, 20,
				(t, x, y, z) -> t > 0.6 ? glow(mix(mid, tip, (float) t)) : shade(mid, 0.95f + hash(x, y, z, 43) * 0.1f));
		}
		v.carve((x, y, z, c) -> HEAD.at(x, y, z));
		return v.seal(HEAD).light(3, 0.9f, HEAD);
	}

	private static Voxels cloudHair() {
		Voxels v = new Voxels(0.5f);
		int white = 0xFFFFFFFF, shadow = 0xFFDDE4FF;
		Voxels.Paint puff = (x, y, z) -> glow(mix(white, shadow, clamp((13 - y) / 16.0) * 0.75f + (hash(x, y, z, 51) - 0.5f) * 0.08f));
		// A full crown of cloud over the top, back and sides, then three tongues rising up, a little back like white flame.
		double[][] puffs = {
			{0, 17, 0, 7.5}, {-6, 16, -1, 6}, {6, 16, -1, 6}, {0, 18, -5, 7}, {-9, 13, -1, 4.2}, {9, 13, -1, 4.2},
			{0, 11, -9, 6}, {-6, 8, -8, 4.5}, {6, 8, -8, 4.5}, {-4, 16, 6, 3.6}, {4, 16, 6, 3.6},
			{0, 23, -4, 6}, {0, 28, -5, 5}, {1, 33, -6.5, 4}, {2, 37, -8, 3}, {3, 40, -9, 2},
			{-7, 21, -3, 4.6}, {-9, 25, -4.5, 3.6}, {-10, 29, -5.5, 2.6}, {-10.5, 32, -6, 1.8},
			{7, 21, -3, 4.6}, {9, 25, -4.5, 3.6}, {10, 29, -5.5, 2.6}, {10.5, 32, -6, 1.8},
		};
		for (double[] p : puffs) v.sphere(p[0] - 0.5, p[1], p[2] - 0.5, p[3], puff);
		// clear of the face (the laughing grin is drawn on it)
		v.carve((x, y, z, c) -> HEAD.at(x, y, z) || z >= 8 && y < 14);
		return v.seal(HEAD);
	}

	private static Voxels cloudScarf() {
		Voxels v = new Voxels(0.5f);
		int white = 0xFFF7F8FF, shadow = 0xFFD5D9EE;
		for (int i = 0; i < 14; i++) {
			double a = i / 14.0 * Math.PI * 2;
			double r = 3.6 + (i % 2) * 0.6;
			v.sphere(Math.cos(a) * 9.5 - 0.5, 1 + (i % 3) * 0.7, Math.sin(a) * 5.5 - 0.5, r,
				(x, y, z) -> glow(mix(white, shadow, clamp((2 - y) / 5.0) * 0.8f + (hash(x, y, z, 52) - 0.5f) * 0.1f)));
		}
		// leave room for the neck and the body
		v.carve((x, y, z, c) -> x >= -8 && x <= 7 && z >= -4 && z <= 3 && y <= 1 || x >= -8 && x <= 7 && z >= -8 && z <= 7 && y >= 0 && y <= 3 && Math.abs(x) < 6 && Math.abs(z) < 5);
		return v;
	}

	// ------------------------------------------------------------------ the luck aura and the laughing face

	/**
	 * Tongues of green light round a standing figure, for the Jackpot Dance's picture (the dance itself draws its
	 * aura as moving light). Left open at the front so the figure shows.
	 */
	private static Voxels luckAura() {
		Voxels v = new Voxels(0.5f);
		int core = 0xFFDFFFE8, mid = 0xFF35F072, deep = 0xFF0E9C46;
		for (int i = 0; i < 24; i++) {
			double a = i / 24.0 * Math.PI * 2 + 0.13;
			if (Math.sin(a) > 0.45) continue; // the front
			double r = 17 + hash(i, 0, 0, 71) * 4;
			double x0 = Math.cos(a) * r, z0 = Math.sin(a) * r * 0.85;
			double h = 30 + hash(i, 1, 0, 72) * 34;
			double curl = (hash(i, 2, 0, 73) - 0.5) * 1.2, phase = i;
			v.sweep(t -> new double[] {x0 * (1 - t * 0.35) + Math.sin(t * 3 + phase) * 2, t * h, z0 * (1 - t * 0.35) + curl * t * 6},
				t -> 2.3 * (1 - t) + 0.35, 24,
				(t, x, y, z) -> glow(t < 0.45 ? mix(core, mid, (float) (t / 0.45)) : mix(mid, deep, (float) ((t - 0.45) / 0.55))));
		}
		return v;
	}

	/**
	 * A huge laughing face for the white form, in the head's frame just in front of the face: eyes squeezed shut
	 * in two arches and a wide-open grin full of teeth.
	 */
	private static Voxels laughFace() {
		Voxels v = new Voxels(0.5f);
		int line = 0xFF241015, inside = 0xFF5E1420, tongue = 0xFFE0606E, teeth = glow(0xFFFFFFFF);
		// eyes: arches, the head is -8..7 across (half pixels), so the eyes sit round x = -4 and x = 3
		int[][] arch = {{-2, 0}, {-1, 1}, {0, 2}, {1, 1}, {2, 0}};
		for (int cx : new int[] {-4, 3}) {
			for (int[] p : arch) {
				v.set(cx + p[0], 9 + p[1], 8, line);
				v.set(cx + p[0], 10 + p[1], 8, line);
			}
		}
		// the grin: a wide D, teeth along the top
		String[] grin = {
			"LTTTTTTTTTTL",
			"LIIIIIIIIIIL",
			".LIIITTIIIL.",
			"..LITTTTIL..",
			"...LLLLLL...",
		};
		for (int row = 0; row < grin.length; row++) {
			for (int col = 0; col < 12; col++) {
				int c = switch (grin[row].charAt(col)) {
					case 'L' -> line;
					case 'T' -> row == 0 ? teeth : tongue;
					case 'I' -> inside;
					default -> 0;
				};
				if (c != 0) v.set(col - 6, 6 - row, 8, c);
			}
		}
		return v;
	}

	// ------------------------------------------------------------------ the dragon

	private static final int SCALE = 0xFF2E9E4C, SCALE_DARK = 0xFF1B6E35, BELLY = 0xFFF1DFA0, FIN = 0xFFF2B33D, MANE = 0xFF136047;

	/** The body's radius along it, i from 0 (behind the head) to the tail tip (pixels). */
	static float dragonRadius(int i) {
		float u = i / (float) (DRAGON_SEGMENTS - 1);
		if (u < 0.12f) return 3.2f + u / 0.12f * 1.3f;
		return 4.5f - 3.4f * (float) Math.pow((u - 0.12f) / 0.88f, 1.3);
	}

	private static Voxels dragonSegment(int i) {
		Voxels v = new Voxels(0.5f);
		double r = dragonRadius(i) * 2;
		double half = 3.4 * 2;
		for (int x = (int) -Math.ceil(r) - 1; x <= Math.ceil(r); x++)
			for (int y = (int) -Math.ceil(r) - 1; y <= Math.ceil(r); y++)
				for (int z = (int) -half - 1; z <= half; z++) {
					double cx = x + 0.5, cy = y + 0.5, cz = z + 0.5;
					double rr = r * (1 - 0.18 * Math.pow(cz / half, 2));
					if (cx * cx + cy * cy * 1.1 > rr * rr) continue;
					int c;
					if (cy < -rr * 0.38) {
						// belly plates in bands
						c = ((int) Math.floor((cz + 100) / 2.6)) % 2 == 0 ? BELLY : shade(BELLY, 0.88f);
					} else {
						// scales: a staggered pattern, darker along the back
						boolean edge = ((int) Math.floor(cz / 2 + (Math.floor(Math.atan2(cy, cx) * 3) % 2) * 0.5) & 1) == 0
							&& hash(x, y, z, 70 + i) < 0.5f;
						c = mix(SCALE, SCALE_DARK, clamp((cy / rr - 0.25) * 1.4));
						if (edge) c = shade(c, 0.85f);
					}
					v.set(x, y, z, shade(c, 0.93f + hash(x, y, z, 71) * 0.1f));
				}
		// a fin along the top, taller in the middle of the body
		double fin = Math.max(1.2, r * 0.42);
		for (int z = (int) -half; z <= half - 2; z++) {
			double h = fin * (1 - (z + half) / (2 * half) * 0.65);
			for (int y = (int) Math.ceil(r); y <= r + h; y++) v.set(-1, y, z, shade(FIN, 0.9f + hash(0, y, z, 72) * 0.15f));
			for (int y = (int) Math.ceil(r); y <= r + h; y++) v.set(0, y, z, shade(FIN, 0.9f + hash(1, y, z, 72) * 0.15f));
		}
		// the tail ends in a tuft of golden fur
		if (i == DRAGON_SEGMENTS - 1) {
			for (int k = 0; k < 5; k++) {
				double a = k * Math.PI * 2 / 5;
				v.tube(0, 0, -4, Math.cos(a) * 3.5, Math.sin(a) * 3.5, -15, 1.5, 0.4, (x, y, z) -> shade(FIN, 0.88f + hash(x, y, z, 73) * 0.18f));
			}
		}
		// a mane down the neck
		if (i < 6) {
			for (int k = 0; k < 3; k++) {
				double z0 = -half + k * half * 0.7;
				v.tube(0, r - 1, z0, 0, r + 4 - i * 0.4, z0 - 5, 1.6, 0.4, (x, y, z) -> shade(MANE, 0.85f + hash(x, y, z, 74) * 0.2f));
				for (int s = -1; s <= 1; s += 2) v.tube(s * (r - 2), r * 0.4, z0, s * (r + 2), r * 0.6 + 1, z0 - 4, 1.2, 0.35, (x, y, z) -> shade(MANE, 0.85f + hash(x, y, z, 75) * 0.2f));
			}
		}
		return v.light(3, 1.0f, null);
	}

	private static Voxels dragonHead() {
		Voxels v = new Voxels(0.5f);
		Voxels.Paint skin = (x, y, z) -> shade(mix(SCALE, SCALE_DARK, clamp((y - 2) / 10.0)), 0.92f + hash(x, y, z, 81) * 0.12f);
		// skull, brow and a long snout
		v.ellipsoid(0, 1, 2, 8, 7.5, 9, skin);
		v.ellipsoid(0, 0, 14, 5.6, 4.4, 9, skin);
		v.ellipsoid(0, 5, 6, 7.5, 3, 4, (x, y, z) -> shade(SCALE_DARK, 0.92f + hash(x, y, z, 82) * 0.12f));
		// a lower jaw, a little open, with a red mouth and white teeth
		v.ellipsoid(0, -5, 11, 4.6, 2.2, 8, (x, y, z) -> shade(BELLY, 0.9f + hash(x, y, z, 83) * 0.1f));
		v.box(-4, -3, 7, 3, -3, 20, (x, y, z) -> v.has(x, y, z) ? 0xFFB0303A : 0);
		for (int z = 10; z <= 20; z += 3) for (int s = -1; s <= 1; s += 2) v.set(s < 0 ? -4 : 3, -3, z, 0xFFFFF7E6);
		// nostrils and glowing eyes
		v.set(-3, 2, 22, 0xFF0D2A16);
		v.set(2, 2, 22, 0xFF0D2A16);
		for (int s = -1; s <= 1; s += 2) {
			int x = s < 0 ? -8 : 7;
			v.box(x, 3, 7, x, 4, 9, glow(0xFFFFB02E));
			v.set(x, 4, 8, glow(0xFFFFF2B0));
		}
		// antler horns sweeping back, with a branch
		for (int s = -1; s <= 1; s += 2) {
			int side = s;
			Voxels.Paint horn = (x, y, z) -> shade(0xFFF4E2B0, 0.88f + hash(x, y, z, 84) * 0.14f);
			v.sweep(t -> new double[] {side * (4 + 3 * t), 7 + 7 * t, 1 - 14 * t}, t -> 1.6 - 1.0 * t, 30, (t, x, y, z) -> horn.at(x, y, z));
			v.tube(side * 5.5, 10.5, -5, side * 9, 14, -3, 1.0, 0.4, horn);
		}
		// whiskers: long and thin, drooping back from the snout
		for (int s = -1; s <= 1; s += 2) {
			int side = s;
			v.sweep(t -> new double[] {side * (4.5 + 14 * t), -1 - 6 * t * t, 18 - 24 * t}, t -> 0.75 - 0.35 * t, 50, (t, x, y, z) -> shade(FIN, 0.9f + hash(x, y, z, 85) * 0.15f));
		}
		// a mane behind the head
		for (int k = 0; k < 7; k++) {
			double a = Math.PI * (0.15 + 0.7 * k / 6.0);
			v.tube(Math.cos(a) * 6, Math.sin(a) * 6 + 1, -4, Math.cos(a) * 11, Math.sin(a) * 9 + 2, -13, 2.0, 0.5, (x, y, z) -> shade(MANE, 0.85f + hash(x, y, z, 86) * 0.2f));
		}
		return v.light(3, 1.0f, null);
	}

	private static Voxels dragonLeg(int side) {
		Voxels v = new Voxels(0.5f);
		Voxels.Paint skin = (x, y, z) -> shade(SCALE, 0.9f + hash(x, y, z, 91) * 0.12f);
		v.tube(0, 0, 0, side * 12, -8, 3, 4.2, 3.4, skin);
		v.tube(side * 12, -8, 3, side * 14, -18, 9, 3.4, 2.8, skin);
		for (int i = -1; i <= 1; i++) {
			double x = side * 14 + i * 2.4;
			v.tube(x, -19, 10, x + i * 1.0, -21, 17, 1.4, 0.4, (xx, y, z) -> shade(0xFFF4E2B0, 0.9f + hash(xx, y, z, 92) * 0.1f));
		}
		return v.light(2, 0.9f, null);
	}

	// ------------------------------------------------------------------ the spaceship

	private static Voxels spaceship() {
		// In half pixels: about 12 wide (28 with the wings), 22 long, the seat at the origin.
		Voxels v = new Voxels(0.5f);
		int white = 0xFFF2F4F8, stripe = 0xFFFF7A2E, teal = 0xFF2EBFC9, dark = 0xFF2A3140, red = 0xFFE5394A;
		// The hull: a rounded pod with an orange stripe round it and a red nose.
		v.ellipsoid(-0.5, -6, 6, 12, 8, 22, (x, y, z) -> {
			int c = z > 21 ? red : Math.abs(y + 5) < 1.6 ? stripe : white;
			return shade(c, 0.93f + hash(x, y, z, 101) * 0.08f);
		});
		// The cockpit, open on top, long enough for outstretched legs, with a padded seat and back.
		v.carve((x, y, z, c) -> y >= -3 && Math.abs(x + 0.5) < 7.5 && z >= -12 && z <= 24);
		v.box(-7, -4, -12, 6, -4, 24, (x, y, z) -> v.has(x, y, z) ? shade(dark, 1.25f) : 0);
		v.box(-7, -4, -13, 6, 7, -12, (x, y, z) -> shade(0xFF3A4458, 0.95f + hash(x, y, z, 103) * 0.08f));
		// The windscreen, curved round the front of the cockpit.
		for (int x = -9; x <= 8; x++)
			for (int y = -2; y <= 9; y++) {
				double bend = Math.pow((x + 0.5) / 9.0, 2) * 4;
				int z = (int) Math.round(26 - bend - y * 0.45);
				if (y > 9 - Math.pow(Math.abs(x + 0.5) / 9.0, 2) * 6) continue;
				boolean shine = y >= 5 && x >= -6 && x <= -3;
				v.set(x, y, z, glass(shine ? 0xFFFFFFFF : 0xFF8FE6FF, shine ? 0xB0 : 0x58));
			}
		// A dashboard with three lights.
		v.box(-6, -3, 22, 5, -1, 23, (x, y, z) -> shade(dark, 1.1f));
		v.set(-3, -1, 23, glow(0xFF6BFF8E));
		v.set(-1, -1, 23, glow(0xFFFFD84A));
		v.set(2, -1, 23, glow(0xFFFF5A6E));
		// Swept wings with teal tips.
		for (int s = -1; s <= 1; s += 2) {
			int side = s;
			for (int x = 0; x <= 16; x++)
				for (int z = -12; z <= 8; z++) {
					if (z > 8 - x * 0.9 || z < -12 + x * 0.35) continue;
					int xx = side < 0 ? -11 - x : 10 + x;
					int c = x > 11 ? teal : white;
					v.set(xx, -8, z, shade(c, 0.95f + hash(xx, -8, z, 102) * 0.06f));
					v.set(xx, -9, z, shade(c, 0.82f));
				}
		}
		// A tail fin.
		for (int y = -2; y <= 12; y++)
			for (int z = -18; z <= -6; z++) {
				if (z > -6 - (y + 2) * 0.55 || z < -18 + (12 - y) * 0.15) continue;
				v.set(-1, y, z, shade(teal, 0.95f + hash(0, y, z, 104) * 0.06f));
				v.set(0, y, z, shade(teal, 0.95f + hash(1, y, z, 104) * 0.06f));
			}
		// The thruster at the back and the hover pad underneath, glowing.
		for (int x = -6; x <= 5; x++)
			for (int y = -12; y <= 0; y++) {
				double d = Math.hypot(x + 0.5, y + 6);
				if (d > 5.6) continue;
				v.set(x, y, -16, d < 3.6 ? glow(0xFFB8FBFF) : shade(dark, 1.1f));
				v.set(x, y, -15, d < 3.6 ? glow(0xFF7FF6FF) : shade(dark, 1.1f));
			}
		for (int x = -8; x <= 7; x++)
			for (int z = -8; z <= 18; z++) {
				double d = Math.hypot((x + 0.5) / 8.0, (z - 5) / 13.0);
				if (d > 1) continue;
				v.set(x, -14, z, d < 0.62 ? glow(0xFF7FF6FF) : shade(dark, 1.2f));
			}
		// An antenna with a light on top.
		v.column(-9.5, -11.5, -2, 15, 0.6, 0.6, (x, y, z) -> 0xFF9AA3B5);
		v.sphere(-9.5, 17, -11.5, 1.2, (x, y, z) -> 0xFF5A6272);
		return v.light(3, 0.9f, null);
	}

	// ------------------------------------------------------------------ the phone and the popcorn

	private static Voxels phone() {
		Voxels v = new Voxels(0.25f);
		int body = 0xFF1C1F26, rim = 0xFF4A505E;
		// 3 x 5.5 pixels, the screen facing +z: a thin slab with a lighter rim.
		v.box(-6, -11, -2, 5, 10, -1, (x, y, z) -> x == -6 || x == 5 || y == -11 || y == 10 ? rim : body);
		v.box(-5, -10, 0, 4, 9, 0, body);
		// the camera on the back
		v.set(-4, 8, -3, 0xFF0B0C10);
		v.set(-3, 8, -3, 0xFF0B0C10);
		return v;
	}

	private static Voxels popcornBucket() {
		Voxels v = new Voxels(0.5f);
		int red = 0xFFE0303E, white = 0xFFF6F2EA;
		// A tapered bucket in red and white stripes, with a white band at the rim.
		for (int y = 0; y <= 17; y++) {
			double r = 6.4 + y * 0.16;
			for (int x = -9; x <= 9; x++)
				for (int z = -9; z <= 9; z++) {
					double d = Math.hypot(x + 0.5, z + 0.5);
					if (d > r) continue;
					double a = Math.atan2(z + 0.5, x + 0.5);
					boolean stripe = ((int) Math.floor((a + Math.PI) / (Math.PI / 5))) % 2 == 0;
					int c = y >= 16 ? white : stripe ? red : white;
					v.set(x, y, z, shade(c, 0.93f + hash(x, y, z, 111) * 0.07f));
				}
		}
		// Popcorn piled up over the rim, with a few buttery pieces.
		for (int i = 0; i < 38; i++) {
			double a = hash(i, 0, 0, 112) * Math.PI * 2, d = Math.sqrt(hash(i, 1, 0, 113)) * 7;
			double y = 18 + (1 - d / 7.5) * 4 + hash(i, 2, 0, 114) * 2;
			int c = hash(i, 3, 0, 115) < 0.25f ? 0xFFFFE08A : 0xFFFFF8E6;
			v.sphere(Math.cos(a) * d - 0.5, y, Math.sin(a) * d - 0.5, 1.5 + hash(i, 4, 0, 116) * 0.9, (x, yy, z) -> shade(c, 0.9f + hash(x, yy, z, 117) * 0.14f));
		}
		return v.light(2, 0.9f, null);
	}
}
