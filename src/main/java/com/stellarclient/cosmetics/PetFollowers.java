package com.stellarclient.cosmetics;

import com.stellarclient.cosmetics.voxel.Model;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Where every following pet is: the companions that hover beside a player and drift after them, and the pets
 * that walk on the ground behind them. Each one has a place of its own in the world, moved a little every
 * frame (from the player's frame-interpolated position, by the time since the last frame), so it glides
 * instead of being bolted to the player: it lags when they dash off, swings round smoothly when they turn,
 * and never jitters. Nothing here touches the game: pets are only drawn.
 */
public final class PetFollowers {
	/** Blocks per model pixel (the player model is drawn at 15/16 of its size). */
	public static final float PIXEL = 0.9375f / 16f;
	/** A pet this far behind (blocks) is put back beside its player. */
	private static final double LOST = 12;

	/** One pet's place in the world. */
	public static final class Pet {
		Cosmetic cosmetic;
		/** Where the model's home point is (world). */
		public double x, y, z;
		double vx, vy, vz;
		/** The way it faces: radians about y, 0 facing +z (south), turning toward +x (east). */
		public float heading;
		float headingVel;
		/** How fast it's going, 0 (still) to 1: walk cycles and wing beats use this. */
		public float speed;
		/** Leaning into its movement (floating pets), radians: nose down, and a bank to the side. */
		public float pitch, roll;
		/** 0 to 1: grows from nothing when it appears or catches up after being left behind. */
		public float pop;
		/** Walking pets: standing on solid ground (false while swimming or being carried through the air). */
		public boolean grounded;
		float age = Float.NaN;
		float walkSpeed;
		float idle;
		double groundY = Double.NaN;

		/** The height of the ground under a walking pet (where its shadow lies). */
		public double shadowY() {
			return Double.isNaN(groundY) ? y : groundY;
		}
	}

	private static final Map<Entity, Pet> PETS = new WeakHashMap<>();
	private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

	private PetFollowers() {
	}

	/** Moves the entity's pet on to this frame and returns it. */
	public static Pet update(Entity entity, Cosmetic c, Model model, AvatarRenderState s) {
		Pet p = PETS.computeIfAbsent(entity, e -> new Pet());
		float dt = s.ageInTicks - p.age;
		boolean fresh = p.cosmetic != c || Float.isNaN(p.age) || dt > 40 || dt < -40;
		p.cosmetic = c;
		float bodyHeading = (float) -Math.toRadians(s.bodyRot);
		if (!fresh) {
			double far = Math.hypot(Math.hypot(p.x - s.x, p.z - s.z), p.y - s.y);
			if (far > LOST) fresh = true;
		}
		if (fresh) {
			place(p, model, s, bodyHeading, entity.level());
			p.age = s.ageInTicks;
			return p;
		}
		if (dt <= 0) return p; // drawn twice in a frame (or a menu drew the player a moment ahead)
		p.age = s.ageInTicks;
		p.pop = Math.min(1, p.pop + dt / 7f);
		switch (model.follow) {
			case GROUND -> walk(p, model, s, bodyHeading, dt, entity.level());
			default -> hover(p, model, s, bodyHeading, dt);
		}
		return p;
	}

	/** The spot (world) a point of the whole-model frame (pixels, origin at the neck) is at for a standing player. */
	private static double[] spot(AvatarRenderState s, float bodyHeading, float px, float py, float pz) {
		float k = PIXEL * s.scale;
		double sin = Math.sin(bodyHeading), cos = Math.cos(bodyHeading);
		double lx = px * k, lz = pz * k;
		return new double[] {s.x + lx * cos + lz * sin, s.y + (py + 24) * k, s.z - lx * sin + lz * cos};
	}

	/** Where a hovering pet wants to be right now. */
	private static double[] hoverTarget(Model model, AvatarRenderState s, float bodyHeading) {
		float hx = model.home.x, hy = model.home.y, hz = model.home.z;
		// Lying flat (swimming, gliding) there's no shoulder to float beside: it comes down to the player's side.
		float flat = s.isFallFlying ? 1 : Math.min(1, s.swimAmount);
		hy += (-16 - hy) * flat;
		if (s.isCrouching) hy -= 3;
		if (model.follow == Model.Follow.ORBIT) {
			// Round the head, in the world's frame so turning on the spot doesn't fling it about.
			double a = s.ageInTicks * 0.045;
			double r = Math.hypot(hx, hz) * PIXEL * s.scale;
			return new double[] {s.x + Math.cos(a) * r, s.y + (hy + 24) * PIXEL * s.scale + Math.sin(a * 2) * 0.06, s.z + Math.sin(a) * r};
		}
		return spot(s, bodyHeading, hx, hy, hz);
	}

	private static void place(Pet p, Model model, AvatarRenderState s, float bodyHeading, Level level) {
		double[] t = model.follow == Model.Follow.GROUND ? spot(s, bodyHeading, model.home.x, model.home.y, model.home.z) : hoverTarget(model, s, bodyHeading);
		p.x = t[0];
		p.y = t[1];
		p.z = t[2];
		p.vx = p.vy = p.vz = 0;
		p.heading = bodyHeading;
		p.headingVel = 0;
		p.speed = p.walkSpeed = p.pitch = p.roll = p.idle = 0;
		p.pop = 0;
		p.groundY = Double.NaN;
		p.grounded = false;
		if (model.follow == Model.Follow.GROUND) {
			double g = ground(level, p.x, p.z, s.y, p);
			if (!Double.isNaN(g)) {
				p.y = g;
				p.grounded = true;
			} else {
				p.y = s.y + 0.4;
			}
		}
	}

	// ---- hovering ----

	private static void hover(Pet p, Model model, AvatarRenderState s, float bodyHeading, float dt) {
		double[] t = hoverTarget(model, s, bodyHeading);
		boolean orbit = model.follow == Model.Follow.ORBIT;
		float omega = orbit ? 0.5f : 0.42f;
		double[] r = damp(p.x, p.vx, t[0], omega, dt);
		p.x = r[0];
		p.vx = r[1];
		r = damp(p.y, p.vy, t[1], omega * 1.3f, dt);
		p.y = r[0];
		p.vy = r[1];
		r = damp(p.z, p.vz, t[2], omega, dt);
		p.z = r[0];
		p.vz = r[1];
		// Never further than this from its spot, however fast the player goes.
		double max = 1.7;
		double ox = p.x - t[0], oy = p.y - t[1], oz = p.z - t[2];
		double off = Math.sqrt(ox * ox + oy * oy + oz * oz);
		if (off > max) {
			double k = max / off;
			p.x = t[0] + ox * k;
			p.y = t[1] + oy * k;
			p.z = t[2] + oz * k;
		}
		// Round the player, not through them, when its spot swings to the other side.
		double dx = p.x - s.x, dz = p.z - s.z;
		double d = Math.hypot(dx, dz);
		double clear = 0.5 * s.scale;
		if (d < clear && p.y > s.y - 0.3 && p.y < s.y + 2.1 * s.scale) {
			if (d < 1e-4) {
				dx = Math.cos(bodyHeading);
				dz = -Math.sin(bodyHeading);
				d = 1;
			}
			p.x = s.x + dx / d * clear;
			p.z = s.z + dz / d * clear;
		}
		float want = bodyHeading - (float) Math.toRadians(s.yRot) * 0.5f;
		turn(p, want, 0.3f, dt);
		lean(p, dt, 1);
	}

	/** Leans a hovering pet into the way it's moving, and works out how fast that is. */
	private static void lean(Pet p, float dt, float amount) {
		double sin = Math.sin(p.heading), cos = Math.cos(p.heading);
		double forward = p.vx * sin + p.vz * cos;
		double left = p.vx * cos - p.vz * sin;
		float k = 1 - (float) Math.exp(-dt * 0.35f);
		float wantPitch = (float) Math.max(-0.38, Math.min(0.38, forward * 1.5)) * amount;
		float wantRoll = (float) Math.max(-0.38, Math.min(0.38, -left * 1.5)) * amount;
		p.pitch += (wantPitch - p.pitch) * k;
		p.roll += (wantRoll - p.roll) * k;
		float v = (float) Math.min(1, Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz) / 0.3);
		p.speed += (v - p.speed) * k;
	}

	// ---- walking ----

	private static void walk(Pet p, Model model, AvatarRenderState s, float bodyHeading, float dt, Level level) {
		double g = ground(level, p.x, p.z, s.y, p);
		if (Double.isNaN(g)) {
			// Nothing to stand on (the player is flying, or high over a drop): it's carried along at their side.
			p.grounded = false;
			double[] t = spot(s, bodyHeading, 12, -17, -6);
			double[] r = damp(p.x, p.vx, t[0], 0.42f, dt);
			p.x = r[0];
			p.vx = r[1];
			r = damp(p.y, p.vy, t[1], 0.5f, dt);
			p.y = r[0];
			p.vy = r[1];
			r = damp(p.z, p.vz, t[2], 0.42f, dt);
			p.z = r[0];
			p.vz = r[1];
			turn(p, bodyHeading, 0.3f, dt);
			float k = 1 - (float) Math.exp(-dt * 0.35f);
			p.speed += (0.35f - p.speed) * k; // legs paddle in the air
			p.walkSpeed = 0;
			p.idle = 0;
			return;
		}
		boolean wasGrounded = p.grounded;
		p.grounded = true;
		// A lead: it stays where it is until the player is more than a few steps off, then trots after them.
		double dx = s.x - p.x, dz = s.z - p.z;
		double dist = Math.hypot(dx, dz);
		double lead = 1.3 * s.scale;
		double want = dist > lead ? Math.min(0.85, (dist - lead) * 0.4) : 0;
		p.walkSpeed += (float) (want - p.walkSpeed) * (1 - (float) Math.exp(-dt * 0.6f));
		if (!wasGrounded) p.walkSpeed = (float) Math.max(p.walkSpeed, Math.min(0.85, Math.hypot(p.vx, p.vz)));
		double step = Math.min(p.walkSpeed * dt, Math.max(0, dist - lead));
		if (dist > 1e-4 && step > 0) {
			p.x += dx / dist * step;
			p.z += dz / dist * step;
		}
		// Shuffles out of the way when the player walks into it.
		double near = 0.7 * s.scale;
		if (dist < near) {
			double push = (near - dist) * (1 - Math.exp(-dt * 0.4));
			if (dist < 1e-4) {
				dx = -Math.sin(bodyHeading);
				dz = -Math.cos(bodyHeading);
				dist = 1;
			}
			p.x -= dx / dist * push;
			p.z -= dz / dist * push;
			step = Math.max(step, push);
		}
		p.vx = p.vz = 0;
		// Up and down steps and slopes: quick, but never a jump.
		p.y += (g - p.y) * (1 - Math.exp(-dt * (g > p.y ? 0.55 : 0.4)));
		p.vy = 0;
		float moving = (float) Math.min(1, step / Math.max(1e-4, dt) / 0.22);
		p.speed += (moving - p.speed) * (1 - (float) Math.exp(-dt * 0.5f));
		if (p.walkSpeed > 0.02 && dist > lead) {
			p.idle = 0;
			turn(p, (float) Math.atan2(dx, dz), 0.4f, dt);
		} else {
			// After standing a moment it turns to look at its player.
			p.idle += dt;
			if (p.idle > 12 && dist > 0.3) turn(p, (float) Math.atan2(dx, dz), 0.14f, dt);
			else p.headingVel *= (float) Math.exp(-dt * 0.5f);
		}
		p.pitch = p.roll = 0;
	}

	/**
	 * The height of what a pet at x, z would stand on near a player whose feet are at feetY: the top of the
	 * first solid block (or water surface, where it paddles) below the player's waist, down to five blocks
	 * under them. NaN when there's nothing in reach. A pet whose column is walled up keeps its last height.
	 */
	private static double ground(Level level, double x, double z, double feetY, Pet p) {
		if (level == null) return feetY;
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		int top = (int) Math.floor(feetY + 1.2);
		for (int by = top; by >= top - 6; by--) {
			POS.set(bx, by, bz);
			BlockState state = level.getBlockState(POS);
			if (state.isAir()) continue;
			double h = Double.NaN;
			FluidState fluid = state.getFluidState();
			if (!fluid.isEmpty()) h = by + fluid.getHeight(level, POS) - 0.2;
			VoxelShape shape = state.getCollisionShape(level, POS);
			if (!shape.isEmpty()) {
				double sh = by + shape.max(Direction.Axis.Y);
				h = Double.isNaN(h) ? sh : Math.max(h, sh);
			}
			if (Double.isNaN(h)) continue;
			if (by == top) {
				// Under water it swims along beside its player; inside a wall there's no better idea than where it was.
				if (shape.isEmpty()) break;
				return p.groundY = Double.isNaN(p.groundY) ? feetY : p.groundY;
			}
			return p.groundY = h;
		}
		p.groundY = Double.NaN;
		return Double.NaN;
	}

	// ---- smoothing ----

	/**
	 * A critically damped spring (the usual "smooth damp"): moves x toward target without overshooting,
	 * whatever the frame time. Returns {x, velocity}. Higher omega (per tick) is snappier.
	 */
	private static double[] damp(double x, double v, double target, float omega, float dt) {
		double k = omega * dt;
		double exp = 1 / (1 + k + 0.48 * k * k + 0.235 * k * k * k);
		double change = x - target;
		double temp = (v + omega * change) * dt;
		return new double[] {target + (change + temp) * exp, (v - omega * temp) * exp};
	}

	/** Turns the pet toward a heading the short way round, smoothly. */
	private static void turn(Pet p, float want, float omega, float dt) {
		float diff = (float) Math.IEEEremainder(want - p.heading, Math.PI * 2);
		double[] r = damp(0, p.headingVel, diff, omega, dt);
		p.heading += (float) r[0];
		p.headingVel = (float) r[1];
		p.heading = (float) Math.IEEEremainder(p.heading, Math.PI * 2);
	}
}
