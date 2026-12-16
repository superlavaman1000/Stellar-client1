package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Little companions that float beside your shoulder and bob gently. Each faces forward (+z) like you.
 * Built around their own origin (feet at y = 0) and placed at the shoulder by {@link #companion}.
 */
public final class Pets {
	static final float PET_SCALE = 1.2f;

	private Pets() {
	}

	static Voxels.Paint fur(int c, float amount, int salt) {
		return (x, y, z) -> shade(c, 1 - amount / 2 + hash(x, y, z, salt) * amount);
	}

	/** Places a pet's body beside the left shoulder, floating up and down. */
	static Model.Part companion(Model m, Voxels v, float phase) {
		return m.part(v, Anchor.ROOT).at(13, 3.5f, -3).scale(PET_SCALE).motion(companionMotion(phase));
	}

	/** The companion float: a gentle bob and a slow look around. */
	static Model.Motion companionMotion(float phase) {
		return Model.both(Model.bob(0.9f, 0.09f, phase), (mm, t, move) -> mm.rotateY((float) Math.toRadians(Math.sin(t * 0.03 + phase) * 12)));
	}

	/** Two small black eyes with a white glint on the front face at height y, spaced dx from x = -0.5. */
	static void eyes(Voxels v, int y, int dx, int z) {
		for (int s = -1; s <= 1; s += 2) {
			int x = s < 0 ? -dx - 1 : dx;
			v.set(x, y, z, 0xFF101014);
			v.set(x, y + 1, z, 0xFF101014);
			v.set(x + (s < 0 ? 0 : 0), y + 1, z + 1, 0);
		}
	}

	public static Model snowman() {
		Voxels v = new Voxels();
		Voxels.Paint snow = (x, y, z) -> shade(0xFFF6F8FC, 0.9f + hash(x, y, z, 1) * 0.1f);
		v.sphere(-0.5, 5, -0.5, 5.2, snow);
		v.sphere(-0.5, 12.5, -0.5, 3.8, snow);
		// Coal eyes, buttons and smile.
		v.set(-2, 14, 3, 0xFF15151A);
		v.set(1, 14, 3, 0xFF15151A);
		for (int x = -2; x <= 1; x++) v.set(x, 11, 3 - (x == -2 || x == 1 ? 0 : 0), 0xFF2A2A30);
		v.clear(-2, 11, 3);
		v.clear(1, 11, 3);
		v.set(-3, 12, 3, 0xFF2A2A30);
		v.set(2, 12, 3, 0xFF2A2A30);
		for (int y : new int[] {3, 6}) v.set(-1, y, 4, 0xFF15151A);
		v.set(0, 3, 4, 0xFF15151A);
		v.set(0, 6, 4, 0xFF15151A);
		// Carrot nose.
		v.tube(-0.5, 12.6, 3, -0.5, 12.6, 7.5, 1.0, 0.3, (x, y, z) -> shade(0xFFF07C1E, 0.9f + hash(x, y, z, 2) * 0.15f));
		// Scarf: red and green stripes, with a tail.
		v.torus(-0.5, 9.2, -0.5, 3.4, 1.1, (x, y, z) -> (Math.floorMod(x + z, 4) < 2) ? 0xFFD42A2A : 0xFF1F8A3E);
		v.box(1, 4, 2, 2, 8, 3, (x, y, z) -> (y % 2 == 0) ? 0xFFD42A2A : 0xFF1F8A3E);
		// Top hat.
		v.column(-0.5, -0.5, 16, 16, 4.0, 4.0, (x, y, z) -> 0xFF1C1B22);
		v.column(-0.5, -0.5, 17, 21, 2.6, 2.6, (x, y, z) -> y == 17 ? 0xFFB3122E : shade(0xFF1C1B22, 0.9f + hash(x, y, z, 3) * 0.2f));
		v.set(1, 18, 1, 0xFF2A9444);
		v.set(1, 18, 2, 0xFFE0283A);
		// Stick arms.
		Voxels.Paint wood = (x, y, z) -> shade(0xFF6B4423, 0.9f + hash(x, y, z, 4) * 0.15f);
		v.tube(4, 8, -0.5, 9, 11, -0.5, 0.6, 0.5, wood);
		v.tube(7.5, 10, -0.5, 8.5, 12.5, -0.5, 0.5, 0.4, wood);
		v.tube(-5, 8, -0.5, -10, 10, -0.5, 0.6, 0.5, wood);
		Model m = new Model();
		companion(m, v, 0);
		return m.icon(-24, 10);
	}

	public static Model gingerbread() {
		Voxels v = new Voxels();
		int dough = 0xFFB86A2E;
		Voxels.Mask shape = (x, y) -> {
			double hx = x + 0.5, hy = y;
			boolean head = Math.hypot(hx, hy - 15) <= 4.2;
			boolean body = Math.abs(hx) <= 4 && hy >= 4 && hy <= 12;
			boolean arms = hy >= 8.5 && hy <= 11.5 && Math.abs(hx) <= 9 - (hy - 8.5) * 0.4;
			boolean legs = hy >= -1 && hy <= 5 && Math.abs(hx) >= 0.8 && Math.abs(hx) <= 4.4 - (5 - hy) * 0.15;
			return head || body || arms || legs;
		};
		v.slab(-11, -2, 10, 20, -1, 1, shape, (x, y, z) -> shade(dough, 0.9f + hash(x, y, z, 1) * 0.12f));
		// Rounded edges: darker baked rim.
		v.recolor((x, y, z, c) -> !shape.test(x - 1, y) || !shape.test(x + 1, y) || !shape.test(x, y - 1) || !shape.test(x, y + 1),
			(x, y, z) -> shade(0xFF8E4D1E, 0.95f + hash(x, y, z, 2) * 0.08f));
		// White icing zigzags on arms and legs, face and gumdrop buttons.
		for (int x = -9; x <= 8; x++) {
			if (Math.abs(x + 0.5) < 5) continue;
			int y = 10 + (Math.floorMod(x, 2) == 0 ? 0 : 1);
			if (shape.test(x, y)) v.set(x, y, 2, 0xFFFFFFFF);
		}
		for (int x = -4; x <= 3; x++) {
			if (Math.abs(x + 0.5) < 1) continue;
			v.set(x, 1 + Math.floorMod(x, 2), 2, 0xFFFFFFFF);
		}
		v.set(-2, 16, 2, 0xFF1A0E08);
		v.set(1, 16, 2, 0xFF1A0E08);
		for (int x = -2; x <= 1; x++) v.set(x, 13, 2, 0xFFFFFFFF);
		v.set(-3, 14, 2, 0xFFFFFFFF);
		v.set(2, 14, 2, 0xFFFFFFFF);
		v.box(-1, 10, 2, 0, 10, 2, 0xFFE0283A);
		v.box(-1, 7, 2, 0, 7, 2, 0xFF2A9444);
		v.box(-1, 4, 2, 0, 4, 2, 0xFFE0283A);
		Model m = new Model();
		companion(m, v, 1.1f);
		return m.icon(-18, 6);
	}

	public static Model penguin() {
		final float phase = 2.2f;
		int black = 0xFF1C2230, white = 0xFFF7F8FB, orange = 0xFFF7A72B;
		Voxels v = new Voxels();
		// A round body and a big chibi head, slightly forward.
		v.ellipsoid(-0.5, 5.6, -0.5, 4.4, 5.4, 4.1, fur(black, 0.1f, 1));
		v.ellipsoid(-0.5, 13.4, 0, 4.7, 4.4, 4.4, fur(black, 0.1f, 2));
		// A soft blue sheen on the crown and back.
		v.recolor((x, y, z, c) -> y >= 16 && z <= 1, (x, y, z) -> shade(mix(black, 0xFF34405E, 0.45f), 0.95f + hash(x, y, z, 9) * 0.08f));
		// Oval white belly.
		v.recolor((x, y, z, c) -> z >= 1 && sq((x + 0.5) / 3.3) + sq((y - 4.8) / 4.4) <= 1, fur(white, 0.05f, 3));
		// White face mask around the eyes, a black cap with a little widow's peak above.
		// (a heart shape: two lobes around the eyes meeting in a point at the chin, under a black cap)
		v.recolor((x, y, z, c) -> z >= 2 && sq((x + 0.5) / 3.7) + sq((y - 12.3) / 2.5) <= 1
			&& !(Math.abs(x + 0.5) < 1 && y >= 14), fur(white, 0.04f, 4));
		// Eyes with a glint, rosy cheeks.
		for (int s = -1; s <= 1; s += 2) {
			int ex = s < 0 ? -3 : 1;
			for (int dx = 0; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) front(v, ex + dx, 12 + dy, 0xFF0C0C12);
			front(v, s < 0 ? -2 : 1, 13, 0xFFFFFFFF);
			front(v, s < 0 ? -4 : 3, 11, 0xFFF6A0B6);
		}
		// Beak: short, orange, darker underneath.
		v.tube(-0.5, 11.2, 3.4, -0.5, 10.9, 6.4, 1.1, 0.35, (x, y, z) -> y <= 10 ? shade(orange, 0.82f) : orange);
		// Feet.
		v.ellipsoid(-2.6, 0.4, 1.6, 1.7, 0.7, 2.3, (x, y, z) -> shade(orange, 0.95f + hash(x, y, z, 6) * 0.08f));
		v.ellipsoid(1.6, 0.4, 1.6, 1.7, 0.7, 2.3, (x, y, z) -> shade(orange, 0.95f + hash(x, y, z, 6) * 0.08f));
		// Santa hat: a fur band on the crown, a red cone flopping back and to one side, a pompom.
		v.ring(-0.5, 0, 16, 17, 0, 3.3, fur(0xFFF4F4F6, 0.1f, 7));
		v.sweep(t -> new double[] {-0.5 + 3.6 * t * t, 17.5 + 6.2 * t - 5.5 * Math.max(0, t - 0.55) * Math.max(0, t - 0.55) * 4, -0.2 - 2.8 * t * t},
			t -> 2.7 * Math.pow(1 - t, 1.2) + 0.45, 50,
			(t, x, y, z) -> y < 18 && t < 0.3 ? 0 : shade(mix(0xFFD8262E, 0xFFA3151B, (float) t), 0.92f + hash(x, y, z, 5) * 0.12f));
		double tipY = 17.5 + 6.2 - 5.5 * 0.45 * 0.45 * 4;
		v.sphere(3.4, tipY - 1.2, -3.0, 1.5, (x, y, z) -> shade(0xFFFFFFFF, 0.9f + hash(x, y, z, 8) * 0.1f));

		Model m = new Model();
		Model.Motion waddle = (mm, t, move) -> mm.rotateZ((float) Math.toRadians(Math.sin(t * 0.14 + phase) * (5 + 6 * move)));
		m.part(v, Anchor.ROOT).at(13, 3.5f, -3).scale(PET_SCALE).motion(Model.both(companionMotion(phase), waddle));
		// Flippers: their own parts so they can flap, pivoting at the shoulder.
		for (int s = -1; s <= 1; s += 2) {
			Voxels f = new Voxels();
			double sx = s < 0 ? -4.6 : 3.6;
			f.tube(sx, 8.6, -0.5, sx + s * 1.8, 3.0, -0.3, 1.4, 0.75, fur(black, 0.1f, 10));
			f.recolor((x, y, z, c) -> y <= 5, (x, y, z) -> shade(black, 1.25f));
			final int side = s;
			final float px = (float) (sx * 0.5), py = 4.3f;
			Model.Motion flap = (mm, t, move) -> {
				float a = (float) (Math.sin(t * 0.28 + phase + side) * (10 + 14 * move) + 8);
				mm.translate(px, py, 0).rotateZ((float) Math.toRadians(-side * a)).translate(-px, -py, 0);
			};
			m.part(f, Anchor.ROOT).at(13, 3.5f, -3).scale(PET_SCALE).motion(Model.both(Model.both(companionMotion(phase), waddle), flap));
		}
		return m.icon(-26, 8);
	}

	static double sq(double d) {
		return d * d;
	}

	/** Repaints the front-most voxel of the column at x, y (a detail on the face). */
	static void front(Voxels v, int x, int y, int argb) {
		for (int z = 30; z >= -30; z--) {
			if (v.has(x, y, z)) {
				v.set(x, y, z, argb);
				return;
			}
		}
	}

	public static Model miniDragon() {
		Model m = new Model();
		Voxels v = new Voxels();
		int scale = 0xFF7A3FD1, belly = 0xFFF2C46B;
		v.ellipsoid(-0.5, 6, -1, 3.6, 3.8, 5.0, fur(scale, 0.16f, 1));
		v.recolor((x, y, z, c) -> y <= 6 && z >= 1, fur(belly, 0.1f, 2));
		// Head and snout.
		v.ellipsoid(-0.5, 11.5, 2.5, 3.2, 3.0, 3.2, fur(scale, 0.16f, 3));
		v.ellipsoid(-0.5, 10.5, 5.5, 2.0, 1.6, 2.2, fur(scale, 0.16f, 4));
		v.set(-2, 11, 7, 0xFF241045);
		v.set(1, 11, 7, 0xFF241045);
		// Eyes: glowing amber.
		v.set(-3, 12, 5, glow(0xFFFFC23D));
		v.set(2, 12, 5, glow(0xFFFFC23D));
		// Horns.
		v.tube(-2, 14, 1.5, -3, 17.5, -1, 0.8, 0.3, (x, y, z) -> 0xFFF4EBD5);
		v.tube(1, 14, 1.5, 2, 17.5, -1, 0.8, 0.3, (x, y, z) -> 0xFFF4EBD5);
		// Back spikes and tail.
		for (int i = 0; i < 4; i++) v.tube(-0.5, 9.5 - i * 0.6, 1 - i * 2.2, -0.5, 11.5 - i * 0.6, -0.5 - i * 2.2, 0.7, 0.2, (x, y, z) -> 0xFFF2C46B);
		v.sweep(t -> new double[] {-0.5 + 3 * Math.sin(t * 3), 4 - 2 * t, -5 - 8 * t}, t -> 2.0 * (1 - t) + 0.5, 50, (t, x, y, z) -> fur(scale, 0.16f, 5).at(x, y, z));
		v.tube(-0.5 + 3 * Math.sin(3), 2, -13, -0.5 + 3 * Math.sin(3), 3.5, -15, 1.4, 0.2, (x, y, z) -> 0xFFF2C46B);
		// Legs.
		for (int s = -1; s <= 1; s += 2) v.ellipsoid(-0.5 + s * 2.4, 2.4, 1.6, 1.2, 1.8, 1.4, fur(scale, 0.12f, 6));
		companion(m, v, 0.6f);
		// Wings that flap, attached to the same floating spot.
		for (int side = -1; side <= 1; side += 2) {
			Voxels w = new Voxels();
			for (int x = 0; x <= 10; x++)
				for (int y = -3; y <= 6; y++) {
					double top = 6 - x * 0.35, bottom = -3 + x * 0.55 + Math.abs(Math.sin(x * 0.9)) * 1.5;
					if (y > top || y < bottom) continue;
					w.set(side > 0 ? x : -1 - x, y, 0, x == 0 || y >= top - 1 ? shade(scale, 0.8f) : shade(0xFFB18CF0, 0.9f + hash(x, y, 0, 7) * 0.1f));
				}
			int s = side;
			m.part(w, Anchor.ROOT).at(13 + s * 1.6f * PET_SCALE, 3.5f + 3.6f * PET_SCALE, -3 - 0.8f * PET_SCALE).scale(PET_SCALE).motion(Model.both(Model.bob(0.9f, 0.09f, 0.6f),
				(mm, t, move) -> mm.rotateY((float) Math.toRadians(s * (35 + Math.sin(t * 0.45) * 30)))));
		}
		return m.icon(-34, 12);
	}

	public static Model ghost() {
		Voxels v = new Voxels();
		int sheet = 0xFFF4F6FF;
		// Round head and a skirt with a wavy hem.
		v.sphere(-0.5, 9, -0.5, 5, (x, y, z) -> glass(sheet, 0xD8));
		for (int y = 1; y <= 9; y++)
			for (int x = -6; x <= 5; x++)
				for (int z = -6; z <= 5; z++) {
					double d = Math.hypot(x + 0.5, z + 0.5);
					double r = 5.0 + (9 - y) * 0.08;
					double hem = 1.5 + Math.sin(Math.atan2(z + 0.5, x + 0.5) * 5) * 1.3;
					if (d <= r && y >= hem) v.set(x, y, z, glass(sheet, 0xD8));
				}
		// Face: dark eyes, an open mouth and blush.
		v.box(-3, 9, 4, -2, 11, 4, 0xFF1A1A2A);
		v.box(1, 9, 4, 2, 11, 4, 0xFF1A1A2A);
		v.set(-2, 11, 5, 0);
		v.box(-1, 6, 4, 0, 7, 4, 0xFF2A1A2A);
		v.set(-4, 8, 4, glass(0xFFFFA3C4, 0xE0));
		v.set(3, 8, 4, glass(0xFFFFA3C4, 0xE0));
		// A faint glowing core.
		v.sphere(-0.5, 8, -0.5, 2.2, (x, y, z) -> glow(0xFFDDE6FF));
		Model m = new Model();
		m.part(v, Anchor.ROOT).at(13, 3.5f, -3).scale(PET_SCALE).motion(Model.both(Model.bob(1.4f, 0.07f, 0.3f), (mm, t, move) ->
			mm.rotateZ((float) Math.toRadians(Math.sin(t * 0.07) * 8))));
		return m.icon(-22, 8);
	}

	public static Model fox() {
		Voxels v = new Voxels();
		int orange = 0xFFE8742A, white = 0xFFF7F3EC, dark = 0xFF2A1E1A;
		// Sitting body.
		v.ellipsoid(-0.5, 4.5, -1, 3.6, 4.5, 4.4, fur(orange, 0.14f, 1));
		v.recolor((x, y, z, c) -> z >= 1 && Math.abs(x + 0.5) <= 2.2 && y >= 3, fur(white, 0.06f, 2));
		// Head.
		v.ellipsoid(-0.5, 11, 0.5, 3.8, 3.2, 3.4, fur(orange, 0.14f, 3));
		v.ellipsoid(-0.5, 9.8, 3.6, 1.8, 1.4, 2.0, fur(white, 0.06f, 4));
		v.set(-1, 10, 6, dark);
		v.set(0, 10, 6, dark);
		v.set(-3, 12, 3, dark);
		v.set(2, 12, 3, dark);
		// Ears.
		for (int s = -1; s <= 1; s += 2) {
			double ex = -0.5 + s * 2.4;
			v.tube(ex, 13, 0.5, ex + s * 0.6, 17, 0.2, 1.6, 0.3, fur(orange, 0.1f, 6));
			v.paint((int) Math.round(ex), 14, 2, dark);
		}
		// Paws.
		v.ellipsoid(-2, 0.6, 2.5, 1.2, 0.8, 1.4, fur(white, 0.05f, 7));
		v.ellipsoid(1, 0.6, 2.5, 1.2, 0.8, 1.4, fur(white, 0.05f, 7));
		// Big fluffy tail curling round, white tip.
		v.sweep(t -> new double[] {-0.5 + 6 * Math.sin(t * 2.2), 1.5 + 2 * t, -4 - 2 * Math.cos(t * 2.2)}, t -> 1.6 + 1.6 * Math.sin(t * Math.PI), 60,
			(t, x, y, z) -> t > 0.82 ? fur(white, 0.06f, 8).at(x, y, z) : fur(orange, 0.14f, 8).at(x, y, z));
		Model m = new Model();
		companion(m, v, 1.7f);
		return m.icon(-30, 10);
	}

	public static Model slime() {
		Model m = new Model();
		Voxels v = new Voxels();
		v.box(-6, 0, -6, 5, 11, 5, (x, y, z) -> glass(mix(0xFF8BE36B, 0xFF5BC24A, y / 11f), 0xA8));
		v.box(-3, 3, -3, 2, 8, 2, (x, y, z) -> shade(0xFF3E9A35, 0.9f + hash(x, y, z, 1) * 0.12f));
		v.box(-4, 7, 6, -3, 8, 6, 0xFF1C3A18);
		v.box(2, 7, 6, 3, 8, 6, 0xFF1C3A18);
		v.box(-1, 4, 6, 0, 4, 6, 0xFF1C3A18);
		m.part(v, Anchor.ROOT).at(13, 3f, -3).scale(PET_SCALE).motion((mm, t, move) -> {
			// Hop: squash on landing, stretch in the air.
			float phase = (t * 0.06f) % 1f;
			float hop = (float) Math.max(0, Math.sin(phase * Math.PI * 2));
			mm.translate(0, hop * 2.2f, 0);
			float sq = 1 + (hop < 0.05f ? 0.12f : -0.06f * hop);
			mm.scale(1 / (float) Math.sqrt(sq), sq, 1 / (float) Math.sqrt(sq));
		});
		return m.icon(-28, 16);
	}

	public static Model starSprite() {
		Voxels v = new Voxels();
		// A plump five-point star.
		Voxels.Mask star = (x, y) -> {
			double px = x + 0.5, py = y - 7;
			double a = Math.atan2(py, px), r = Math.hypot(px, py);
			double k = Math.cos(Math.PI / 5) / Math.cos((a - Math.PI / 2 + Math.PI * 2) % (2 * Math.PI / 5) - Math.PI / 5);
			double outer = 7.6, inner = 3.6;
			double edge = inner + (outer - inner) * Math.pow(Math.abs(Math.cos(((a - Math.PI / 2) * 5) / 2)), 1.6);
			return r <= edge && k > 0;
		};
		for (int z = -2; z <= 1; z++) {
			int zz = z;
			v.slab(-9, -2, 8, 16, z, z, (x, y) -> {
				if (!star.test(x, y)) return false;
				// Thinner toward the points: the outer layers only cover the middle.
				double r = Math.hypot(x + 0.5, y - 7);
				return zz == -1 || zz == 0 || r < 4.6;
			}, (x, y, z2) -> glow(mix(0xFFFFF6B8, 0xFFFFC93D, (float) Math.min(1, Math.hypot(x + 0.5, y - 7) / 7.6))));
		}
		// Cute face.
		v.set(-2, 8, 2, 0xFF5A3A10);
		v.set(1, 8, 2, 0xFF5A3A10);
		v.set(-1, 6, 2, 0xFF5A3A10);
		v.set(0, 6, 2, 0xFF5A3A10);
		v.set(-3, 7, 2, 0xFFFF9EB0);
		v.set(2, 7, 2, 0xFFFF9EB0);
		Model m = new Model();
		m.part(v, Anchor.ROOT).at(13, 3.5f, -3).scale(PET_SCALE).motion(Model.both(Model.bob(1.1f, 0.08f, 0.9f), (mm, t, move) -> {
			mm.translate(-0.25f, 3.5f, 0);
			mm.rotateY((float) Math.toRadians(Math.sin(t * 0.05) * 30));
			mm.rotateZ((float) Math.toRadians(Math.sin(t * 0.08) * 10));
			mm.translate(0.25f, -3.5f, 0);
		}));
		return m.icon(-16, 4);
	}

	public static Model bee() {
		Model m = new Model();
		Voxels v = new Voxels();
		v.ellipsoid(-0.5, 6, -0.5, 4.2, 4.0, 5.4, (x, y, z) -> {
			boolean stripe = Math.floorMod(z, 4) < 2 && z < 3;
			return stripe ? fur(0xFF2A2018, 0.12f, 1).at(x, y, z) : fur(0xFFF7C531, 0.1f, 2).at(x, y, z);
		});
		// Face.
		v.recolor((x, y, z, c) -> z >= 4, fur(0xFFF7C531, 0.08f, 3));
		v.box(-3, 6, 5, -2, 7, 5, 0xFF15100C);
		v.box(1, 6, 5, 2, 7, 5, 0xFF15100C);
		v.set(-2, 7, 5, 0xFFFFFFFF);
		v.set(2, 7, 5, 0xFFFFFFFF);
		v.paint(-4, 5, 4, 0xFFF7A1B4);
		v.paint(3, 5, 4, 0xFFF7A1B4);
		// Antennae and stinger.
		v.tube(-2, 9.5, 3, -3, 13, 4.5, 0.4, 0.4, (x, y, z) -> 0xFF15100C);
		v.tube(1, 9.5, 3, 2, 13, 4.5, 0.4, 0.4, (x, y, z) -> 0xFF15100C);
		v.sphere(-3, 13, 4.5, 0.8, 0xFF15100C);
		v.sphere(2, 13, 4.5, 0.8, 0xFF15100C);
		v.tube(-0.5, 5, -5.5, -0.5, 4.5, -8, 0.8, 0.2, (x, y, z) -> 0xFF3A2E22);
		companion(m, v, 0.4f);
		for (int side = -1; side <= 1; side += 2) {
			Voxels w = new Voxels();
			w.ellipsoid(0, 0, -1, 4.6, 0.4, 2.6, (x, y, z) -> glass(0xFFE8F6FF, 0x90));
			w.recolor((x, y, z, c) -> true, (x, y, z) -> glass(0xFFE8F6FF, Math.abs(x) > 3 ? 0xB0 : 0x88));
			int s = side;
			m.part(w, Anchor.ROOT).at(13 + s * 2.6f * PET_SCALE, 3.5f + 5f * PET_SCALE, -3 - 0.5f * PET_SCALE).scale(PET_SCALE).rotate(0, 0, s * 20).motion(Model.both(Model.bob(0.9f, 0.09f, 0.4f),
				(mm, t, move) -> mm.rotateZ((float) Math.toRadians(s * Math.sin(t * 2.4) * 25))));
		}
		return m.icon(-38, 16);
	}

	public static Model owl() {
		Voxels v = new Voxels();
		int brown = 0xFF8A5A3C, light = 0xFFE3C9A4;
		v.ellipsoid(-0.5, 6.5, -0.5, 4.8, 6.4, 4.4, fur(brown, 0.16f, 1));
		// Speckled chest.
		v.recolor((x, y, z, c) -> z >= 2 && y <= 8 && Math.abs(x + 0.5) <= 3.2, (x, y, z) ->
			hash(x, y, z, 2) > 0.8 ? shade(brown, 0.8f) : fur(light, 0.08f, 3).at(x, y, z));
		// Face disc and big eyes.
		v.recolor((x, y, z, c) -> z >= 2 && y >= 9 && Math.abs(x + 0.5) <= 3.8, fur(0xFFF1E2C8, 0.05f, 4));
		for (int s = -1; s <= 1; s += 2) {
			double ex = -0.5 + s * 1.8;
			v.ellipsoid(ex, 10.5, 3.6, 1.6, 1.6, 0.6, (x, y, z) -> 0xFFF5A623);
			v.set((int) Math.floor(ex + 0.5), 10, 4, 0xFF15100C);
			v.set((int) Math.floor(ex + 0.5), 11, 4, 0xFF15100C);
			// Ear tufts.
			v.tube(-0.5 + s * 3.2, 12, -0.5, -0.5 + s * 4.4, 15.5, -1, 1.2, 0.3, fur(brown, 0.1f, 5));
		}
		v.tube(-0.5, 9.5, 4, -0.5, 8, 4.8, 0.7, 0.3, (x, y, z) -> 0xFF4A3A2A);
		// Folded wings and feet.
		v.ellipsoid(-5.2, 6, -1, 1.2, 4.2, 3.0, fur(shade(brown, 0.85f), 0.14f, 6));
		v.ellipsoid(4.2, 6, -1, 1.2, 4.2, 3.0, fur(shade(brown, 0.85f), 0.14f, 6));
		v.box(-3, 0, 2, -2, 0, 3, 0xFFF5A623);
		v.box(1, 0, 2, 2, 0, 3, 0xFFF5A623);
		Model m = new Model();
		companion(m, v, 2.8f);
		return m.icon(-24, 8);
	}
}
