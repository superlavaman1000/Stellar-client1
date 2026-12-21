package com.stellarclient.emotes;

import static com.stellarclient.emotes.EmoteStage.ADD;
import static com.stellarclient.emotes.EmoteStage.GLOW;
import static com.stellarclient.emotes.EmoteStage.LIT;
import static com.stellarclient.emotes.EmoteStage.alpha;
import static com.stellarclient.emotes.EmoteStage.frac;
import static com.stellarclient.emotes.EmoteStage.ramp;
import static com.stellarclient.emotes.EmoteStage.rand;
import static com.stellarclient.emotes.EmoteStage.window;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.voxel.Voxels;
import com.stellarclient.emotes.ShowModels.Piece;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * What the emotes with props draw around the player (see {@link EmoteStage} for the frames and drawing, and
 * {@link ShowClips} for the animations they keep time with). All of it is worked out from the emote's time,
 * so a looping emote's effects loop with it.
 */
final class ShowProps {
	/** Draws an emote's props for one frame. */
	@FunctionalInterface
	interface Prop {
		void draw(EmoteStage s);
	}

	private static final Map<Cosmetic, Prop> PROPS = new EnumMap<>(Cosmetic.class);
	private static final float PI = (float) Math.PI;

	static {
		PROPS.put(Cosmetic.EMOTE_SHADOW_SUMMON, ShowProps::shadowSummon);
		PROPS.put(Cosmetic.EMOTE_POWER_SURGE, ShowProps::powerSurge);
		PROPS.put(Cosmetic.EMOTE_JACKPOT_DANCE, ShowProps::jackpot);
		PROPS.put(Cosmetic.EMOTE_SHADOW_CLONES, ShowProps::shadowClones);
		PROPS.put(Cosmetic.EMOTE_SUN_GOD_LAUGH, ShowProps::sunGod);
		PROPS.put(Cosmetic.EMOTE_DRAGON_RIDE, ShowProps::dragonRide);
		PROPS.put(Cosmetic.EMOTE_SPACESHIP_RIDE, ShowProps::spaceship);
		PROPS.put(Cosmetic.EMOTE_DOOMSCROLLING, ShowProps::doomscrolling);
		PROPS.put(Cosmetic.EMOTE_POPCORN, ShowProps::popcorn);
	}

	private ShowProps() {
	}

	/** The emote's props, or null if it has none (or they're still being built). */
	static Prop of(Cosmetic c) {
		return of(c, false);
	}

	/** The same, waiting for the props to be built if they aren't yet (for pictures). */
	static Prop of(Cosmetic c, boolean wait) {
		Prop p = PROPS.get(c);
		if (p == null) return null;
		if (wait) ShowModels.await();
		return ShowModels.ready() ? p : null;
	}

	static boolean has(Cosmetic c) {
		return PROPS.containsKey(c);
	}

	private static float smooth(float f) {
		f = Math.max(0, Math.min(1, f));
		return f * f * (3 - 2 * f);
	}

	/** Grows past full size and settles back: something popping into being. */
	private static float pop(float f) {
		if (f <= 0) return 0;
		if (f >= 1) return 1;
		float u = f - 1;
		return 1 + u * u * (2.6f * u + 1.6f);
	}

	// ------------------------------------------------------------------ shared effects

	/**
	 * A puff of smoke: cubes bursting out from a point and drifting up, growing and fading. age is ticks since
	 * it went off; it lasts life ticks. Positions in pixels in the batch's frame.
	 */
	private static void puff(EmoteStage.Batch b, float x, float y, float z, float age, float life, int count, float reach, int colour, int salt) {
		if (age < 0 || age > life) return;
		float f = age / life;
		float spread = 1 - (1 - f) * (1 - f) * (1 - f);
		count = EmoteExtras.fx(count);
		for (int i = 0; i < count; i++) {
			float a = rand(i, salt) * PI * 2, up = rand(i, salt + 1) * 1.3f - 0.3f;
			float d = (0.35f + rand(i, salt + 2) * 0.65f) * reach * spread;
			float px = x + Mth.cos(a) * d, pz = z + Mth.sin(a) * d, py = y + up * d * 0.7f + f * 4;
			float size = (0.8f + rand(i, salt + 3) * 0.9f) * (0.7f + f * 1.6f);
			int c = Voxels.shade(colour, 0.85f + rand(i, salt + 4) * 0.25f);
			b.cube(px, py, pz, size, rand(i, salt + 5) * 3 + f, rand(i, salt + 6) * 3, alpha(c, (float) Math.pow(1 - f, 1.4) * 0.9f));
		}
	}

	/** A thin ring lying on the ground (y), radius r, for shock waves and drum beats: short pieces laid end to end round it. */
	private static void ring(EmoteStage.Batch b, float x, float y, float z, float r, float width, int argb) {
		int n = Math.max(16, (int) (r * 1.2f));
		float half = PI * r / n * 1.04f;
		org.joml.Matrix4f m = new org.joml.Matrix4f();
		for (int i = 0; i < n; i++) {
			float a = i * PI * 2 / n;
			m.translation(x + Mth.cos(a) * r, y, z + Mth.sin(a) * r).rotateY(-(a + PI / 2));
			b.shape(m, -half, 0, -width / 2, half, 0.08f, width / 2, argb);
		}
	}

	// ------------------------------------------------------------------ Shadow Summon

	private static void shadowSummon(EmoteStage s) {
		float t = s.clipTime();
		float pool = window(t, 12, 26, ShowClips.SUMMON_GONE - 8, ShowClips.SUMMON_GONE + 6) * Math.min(1, s.w * 1.5f);
		if (pool <= 0) return;
		float bx = 0, bz = -17;
		s.ground();
		// in the wardrobe's little window the beast would fill it: a smaller one, about your feet
		if (s.menu()) s.at(0, -24, 0).scale(0.55f).at(0, 24, -6);
		// The pool of shadow it rises from: a ragged dark disc on the ground, its edge rippling.
		EmoteStage.Batch ground = s.batch(LIT);
		float r = 21 * smooth(pool);
		for (int gx = -12; gx <= 12; gx++)
			for (int gz = -12; gz <= 12; gz++) {
				float cx = bx + gx * 2, cz = bz + gz * 2 * 0.8f;
				float d = (float) Math.hypot(gx * 2, gz * 2);
				float a = (float) Math.atan2(gz, gx);
				float edge = r * (0.86f + 0.14f * Mth.sin(a * 5 + t * 0.15f) + 0.06f * Mth.sin(a * 9 - t * 0.2f));
				if (d > edge) continue;
				float inner = d / Math.max(1, edge);
				int c = Voxels.mix(0xFF06040B, 0xFF2A1A45, inner * inner);
				ground.box(cx - 1, -23.95f, cz - 0.8f, cx + 1, -23.9f + (1 - inner) * 0.04f, cz + 0.8f, alpha(c, 0.92f - 0.3f * inner * inner));
			}
		s.draw(ground);

		// The beast: rises out of the pool, leans in over the summoner, and sinks back.
		float rise = ramp(t, ShowClips.SUMMON_RISE, ShowClips.SUMMON_UP) * (1 - ramp(t, ShowClips.SUMMON_SINK, ShowClips.SUMMON_GONE));
		float loom = window(t, ShowClips.SUMMON_UP - 4, 62, 86, ShowClips.SUMMON_SINK + 4);
		if (rise > 0.001f) {
			s.ps.pushPose();
			float sink = (1 - rise) * 60;
			s.at(bx, -24 - sink, bz);
			if (s.preview) {
				// no ground to hide it in a menu: it grows out of the pool instead
				s.at(0, sink, 0).scale(0.15f + 0.85f * rise);
			}
			float breathe = Mth.sin(t * 0.2f);
			s.turn(0, 9 * loom + 1.5f * breathe, 0);
			float a = s.preview ? Math.min(1, rise * 1.5f) : 1;
			s.mesh(ShowModels.mesh(Piece.BEAST), a * s.w);
			for (int side = -1; side <= 1; side += 2) {
				s.ps.pushPose();
				s.at(side * 12, 35, -1);
				// arms hang, then reach forward round the summoner as it looms
				s.turn(-side * 8 * loom, -30 * loom - 10 - breathe * 2 * side, side * (10 + 6 * loom));
				s.mesh(ShowModels.mesh(side < 0 ? Piece.BEAST_ARM_R : Piece.BEAST_ARM_L), a * s.w);
				s.ps.popPose();
			}
			// The wheel over its head: turning slowly, and clicking round an eighth with a jolt now and then.
			s.ps.pushPose();
			s.at(0, 65 + Mth.sin(t * 0.13f) * 0.6f, -1);
			float clicks = ramp(t, 62, 65) + ramp(t, 78, 81);
			float jolt = Mth.sin(Math.min(1, Math.max(0, (t - 62) / 3)) * PI) + Mth.sin(Math.min(1, Math.max(0, (t - 78) / 3)) * PI);
			s.at(0, jolt * 0.8f, 0);
			s.turn(0, 0, t * 0.6f + clicks * 45);
			s.mesh(ShowModels.mesh(Piece.WHEEL), a * s.w);
			s.ps.popPose();
			s.ps.popPose();
		}

		// Shadow rising off the pool and the beast like smoke, and a few violet motes.
		EmoteStage.Batch smoke = s.batch(LIT);
		EmoteStage.Batch motes = s.batch(ADD);
		int n = EmoteExtras.fx(34);
		for (int i = 0; i < n; i++) {
			float life = frac(t / (22 + rand(i, 1) * 14) + rand(i, 2));
			float a = rand(i, 3) * PI * 2, d = (0.2f + rand(i, 4) * 0.8f) * 18 * smooth(pool);
			float x = bx + Mth.cos(a) * d + Mth.sin(t * 0.07f + i) * 1.5f, z = bz + Mth.sin(a) * d * 0.8f;
			float y = -24 + life * (14 + 40 * rise * rand(i, 5));
			float size = (0.7f + life * 1.8f) * (0.7f + rand(i, 6) * 0.6f);
			float fade = Math.min(1, life * 5) * (1 - life) * pool;
			smoke.cube(x, y, z, size, life * 2 + i, rand(i, 7) * 3, alpha(Voxels.shade(0xFF1A1328, 0.8f + rand(i, 8) * 0.5f), fade * 0.75f));
			if (i % 3 == 0) motes.cube(x * 0.9f, y + 4, z, 0.35f, t * 0.1f, i, alpha(0xFFB98CFF, fade));
		}
		s.draw(smoke);
		s.draw(motes);
		s.pop();
	}

	// ------------------------------------------------------------------ Power Surge

	private static void powerSurge(EmoteStage s) {
		float t = s.clipTime();
		float burst = ShowClips.SURGE_BURST;
		float raw = s.t;
		// How strong the power is: building through the charge, a flare at the burst, then steady.
		float charge = ramp(t, 12, burst);
		float flare = t >= burst ? 1 + 1.2f * (1 - ramp(t, burst, burst + 10)) : 0;
		float power = Math.max(charge * 0.45f, flare) * s.w;

		// The hair: flickers on as the charge peaks, then stays, popping in at the burst.
		boolean flicker = t > burst - 12 && t < burst && Mth.sin(t * (2.2f + (t - burst + 12) * 0.35f)) > 0.35f;
		if (t >= burst || flicker) {
			float k = t >= burst ? pop(Math.min(1, (t - burst) / 4f)) : 0.92f;
			s.head();
			s.scale(Math.max(0.02f, k * Math.min(1, s.w * 1.4f)));
			s.mesh(ShowModels.mesh(Piece.HAIR_GOLD));
			s.pop();
		}

		s.ground();
		// The aura: tongues of golden light rising round the body, flaring at the burst.
		EmoteStage.Batch fire = s.batch(ADD);
		int n = EmoteExtras.fx((int) (50 + 90 * Math.min(1, power)));
		for (int i = 0; i < n; i++) {
			float speed = 9 + rand(i, 1) * 7;
			float life = frac(raw / speed + rand(i, 2));
			float a = rand(i, 3) * PI * 2 + Mth.sin(raw * 0.05f + i) * 0.2f;
			float base = 5.5f + rand(i, 4) * 2.5f;
			float rad = base * (1 + life * 0.35f) * (0.8f + 0.25f * power);
			float x = Mth.cos(a) * rad, z = Mth.sin(a) * rad * 0.8f;
			float y = -24 + rand(i, 5) * 8 + life * (30 + 14 * power);
			// tongues pull in toward the middle as they rise, like a flame
			x *= 1 - life * 0.45f;
			z *= 1 - life * 0.45f;
			float size = (0.35f + (1 - life) * 0.55f) * (0.6f + 0.4f * Math.min(1.5f, power));
			int c = Voxels.mix(0xFFFFF4B0, 0xFFFFB31F, life);
			fire.shape(new org.joml.Matrix4f().translation(x, y, z).rotateY(a), -size * 0.5f, -size * 2.4f, -size * 0.5f, size * 0.5f, size * 2.4f, size * 0.5f,
				alpha(c, (1 - life) * Math.min(1, life * 6) * Math.min(1, 0.3f + power) * 0.6f));
		}
		// Sparks: short zigzags of electric blue light flicking round the body.
		if (t > burst - 8) {
			int bolts = t > burst ? 3 : 1;
			for (int k = 0; k < bolts; k++) {
				int id = (int) Math.floor(raw / 4) * 7 + k;
				float phase = frac(raw / 4);
				if (phase > 0.55f || rand(id, 11) < 0.3f) continue;
				float a = rand(id, 12) * PI * 2;
				float x = Mth.cos(a) * (5 + rand(id, 13) * 3), z = Mth.sin(a) * (4 + rand(id, 14) * 2), y = -20 + rand(id, 15) * 28;
				for (int seg = 0; seg < 6; seg++) {
					float nx = x + (rand(id * 9 + seg, 16) - 0.5f) * 4, ny = y + 1.5f + rand(id * 9 + seg, 17) * 2.5f, nz = z + (rand(id * 9 + seg, 18) - 0.5f) * 3;
					for (int st = 0; st <= 4; st++) {
						float f = st / 4f;
						fire.cube(x + (nx - x) * f, y + (ny - y) * f, z + (nz - z) * f, 0.32f, 0xFFE6FAFF);
						fire.cube(x + (nx - x) * f, y + (ny - y) * f, z + (nz - z) * f, 0.62f, alpha(0xFF5AC8FF, 0.45f));
					}
					x = nx;
					y = ny;
					z = nz;
				}
			}
		}
		// The flash and the shock wave at the burst.
		EmoteStage.Batch dust = s.batch(LIT);
		float since = t - burst;
		if (since >= 0 && since < 12) {
			float f = since / 12;
			ring(fire, 0, -23.8f, 0, 6 + f * 30, 1.6f, alpha(0xFFFFE9A0, (1 - f) * 0.8f));
			for (int i = 0, n2 = EmoteExtras.fx(24); i < n2; i++) {
				float a = i / 24f * PI * 2;
				float d = 4 + f * 26 * (0.8f + rand(i, 21) * 0.4f);
				fire.cube(Mth.cos(a) * d, -10 + Mth.sin(i * 1.7f) * 8 + f * 3, Mth.sin(a) * d, 0.6f * (1 - f) + 0.2f, alpha(0xFFFFFFFF, 1 - f));
			}
			puff(dust, 0, -23, 0, since, 12, 18, 22, 0xFFB8A98E, 23);
		}
		// Pebbles lifted off the ground by the charge, flung away at the burst.
		if (t > 12 && t < burst + 14) {
			for (int i = 0, n2 = EmoteExtras.fx(14); i < n2; i++) {
				float a = rand(i, 31) * PI * 2, d = 8 + rand(i, 32) * 9;
				float lift = ramp(t, 14 + rand(i, 33) * 10, burst) * (3 + rand(i, 34) * 8);
				float x = Mth.cos(a) * d, z = Mth.sin(a) * d, y = -23.4f + lift + Mth.sin(raw * 1.3f + i) * 0.3f * charge;
				float out = Math.max(0, t - burst);
				x *= 1 + out * 0.25f;
				z *= 1 + out * 0.25f;
				y += out * 1.2f - out * out * 0.12f;
				int c = Voxels.shade(i % 3 == 0 ? 0xFF8C8478 : 0xFF6F6A63, 0.9f + rand(i, 35) * 0.2f);
				dust.cube(x, y, z, 0.45f + rand(i, 36) * 0.35f, raw * 0.2f * rand(i, 37), i, alpha(c, 1 - ramp(t, burst + 6, burst + 14)));
			}
		}
		s.draw(dust);
		s.draw(fire);
		s.pop();
	}

	// ------------------------------------------------------------------ Jackpot Dance

	/** How strongly the luck aura burns at clip time t: building through the wind-up, flaring, pulsing on the beat. */
	private static float jackpotPower(float t, float[] beatOut) {
		float burst = ShowClips.JACKPOT_BURST, loop = ShowClips.JACKPOT_LOOP;
		float u = t >= loop ? (t - loop) % ShowClips.JACKPOT_LENGTH : -1;
		float beat = 0;
		if (u >= 0) {
			float b = 1 - (u % ShowClips.JACKPOT_BEAT) / ShowClips.JACKPOT_BEAT;
			beat = b * b * b;
		}
		float flare = t >= burst ? 1 - ramp(t, burst, burst + 12) : 0;
		float pose = ShowClips.JACKPOT_POSE;
		if (u >= pose - 2) flare = Math.max(flare, ramp(u, pose - 2, pose) * (1 - ramp(u, pose + 2, pose + 14)));
		beatOut[0] = beat;
		beatOut[1] = flare;
		return 0.35f * ramp(t, 2, burst) + 0.4f * ramp(t, burst, burst + 2) + 0.25f * beat + 0.9f * flare;
	}

	/**
	 * A blazing green aura of luck: green light flowing up round the dancer in swirling tongues, two bright ribbons
	 * winding up the body, a glow over the body itself, a ring on the ground thumping with the beat, and glints of
	 * green and gold rising. It bursts out at the start and flares at the big pose.
	 */
	private static void jackpot(EmoteStage s) {
		float t = s.clipTime(), raw = s.t;
		float[] beats = new float[2];
		float power = jackpotPower(t, beats) * s.w;
		float beat = beats[0], flare = beats[1];
		if (power <= 0.01f) return;
		if (s.picture()) {
			// a picture can't show moving light: flames of green round the figure instead
			s.ground();
			s.at(0, -24, 0);
			s.mesh(ShowModels.mesh(Piece.LUCK_AURA));
			s.pop();
			return;
		}
		float burst = ShowClips.JACKPOT_BURST;
		// The glow over the body: the dancer again, a little bigger, in see-through green.
		if (t > burst - 2) {
			float glow = (0.05f + 0.06f * beat + 0.12f * flare) * ramp(t, burst - 2, burst) * s.w;
			s.figure(0, 0, 0, 0, 1.07f + 0.02f * beat + 0.03f * flare, alpha(0xFF39FF7E, glow), true);
		}
		// the light stays round the dancer as they step side to side
		float cx = -s.pose[Pose.MOVE_RIGHT], cz = s.pose[Pose.MOVE_FORWARD];
		s.ground();
		EmoteStage.Batch fire = s.batch(ADD);
		org.joml.Matrix4f m = new org.joml.Matrix4f();
		// Tongues of green light swirling up round the body.
		int n = EmoteExtras.fx((int) (60 + 70 * Math.min(1, power)));
		for (int i = 0; i < n; i++) {
			float speed = 10 + rand(i, 501) * 6;
			float life = frac(raw / speed + rand(i, 502));
			float a = rand(i, 503) * PI * 2 + life * 1.9f + raw * 0.07f;
			float rad = (6 + rand(i, 504) * 2.6f) * (0.85f + 0.3f * Math.min(1.4f, power)) * (1 - life * 0.42f);
			float x = cx + Mth.cos(a) * rad, z = cz + Mth.sin(a) * rad * 0.85f;
			float y = -24 + rand(i, 505) * 5 + life * (27 + 15 * Math.min(1.4f, power));
			float size = (0.32f + (1 - life) * 0.55f) * (0.65f + 0.35f * Math.min(1.5f, power));
			int c = life < 0.5f ? Voxels.mix(0xFFE4FFEA, 0xFF2EF06E, life * 2) : Voxels.mix(0xFF2EF06E, 0xFF0C9A44, (life - 0.5f) * 2);
			// leaning along the swirl
			m.translation(x, y, z).rotateY(-a).rotateX(0.35f);
			fire.shape(m, -size * 0.8f, -size * 2.4f, -size * 0.35f, size * 0.8f, size * 2.4f, size * 0.35f,
				alpha(c, (1 - life) * Math.min(1, life * 6) * Math.min(1, 0.35f + power) * 0.55f));
		}
		// A soft outer envelope: big, faint sheets of green licking up round the tongues so they read as one flame.
		for (int i = 0, k = EmoteExtras.fx(26); i < k; i++) {
			float life = frac(raw / (14 + rand(i, 531) * 5) + rand(i, 532));
			float a = i / 26f * PI * 2 + life * 1.4f + raw * 0.05f;
			float rad = (8.2f + rand(i, 533) * 1.6f) * (1 - life * 0.35f) * (0.9f + 0.15f * Math.min(1.4f, power));
			float x = cx + Mth.cos(a) * rad, z = cz + Mth.sin(a) * rad * 0.85f;
			float y = -22 + life * (24 + 12 * Math.min(1.4f, power));
			float w = (1.6f + (1 - life) * 1.4f) * (0.7f + 0.3f * Math.min(1.5f, power));
			m.translation(x, y, z).rotateY(-a - PI / 2).rotateX(0.25f);
			fire.shape(m, -w, -w * 2.2f, -0.2f, w, w * 2.2f, 0.2f,
				alpha(life < 0.4f ? 0xFF5CFF8E : 0xFF1FC45A, Mth.sin(life * PI) * Math.min(1, 0.3f + power) * 0.2f));
		}
		// Two bright ribbons winding up the body.
		for (int k = 0; k < 2; k++) {
			for (int j = 0; j < 30; j++) {
				float f = j / 30f;
				float a = raw * 0.24f + k * PI + f * 5.4f;
				float r = (9 - f * 3.5f) * (0.9f + 0.15f * beat);
				float fade = Mth.sin(f * PI) * Math.min(1, power) * 0.85f;
				fire.cube(cx + Mth.cos(a) * r, -23 + f * 37, cz + Mth.sin(a) * r * 0.85f, 0.55f - f * 0.2f, alpha(0xFF8CFFB0, fade));
				fire.cube(cx + Mth.cos(a) * r, -23 + f * 37, cz + Mth.sin(a) * r * 0.85f, 0.22f, alpha(0xFFF4FFF6, fade));
			}
		}
		// The ring on the ground, thumping with the beat, and a wave of light out from it on every beat.
		ring(fire, cx, -23.85f, cz, 8.5f + 1.2f * beat, 1.1f + 0.4f * beat, alpha(0xFF3BFF7C, 0.45f * Math.min(1, power)));
		if (t >= ShowClips.JACKPOT_LOOP) {
			float a = (t - ShowClips.JACKPOT_LOOP) % ShowClips.JACKPOT_BEAT;
			if (a < 7) ring(fire, cx, -23.8f, cz, 8 + a * 2.4f, 0.9f, alpha(0xFFB4FFC8, (1 - a / 7) * 0.4f * s.w));
		}
		// Flares (the burst, the big pose): a shock ring racing out and sparks flung wide.
		if (flare > 0.02f) {
			float f = 1 - flare;
			ring(fire, cx, -23.75f, cz, 6 + f * 26, 1.6f, alpha(0xFFDFFFE6, flare * 0.75f));
			for (int i = 0, k = EmoteExtras.fx(26); i < k; i++) {
				float a = i / 26f * PI * 2 + rand(i, 511);
				float d = 5 + f * 24 * (0.7f + rand(i, 512) * 0.5f);
				fire.cube(cx + Mth.cos(a) * d, -14 + Mth.sin(i * 1.9f) * 10 + f * 4, cz + Mth.sin(a) * d, 0.2f + 0.5f * flare,
					alpha(i % 4 == 0 ? 0xFFFFE27A : 0xFFC8FFD6, flare));
			}
		}
		// Glints of luck rising round about: green, white and now and then gold.
		for (int i = 0, k = EmoteExtras.fx(22); i < k; i++) {
			float life = frac(raw / (18 + rand(i, 521) * 10) + rand(i, 522));
			float a = rand(i, 523) * PI * 2, d = 5 + rand(i, 524) * 9;
			float tw = Mth.sin(life * PI) * (0.6f + 0.4f * Mth.sin(raw * 0.9f + i));
			int c = i % 5 == 0 ? 0xFFFFE07A : i % 2 == 0 ? 0xFFFFFFFF : 0xFF7DFFA6;
			fire.cube(cx + Mth.cos(a) * d, -22 + life * 42, cz + Mth.sin(a) * d * 0.85f, 0.2f + 0.3f * tw, raw * 0.1f, i, alpha(c, tw * Math.min(1, power)));
		}
		s.draw(fire);
		s.pop();
	}

	// ------------------------------------------------------------------ Shadow Clones

	/** Where the copies stand (pixels from the feet, author frame) and which way they turn. */
	private static final float[][] CLONES = {{22, 0, -6, -12}, {-22, 0, -6, 12}, {11, 0, -22, -6}, {-11, 0, -22, 6}};

	private static void shadowClones(EmoteStage s) {
		float t = s.clipTime();
		EmoteStage.Batch smoke = s.batch(LIT);
		for (int k = 0; k < CLONES.length; k++) {
			float[] c = CLONES[k];
			float in = ShowClips.CLONES_IN + k * 1.5f, out = ShowClips.CLONES_OUT + k * 1.5f;
			if (t >= in + 1 && t < out + 2) {
				float grow = 0.9f + 0.1f * smooth((t - in - 1) / 4);
				float shrink = 1 - 0.15f * smooth((t - out) / 2);
				s.figure(c[0], c[1], c[2], c[3], grow * shrink * Math.min(1, s.w * 1.2f + 0.2f), 0xFFFFFFFF, false);
			}
			puff(smoke, c[0], -12, c[2], t - in, 16, 22, 11, 0xFFE6E6EC, 100 + k * 10);
			puff(smoke, c[0], -12, c[2], t - out, 16, 22, 11, 0xFFE6E6EC, 200 + k * 10);
		}
		s.ground();
		s.draw(smoke);
		s.pop();
	}

	// ------------------------------------------------------------------ Sun God Laugh

	/** "HA", five pixels high, for the laughs that pop out round the head. */
	private static final String[] HA = {"#.#..#.", "#.#.#.#", "###.###", "#.#.#.#", "#.#.#.#"};

	/** When a laugh pops out (ticks into the laughing loop), and on which side (+1 the player's left). */
	private static final float[][] LAUGHS = {{1, 1}, {7, -1}, {13, 1}, {18, -1}, {25, 1}, {30, -1}, {37, 1}};

	private static void sunGod(EmoteStage s) {
		float t = s.clipTime(), raw = s.t;
		float burst = ShowClips.SUN_BURST;
		if (t < burst - 3) return;
		float on = ramp(t, burst - 1, burst + 2) * s.w;
		// a drum beat (0 to 1, fading) for the pulses
		float beat = 0;
		float u = t >= ShowClips.SUN_LOOP ? (t - ShowClips.SUN_LOOP) % ShowClips.SUN_LOOP_LENGTH : -100;
		for (float b : ShowClips.SUN_BEATS) {
			float a = u - b;
			if (a >= 0 && a < 6) beat = Math.max(beat, 1 - a / 6);
		}
		// The white form: the player drawn again in white over themselves, nearly solid (the clothes and skin only
		// faintly show through), flashing at the burst and brightening on each beat.
		float flash = 1 - ramp(t, burst, burst + 14);
		int shell = (int) (Math.min(1, 0.74f + 0.22f * flash + 0.08f * beat) * 255 * on);
		s.figure(0, 0, 0, 0, 1.035f + 0.012f * beat, shell << 24 | 0xFFFFFF, true);
		// Cloud hair rising like white flame, a cloud round the neck, and a huge laughing grin.
		float k = pop(Math.min(1, (t - burst) / 5f)) * Math.min(1, s.w * 1.4f);
		if (k > 0.01f) {
			s.head();
			s.ps.pushPose();
			s.at(0, 4, 0).scale(1, 1 + 0.06f * beat, 1).at(0, -4, 0);
			s.scale(k * 1.08f);
			s.mesh(ShowModels.mesh(Piece.HAIR_CLOUD));
			s.ps.popPose();
			s.scale(Math.min(1, k));
			// out in front of the white form's head, hat layer and all, or it hides the face
			s.ps.pushPose();
			s.at(0, 4.5f, 0.8f).scale(1.06f, 1.06f, 1.06f).at(0, -4, 0);
			s.mesh(ShowModels.mesh(Piece.LAUGH_FACE));
			s.ps.popPose();
			// wisps of cloud curling up off the top of the hair
			if (t > burst + 4 && !s.picture()) {
				EmoteStage.Batch wisps = s.batch(ADD);
				for (int i = 0, n = EmoteExtras.fx(14); i < n; i++) {
					float life = frac(raw / (20 + rand(i, 61) * 10) + rand(i, 62));
					float a = rand(i, 63) * PI * 2;
					float x = Mth.cos(a) * (1.5f + life * 4) + Mth.sin(raw * 0.12f + i) * 1.2f, z = Mth.sin(a) * (1.5f + life * 3) - 4 - life * 3;
					wisps.cube(x, 15 + life * 14, z, 0.3f + life * 0.55f, life * 2, i, alpha(0xFFFFFFFF, Math.min(1, life * 6) * (1 - life) * 0.7f * on));
				}
				s.draw(wisps);
			}
			s.pop();
			s.torso();
			s.scale(k);
			s.mesh(ShowModels.mesh(Piece.CLOUD_SCARF));
			s.pop();
		}
		if (s.picture()) return;
		float cx = -s.pose[Pose.MOVE_RIGHT], cz = s.pose[Pose.MOVE_FORWARD];
		s.ground();
		EmoteStage.Batch light = s.batch(ADD);
		// The burst: cloud thrown out in a ring, and a flash of rays.
		float since = t - burst;
		if (since >= 0 && since < 18) {
			puff(light, 0, -16, 0, since, 18, 34, 24, 0xFFFFFFFF, 300);
			float f = since / 18;
			ring(light, 0, -23.8f, 0, 4 + f * 30, 1.8f, alpha(0xFFFFF6D8, (1 - f) * 0.8f));
			for (int i = 0; i < 12; i++) {
				float a = i / 12f * PI * 2;
				org.joml.Vector3f from = new org.joml.Vector3f(Mth.cos(a) * (4 + f * 10), -6 + Mth.sin(i * 2.3f) * 8, Mth.sin(a) * (4 + f * 10));
				light.shape(new org.joml.Matrix4f().translation(from).rotateY(-a), 0, -0.25f, -0.25f, 6 + 10 * (1 - f), 0.25f, 0.25f, alpha(0xFFFFFFFF, (1 - f) * 0.7f));
			}
		}
		// Drum beats: a ring of light racing out over the ground under the hops.
		if (u >= 0) {
			for (float b : ShowClips.SUN_BEATS) {
				float a = u - b;
				if (a < 0 || a > 14) continue;
				float f = a / 14;
				ring(light, cx, -23.85f, cz, 5 + f * 28, 1.3f + f, alpha(0xFFFFFFFF, (1 - f) * 0.65f * on));
			}
		}
		s.draw(light);
		// The laughs: a big "HA" popping out by the head, floating up and away.
		if (u >= 0) {
			EmoteStage.Batch ha = s.batch(GLOW);
			for (float[] l : LAUGHS) {
				float a = u - l[0];
				if (a < 0 || a > 14) continue;
				float side = l[1];
				float size = 0.62f * pop(Math.min(1, a / 3)) * (1 - ramp(a, 10, 14) * 0.3f);
				float fade = (1 - ramp(a, 9, 14)) * on;
				float x = cx + side * (11 + a * 0.35f), y = 8 + s.pose[Pose.MOVE_UP] + a * 0.55f, z = cz + 2;
				org.joml.Matrix4f m = new org.joml.Matrix4f().translation(x, y, z).rotateZ(-side * 0.14f);
				for (int row = 0; row < 5; row++) {
					for (int col = 0; col < 7; col++) {
						if (HA[row].charAt(col) != '#') continue;
						float px = (col - 3) * size, py = (2 - row) * size;
						ha.shape(m, px - size / 2, py - size / 2, -0.25f, px + size / 2, py + size / 2, 0.25f, alpha(0xFFFFF3C2, fade));
					}
				}
			}
			s.draw(ha);
		}
		s.pop();
	}

	// ------------------------------------------------------------------ Dragon Ride

	private static void dragonRide(EmoteStage s) {
		float raw = s.t;
		float tau = raw - ShowClips.Dragon.START;
		float fade = Math.min(1, s.w * 1.3f);
		float[] pos = new float[3], dir = new float[3];
		// steering: round its loop when you stand, carrying you along when you walk
		float motion = s.pose[Pose.MOTION], turn = s.pose[Pose.TURN], heading = s.pose[Pose.HEADING], clipT = s.clipTime();
		s.ground();
		s.at(0, -24, 0);
		// the body: segment 0 is the head, the rider sits on segment 3
		int n = ShowModels.DRAGON_SEGMENTS;
		for (int i = -1; i < n; i++) {
			float at = tau + ShowClips.Dragon.LEAD - (i + 1) * ShowClips.Dragon.SPACING;
			ShowClips.Dragon.place(at, tau, clipT, motion, turn, heading, pos, dir);
			float wave = 2.6f * ramp(i, 3, 9);
			pos[1] += wave * Mth.sin(raw * 0.3f - i * 0.7f);
			float r = i < 0 ? 5 : ShowModels.dragonRadius(i);
			if (pos[1] < -r - 2) continue; // still under the ground
			if (s.preview && pos[1] < -1) continue;
			float flat = (float) Math.sqrt(dir[0] * dir[0] + dir[2] * dir[2]);
			float yaw = (float) Math.toDegrees(Math.atan2(dir[0], dir[2]));
			float pitch = -(float) Math.toDegrees(Math.atan2(dir[1], flat));
			float bank = ShowClips.Dragon.bank(at, tau, motion, turn);
			s.ps.pushPose();
			s.at(pos[0], pos[1], pos[2]);
			s.turn(yaw, pitch, bank);
			s.scale(fade);
			if (i < 0) {
				// the head: a slow nod and a look about
				s.at(0, 0, 2.5f).turn(Mth.sin(raw * 0.09f) * 8, Mth.sin(raw * 0.13f) * 5, 0);
				s.mesh(ShowModels.mesh(Piece.DRAGON_HEAD));
			} else {
				s.mesh(ShowModels.segment(i));
				if (i == 2 || i == 10) {
					for (int side = -1; side <= 1; side += 2) {
						s.ps.pushPose();
						s.at(side * (r - 1), -r * 0.4f, 0);
						s.turn(0, Mth.sin(raw * 0.25f + i + side) * 22, 0);
						s.mesh(ShowModels.mesh(side < 0 ? Piece.DRAGON_LEG_R : Piece.DRAGON_LEG_L));
						s.ps.popPose();
					}
				}
			}
			s.ps.popPose();
		}
		EmoteStage.Batch mist = s.batch(LIT);
		EmoteStage.Batch sparkle = s.batch(ADD);
		// Green mist swirling where it rises from the ground.
		float rise = window(raw, 2, 8, 20, 34);
		if (rise > 0) {
			for (int i = 0, k = EmoteExtras.fx(30); i < k; i++) {
				float life = frac(raw / 16 + rand(i, 71));
				float a = rand(i, 72) * PI * 2 + raw * 0.12f;
				float d = 3 + rand(i, 73) * 9 + life * 4;
				mist.cube(Mth.cos(a) * d, life * 16 + 0.5f, ShowClips.Dragon.RISE_Z + Mth.sin(a) * d, 0.8f + life * 1.8f, life * 3, i,
					alpha(Voxels.mix(0xFFCDEFD6, 0xFF6CC48A, rand(i, 74)), (1 - life) * Math.min(1, life * 5) * rise * 0.85f));
			}
		}
		// Golden sparkles shed from its body as it flies, drifting down.
		if (tau > 0) {
			for (int j = 0, k = EmoteExtras.fx(14); j < k; j++) {
				float born = ((float) Math.floor(raw / 2.5f) - j) * 2.5f;
				float age = raw - born;
				int id = (int) Math.floor(born / 2.5f);
				float at = born - ShowClips.Dragon.START + ShowClips.Dragon.LEAD - (2 + rand(id, 75) * (n - 4)) * ShowClips.Dragon.SPACING;
				if (at < 0) continue;
				ShowClips.Dragon.place(at, tau, clipT, motion, turn, heading, pos, dir);
				float life = age / 35;
				if (life > 1) continue;
				float x = pos[0] + (rand(id, 76) - 0.5f) * 8, y = pos[1] + (rand(id, 77) - 0.3f) * 6 - age * 0.25f, z = pos[2] + (rand(id, 78) - 0.5f) * 8;
				float tw = 0.6f + 0.4f * Mth.sin(age * 0.8f + id);
				sparkle.cube(x, y, z, 0.35f + 0.25f * tw, age * 0.2f, id, alpha(id % 3 == 0 ? 0xFFFFFFFF : 0xFFFFD45A, (1 - life) * tw * fade));
			}
		}
		s.draw(mist);
		s.draw(sparkle);
		s.pop();
	}

	// ------------------------------------------------------------------ Spaceship Ride

	private static void spaceship(EmoteStage s) {
		float t = s.clipTime(), raw = s.t;
		float k = pop(Math.min(1, (raw - 2) / 8f)) * Math.min(1, s.w * 1.3f);
		if (k <= 0.01f) return;
		s.body();
		s.at(0, -12, 0);
		s.ps.pushPose();
		s.scale(k);
		s.mesh(ShowModels.mesh(Piece.SPACESHIP));
		// running lights on the wing tips and the antenna, blinking
		EmoteStage.Batch lights = s.batch(GLOW);
		boolean blink = ((int) (raw / 6)) % 2 == 0;
		lights.cube(-13.75f, -4.25f, -3.5f, 0.5f, blink ? 0xFFFF4A5A : 0xFF5A1A20);
		lights.cube(13.75f, -4.25f, -3.5f, 0.5f, blink ? 0xFF4AFF7A : 0xFF1A5A2A);
		lights.cube(-4.75f, 9.25f, -5.75f, 0.55f, !blink ? 0xFFFF4A5A : 0xFF5A1A20);
		s.draw(lights);
		s.ps.popPose();
		// The thruster flame out of the back, and the hover glow underneath.
		EmoteStage.Batch flame = s.batch(ADD);
		float thrust = 1 + 1.3f * s.pose[Pose.MOTION];
		for (int i = 0, n = Math.max(6, EmoteExtras.fx(s.pose[Pose.MOTION] > 0.3f ? 28 : 18)); i < n; i++) {
			float life = frac(raw / 6 + rand(i, 81));
			float x = (rand(i, 82) - 0.5f) * 3.6f * (1 - life), y = -3 + (rand(i, 83) - 0.5f) * 3.6f * (1 - life);
			float z = -8.4f - life * 9 * thrust;
			flame.cube(x * k, y * k, z * k, (0.9f - life * 0.6f) * k, Voxels.mix(0xFFE6FFFF, 0xFF2A7BFF, life) & 0x00FFFFFF | (int) ((1 - life) * 230) << 24);
		}
		for (int i = 0; i < 12; i++) {
			float life = frac(raw / 9 + rand(i, 84));
			float a = rand(i, 85) * PI * 2;
			float d = rand(i, 86) * 3;
			flame.cube(Mth.cos(a) * d * k, (-7.6f - life * 7) * k, (2.5f + Mth.sin(a) * d) * k, (0.7f - life * 0.4f) * k, alpha(0xFF7FF6FF, (1 - life) * 0.8f));
		}
		s.draw(flame);
		s.pop();
		// a soft round glow on the ground beneath it
		s.ground();
		EmoteStage.Batch pad = s.batch(ADD);
		float glowR = 7 + Mth.sin(raw * 0.2f) * 0.8f;
		for (int ring = 0; ring < 4; ring++) {
			float rr = glowR * (1 - ring * 0.22f);
			float x = -s.pose[Pose.MOVE_RIGHT], z = s.pose[Pose.MOVE_FORWARD];
			for (int q = 0; q < 8; q++) {
				// a rounded glow: thin boxes fanned round the centre
				float a = q * PI / 8;
				pad.shape(new org.joml.Matrix4f().translation(x, -23.9f + ring * 0.01f, z + 1.25f).rotateY(a), -rr, 0, -rr * 0.38f, rr, 0.02f, rr * 0.38f,
					alpha(0xFF2FD8FF, 0.06f * k));
			}
		}
		s.draw(pad);
		s.pop();
	}

	// ------------------------------------------------------------------ Doomscrolling

	/** How far the feed has scrolled (pixels) at clip time t: a quick ease after each flick of the thumb. */
	private static float scrolled(float t) {
		float total = 0;
		for (float f = ShowClips.SCROLL_IN; f <= t; f += ShowClips.FLICK) {
			if (!ShowClips.scrolling(f + 0.5f)) continue;
			float u = Math.min(1, (t - f) / 5);
			total += 3.1f * (1 - (1 - u) * (1 - u));
		}
		return total;
	}

	private static void doomscrolling(EmoteStage s) {
		float t = s.clipTime(), raw = s.t;
		float k = Math.min(1, s.w * 1.3f);
		s.hand(true);
		s.at(0, -0.8f, 1.6f).turn(0, -86, 0).scale(k);
		s.mesh(ShowModels.mesh(Piece.PHONE));
		// The screen: a feed of posts (a picture and two lines of text each) scrolling up.
		EmoteStage.Batch screen = s.batch(GLOW);
		float left = -1.25f, right = 1.25f, top = 2.5f, bottom = -2.5f, sz = 0.27f;
		screen.square(left, bottom, right, top, sz - 0.02f, 0xFFF2F5FA);
		float scroll = scrolled(t) + raw * 0.02f;
		int first = (int) Math.floor(scroll / 3.2f);
		for (int p = first; p <= first + 2; p++) {
			float y = top - (p * 3.2f - scroll);
			int hue = Math.floorMod(p * 7919, 6);
			int[] pics = {0xFF5B8CFF, 0xFFFF6B8B, 0xFF39C28A, 0xFFFFB13D, 0xFF9B6BFF, 0xFF3CC8E8};
			clip(screen, left + 0.2f, y - 1.8f, right - 0.2f, y - 0.2f, bottom, top, sz, pics[hue]);
			clip(screen, left + 0.2f, y - 2.3f, right - 0.5f, y - 2.05f, bottom, top, sz, 0xFF9AA2B4);
			clip(screen, left + 0.2f, y - 2.75f, right - 1.0f, y - 2.5f, bottom, top, sz, 0xFFC2C8D6);
		}
		s.draw(screen);
		s.pop();

		s.ground();
		EmoteStage.Batch pop = s.batch(GLOW);
		// A laugh: tears of joy flying off.
		float laugh = t - ShowClips.SCROLL_LAUGH;
		if (laugh > 0 && laugh < 18) {
			for (int i = 0; i < 6; i++) {
				float a = laugh - i * 2.5f;
				if (a < 0 || a > 10) continue;
				float side = i % 2 == 0 ? 1 : -1;
				float x = side * (4 + a * 0.6f), y = 2 + a * 0.7f - a * a * 0.06f, z = 3;
				pop.cube(x, y, z, 0.42f, alpha(0xFF7CD6FF, 1 - a / 10));
			}
		}
		// A gasp: an exclamation mark pops up over the head.
		float shock = t - ShowClips.SCROLL_SHOCK;
		if (shock > 0 && shock < 22) {
			float sc = pop(Math.min(1, shock / 4)) * (1 - ramp(shock, 16, 22));
			s.ps.pushPose();
			s.at(0, 13 + Mth.sin(shock * 0.5f) * 0.4f, 0).scale(sc);
			pop.box(-0.7f, 1.2f, -0.3f, 0.7f, 5.2f, 0.3f, 0xFFFF3B3B);
			pop.box(-0.7f, -0.6f, -0.3f, 0.7f, 0.7f, 0.3f, 0xFFFF3B3B);
			pop.box(-0.35f, 3.6f, 0.31f, 0.0f, 4.9f, 0.4f, 0xFFFFB0B0);
			s.draw(pop);
			s.ps.popPose();
		} else {
			s.draw(pop);
		}
		s.pop();
	}

	/** A rectangle on the phone's screen, cut to the screen's top and bottom. */
	private static void clip(EmoteStage.Batch b, float x0, float y0, float x1, float y1, float bottom, float top, float z, int argb) {
		y0 = Math.max(y0, bottom + 0.15f);
		y1 = Math.min(y1, top - 0.15f);
		if (y1 > y0) b.square(x0, y0, x1, y1, z, argb);
	}

	// ------------------------------------------------------------------ Popcorn

	private static void popcorn(EmoteStage s) {
		float t = s.clipTime(), raw = s.t;
		float k = pop(Math.min(1, (raw - 5) / 7f)) * Math.min(1, s.w * 1.4f);
		if (k <= 0.01f) return;
		s.body();
		s.ps.pushPose();
		s.at(0, -10.6f, 8.2f).scale(k * 0.85f);
		s.mesh(ShowModels.mesh(Piece.POPCORN_BUCKET));
		s.ps.popPose();
		EmoteStage.Batch corn = s.batch(LIT);
		// The piece thrown up and caught in the mouth.
		float toss = ShowClips.POP_TOSS, caught = ShowClips.POP_CATCH;
		if (t > toss - 1 && t < caught) {
			float f = Math.max(0, (t - toss + 1) / (caught - toss + 1));
			float x = -4 + 4 * f, z = 7 - 3.5f * f, y = 1 + 3 * f + Mth.sin(f * PI) * 16;
			kernel(corn, x, y, z, t * 0.6f, 1);
		}
		// A crumb now and then, falling from the bucket and bouncing on the ground.
		float groundY = -24 - s.pose[Pose.MOVE_UP];
		float crumb = (t - ShowClips.POP_IN) % 40;
		if (t > ShowClips.POP_IN + 20 && crumb < 14) {
			int id = (int) ((t - ShowClips.POP_IN) / 40);
			float x = 2.5f + rand(id, 91) * 2, z = 9 + rand(id, 92) * 2;
			float y = -1 - crumb * crumb * 0.12f;
			if (y < groundY + 0.4f) y = groundY + 0.4f;
			kernel(corn, x, y, z, crumb * 0.5f, 1 - ramp(crumb, 10, 14));
		}
		s.draw(corn);
		s.pop();
		// A handful in the hand on its way to the mouth.
		boolean carrying = false;
		for (int i = 0; i < 2; i++) {
			float c = ShowClips.POP_IN + i * 36;
			if (t > c + 8 && t < c + 24) carrying = true;
		}
		if (t > toss - 8 && t < toss) carrying = true;
		if (carrying) {
			s.hand(true);
			EmoteStage.Batch hand = s.batch(LIT);
			kernel(hand, 0, -0.4f, 1.4f, 0, 1);
			kernel(hand, 0.9f, -0.2f, 1.0f, 1, 1);
			if (t < toss - 8) kernel(hand, -0.8f, -0.1f, 1.1f, 2, 1);
			s.draw(hand);
			s.pop();
		}
	}

	/** A piece of popcorn: a few lumpy white puffs with a buttery one. */
	private static void kernel(EmoteStage.Batch b, float x, float y, float z, float spin, float a) {
		b.cube(x, y, z, 0.55f, spin, spin * 0.7f, alpha(0xFFFFF8E6, a));
		b.cube(x + 0.4f, y + 0.3f, z - 0.2f, 0.4f, spin + 1, spin, alpha(0xFFFFF2D0, a));
		b.cube(x - 0.3f, y - 0.25f, z + 0.3f, 0.35f, spin + 2, spin, alpha(0xFFFFDF85, a));
	}
}
