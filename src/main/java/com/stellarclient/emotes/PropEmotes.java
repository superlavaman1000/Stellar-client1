package com.stellarclient.emotes;

import static com.stellarclient.emotes.EmoteExtras.GROUND;
import static com.stellarclient.emotes.EmoteExtras.fade;
import static com.stellarclient.emotes.EmoteExtras.pop;
import static com.stellarclient.emotes.EmoteExtras.ramp;
import static com.stellarclient.emotes.EmoteExtras.rand;
import static com.stellarclient.emotes.EmoteExtras.smooth;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.emotes.EmoteExtras.Anchor;
import com.stellarclient.emotes.EmoteExtras.Canvas;
import com.stellarclient.emotes.EmoteExtras.Prop;
import java.util.Map;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Emotes that bring props and light along (see {@link EmoteExtras}), plus a few dances. All original moves for a
 * blocky player whose arms and legs don't bend. Each one is a clip (the body) and, where it has any, extras worked
 * out from the same time so the props stay in step with the body.
 */
final class PropEmotes {
	private static final float RAD = Mth.DEG_TO_RAD;

	private PropEmotes() {
	}

	static void register(Map<Cosmetic, Clip> clips) {
		clips.put(Cosmetic.EMOTE_SLEIGH_RIDE, sleighRide());
		EmoteExtras.put(Cosmetic.EMOTE_SLEIGH_RIDE, PropEmotes::sleighExtras);
		clips.put(Cosmetic.EMOTE_JACK_IN_THE_BOX, jackInTheBox());
		EmoteExtras.put(Cosmetic.EMOTE_JACK_IN_THE_BOX, PropEmotes::jackExtras);
		clips.put(Cosmetic.EMOTE_ASCENSION, ascension());
		EmoteExtras.put(Cosmetic.EMOTE_ASCENSION, PropEmotes::ascensionExtras);
		clips.put(Cosmetic.EMOTE_AURA_SIT, auraSit());
		EmoteExtras.put(Cosmetic.EMOTE_AURA_SIT, PropEmotes::auraSitExtras);
		clips.put(Cosmetic.EMOTE_PADDLEBALL, paddleball());
		EmoteExtras.put(Cosmetic.EMOTE_PADDLEBALL, PropEmotes::paddleballExtras);
		clips.put(Cosmetic.EMOTE_WORM, worm());
		EmoteExtras.put(Cosmetic.EMOTE_WORM, PropEmotes::wormExtras);
		clips.put(Cosmetic.EMOTE_TOUCH_GRASS, touchGrass());
		EmoteExtras.put(Cosmetic.EMOTE_TOUCH_GRASS, PropEmotes::grassExtras);
		clips.put(Cosmetic.EMOTE_ROCK_PAPER_SCISSORS, rockPaperScissors());
		EmoteExtras.put(Cosmetic.EMOTE_ROCK_PAPER_SCISSORS, PropEmotes::rpsExtras);
		clips.put(Cosmetic.EMOTE_KINGLY_AURA, kinglyAura());
		EmoteExtras.put(Cosmetic.EMOTE_KINGLY_AURA, PropEmotes::kinglyExtras);
		clips.put(Cosmetic.EMOTE_BEAST_SLIDE, beastSlide());
		EmoteExtras.put(Cosmetic.EMOTE_BEAST_SLIDE, PropEmotes::slideExtras);
		clips.put(Cosmetic.EMOTE_SHUFFLE_LINE, shuffleLine());
		clips.put(Cosmetic.EMOTE_BULLET_DODGE, bulletDodge());
		EmoteExtras.put(Cosmetic.EMOTE_BULLET_DODGE, PropEmotes::dodgeExtras);
	}

	private static Pose rest() {
		return Pose.rest();
	}

	/** How big a prop is drawn as the emote starts (popping in over `grow` ticks) and stops (shrinking away). */
	private static float presence(float t, float w, float grow) {
		return Math.max(0, Math.min(pop(t / grow), t > grow ? w : 1));
	}

	/** Scales m about a point. */
	private static Matrix4f scaleAbout(Matrix4f m, float x, float y, float z, float s) {
		return m.translate(x, y, z).scale(s).translate(-x, -y, -z);
	}

	// ------------------------------------------------------------------ Sleigh Ride

	/** The loop of the sleigh ride, in ticks; the glide's bob repeats a whole number of times in it. */
	private static final float SLEIGH_FROM = 14, SLEIGH_LOOP = 80;
	private static final float GLIDE = Mth.TWO_PI * 6 / SLEIGH_LOOP;

	/** The sleigh's bob over the snow (pixels up) and its rocking (degrees forward), the same for the player and the sleigh. */
	private static float glideUp(float t) {
		return 0.55f * Mth.sin(t * GLIDE) * ramp(t, 8, 16);
	}

	private static float glideRock(float t) {
		return 1.3f * Mth.sin(t * GLIDE + 1.1f) * ramp(t, 8, 16);
	}

	/** Hops into a sleigh, holds on to the front, and now and then waves. Loops until you move. */
	private static Clip sleighRide() {
		Pose seat = rest().legs(88, 3, 5).up(-2).torso(-4, 0, 0).arms(74, 10, 8).head(-2, 0, 0).cape(55);
		Pose wave = seat.copy().rightArm(10, 0, 166).leftArm(70, 14, 8).torso(-4, -6, 5).head(-5, -12, 5);
		Pose waveOut = wave.copy().rightArm(10, 0, 132);
		return new Clip()
			.at(4, rest().up(2.5f).arms(20, 0, 28).legs(20, 0, 6), Clip.Ease.OUT)
			.at(10, seat.copy().up(-3.2f), Clip.Ease.IN)
			.at(SLEIGH_FROM, seat)
			.at(30, seat.copy().head(-2, 10, 0))
			.at(38, wave).at(43, waveOut).at(48, wave).at(53, waveOut).at(58, wave)
			.at(66, seat)
			.at(80, seat.copy().head(-2, -9, 0))
			.at(SLEIGH_FROM + SLEIGH_LOOP, seat)
			.loopFrom(SLEIGH_FROM)
			.still(43)
			.layer((t, p) -> {
				// Steered: it faces the way you go, banks into turns (you lean in with it) and rides the bumps harder.
				float m = p[Pose.MOTION];
				p[Pose.MOVE_UP] += glideUp(t) * (1 + m);
				p[Pose.ROOT_PITCH] += glideRock(t) * (1 + m * 0.6f);
				p[Pose.ROOT_YAW] += p[Pose.HEADING];
				p[Pose.ROOT_ROLL] -= EmoteClips.bank(p, 2.2f, 16);
				p[Pose.TORSO_ROLL] -= EmoteClips.bank(p, 1.0f, 8);
			});
	}

	private static void sleighExtras(Canvas c, float t, float w, int seed) {
		float s = presence(t, w, 8);
		float m = c.pose[Pose.MOTION];
		// turned and tipped exactly as the rider is (EmoteRig turns the whole body about the feet)
		Matrix4f ride = new Matrix4f().translate(0, GROUND + glideUp(t) * (1 + m), 0)
			.rotateZ(-c.pose[Pose.ROOT_ROLL] * RAD).rotateY(-c.pose[Pose.ROOT_YAW] * RAD).rotateX(c.pose[Pose.ROOT_PITCH] * RAD);
		c.prop(Anchor.ROOT, EmoteProps.SLEIGH, new Matrix4f(ride).scale(s));
		if (s < 0.05f) return;
		Matrix4f yaw = new Matrix4f().rotateY(-c.pose[Pose.ROOT_YAW] * RAD);
		Vector3f q = new Vector3f();
		// Snow sprayed back from the runners, as if gliding forward (more of it when really moving).
		int spray = EmoteExtras.fx(m > 0.3f ? 30 : 22);
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < spray; i++) {
				float life = 16, age = (t + i * life / 22) % life, f = age / life;
				int round = (int) ((t + i * life / 22) / life);
				float r1 = rand(i * 7 + round, 11 + side), r2 = rand(i * 5 + round, 13 + side), r3 = rand(i + round * 3, 17 + side);
				float x = side * (8 + r1 * 3), y = 1 + age * (0.5f + r2 * 0.4f) * (1 + m * 0.6f) - 0.035f * age * age, z = -14 - age * (1.1f + r3 * 0.9f);
				ride.transformPosition(q.set(x * s, Math.max(0.3f, y), z * s));
				c.bit(q.x, Math.max(GROUND + 0.3f, q.y), q.z, (0.9f - f * 0.6f) * s, fade(0xFFF2F7FF, (1 - f) * 0.9f), true);
			}
		}
		// Snowflakes streaming past.
		for (int i = 0, n = EmoteExtras.fx(26); i < n; i++) {
			float x = (rand(i, 21) - 0.5f) * 56, z0 = rand(i, 22) * 90;
			float z = 45 - (z0 + t * 1.6f) % 90, y = 4 - (rand(i, 23) * 28 + t * 0.35f) % 28;
			float edge = Math.min(1, Math.min((45 - z) / 10, (z + 45) / 10));
			yaw.transformPosition(q.set(x + Mth.sin(t * 0.1f + i) * 1.5f, y, z));
			c.bit(q.x, q.y, q.z, 0.4f, fade(0xFFFFFFFF, edge * 0.95f * s), true);
		}
		// Bells jingle: little gold sparkles twinkling off them.
		for (int side = -1; side <= 1; side += 2) {
			for (int k = 0; k < 3; k++) {
				float life = 9, age = (t + k * 3 + (side > 0 ? 4.5f : 0)) % life, f = age / life;
				int round = (int) ((t + k * 3 + (side > 0 ? 4.5f : 0)) / life);
				float ox = (rand(round, 31 + k) - 0.5f) * 3, oz = (rand(round, 41 + k) - 0.5f) * 3;
				ride.transformPosition(q.set(side * 12.2f + ox, 16.5f + age * 0.35f, 10.5f + oz - age * 0.5f));
				float tw = Mth.sin(f * Mth.PI) * s;
				star(c, q.x, q.y, q.z, 0.8f * tw, fade(0xFFFFE27A, tw));
			}
		}
		// Speed streaks along the sides.
		for (int i = 0, n = EmoteExtras.fx(6); i < n; i++) {
			float z = 30 - ((rand(i, 51) * 70 + t * 3.2f) % 70);
			float x = (i % 2 == 0 ? -1 : 1) * (15 + rand(i, 52) * 5), y = GROUND + 3 + rand(i, 53) * 16;
			float a = Math.min(1, Math.min((30 - z) / 8, (z + 40) / 8)) * 0.35f * s;
			c.line(yaw.transformPosition(new Vector3f(x, y, z)), yaw.transformPosition(new Vector3f(x, y, z + 7)), 0.35f, fade(0xFFFFFFFF, a), false);
		}
	}

	/** A twinkle: a bright point with four short rays. */
	private static void star(Canvas c, float x, float y, float z, float size, int argb) {
		if (size <= 0.05f) return;
		c.bit(x, y, z, size, argb, true);
		float r = size * 1.3f;
		c.line(new Vector3f(x - r, y, z), new Vector3f(x + r, y, z), size * 0.35f, argb, true);
		c.line(new Vector3f(x, y - r, z), new Vector3f(x, y + r, z), size * 0.35f, argb, true);
	}

	// ------------------------------------------------------------------ Jack-in-the-Box

	private static final float JACK_POP = 60, JACK_END = 122;

	/** How far the present rocks to the player's right (degrees) while it wobbles, and how far it lifts off the ground. */
	private static float jackRock(float t) {
		if (t < 10 || t > 56) return 0;
		float k = (t - 10) / 46f;
		return (2 + 6 * k) * Mth.sin((t - 10) * (0.75f + 0.35f * k)) * smooth((56 - t) / 4);
	}

	private static float jackLift(float t) {
		float hop = 0;
		for (float at : new float[] {30, 41, 49}) {
			float a = (t - at) / 5;
			if (a > 0 && a < 1) hop += 2.4f * Mth.sin(a * Mth.PI);
		}
		return Math.abs(Mth.sin(jackRock(t) * RAD)) * 10 + hop;
	}

	/** How high the player springs out of the present, and how they wobble on the spring (degrees to the right). */
	private static float jackSpring(float t) {
		if (t < JACK_POP) return 0;
		float a = t - JACK_POP;
		float out = 15 + 6 * (float) Math.exp(-a / 11) * Mth.cos(a * 0.62f);
		if (a < 3) out *= pop(a / 3);
		return out * (1 - ramp(t, 96, 104));
	}

	private static float jackSway(float t) {
		if (t < JACK_POP) return 0;
		float a = t - JACK_POP;
		return 9 * (float) Math.exp(-a / 16) * Mth.sin(a * 0.45f) * (1 - ramp(t, 92, 100));
	}

	/** Hides in a wrapped present that wobbles and hops, then pops the lid and springs out on a spring. */
	private static Clip jackInTheBox() {
		Pose hidden = rest().arms(4, 0, 6).head(6, 0, 0).headFree(0.6f);
		Pose out = rest().arms(-4, 0, 150).head(-10, 0, 0).headFree(0.5f).torso(-4, 0, 0);
		Pose wave = out.copy().rightArm(-4, 0, 128).leftArm(-4, 0, 168);
		return new Clip()
			.at(6, hidden)
			.at(54, hidden)
			.at(JACK_POP - 2, hidden.copy().torso(10, 0, 0).arms(10, 10, 4), Clip.Ease.IN)
			.at(JACK_POP + 3, out, Clip.Ease.SNAP)
			.at(70, wave).at(76, out).at(82, wave).at(88, out)
			.at(96, out.copy().arms(0, 0, 90))
			.at(104, rest().arms(0, 0, 8))
			.at(112, rest().arms(10, 0, 40).head(-6, 0, 0), Clip.Ease.SNAP)
			.at(JACK_END, rest())
			.still(68)
			.layer((t, p) -> {
				float rock = jackRock(t);
				p[Pose.ROOT_ROLL] -= rock;
				p[Pose.MOVE_UP] += jackLift(t) + jackSpring(t);
				float sway = jackSway(t);
				p[Pose.TORSO_ROLL] -= sway;
				p[Pose.HEAD_ROLL] += sway * 0.6f;
			});
	}

	private static final int[] CONFETTI = {0xFFFF4D6D, 0xFFFFD23F, 0xFF3DDC97, 0xFF4CC9F0, 0xFFB388FF, 0xFFFFFFFF};

	private static void jackExtras(Canvas c, float t, float w, int seed) {
		// The present: pops up around the player, wobbles, squashes before the pop, and vanishes at the end.
		float grow = pop(t / 6) * (1 - smooth((t - 104) / 7));
		if (t > 104 && grow < 0.02f) grow = 0;
		float rock = jackRock(t), lift = jackLift(t);
		float squash = t > 52 && t < JACK_POP ? Mth.sin((t - 52) / 8 * Mth.PI) * 0.07f : 0;
		float bounce = t >= JACK_POP && t < JACK_POP + 8 ? Mth.sin((t - JACK_POP) / 8 * Mth.PI) * 0.05f : 0;
		Matrix4f box = new Matrix4f().translate(0, GROUND + lift, 0).rotateZ(rock * RAD).scale(grow * (1 + squash * 0.6f), grow * (1 - squash + bounce), grow * (1 + squash * 0.6f));
		if (grow > 0) c.prop(Anchor.ROOT, EmoteProps.PRESENT, box);
		// The lid sits on top, then flies off spinning and bursts into sparkles.
		if (t < JACK_POP) {
			if (grow > 0) c.prop(Anchor.ROOT, EmoteProps.LID, new Matrix4f(box).translate(0, 36, 0));
		} else if (t < 84) {
			float a = t - JACK_POP;
			float y = 36 + 3.4f * a - 0.13f * a * a, z = -0.9f * a, x = 0.4f * a;
			float shrink = 1 - smooth((t - 78) / 6);
			c.prop(Anchor.ROOT, EmoteProps.LID, new Matrix4f().translate(x, GROUND + y, z).rotateX(-a * 0.16f).rotateZ(a * 0.07f).scale(shrink));
			if (t > 77) burst(c, x, GROUND + y + 2, z, t - 77, 10, 3);
		}
		// Puff of sparkles as the present appears and as it goes.
		if (t < 10) burst(c, 0, GROUND + 18, 0, t, 14, 1);
		if (t > 103 && t < 116) burst(c, 0, GROUND + 18, 0, t - 103, 14, 2);
		// Confetti flying out of the top when it pops.
		if (t >= JACK_POP && t < JACK_POP + 44) {
			float a = t - JACK_POP;
			for (int i = 0, n = EmoteExtras.fx(46); i < n; i++) {
				float ang = rand(i, 61) * Mth.TWO_PI, sp = 0.5f + rand(i, 62) * 0.9f, up = 1.6f + rand(i, 63) * 1.6f;
				float x = Mth.cos(ang) * sp * a * 0.8f, z = Mth.sin(ang) * sp * a * 0.8f;
				float y = 36 + up * a - 0.09f * a * a;
				if (y < 0) continue;
				float fl = 1 - smooth((a - 30) / 14);
				// flutter: confetti is flat, so it flickers as it turns
				float flick = 0.55f + 0.45f * Mth.abs(Mth.sin(a * (0.4f + rand(i, 64)) + i));
				c.bit(x, GROUND + y, z, 0.9f * flick, fade(CONFETTI[i % CONFETTI.length], fl), false);
			}
		}
	}

	/** Sparkles flying out from a point (age in ticks since they started). */
	private static void burst(Canvas c, float x, float y, float z, float age, int n, int salt) {
		float f = age / 12;
		if (f >= 1) return;
		n = EmoteExtras.fx(n);
		for (int i = 0; i < n; i++) {
			float a = rand(i, 70 + salt) * Mth.TWO_PI, b = (rand(i, 80 + salt) - 0.5f) * Mth.PI;
			float r = 2 + 12 * (1 - (1 - f) * (1 - f)) * (0.6f + rand(i, 90 + salt) * 0.6f);
			star(c, x + Mth.cos(a) * Mth.cos(b) * r, y + Mth.sin(b) * r, z + Mth.sin(a) * Mth.cos(b) * r, 0.9f * (1 - f), fade(i % 3 == 0 ? 0xFFFFE27A : 0xFFFFFFFF, 1 - f));
		}
	}

	// ------------------------------------------------------------------ Heavenly Ascension

	private static final float ASCEND_TOP = 16, ASCEND_FROM = 46, ASCEND_LOOP = 80;

	/** Floats up, arms a little out and palms up, chin raised, and hovers in a glow of light. Loops until you move. */
	private static Clip ascension() {
		Pose calm = rest().arms(14, -4, 30).rightLeg(-7, 0, 2).leftLeg(5, 0, 1).head(-7, 0, 0).headFree(0.85f).torso(-3, 0, 0);
		Pose high = calm.copy().up(ASCEND_TOP).arms(16, -4, 36).head(-9, 0, 0);
		Pose drift = high.copy().up(ASCEND_TOP + 1.4f).arms(18, -4, 40).rightLeg(-9, 0, 3).leftLeg(7, 0, 2).head(-8, 0, -2);
		return new Clip()
			.at(10, calm.copy().up(0.5f))
			.at(ASCEND_FROM, high)
			.at(ASCEND_FROM + ASCEND_LOOP / 2, drift)
			.at(ASCEND_FROM + ASCEND_LOOP, high)
			.loopFrom(ASCEND_FROM)
			.still(64);
	}

	private static void ascensionExtras(Canvas c, float t, float w, int seed) {
		float on = Math.min(ramp(t, 4, 24), w);
		if (on <= 0.01f) return;
		float rise = Math.min(1, t / ASCEND_FROM);
		float feet = GROUND + ASCEND_TOP * smooth(rise);
		// The halo: a ring of light floating over the head, tipped back a little so it reads from the front as
		// well as from above, with sparks running round it. On the body (not the head), so it stays level whichever
		// way the head turns; high enough to clear the head when it tilts back.
		float halo = pop(ramp(t, 8, 22)) * Math.min(1, w * 1.5f);
		if (halo > 0.02f) {
			float bob = Mth.sin(t * 0.12f) * 0.4f;
			Matrix4f ring = new Matrix4f().translate(0, 11.8f + bob, -1.5f).rotateX(-58 * RAD).scale(halo);
			c.prop(Anchor.BODY, EmoteProps.HALO, new Matrix4f(ring).rotateZ(t * 0.02f));
			Vector3f q = new Vector3f();
			for (int k = 0; k < 8; k++) {
				float a = t * 0.07f + k * Mth.TWO_PI / 8;
				ring.transformPosition(q.set(Mth.cos(a) * 6.8f, Mth.sin(a) * 6.8f, 0.5f));
				Vector3f p = c.at(Anchor.BODY, q.x, q.y, q.z);
				c.bit(p.x, p.y, p.z, 0.9f * halo, fade(0xFFFFFFFF, 0.9f * on), true);
			}
		}
		// Motes running along a figure of eight behind the back, leaving short trails.
		for (int i = 0, n = EmoteExtras.fx(26); i < n; i++) {
			for (int tail = 0; tail < 3; tail++) {
				float s = t * 0.05f + i * Mth.TWO_PI / 26 - tail * 0.06f;
				float d = 1 + Mth.sin(s) * Mth.sin(s);
				float x = 15 * Mth.cos(s) / d, y = 15 * Mth.sin(s) * Mth.cos(s) / d;
				Vector3f p = c.at(Anchor.BODY, x, -4 + y, -7);
				int col = tail == 0 ? 0xFFE6F7FF : 0xFF3FA2FF;
				c.bit(p.x, p.y, p.z, (0.9f - tail * 0.25f), fade(col, on * (1 - tail * 0.3f)), true);
			}
		}
		// A soft column of light under the feet, rising.
		for (int i = 0, n = EmoteExtras.fx(30); i < n; i++) {
			float a = rand(i, 101) * Mth.TWO_PI, r = rand(i, 102) * 5;
			float f = (rand(i, 103) + t * 0.03f) % 1;
			float y = GROUND + f * (feet - GROUND + 6);
			c.bit(Mth.cos(a) * r, y, Mth.sin(a) * r, 0.7f + rand(i, 104) * 0.5f, fade(0xFF6CC0FF, on * Mth.sin(f * Mth.PI) * 0.8f), true);
		}
		// Light rings spreading over the ground.
		for (int ring = 0; ring < 2; ring++) {
			float f = (t * 0.025f + ring * 0.5f) % 1;
			float r = 3 + f * 14;
			int n = 28;
			for (int k = 0; k < n; k++) {
				float a = k * Mth.TWO_PI / n;
				c.bit(Mth.cos(a) * r, GROUND + 0.4f, Mth.sin(a) * r, 0.8f, fade(0xFF3D9BFF, on * (1 - f) * 0.7f), true);
			}
		}
		// Twinkles in the air around.
		for (int i = 0, n = EmoteExtras.fx(22); i < n; i++) {
			float a = rand(i, 111) * Mth.TWO_PI, r = 8 + rand(i, 112) * 8, y = feet + rand(i, 113) * 36;
			float tw = Mth.sin(t * (0.15f + rand(i, 114) * 0.2f) + i * 2.1f);
			if (tw > 0.3f) star(c, Mth.cos(a) * r, y, Mth.sin(a) * r, (tw - 0.3f) * 1.1f, fade(0xFFFFFFFF, on));
		}
	}

	// ------------------------------------------------------------------ Aura Sit

	private static final float SIT_FROM = 14, SIT_LOOP = 60;

	/** Floats up into a cross-legged sit, hands on the knees, in a swirling aura. Loops until you move. */
	private static Clip auraSit() {
		Pose sit = rest().rightLeg(86, -6, -14).leftLeg(80, -6, -14).up(-1.5f).arms(38, -2, 16).torso(2, 0, 0).head(2, 0, 0).headFree(0.4f).cape(70);
		Pose breathe = sit.copy().up(-0.5f).arms(36, -2, 17).torso(0, 0, 0).head(0, 0, 0).shoulders(0.5f);
		return new Clip()
			.at(6, rest().legs(30, 0, 4).arms(10, 0, 14).up(1), Clip.Ease.OUT)
			.at(SIT_FROM, sit)
			.at(SIT_FROM + SIT_LOOP / 2, breathe)
			.at(SIT_FROM + SIT_LOOP, sit)
			.loopFrom(SIT_FROM)
			.still(40);
	}

	private static void auraSitExtras(Canvas c, float t, float w, int seed) {
		float on = Math.min(ramp(t, 2, 16), w);
		if (on <= 0.01f) return;
		// Three strands winding up around the body.
		for (int k = 0; k < 3; k++) {
			for (int j = 0; j < 16; j++) {
				float f = ((j + t * 0.22f) % 16) / 16f;
				float a = t * 0.09f + k * Mth.TWO_PI / 3 + f * 5.2f;
				float r = 10 - f * 4 + Mth.sin(t * 0.05f + k) * 0.8f;
				float y = GROUND + 4 + f * 34;
				int col = mix(0xFF8A2BE2, 0xFFD06BFF, f);
				c.bit(Mth.cos(a) * r, y, Mth.sin(a) * r, 1.1f - f * 0.5f, fade(col, on * Mth.sin(f * Mth.PI) * 0.95f), true);
			}
		}
		// A glowing ring on the ground below, breathing.
		float pulse = 0.6f + 0.4f * Mth.sin(t * Mth.TWO_PI / 30);
		for (int k = 0; k < 32; k++) {
			float a = k * Mth.TWO_PI / 32 + t * 0.01f;
			c.bit(Mth.cos(a) * 9, GROUND + 0.4f, Mth.sin(a) * 9, 0.8f, fade(0xFFB57BFF, on * pulse * 0.8f), true);
		}
		// Flecks drifting up.
		for (int i = 0, n = EmoteExtras.fx(14); i < n; i++) {
			float f = (rand(i, 121) + t * 0.012f) % 1;
			float a = rand(i, 122) * Mth.TWO_PI + f * 2, r = 4 + rand(i, 123) * 9;
			c.bit(Mth.cos(a) * r, GROUND + 2 + f * 40, Mth.sin(a) * r, 0.55f, fade(0xFFE9D8FF, on * Mth.sin(f * Mth.PI)), true);
		}
	}

	private static int mix(int a, int b, float f) {
		return com.stellarclient.cosmetics.voxel.Voxels.mix(a, b, f);
	}

	// ------------------------------------------------------------------ Paddleball

	private static final float PADDLE_FROM = 10, PADDLE_BEAT = 12, PADDLE_HIGH = 15;

	/** How far into the current bounce (0 at the paddle, going out and back to 1), or -1 before the first hit. */
	private static float paddlePhase(float t) {
		if (t < PADDLE_FROM) return -1;
		return ((t - PADDLE_FROM) % PADDLE_BEAT) / PADDLE_BEAT;
	}

	/** How far the ball is from the paddle's face (pixels). */
	private static float ballOut(float t) {
		float u = paddlePhase(t);
		if (u < 0) return 0;
		return PADDLE_HIGH * 4 * u * (1 - u);
	}

	/** Keeps a ball on a string bouncing off a paddle, the wrist flicking up at each hit. Loops until you move. */
	private static Clip paddleball() {
		Pose ready = rest().rightArm(80, 16, 4).leftArm(-8, 0, 20).torso(3, 0, 0).head(14, 0, 0).headFree(0.7f);
		return new Clip()
			.at(PADDLE_FROM, ready)
			.at(PADDLE_FROM + PADDLE_BEAT * 2, ready.copy().leftArm(-6, 0, 24).head(14, 4, 0))
			.at(PADDLE_FROM + PADDLE_BEAT * 4, ready)
			.loopFrom(PADDLE_FROM)
			.still(PADDLE_FROM + PADDLE_BEAT / 2)
			.layer((t, p) -> {
				float u = paddlePhase(t);
				if (u < 0) return;
				float on = ramp(t, PADDLE_FROM, PADDLE_FROM + 2);
				// the wrist comes up to meet the ball, then drops back
				float flick = u > 0.8f ? (u - 0.8f) / 0.2f : Math.max(0, 1 - u / 0.25f);
				p[Pose.RIGHT_ARM] -= 9 * flick * flick * on;
				// the eyes follow the ball up and down
				p[Pose.HEAD_PITCH] -= ballOut(t) / PADDLE_HIGH * 16 * on;
				p[Pose.MOVE_UP] += 0.3f * flick * on;
			});
	}

	private static void paddleballExtras(Canvas c, float t, float w, int seed) {
		float s = presence(t, w, 6);
		Vector3f hand = EmoteExtras.RIGHT_HAND;
		c.prop(Anchor.RIGHT_ARM, EmoteProps.PADDLE, scaleAbout(new Matrix4f(), hand.x, hand.y, hand.z, s));
		if (s < 0.05f) return;
		float face = 0.5f + 1.25f;
		Vector3f from = c.at(Anchor.RIGHT_ARM, -1, -19.5f * s + hand.y * (1 - s), 0.5f);
		Vector3f ball = c.at(Anchor.RIGHT_ARM, -1, -19.5f * s + hand.y * (1 - s), (face + ballOut(t)) * s);
		c.prop(Anchor.ROOT, EmoteProps.BALL, new Matrix4f().translate(ball).scale(s));
		// The elastic: straight when the ball is far out, sagging when it comes back.
		float sag = 3.2f * (1 - ballOut(t) / PADDLE_HIGH);
		Vector3f prev = from;
		for (int i = 1; i <= 6; i++) {
			float f = i / 6f;
			Vector3f q = new Vector3f(from).lerp(ball, f);
			q.y -= sag * 4 * f * (1 - f);
			c.line(prev, q, 0.28f, 0xFFF3E9D2, false);
			prev = q;
		}
		// A little puff at each hit.
		float u = paddlePhase(t);
		if (u >= 0 && u < 0.25f && !c.still()) {
			float f = u / 0.25f;
			for (int k = 0; k < 4; k++) {
				float a = k * Mth.TWO_PI / 4 + 0.6f;
				Vector3f q = c.at(Anchor.RIGHT_ARM, -1 + Mth.cos(a) * 3 * f, -19.5f + Mth.sin(a) * 3 * f, 1.5f);
				c.bit(q.x, q.y, q.z, 0.6f * (1 - f), fade(0xFFFFFFFF, 1 - f), true);
			}
		}
	}

	// ------------------------------------------------------------------ The Worm

	private static final float WORM_FROM = 15, WORM_LOOP = 24;

	/** Drops to the floor and ripples along it: hips up, chest up, legs up, flat again. Loops until you move. */
	private static Clip worm() {
		Pose flat = rest().lean(90, 0).up(2).arms(172, 0, 10).head(-66, 0, 0).headFree(1).cape(10);
		Pose hips = rest().lean(64, 0).up(2).torso(42, 0, 0).arms(168, 0, 12).head(-50, 0, 0).headFree(1).cape(10);
		Pose chest = rest().lean(90, 0).up(2).torso(-38, 0, 0).arms(122, 0, 10).head(-48, 0, 0).headFree(1).cape(20);
		Pose legs = rest().lean(90, 0).up(2).torso(-8, 0, 0).legs(-26, 0, 2).arms(150, 0, 12).head(-60, 0, 0).headFree(1).cape(10);
		return new Clip()
			.at(5, rest().torso(22, 0, 0).arms(-34, 0, 10).up(-0.8f).head(8, 0, 0))
			.at(11, rest().lean(62, 0).up(3).arms(170, 0, 14).head(-40, 0, 0).headFree(1), Clip.Ease.IN)
			.at(WORM_FROM, flat, Clip.Ease.OUT)
			.at(WORM_FROM + 6, hips)
			.at(WORM_FROM + 12, chest)
			.at(WORM_FROM + 18, legs)
			.at(WORM_FROM + WORM_LOOP, flat)
			.loopFrom(WORM_FROM)
			.still(WORM_FROM + 12);
	}

	private static void wormExtras(Canvas c, float t, float w, int seed) {
		if (c.still() || t < 13) return;
		// Dust where the body slaps the floor: landing, and the chest coming down each ripple.
		float landing = t - 14;
		float beat = t < WORM_FROM ? -1 : (t - WORM_FROM) % WORM_LOOP - 18;
		puff(c, 0, 18, landing, 10, 1);
		puff(c, 0, 13, beat, 7, 2);
	}

	/** A little cloud of dust kicked up on the ground at (x, z), age ticks after it started. */
	private static void puff(Canvas c, float x, float z, float age, int n, int salt) {
		if (age < 0 || age > 10) return;
		float f = age / 10;
		n = EmoteExtras.fx(n);
		for (int i = 0; i < n; i++) {
			float a = rand(i, 130 + salt) * Mth.TWO_PI, r = (3 + 6 * rand(i, 140 + salt)) * (1 - (1 - f) * (1 - f));
			c.bit(x + Mth.cos(a) * r, GROUND + 0.6f + f * 2.5f * rand(i, 150 + salt), z + Mth.sin(a) * r, 1.4f - f * 0.6f, fade(0xFFD8CCB6, (1 - f) * 0.7f), false);
		}
	}

	// ------------------------------------------------------------------ Touching Grass

	private static final float PAT_FROM = 22, PAT_TO = 70, PAT_BEAT = 12;
	/** Where the tuft of grass grows: in front, a little to the right where the right hand can reach it. */
	private static final float GRASS_X = -2.5f, GRASS_Z = 9.5f;

	/** How far the hand is pressed down into the grass (0 to 1) in the middle of a pat. */
	private static float patDown(float t) {
		if (t < PAT_FROM || t > PAT_TO) return 0;
		float u = ((t - PAT_FROM) % PAT_BEAT) / PAT_BEAT;
		return u < 0.3f ? smooth(u / 0.3f) : 1 - smooth((u - 0.3f) / 0.45f);
	}

	/** Kneels, gently pats a tuft of grass that sprouts in front, then sits back with a long relieved breath out. */
	private static Clip touchGrass() {
		Pose kneel = rest().legs(-78, 0, 4).up(-7.5f).torso(30, 0, 0).rightArm(84, 14, 2).leftArm(30, 0, 10).head(18, 0, 0).headFree(0.8f).cape(30);
		Pose inhale = kneel.copy().torso(10, 0, 0).rightArm(30, 0, 8).leftArm(14, 0, 8).head(-18, 0, 0).shoulders(1.5f);
		Pose exhale = kneel.copy().torso(16, 0, 0).rightArm(24, 0, 8).leftArm(18, 0, 8).head(8, 0, -6).shoulders(-0.3f);
		return new Clip()
			.at(6, rest().torso(16, 0, 0).legs(-30, 0, 2).up(-2.5f).arms(20, 0, 10).head(10, 0, 0))
			.at(14, kneel, Clip.Ease.OUT)
			.at(PAT_TO + 4, kneel)
			.at(84, inhale)
			.at(94, exhale, Clip.Ease.OUT)
			.at(104, exhale)
			.at(114, rest().arms(4, 0, 6))
			.at(120, rest())
			.still(PAT_FROM + PAT_BEAT * 1 + 3)
			.layer((t, p) -> {
				float d = patDown(t);
				p[Pose.RIGHT_ARM] += 16 * d;
				p[Pose.TORSO_PITCH] += 2 * d;
				p[Pose.HEAD_PITCH] += 3 * d;
			});
	}

	private static void grassExtras(Canvas c, float t, float w, int seed) {
		float grow = (1 - (1 - ramp(t, 10, 20)) * (1 - ramp(t, 10, 20))) * (1 - ramp(t, 108, 118));
		if (grow <= 0.01f) return;
		float d = patDown(t);
		float u = t < PAT_FROM || t > PAT_TO + PAT_BEAT ? 1 : ((t - PAT_FROM) % PAT_BEAT) / PAT_BEAT;
		// after each pat the blades spring back and wave a little
		float wave = (1 - smooth(u)) * Mth.sin(u * 14) * 0.25f;
		Matrix4f m = new Matrix4f().translate(GRASS_X, GROUND, GRASS_Z).scale(grow, grow * (1 - 0.32f * d), grow);
		m.m10(wave * 0.6f).m12(wave * 0.3f);
		c.prop(Anchor.ROOT, EmoteProps.GRASS, m);
		if (c.still()) return;
		// A few bits of grass hop up at each pat.
		if (t >= PAT_FROM && t <= PAT_TO + PAT_BEAT && u > 0.25f && u < 0.75f) {
			float f = (u - 0.25f) / 0.5f;
			int round = (int) ((t - PAT_FROM) / PAT_BEAT);
			for (int i = 0; i < 3; i++) {
				float a = rand(i + round * 3, 161) * Mth.TWO_PI, r = 1.5f + 3 * f;
				float y = 5 + 5 * f - 7 * f * f;
				c.bit(GRASS_X + Mth.cos(a) * r, GROUND + y, GRASS_Z + Mth.sin(a) * r, 0.6f, fade(0xFF6CC03E, 1 - f), false);
			}
		}
		// The relieved breath out: a soft puff from the mouth.
		if (t > 92 && t < 112) {
			float a = t - 92;
			for (int i = 0; i < 7; i++) {
				float f = (a - i * 1.2f) / 12;
				if (f < 0 || f > 1) continue;
				Vector3f p = c.at(Anchor.HEAD, (rand(i, 171) - 0.5f) * 2 * f, 2 + 3 * f, 4.6f + 6 * f);
				c.bit(p.x, p.y, p.z, 1 + 1.6f * f, fade(0xFFFFFFFF, (1 - f) * 0.55f), false);
			}
		}
	}

	// ------------------------------------------------------------------ Rock Paper Scissors

	private static final float RPS_THROW = 38;

	/** Three shakes of the fist, then the throw: rock, paper or scissors (from the seed, so everyone sees the same). */
	private static Clip rockPaperScissors() {
		Pose up = rest().rightArm(104, 8, 6).leftArm(-8, 0, 24).torso(-2, 0, 0).head(-4, 0, 0).headFree(0.5f);
		Pose down = up.copy().rightArm(64, 8, 6).torso(3, 0, 0).head(4, 0, 0);
		Pose thrown = rest().rightArm(90, 4, 2).leftArm(-10, 0, 26).torso(7, -10, 0).head(6, 8, 0).headFree(0.5f).rightLeg(8, 0, 2).leftLeg(-6, 0, 2);
		return new Clip()
			.at(6, down)
			.at(10, up, Clip.Ease.OUT).at(15, down, Clip.Ease.IN)
			.at(20, up, Clip.Ease.OUT).at(25, down, Clip.Ease.IN)
			.at(30, up, Clip.Ease.OUT).at(35, down, Clip.Ease.IN)
			.at(RPS_THROW + 3, thrown, Clip.Ease.SNAP)
			.at(64, thrown.copy().head(4, 4, 0))
			.at(74, rest())
			.still(54);
	}

	private static final float BADGE_X = -13, BADGE_Y = 7;
	private static final Prop[] THROWN ={EmoteProps.GLOVE_ROCK, EmoteProps.GLOVE_PAPER, EmoteProps.GLOVE_SCISSORS};
	private static final Prop[] BADGES = {EmoteProps.BADGE_ROCK, EmoteProps.BADGE_PAPER, EmoteProps.BADGE_SCISSORS};

	/** Which throw a seed makes: 0 rock, 1 paper, 2 scissors. */
	static int rpsThrow(int seed) {
		return Math.floorMod(seed, 3);
	}

	private static void rpsExtras(Canvas c, float t, float w, int seed) {
		int pick = rpsThrow(seed);
		float s = presence(t, w, 5);
		Vector3f hand = EmoteExtras.RIGHT_HAND;
		boolean shown = t >= RPS_THROW;
		float punch = shown ? 1 + 0.35f * Mth.sin(Math.min(1, (t - RPS_THROW) / 6) * Mth.PI) : 1;
		Prop glove = shown ? THROWN[pick] : EmoteProps.GLOVE_ROCK;
		c.prop(Anchor.RIGHT_ARM, glove, scaleAbout(new Matrix4f(), hand.x, hand.y, hand.z, s * punch));
		// A tick of light at the bottom of each shake: one, two, three.
		if (!c.still()) {
			for (float beat : new float[] {15, 25, 35}) {
				float f = (t - beat) / 6;
				if (f < 0 || f > 1) continue;
				Vector3f p = c.at(Anchor.RIGHT_ARM, hand.x, hand.y - 3, hand.z);
				for (int k = 0; k < 5; k++) {
					float a = k * Mth.TWO_PI / 5;
					c.bit(p.x + Mth.cos(a) * 3 * f, p.y + Mth.sin(a) * 3 * f, p.z, 0.6f * (1 - f), fade(0xFFFFFFFF, 1 - f), true);
				}
			}
		}
		if (!shown) return;
		// The throw, big, above the head: it pops up, bobs and turns a little so it reads from any side.
		float a = t - RPS_THROW;
		float b = pop(Math.min(1, a / 6)) * Math.min(1, w * 1.4f) * (1 - smooth((t - 66) / 6));
		if (b > 0.02f) {
			float bob = Mth.sin(a * 0.18f) * 0.8f;
			// beside the head on the throwing side, clear of the name tag
			Matrix4f m = new Matrix4f().translate(BADGE_X, BADGE_Y + bob, 0).rotateY(Mth.sin(a * 0.09f) * 0.55f).scale(b * 1.25f);
			c.prop(Anchor.ROOT, BADGES[pick], m);
			for (int k = 0; k < 10; k++) {
				float ang = k * Mth.TWO_PI / 10 + a * 0.05f;
				c.bit(BADGE_X + Mth.cos(ang) * 7 * b, BADGE_Y + bob + Mth.sin(ang) * 7 * b, 0, 0.6f * b, fade(0xFFFFE27A, 0.85f), true);
			}
		}
		if (a < 12 && !c.still()) burst(c, BADGE_X, BADGE_Y, 0, a, 12, 5);
	}

	// ------------------------------------------------------------------ Kingly Aura

	private static final float KING_RELEASE = 24, KING_END = 96;

	/** Gathers itself, then stands tall and lets out crackling waves of pressure that crack the ground. */
	private static Clip kinglyAura() {
		Pose gather = rest().torso(9, 0, 0).head(8, 0, 0).headFree(0.6f).arms(12, 22, 4).legs(0, 0, 6).up(-0.6f).shoulders(0.7f);
		Pose stand = rest().torso(-7, 0, 0).head(-11, 0, 0).headFree(0.55f).arms(-16, -6, 26).legs(0, 6, 9).cape(30);
		Pose breathe = stand.copy().torso(-8, 0, 0).arms(-18, -6, 28).head(-12, 0, 0).shoulders(0.3f);
		return new Clip()
			.at(8, gather)
			.at(KING_RELEASE - 2, gather.copy().torso(11, 0, 0).up(-0.9f))
			.at(KING_RELEASE + 3, stand, Clip.Ease.SNAP)
			.at(50, breathe)
			.at(72, stand)
			.at(86, rest().arms(-4, 0, 8))
			.at(KING_END, rest())
			.still(34)
			.layer((t, p) -> {
				// a tremble that builds while gathering, then the body thrums with each wave
				if (t > 6 && t < KING_RELEASE) {
					float k = (t - 6) / (KING_RELEASE - 6);
					p[Pose.RIGHT_ARM + 1] += Mth.sin(t * 3.1f) * 2.2f * k;
					p[Pose.LEFT_ARM + 1] += Mth.sin(t * 2.7f) * 2.2f * k;
					p[Pose.TORSO_ROLL] += Mth.sin(t * 3.9f) * 1.0f * k;
				}
				for (int i = 0; i < 4; i++) {
					float a = t - (KING_RELEASE + i * 8);
					if (a > 0 && a < 4) p[Pose.MOVE_UP] -= 0.35f * Mth.sin(a / 4 * Mth.PI);
				}
			});
	}

	private static void kinglyExtras(Canvas c, float t, float w, int seed) {
		float end = 1 - ramp(t, 78, 94);
		float on = Math.min(end, w);
		// Gathering: dark motes drawn in towards the body.
		if (t < KING_RELEASE + 2) {
			for (int i = 0, n = EmoteExtras.fx(24); i < n; i++) {
				float f = (rand(i, 201) + t * 0.06f) % 1;
				float a = rand(i, 202) * Mth.TWO_PI, r = 18 * (1 - f) + 2;
				float y = GROUND + 4 + rand(i, 203) * 26;
				c.bit(Mth.cos(a) * r, y, Mth.sin(a) * r, 0.8f, fade(i % 3 == 0 ? 0xFFFF2E2E : 0xFF1A0306, ramp(t, 2, 10) * Mth.sin(f * Mth.PI) * 0.9f), i % 3 == 0);
			}
		}
		if (t < KING_RELEASE) return;
		// Waves of pressure rolling out over the ground.
		for (int wv = 0; wv < 4; wv++) {
			float a = t - (KING_RELEASE + wv * 8);
			if (a < 0 || a > 26) continue;
			float f = a / 26, r = 3 + 58 * (1 - (1 - f) * (1 - f));
			int n = 56;
			for (int k = 0; k < n; k++) {
				float ang = k * Mth.TWO_PI / n + wv * 0.3f;
				float jit = (rand(k + wv * 64 + (int) (a / 2) * 7, 211) - 0.5f) * 1.6f;
				float x = Mth.cos(ang) * (r + jit), z = Mth.sin(ang) * (r + jit);
				c.bit(x, GROUND + 0.5f + (k % 2) * 0.8f, z, 1.5f - f * 0.6f, fade(0xFF120204, (1 - f) * 0.75f), false);
				if (k % 2 == 0) c.bit(x, GROUND + 1.6f, z, 0.9f, fade(0xFFFF2A22, (1 - f) * 0.95f), true);
			}
			// a fainter ring at chest height, as if the air itself is pushed
			for (int k = 0; k < 36; k++) {
				float ang = k * Mth.TWO_PI / 36;
				float rr = r * 0.7f;
				c.bit(Mth.cos(ang) * rr, -10 + Mth.sin(ang * 3 + a) * 1.5f, Mth.sin(ang) * rr, 0.8f, fade(0xFFFF4A3A, (1 - f) * 0.35f), true);
			}
		}
		// Cracks running out from the feet, glowing red inside.
		float grow = ramp(t, KING_RELEASE, KING_RELEASE + 5);
		for (int k = 0; k < 9; k++) {
			float ang = k * Mth.TWO_PI / 9 + (rand(k, 221) - 0.5f) * 0.5f;
			float len = (12 + rand(k, 222) * 12) * grow;
			Vector3f prev = new Vector3f(Mth.cos(ang) * 3, GROUND + 0.06f, Mth.sin(ang) * 3);
			for (int j = 1; j <= 5; j++) {
				float d = 3 + len * j / 5f;
				float side = (rand(k * 8 + j, 223) - 0.5f) * 4;
				Vector3f q = new Vector3f(Mth.cos(ang) * d - Mth.sin(ang) * side, GROUND + 0.06f, Mth.sin(ang) * d + Mth.cos(ang) * side);
				float thin = 1 - j / 6f;
				c.line(prev, q, 1.1f * thin + 0.2f, fade(0xFF0D0205, 0.92f * end), false);
				float flick = 0.6f + 0.4f * Mth.sin(t * 1.7f + k * 2 + j);
				c.line(new Vector3f(prev).add(0, 0.12f, 0), new Vector3f(q).add(0, 0.12f, 0), 0.4f * thin + 0.1f, fade(0xFFFF3B2E, flick * end), true);
				prev = q;
			}
		}
		// Crackling arcs around the body, a new shape every two ticks.
		int frame = (int) (t / 2);
		for (int arc = 0; arc < 3; arc++) {
			if (t > 80) break;
			float a0 = rand(frame * 3 + arc, 231) * Mth.TWO_PI, h0 = GROUND + 4 + rand(frame * 3 + arc, 232) * 26;
			Vector3f prev = new Vector3f(Mth.cos(a0) * 11, h0, Mth.sin(a0) * 11);
			for (int j = 1; j <= 4; j++) {
				float aj = a0 + j * 0.35f, hj = h0 + (rand(frame * 11 + arc * 5 + j, 233) - 0.4f) * 7;
				float rj = 10 + rand(frame * 13 + arc * 5 + j, 234) * 4;
				Vector3f q = new Vector3f(Mth.cos(aj) * rj, hj, Mth.sin(aj) * rj);
				c.line(prev, q, 0.35f, fade(0xFFFF3030, on), true);
				c.line(prev, q, 0.15f, fade(0xFFFFE0D0, on), true);
				prev = q;
			}
		}
		// Stones lifted off the ground by the pressure, trembling, then falling back.
		for (int i = 0, n = EmoteExtras.fx(18); i < n; i++) {
			float a = rand(i, 241) * Mth.TWO_PI, r = 6 + rand(i, 242) * 12;
			float lift = ramp(t, KING_RELEASE + 2 + i * 0.5f, KING_RELEASE + 14 + i * 0.5f) * (3 + rand(i, 243) * 9);
			float drop = ramp(t, 80, 86);
			float y = GROUND + 0.5f + lift * (1 - drop * drop) + Mth.sin(t * 2.3f + i) * 0.2f;
			c.bit(Mth.cos(a) * r, y, Mth.sin(a) * r, 0.7f + rand(i, 244) * 0.7f, i % 4 == 0 ? 0xFF3A2A28 : 0xFF57504D, false);
		}
		// Dark flames licking up from the feet.
		for (int i = 0, n = EmoteExtras.fx(26); i < n; i++) {
			float f = (rand(i, 251) + t * 0.05f) % 1;
			float a = rand(i, 252) * Mth.TWO_PI, r = 3 + rand(i, 253) * 5 * (1 - f);
			c.bit(Mth.cos(a) * r, GROUND + f * 30, Mth.sin(a) * r, 1.4f * (1 - f) + 0.3f, fade(i % 2 == 0 ? 0xFF1A0306 : 0xFF6E0A12, on * Mth.sin(f * Mth.PI) * 0.7f),
				false);
		}
	}

	// ------------------------------------------------------------------ Beast Slide

	/** A smooth slide to one side and back to the other, the arms swinging across. Loops until you move. */
	private static Clip beastSlide() {
		Pose centre = rest().up(-2).torso(14, 0, 0).arms(30, 0, 20).legs(0, 0, 5).head(6, 0, 0);
		Pose right = rest().move(5, 0.4f, 0).lean(0, -7).torso(4, -20, -8).head(0, 22, 6)
			.rightArm(-40, 0, 48).leftArm(72, 30, 12).rightLeg(0, 8, 24).leftLeg(0, 0, -6);
		Pose rightFar = right.copy().move(6, 0.2f, 0).rightArm(-46, 0, 58).leftArm(80, 34, 10).head(2, 24, 6);
		return new Clip()
			.at(0, centre)
			.at(8, right, Clip.Ease.OUT).at(12, rightFar)
			.at(20, centre, Clip.Ease.SMOOTH)
			.at(28, right.mirror(), Clip.Ease.OUT).at(32, rightFar.mirror())
			.at(40, centre, Clip.Ease.SMOOTH)
			.loopFrom(0)
			.still(10);
	}

	private static void slideExtras(Canvas c, float t, float w, int seed) {
		if (c.still()) return;
		float u = t % 40;
		// dust from the trailing foot as it glides
		if (u < 12) puff(c, 2.5f, 0, u - 2, 5, 3);
		else if (u >= 20 && u < 32) puff(c, -2.5f, 0, u - 22, 5, 4);
	}

	// ------------------------------------------------------------------ Shuffle Line

	/**
	 * A line-dance shuffle: step right and close, step left and close, kick, then hop a quarter turn to the left.
	 * Four of those face all four ways and come back round, then it goes again until you move.
	 */
	private static Clip shuffleLine() {
		Clip clip = new Clip();
		for (int k = 0; k < 4; k++) {
			float yaw = -90 * k, at = k * 32;
			Pose home = rest().arms(10, 0, 14).spin(yaw);
			if (k == 0) clip.at(0, home);
			clip.at(at + 4, step(2.6f, yaw).rightLeg(0, 4, 13).leftLeg(0, 0, -2).torso(2, 0, 4).arms(24, -8, 22).up(-0.4f), Clip.Ease.OUT);
			clip.at(at + 8, step(2.6f, yaw).arms(42, 32, 4).up(0.3f).head(4, 0, 0));
			clip.at(at + 12, step(-2.6f, yaw).leftLeg(0, 4, 13).rightLeg(0, 0, -2).torso(2, 0, -4).arms(24, -8, 22).up(-0.4f), Clip.Ease.OUT);
			clip.at(at + 16, step(-2.6f, yaw).arms(42, 32, 4).up(0.3f).head(4, 0, 0));
			clip.at(at + 20, step(0, yaw).rightLeg(-18, 0, 2).torso(4, 0, 0).arms(-10, 0, 18).up(-0.5f));
			clip.at(at + 24, step(0, yaw).rightLeg(66, 0, 3).leftLeg(-6, 0, 0).torso(-7, 0, 0).arms(-24, 0, 26).head(-4, 0, 0).up(0.4f), Clip.Ease.SNAP);
			clip.at(at + 28, step(0, yaw - 55).up(1.8f).arms(20, 0, 34).legs(0, 0, 3).head(-3, 0, 0), Clip.Ease.OUT);
			clip.at(at + 32, rest().arms(10, 0, 14).spin(yaw - 90), Clip.Ease.IN);
		}
		return clip.loopFrom(0).still(24);
	}

	/** Standing a step to the right (pixels) of where the dance started, facing yaw degrees from there. */
	private static Pose step(float right, float yaw) {
		float a = yaw * RAD;
		return rest().spin(yaw).move(right * Mth.cos(a), 0, -right * Mth.sin(a));
	}

	// ------------------------------------------------------------------ Bullet Dodge

	private static final float DODGE_FROM = 12, DODGE_TO = 80;

	/** Bends back in slow motion, arms wheeling, as shots streak past just overhead; then snaps back up. */
	private static Clip bulletDodge() {
		Pose ready = rest().legs(0, 6, 7).arms(14, 0, 14).head(2, 0, 0).torso(4, 0, 0).up(-0.4f);
		Pose back = rest().lean(-26, 0).torso(-58, 0, 0).head(-30, 0, 0).headFree(1).rightLeg(14, 0, 6).leftLeg(-4, 0, 6).cape(-20);
		Pose deeper = back.copy().lean(-30, 0).torso(-64, 0, 0).head(-34, 0, 0);
		return new Clip()
			.at(8, ready)
			.at(34, back)
			.at(56, deeper)
			.at(DODGE_TO, back)
			.at(88, ready.copy().up(0), Clip.Ease.OUT)
			.at(96, ready.copy().head(4, 10, 0))
			.at(106, rest())
			.still(50)
			.layer((t, p) -> {
				// Both arms wheel slowly round, half a turn apart.
				float on = ramp(t, DODGE_FROM, DODGE_FROM + 10) * (1 - ramp(t, DODGE_TO, DODGE_TO + 8));
				if (on <= 0) return;
				float a = 40 + (t - DODGE_FROM) * 6.5f;
				p[Pose.RIGHT_ARM] += (near(-a, p[Pose.RIGHT_ARM]) - p[Pose.RIGHT_ARM]) * on;
				p[Pose.RIGHT_ARM + 2] += (30 - p[Pose.RIGHT_ARM + 2]) * on;
				p[Pose.LEFT_ARM] += (near(-(a + 180), p[Pose.LEFT_ARM]) - p[Pose.LEFT_ARM]) * on;
				p[Pose.LEFT_ARM + 2] += (-30 - p[Pose.LEFT_ARM + 2]) * on;
			});
	}

	/** The same angle (degrees) as a, give or take whole turns, closest to b: so blending from b never spins the long way. */
	private static float near(float a, float b) {
		return b + Mth.wrapDegrees(a - b);
	}

	private static final float[][] SHOTS ={{-3, -2, 26}, {4, 2, 35}, {1, -6, 44}, {-6, 4, 53}, {6, 0, 62}};

	private static void dodgeExtras(Canvas c, float t, float w, int seed) {
		float on = Math.min(1, w * 1.2f);
		for (float[] shot : SHOTS) {
			float a = t - shot[2];
			float z = 58 - a * 2.3f;
			if (z > 58 || z < -70) continue;
			float x = shot[0], y = shot[1];
			// the slug, glowing brass
			c.line(new Vector3f(x, y, z), new Vector3f(x, y, z + 2.6f), 1.6f, fade(0xFFFFC14A, on), true);
			c.bit(x, y, z - 0.3f, 0.8f, fade(0xFFFFF4D0, on), true);
			// its trail, thinning and fading behind it
			float tail = Math.min(30, 58 - z);
			for (int i = 0; i < 6; i++) {
				float z0 = z + 2.6f + tail * i / 6f, z1 = z + 2.6f + tail * (i + 1) / 6f;
				float f = i / 6f;
				c.line(new Vector3f(x, y, z0), new Vector3f(x, y, z1), 1.1f * (1 - f) + 0.15f, fade(0xFFFFF0C8, on * (1 - f) * 0.8f), true);
			}
			// rings of disturbed air left behind it
			for (int r = 1; r <= 3; r++) {
				float rz = z + 2.6f + r * 9;
				if (rz > 58) continue;
				float f = r / 4f, rad = 1.2f + r * 1.1f;
				for (int k = 0; k < 14; k++) {
					float ang = k * Mth.TWO_PI / 14;
					c.bit(x + Mth.cos(ang) * rad, y + Mth.sin(ang) * rad, rz, 0.45f, fade(0xFFFFFFFF, on * (1 - f) * 0.45f), false);
				}
			}
		}
		// Dust hanging in the air, barely moving: time has slowed down.
		float slow = ramp(t, DODGE_FROM, DODGE_FROM + 10) * (1 - ramp(t, DODGE_TO, DODGE_TO + 10));
		if (slow > 0.01f && !c.still()) {
			for (int i = 0, n = EmoteExtras.fx(26); i < n; i++) {
				float x = (rand(i, 261) - 0.5f) * 40, y = GROUND + 4 + rand(i, 262) * 34, z = (rand(i, 263) - 0.5f) * 40 + t * 0.04f;
				c.bit(x, y, z, 0.45f, fade(0xFFE8F4FF, slow * 0.7f), false);
			}
		}
	}
}
