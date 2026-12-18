package com.stellarclient.cosmetics.voxel;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A 3D cosmetic: one or more baked voxel parts, each fixed to the wearer's head, body or whole model, with an
 * optional motion (wings that flap, a halo that bobs, a pet that floats).
 *
 * <p>Part positions are in skin pixels in the author frame (+x the wearer's left, +y up, +z forward). For the
 * head, the origin is the neck and the head fills x -4..4, y 0..8, z -4..4 (face at z = 4). For the body, the
 * origin is the neck too and the body fills x -4..4, y -12..0, z -2..2 (back at z = -2). For the whole model
 * the origin is also at the neck, but nothing turns with the head or body parts (it still turns with the
 * body's facing), and the feet are at y = -24.
 */
public final class Model {
	public enum Anchor {
		HEAD, BODY, ROOT
	}

	/** Moves a part each frame; t is in ticks, move is how fast the wearer is walking (0 to about 1). */
	@FunctionalInterface
	public interface Motion {
		void apply(Matrix4f m, float t, float move);
	}

	public static final class Part {
		public final Mesh mesh;
		/** The voxels the mesh was baked from (for exporting the model). */
		public final Voxels voxels;
		public final Anchor anchor;
		final Matrix4f base = new Matrix4f();
		Motion motion;
		Motion riding;
		/** How far (pixels, +x the wearer's left) the part moves aside when a cape is worn too: wings move to the shoulder blades. */
		public float capeSpread;

		Part(Voxels voxels, Anchor anchor) {
			this.voxels = voxels;
			this.mesh = voxels.bake();
			this.anchor = anchor;
		}

		/** Moves the part's origin (its pivot) to x, y, z pixels. */
		public Part at(float x, float y, float z) {
			base.translate(x, y, z);
			return this;
		}

		/** Turns the part around its pivot, in degrees (applied x, then y, then z). */
		public Part rotate(float rx, float ry, float rz) {
			base.rotateXYZ((float) Math.toRadians(rx), (float) Math.toRadians(ry), (float) Math.toRadians(rz));
			return this;
		}

		public Part scale(float k) {
			base.scale(k);
			return this;
		}

		/** Moves aside by dx pixels over a cape (see {@link #capeSpread}). */
		public Part overCape(float dx) {
			capeSpread = dx;
			return this;
		}

		public Part motion(Motion motion) {
			this.motion = motion;
			return this;
		}

		/**
		 * How a shoulder pet's part settles while it rides on your back (swimming, gliding): applied after
		 * the motion, with move standing for how far into that pose it is (0 to 1).
		 */
		public Part riding(Motion riding) {
			this.riding = riding;
			return this;
		}

		/** The part's full placement for time t: base placement, then its motion. */
		public Matrix4f transform(float t, float move, Matrix4f out) {
			return transform(t, move, 0, out);
		}

		/** The same, ride (0 to 1) into its riding pose. */
		public Matrix4f transform(float t, float move, float ride, Matrix4f out) {
			out.set(base);
			if (motion != null) motion.apply(out, t, move);
			if (ride > 0 && riding != null) riding.apply(out, t, ride);
			return out;
		}
	}

	public final List<Part> parts = new ArrayList<>();
	/** How the shop icon looks at it (degrees): turned around y, then tilted. */
	public float iconYaw = -28, iconPitch = 16;
	/** The time (ticks) the icon freezes motions at. */
	public float iconTime = 0;
	/**
	 * For pets that sit on a shoulder: where their feet rest on the left shoulder (body anchor, pixels), or
	 * null. The renderer moves them to the other shoulder when a real parrot sits there, lifts them over
	 * shoulder armour and lays them along the back while swimming or gliding, turning about this point.
	 */
	public Vector3f shoulder;

	/** How a pet that isn't fixed to the wearer gets about (see {@link #floating} and {@link #walking}). */
	public enum Follow {
		/** Hovers beside the wearer and drifts after them. */
		FLOAT,
		/** Circles the wearer's head, as well as drifting after them. */
		ORBIT,
		/** Walks on the ground behind the wearer. */
		GROUND
	}

	/** Set for pets that follow on their own instead of being fixed to the wearer, or null. */
	public Follow follow;
	/**
	 * For following pets: the spot (whole model, pixels) their parts are built around. In menus and the
	 * launcher, where nobody moves, the pet stays right there; in the world that spot is carried to wherever
	 * the pet has got to (see PetFollowers), turned to face the way it's heading.
	 */
	public Vector3f home;
	/** Walking pets: the radius (pixels) of the soft shadow under them on the ground. */
	public float shadow = 5;

	/** Marks a companion that hovers by itself: its parts are placed around x, y, z (whole model, pixels). */
	public Model floating(float x, float y, float z) {
		follow = Follow.FLOAT;
		home = new Vector3f(x, y, z);
		return this;
	}

	/** Marks a companion that circles the wearer's head, starting from x, y, z (whole model, pixels). */
	public Model orbiting(float x, float y, float z) {
		follow = Follow.ORBIT;
		home = new Vector3f(x, y, z);
		return this;
	}

	/** Marks a pet that walks behind the wearer: its feet stand at x, y, z (whole model, pixels; the ground is y = -24). */
	public Model walking(float x, float y, float z) {
		follow = Follow.GROUND;
		home = new Vector3f(x, y, z);
		return this;
	}

	/** Sets the radius (pixels) of a walking pet's shadow. */
	public Model shadow(float radius) {
		shadow = radius;
		return this;
	}

	public Part part(Voxels voxels, Anchor anchor) {
		Part p = new Part(voxels, anchor);
		parts.add(p);
		return p;
	}

	public Model icon(float yaw, float pitch) {
		iconYaw = yaw;
		iconPitch = pitch;
		return this;
	}

	public Model iconTime(float t) {
		iconTime = t;
		return this;
	}

	/** Marks a shoulder pet: its feet rest at x, y, z (pixels, body anchor) on the left shoulder. */
	public Model shoulder(float x, float y, float z) {
		shoulder = new Vector3f(x, y, z);
		return this;
	}

	/** Gentle up-and-down floating. */
	public static Motion bob(float amount, float speed, float phase) {
		return (m, t, move) -> m.translate(0, (float) Math.sin(t * speed + phase) * amount, 0);
	}

	/** Steady spin around the part's own y axis (degrees per tick). */
	public static Motion spin(float degreesPerTick) {
		return (m, t, move) -> m.rotateY((float) Math.toRadians(t * degreesPerTick));
	}

	/** Swings around the y axis (wings): rest angle plus a beat, beating harder while walking. */
	public static Motion flap(float rest, float amount, float speed, int side) {
		return (m, t, move) -> {
			float beat = (float) Math.sin(t * speed) * amount * (1 + move * 1.2f);
			m.rotateY((float) Math.toRadians(side * (rest + beat)));
		};
	}

	public static Motion both(Motion a, Motion b) {
		return (m, t, move) -> {
			a.apply(m, t, move);
			b.apply(m, t, move);
		};
	}
}
