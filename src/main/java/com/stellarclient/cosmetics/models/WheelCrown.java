package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;
import java.util.HashMap;
import java.util.Map;

/**
 * The Dharma Wheel Crown: the shield's ornate eight-spoked golden wheel (shield/EmblemFaces.DharmaWheel), built
 * in quarter-pixel voxels and floating flat over the head, tipped back a little so it reads from the front.
 * Every time the wearer takes damage it snaps round one spoke (45 degrees) with an overshoot, and a ring of light
 * flashes off its rim. The turn follows the wearer's hurt animation, which every client sees, so other players
 * see it turn too. The model only reads the turn from {@link Model.Pose#wheel}; {@link Hits} works it out.
 */
public final class WheelCrown {
	/** One wheel unit (the shield's units) in voxels: the knobs end about 9 pixels from the middle. */
	private static final double S = 7.8;
	private static final double RIM = 3.2 * S, RIM_W = 0.36 * S, HUB = 1.05 * S;
	/** How long the snap takes, in ticks. */
	public static final float SNAP = 5.5f;
	/** How long the flash of light lasts, in ticks. */
	public static final float FLASH = 7f;
	/** In menus nobody is hit, so the wheel turns on its own this often (ticks). */
	public static final float PREVIEW_EVERY = 45f;

	private WheelCrown() {
	}

	/** Distance (voxels) to the gold of the wheel in its own plane, negative inside; x, z from the centre. */
	static double wheel(double x, double z) {
		double r = Math.hypot(x, z);
		double ang = Math.atan2(z, x);
		double seg = Math.PI / 4;
		double k = ang / seg - Math.floor(ang / seg) - 0.5;
		double local = k * seg;
		double sx = r * Math.cos(local), sy = r * Math.sin(local);
		double d = Math.abs(r - RIM) - RIM_W;
		d = Math.min(d, Math.abs(r - (HUB - 0.12 * S)) - 0.17 * S);
		d = Math.min(d, r - 0.42 * S);
		// spokes with a diamond bulge halfway
		if (sx > HUB - 0.2 * S && sx < RIM) {
			double bulge = Math.max(0, 1 - Math.abs(sx - 2.05 * S) / (0.55 * S));
			d = Math.min(d, Math.abs(sy) - (0.16 * S + 0.26 * S * bulge));
		}
		// handles beyond the rim
		d = Math.min(d, Math.max(Math.abs(sy) - 0.13 * S, Math.max(RIM - sx, sx - 4.2 * S)));
		return d;
	}

	/** The gold ramp of the shield, darkest to brightest. */
	static int gold(float l) {
		int[] stops = {0xFF4A2A06, 0xFF8A5A10, 0xFFC8901E, 0xFFF0C24A, 0xFFFFF0B0};
		l = Math.max(0, Math.min(1, l)) * (stops.length - 1);
		int i = Math.min(stops.length - 2, (int) l);
		return mix(stops[i], stops[i + 1], l - i);
	}

	public static Model model() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int reach = (int) Math.ceil(4.6 * S) + 2;
		for (int x = -reach; x <= reach; x++)
			for (int z = -reach; z <= reach; z++) {
				double px = x + 0.5, pz = z + 0.5;
				double d = wheel(px, pz);
				if (d > 0) continue;
				double r = Math.hypot(px, pz);
				boolean rim = Math.abs(r - RIM) <= RIM_W + 0.01;
				boolean hub = r < HUB + 0.1 * S;
				boolean handle = r > RIM + RIM_W;
				// thickness: the hub stands proud, the rim is a solid band, the spokes and handles are thinner bars
				int top = hub ? 3 : rim ? 2 : 1;
				int bottom = hub ? -3 : rim ? -2 : -1;
				double ang = Math.atan2(pz, px);
				for (int y = bottom; y <= top; y++) {
					boolean face = y == top || y == bottom;
					// bevel: bright along the middle of each bar, darker towards its edges
					float bevel = (float) Math.min(1, -d / 2.2);
					float lit = 0.34f + 0.42f * bevel + (face ? 0.1f : -0.06f);
					// a sheen sweeping round, like light catching polished metal
					lit += 0.1f * (float) Math.cos(ang * 2 + 0.8);
					int c = gold(lit + (hash(x, y, z, 71) - 0.5f) * 0.05f);
					if (d > -0.7) c = mix(c, 0xFF3A2006, 0.55f); // a dark line round every edge
					if (rim && face && Math.abs(r - RIM) < 0.55) c = shade(c, 0.66f); // the groove round the rim
					if (rim && face && Math.abs(r - RIM) > RIM_W - 0.9) c = shade(c, 1.12f); // its raised lips
					if (handle && face) c = shade(c, 0.94f);
					v.set(x, y, z, c);
				}
			}
		// round knobs on the handle ends
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			double kx = Math.cos(a) * 4.32 * S - 0.5, kz = Math.sin(a) * 4.32 * S - 0.5;
			v.sphere(kx, -0.5, kz, 0.33 * S, (x, y, z) -> {
				double up = (y + 0.5) / (0.33 * S);
				return gold(0.55f + 0.32f * (float) up + (hash(x, y, z, 72) - 0.5f) * 0.06f);
			});
		}
		// eight small beads round the hub ring
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4 + Math.PI / 8;
			double bx = Math.cos(a) * 0.93 * S - 0.5, bz = Math.sin(a) * 0.93 * S - 0.5;
			v.sphere(bx, 2.5, bz, 1.4, (x, y, z) -> gold(0.9f));
		}
		v.light(3, 0.9f, null);
		// a ruby at the hub, faceted, its table facing up
		Voxels gem = HatKit.q();
		HatKit.gem(gem, -0.5, 3.5, -0.5, 2.6, 2.2, 2.6, 0xFFC0182C, 0, 1, 0);
		Voxels core = HatKit.q();
		// a warm glowing ring round the ruby, under the hub cap's edge
		core.torus(-0.5, 3.6, -0.5, 3.6, 0.7, (x, y, z) -> glow(mix(0xFFFFF4C0, 0xFFFFC23A, hash(x, y, z, 73) * 0.5f)));

		// The wheel floats flat over the head, tipped back so its face shows from the front. The turn (pose.wheel)
		// is about its own axle, after the gentle bob.
		Model.Motion bob = Model.bob(0.45f, 0.07f, 0);
		Model.Sway turn = (mm, pose) -> mm.rotateY((float) Math.toRadians(pose.wheel));
		float lift = 13.2f, tilt = -16;
		m.part(v, Anchor.HEAD).at(0, lift, 0).rotate(tilt, 0, 0).motion(bob).sway(turn);
		m.part(gem, Anchor.HEAD).at(0, lift, 0).rotate(tilt, 0, 0).motion(bob).sway(turn);
		m.part(core, Anchor.HEAD).at(0, lift, 0).rotate(tilt, 0, 0).motion(bob).sway(turn);

		// The flash of a turn: a thin ring of light that leaves the rim and grows as it fades out, plus a brighter
		// ring along the rim itself. Hidden (scaled to nothing) between turns.
		Voxels ring = HatKit.q();
		ring.torus(-0.5, 0, -0.5, RIM + 1.5, 0.9, (x, y, z) -> glow(mix(0xFFFFFFFF, 0xFFFFD36A, hash(x, y, z, 74) * 0.6f)));
		m.part(ring, Anchor.HEAD).at(0, lift, 0).rotate(tilt, 0, 0).motion(bob).sway((mm, pose) -> {
			float f = pose.wheelFlash;
			if (f <= 0 || f >= 1) {
				mm.scale(0.0001f);
				return;
			}
			mm.scale(1 + 0.38f * f, 1, 1 + 0.38f * f);
			// thinner as it spreads
			mm.scale(1, Math.max(0.05f, 1 - f), 1);
		});
		Voxels rimGlow = HatKit.q();
		rimGlow.torus(-0.5, 2.6, -0.5, RIM, 1.0, (x, y, z) -> glow(mix(0xFFFFF6D8, 0xFFFFC84A, hash(x, y, z, 75) * 0.5f)));
		m.part(rimGlow, Anchor.HEAD).at(0, lift, 0).rotate(tilt, 0, 0).motion(bob).sway((mm, pose) -> {
			float f = pose.wheelFlash;
			if (f <= 0 || f >= 0.55f) {
				mm.scale(0.0001f);
				return;
			}
			float k = 1.0f + 0.03f * (float) Math.sin(f / 0.55f * Math.PI);
			mm.scale(k, 1, k);
		});
		return m.icon(-22, 38);
	}

	/** How far the wheel has turned (degrees) and how far into its flash it is (0 to 1, 0 = none), at age t (ticks) since n hits, the last at hitAge. */
	static float turned(int hits, float hitAge, float t) {
		if (hits <= 0) return 0;
		float f = (t - hitAge) / SNAP;
		if (f >= 1 || f < 0) return hits * 45f;
		// ease in, overshoot a touch and settle: the shield's turn
		float e = 1 - (float) Math.pow(1 - f, 3) * (float) Math.cos(f * 4.2f);
		return (hits - 1 + e) * 45f;
	}

	static float flash(int hits, float hitAge, float t) {
		if (hits <= 0) return 0;
		float f = (t - hitAge) / FLASH;
		return f < 0 || f >= 1 ? 0 : Math.max(0.001f, f);
	}

	/**
	 * Counts the hits each player takes, from their hurt animation (hurtTime jumps back up to its full length each
	 * time a hit lands), so the wheel knows how far round to be. Players are known by entity id; a player out of sight
	 * keeps their count.
	 */
	public static final class Hits {
		private static final Map<Integer, int[]> HURT = new HashMap<>();
		private static final Map<Integer, Float> AGE = new HashMap<>();

		private Hits() {
		}

		/**
		 * Fills in pose.wheel and pose.wheelFlash for the player with the given id: hurtTime is their hurt animation's
		 * ticks left now, age their age in ticks (with the partial tick).
		 */
		public static void apply(int id, int hurtTime, float age, Model.Pose pose) {
			if (HURT.size() > 512) {
				HURT.clear();
				AGE.clear();
			}
			int[] s = HURT.computeIfAbsent(id, k -> new int[] {0, hurtTime});
			if (hurtTime > s[1]) {
				s[0]++;
				AGE.put(id, age);
			}
			s[1] = hurtTime;
			float at = AGE.getOrDefault(id, -1000f);
			// keep the count small: eight spokes make a full turn
			if (s[0] > 64 && age - at > SNAP) s[0] %= 8;
			pose.wheel = turned(s[0], at, age);
			pose.wheelFlash = flash(s[0], at, age);
		}

		/** For menus, where nobody gets hit: a turn every {@link #PREVIEW_EVERY} ticks. */
		public static void preview(float age, Model.Pose pose) {
			int n = (int) Math.floor(age / PREVIEW_EVERY);
			float at = n * PREVIEW_EVERY;
			pose.wheel = turned(n, at, age);
			pose.wheelFlash = flash(n, at, age);
		}
	}
}
