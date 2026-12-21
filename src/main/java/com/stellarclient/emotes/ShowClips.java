package com.stellarclient.emotes;

import com.stellarclient.cosmetics.Cosmetic;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * The animations of the emotes that bring props and effects with them (see {@link ShowProps} for what they
 * draw). Same rules as {@link EmoteClips}: a blocky player whose arms and legs don't bend, poses kept clear of
 * the body. Where a prop has to line up with the body (a ride, a seat), the shared timing lives here.
 */
final class ShowClips {
	private static final float DEG = Mth.DEG_TO_RAD;
	/** One wave every 8 ticks (2 pi / 8): fits any loop a multiple of 8 ticks long without a seam. */
	private static final float QUARTER = (float) (Math.PI / 4);

	private ShowClips() {
	}

	static void register(Map<Cosmetic, Clip> clips) {
		clips.put(Cosmetic.EMOTE_SHADOW_SUMMON, shadowSummon());
		clips.put(Cosmetic.EMOTE_MOONWALK, moonwalk());
		clips.put(Cosmetic.EMOTE_CONGA, conga());
		clips.put(Cosmetic.EMOTE_POWER_SURGE, powerSurge());
		clips.put(Cosmetic.EMOTE_JACKPOT_DANCE, jackpotDance());
		clips.put(Cosmetic.EMOTE_SHADOW_CLONES, shadowClones());
		clips.put(Cosmetic.EMOTE_SUN_GOD_LAUGH, sunGodLaugh());
		clips.put(Cosmetic.EMOTE_JELLY_TIME, jellyTime());
		clips.put(Cosmetic.EMOTE_DRAGON_RIDE, dragonRide());
		clips.put(Cosmetic.EMOTE_SPACESHIP_RIDE, spaceshipRide());
		clips.put(Cosmetic.EMOTE_DOOMSCROLLING, doomscrolling());
		clips.put(Cosmetic.EMOTE_POPCORN, popcorn());
	}

	private static Pose rest() {
		return Pose.rest();
	}

	// ---- small helpers for layers: add to a pose in the words Pose uses

	private static void addArm(float[] p, boolean right, float forward, float in, float out) {
		int at = right ? Pose.RIGHT_ARM : Pose.LEFT_ARM;
		p[at] -= forward;
		p[at + 1] += right ? -in : in;
		p[at + 2] += right ? out : -out;
	}

	private static void addLeg(float[] p, boolean right, float forward, float out) {
		int at = right ? Pose.RIGHT_LEG : Pose.LEFT_LEG;
		p[at] -= forward;
		p[at + 2] += right ? out : -out;
	}

	/** Seated: the hips come down as far as the legs have swung forward, so the feet stay on what's under them. */
	static void seat(float[] p) {
		float a = -p[Pose.RIGHT_LEG] * DEG;
		p[Pose.MOVE_UP] += 12 * Mth.cos(a) + 2 * Mth.sin(a) - 12;
	}

	private static float smooth(float f) {
		f = Math.max(0, Math.min(1, f));
		return f * f * (3 - 2 * f);
	}

	/** A wave between -1 and 1 that dwells at its ends a little (a dance step that lands). */
	private static float swing(float phase) {
		float s = Mth.sin(phase);
		return Math.signum(s) * (float) Math.pow(Math.abs(s), 0.7);
	}

	// ------------------------------------------------------------------ Shadow Summon

	/** Timing shared with the beast (ShowProps): the hand sign, then it rises, looms and sinks. */
	static final float SUMMON_SIGN = 11, SUMMON_RISE = 24, SUMMON_UP = 50, SUMMON_SINK = 94, SUMMON_GONE = 114;

	/** Hands meet in a sign; the beast rises behind; the summoner spreads their arms, glances back, and relaxes. */
	private static Clip shadowSummon() {
		Pose ready = rest().rightArm(40, 28, 0).leftArm(36, 30, 0).torso(4, 0, 0).legs(0, 0, 5).up(-0.2f);
		Pose sign = rest().rightArm(84, 31, 0).leftArm(78, 35, 0).torso(6, 0, 0).head(10, 0, 0).headFree(0.6f)
			.legs(0, 0, 7).up(-0.4f).shoulders(0.5f);
		Pose push = sign.copy().rightArm(96, 30, 0).leftArm(90, 34, 0).head(5, 0, 0).torso(3, 0, 0);
		Pose call = rest().arms(26, -16, 38).torso(-8, 0, 0).head(-8, 0, 0).headFree(0.5f).legs(0, 0, 9).up(-0.3f);
		Pose glance = call.copy().torso(-6, 16, 0).head(-10, 46, 0).headFree(0.95f).rightArm(30, -10, 30).leftArm(20, -20, 44);
		return new Clip()
			.at(6, ready)
			.at(SUMMON_SIGN, sign, Clip.Ease.SNAP)
			.at(20, push)
			.at(SUMMON_RISE, sign)
			.at(32, call, Clip.Ease.OUT)
			.at(48, call.copy().torso(-10, 0, 0).head(-11, 0, 0))
			.at(58, glance)
			.at(80, glance)
			.at(88, call)
			.at(SUMMON_SINK + 6, call)
			.at(SUMMON_GONE, rest())
			.at(122, rest())
			.still(54)
			.layer((t, p) -> {
				// the hands tremble with the effort of the sign
				if (t > SUMMON_SIGN && t < SUMMON_RISE + 6) {
					float k = Math.min(1, (t - SUMMON_SIGN) / 6f) * (1 - smooth((t - SUMMON_RISE) / 6f));
					p[Pose.RIGHT_ARM + 1] += Mth.sin(t * 3.1f) * 1.4f * k;
					p[Pose.LEFT_ARM + 1] += Mth.sin(t * 2.7f + 1) * 1.4f * k;
					p[Pose.HEAD_ROLL] += Mth.sin(t * 2.3f) * 0.8f * k;
				}
				// slow, heavy breathing while it looms
				if (t > 32 && t < 100) p[Pose.TORSO_PITCH] += Mth.sin(t * 0.2f) * 1.2f;
			});
	}

	// ------------------------------------------------------------------ Moonwalk

	/** Ticks of one glide (four steps), of one spin, and the whole loop: glide back, spin, glide back again, spin. */
	private static final float GLIDE = 48, SPIN = 8, MOON_LOOP = 2 * (GLIDE + SPIN), MOON_DISTANCE = 17;

	/** Glides backward while the feet seem to walk forward; spins; glides back the other way to where it started. */
	private static Clip moonwalk() {
		Pose base = rest().arms(-4, 0, 7).torso(-2, 0, 0).head(-2, 0, 0).headFree(0.35f).legs(0, 0, 1);
		return new Clip()
			.at(6, base)
			.at(6 + MOON_LOOP, base)
			.loopFrom(6)
			.still(26)
			.layer((t, p) -> {
				if (t <= 6) return;
				float u = t - 6;
				float glide, yaw, back;
				boolean spinning;
				if (u < GLIDE) {
					glide = u;
					back = u / GLIDE;
					yaw = 0;
					spinning = false;
				} else if (u < GLIDE + SPIN) {
					glide = -1;
					back = 1;
					yaw = 180 * smooth((u - GLIDE) / SPIN);
					spinning = true;
				} else if (u < 2 * GLIDE + SPIN) {
					glide = u - GLIDE - SPIN;
					back = 1 - glide / GLIDE;
					yaw = 180;
					spinning = false;
				} else {
					glide = -1;
					back = 0;
					yaw = 180 + 180 * smooth((u - 2 * GLIDE - SPIN) / SPIN);
					spinning = true;
				}
				p[Pose.ROOT_YAW] += yaw;
				// along its own forward line: the turned body slides the other way and lands back where it began
				p[Pose.MOVE_FORWARD] -= MOON_DISTANCE * back;
				if (spinning) {
					float s = Mth.sin((float) Math.PI * (yaw % 180) / 180);
					addArm(p, true, 10 * s, 0, 70 * s);
					addArm(p, false, 4 * s, 0, 24 * s);
					p[Pose.MOVE_UP] += 0.6f * s;
					p[Pose.HEAD_PITCH] -= 6 * s;
					return;
				}
				// The feet: the flat one slides back while the other stays planted on its toe, then they swap. With the
				// body sliding backwards, both legs swing like a forward walk: that is the trick of it.
				float ramp = Math.min(1, glide / 4) * Math.min(1, (GLIDE - glide) / 4);
				float phase = glide / 12f * (float) Math.PI;
				float legs = swing(phase) * 11 * ramp;
				addLeg(p, true, legs, 0);
				addLeg(p, false, -legs, 0);
				// the heel that pops: a lift and a little hip drop on each step
				float pop = Math.abs(Mth.cos(phase));
				p[Pose.MOVE_UP] += (0.5f - 0.5f * pop) * ramp;
				p[Pose.TORSO_ROLL] += legs * 0.18f;
				p[Pose.ROOT_PITCH] -= 2.5f * ramp;
				addArm(p, true, -legs * 0.5f, 0, 0);
				addArm(p, false, legs * 0.5f, 0, 0);
				p[Pose.HEAD_PITCH] += 2.5f * pop * ramp;
				p[Pose.SHOULDERS] += 0.35f * (1 - pop) * ramp;
			});
	}

	// ------------------------------------------------------------------ Conga

	/** Hands out on the shoulder of someone in front; three steps and a kick, one side then the other. */
	private static Clip conga() {
		Pose base = rest().arms(76, 9, 0).torso(6, 0, 0).head(-3, 0, 0).headFree(0.3f).legs(0, 0, 2);
		Pose down = base.copy().up(-0.5f);
		Pose stepR = base.copy().rightLeg(16, 0, 3).leftLeg(-5, 0, 2).up(0.6f).torso(6, -3, 2).head(-3, 3, 0);
		Pose stepL = stepR.mirror();
		Pose kickL = base.copy().leftLeg(14, 0, 40).rightLeg(0, 0, 2).lean(0, 5).torso(6, 6, 7).head(-3, -8, -6).up(0.4f);
		Pose kickR = kickL.mirror();
		Clip clip = new Clip().at(0, base);
		float t = 0;
		for (int half = 0; half < 2; half++) {
			boolean right = half == 0;
			clip.at(t += 3, right ? stepR : stepL, Clip.Ease.OUT).at(t += 3, down, Clip.Ease.IN);
			clip.at(t += 3, right ? stepL : stepR, Clip.Ease.OUT).at(t += 3, down, Clip.Ease.IN);
			clip.at(t += 3, right ? stepR : stepL, Clip.Ease.OUT).at(t += 3, down, Clip.Ease.IN);
			clip.at(t += 4, right ? kickL : kickR, Clip.Ease.SNAP).at(t += 4, base, Clip.Ease.IN);
		}
		float loop = t;
		return clip.loopFrom(0).still(22)
			// the hips sway with the line, once each way per loop
			.layer((tt, p) -> p[Pose.TORSO_YAW] += Mth.sin(tt * 2 * (float) Math.PI / loop) * 4);
	}

	// ------------------------------------------------------------------ Power Surge

	/** When the power breaks out (the hair, the burst of light), and when it settles into its loop. */
	static final float SURGE_BURST = 38, SURGE_LOOP = 52;

	/** A wide crouch, a roar that builds with the body shaking, a burst, then a glowing power stance until you move. */
	private static Clip powerSurge() {
		Pose stance = rest().legs(0, 0, 13).up(-1.0f).torso(18, 0, 0).head(8, 0, 0).headFree(0.5f).arms(-12, 0, 24);
		Pose charge = rest().legs(0, 0, 15).up(-1.4f).torso(8, 0, 0).head(-24, 0, 0).headFree(0.9f).arms(-18, 0, 19).shoulders(1.4f);
		Pose roar = charge.copy().torso(2, 0, 0).head(-32, 0, 0).arms(-22, 0, 22).shoulders(1.8f);
		Pose burst = rest().legs(0, 0, 12).up(0.4f).torso(-9, 0, 0).head(-14, 0, 0).headFree(0.8f).arms(-10, 0, 36);
		Pose power = rest().legs(0, 0, 10).torso(-2, 0, 0).head(6, 0, 0).headFree(0.6f).arms(-6, 0, 21);
		return new Clip()
			.at(8, stance, Clip.Ease.OUT)
			.at(16, charge)
			.at(SURGE_BURST - 2, roar)
			.at(SURGE_BURST + 1, burst, Clip.Ease.SNAP)
			.at(SURGE_LOOP, power)
			.at(SURGE_LOOP + 20, power.copy().torso(-3, 0, 0).head(4, 0, 0).arms(-7, 0, 23))
			.at(SURGE_LOOP + 40, power)
			.loopFrom(SURGE_LOOP)
			.still(SURGE_LOOP + 10)
			.layer((t, p) -> {
				// shaking that builds through the charge, then a steady simmer of power
				float k = t < 14 ? 0 : t < SURGE_BURST ? (t - 14) / (SURGE_BURST - 14) : t < SURGE_LOOP ? 1 - 0.8f * (t - SURGE_BURST) / (SURGE_LOOP - SURGE_BURST) : 0.2f;
				p[Pose.RIGHT_ARM + 2] += Mth.sin(t * 3.3f) * 2.2f * k;
				p[Pose.LEFT_ARM + 2] += Mth.sin(t * 2.9f + 2) * 2.2f * k;
				p[Pose.TORSO_ROLL] += Mth.sin(t * 3.7f) * 1.3f * k;
				p[Pose.HEAD_ROLL] += Mth.sin(t * 4.1f) * 1.6f * k;
				p[Pose.MOVE_RIGHT] += Mth.sin(t * 5.3f) * 0.25f * k;
			});
	}

	// ------------------------------------------------------------------ Jackpot Dance

	/**
	 * The dance's timing, shared with its aura and sounds: the aura bursts out at BURST, the loop starts at LOOP and
	 * lasts LENGTH ticks, on a beat every BEAT ticks; POSE is the big finishing pose (ticks into the loop).
	 */
	static final float JACKPOT_BURST = 10, JACKPOT_LOOP = 14, JACKPOT_BEAT = 8, JACKPOT_LENGTH = 72, JACKPOT_POSE = 58;

	/**
	 * A swaggering, bouncy victory dance on a quick beat: arms swung across the body side to side, fists pumped
	 * at the sky, kicks, a spin, and a wide power pose as the aura flares. Loops until you move.
	 */
	private static Clip jackpotDance() {
		Pose base = rest().legs(0, 0, 6).torso(5, 0, 0).head(-3, 0, 0).headFree(0.35f).arms(22, 0, 18).up(-0.6f);
		Pose charge = rest().torso(22, 0, 0).head(8, 0, 0).headFree(0.6f).arms(-24, 0, 22).legs(0, 0, 9).up(-1.5f).shoulders(0.8f);
		Pose burst = rest().torso(-10, 0, 0).head(-16, 0, 0).headFree(0.7f).arms(-10, 0, 62).legs(0, 0, 11).up(0.8f);
		// swung across to its left, stepping out to the right, hips the other way
		Pose swingR = rest().move(2.2f, 0, 0).lean(0, -4).torso(6, -18, 0).head(-2, 14, 4).headFree(0.45f)
			.rightArm(62, 36, 0).leftArm(36, -24, 44).rightLeg(0, 0, 15).leftLeg(0, 0, -2).up(-0.9f);
		Pose swingL = swingR.mirror();
		// both fists pumped at the sky, hips popping to one side and then the other
		Pose pumpR = rest().move(1.2f, 0, 0).lean(0, 4).arms(14, 0, 158).torso(-6, 0, -6).head(-14, 0, -6).headFree(0.45f)
			.rightLeg(22, 0, 5).leftLeg(-4, 0, 3).up(0.9f);
		Pose pumpL = pumpR.mirror();
		Pose pumpLow = rest().arms(18, 0, 122).torso(2, 0, 0).head(-6, 0, 0).headFree(0.45f).legs(0, 0, 7).up(-1.0f);
		Pose kickR = rest().rightLeg(58, 0, 16).leftLeg(-6, 0, 2).arms(6, 0, 96).torso(-7, 0, 0).head(-6, 0, 0).headFree(0.4f).up(1.4f);
		Pose kickL = kickR.mirror();
		Pose spin = rest().arms(4, 0, 84).legs(0, 0, 4).head(-6, 0, 0).headFree(0.6f).up(2.2f);
		// the finish: wide stance, chest out, head back, arms thrown down and out
		Pose power = rest().arms(-22, 0, 54).torso(-12, 0, 0).head(-18, 0, 0).headFree(0.85f).legs(0, 0, 13).up(-1.0f).shoulders(0.6f);
		float L = JACKPOT_LOOP;
		return new Clip()
			.at(6, charge, Clip.Ease.OUT)
			.at(JACKPOT_BURST + 1, burst, Clip.Ease.SNAP)
			.at(L, base, Clip.Ease.IN)
			.at(L + 4, swingR, Clip.Ease.OUT).at(L + 12, swingL, Clip.Ease.SMOOTH).at(L + 16, base, Clip.Ease.IN)
			.at(L + 19, pumpR, Clip.Ease.SNAP).at(L + 21, pumpLow, Clip.Ease.IN).at(L + 23, pumpL, Clip.Ease.SNAP).at(L + 25, pumpLow, Clip.Ease.IN)
			.at(L + 27, pumpR, Clip.Ease.SNAP).at(L + 29, pumpLow, Clip.Ease.IN).at(L + 31, pumpL, Clip.Ease.SNAP)
			.at(L + 35, base, Clip.Ease.IN)
			.at(L + 38, kickR, Clip.Ease.SNAP).at(L + 42, base, Clip.Ease.IN).at(L + 45, kickL, Clip.Ease.SNAP)
			.at(L + 48, spin, Clip.Ease.OUT).at(L + 55, spin.copy().up(0.6f))
			.at(L + JACKPOT_POSE, power, Clip.Ease.SNAP)
			.at(L + JACKPOT_POSE + 8, power.copy().torso(-13, 0, 0).head(-20, 0, 0).arms(-24, 0, 58))
			.at(L + JACKPOT_LENGTH, base)
			.loopFrom(L)
			.still(L + 19.5f)
			.layer((t, p) -> {
				if (t < L) return;
				float u = (t - L) % JACKPOT_LENGTH;
				// the groove: a bounce of the knees on every half beat, hardest on the beat
				if (u < 46 || u > JACKPOT_POSE + 10) {
					float half = (u % (JACKPOT_BEAT / 2)) / (JACKPOT_BEAT / 2);
					p[Pose.MOVE_UP] -= Mth.sin(half * (float) Math.PI) * (u % JACKPOT_BEAT < JACKPOT_BEAT / 2 ? 0.9f : 0.5f);
					p[Pose.HEAD_PITCH] += Mth.sin(half * (float) Math.PI) * 3;
				}
				// a full turn on the spot between the kicks and the finish
				if (u > 47 && u < 56) {
					float f = (u - 47) / 9f;
					p[Pose.ROOT_YAW] += 360 * f * f * (3 - 2 * f);
				}
			});
	}

	// ------------------------------------------------------------------ Shadow Clones

	/** The copies appear (one puff each), and later vanish. */
	static final float CLONES_IN = 14, CLONES_OUT = 72;

	/** A hand sign, smoke, and the copies take up a fighting stance with you before vanishing again. */
	private static Clip shadowClones() {
		Pose sign = rest().rightArm(98, 30, 0).leftArm(86, 33, 0).torso(5, 0, 0).head(8, 0, 0).headFree(0.5f).legs(0, 0, 6).up(-0.3f).shoulders(0.4f);
		Pose stance = rest().leftArm(84, -4, 10).rightArm(-26, 0, 14).torso(4, -20, 0).head(-2, 20, 0).headFree(0.7f)
			.rightLeg(-14, 0, 8).leftLeg(18, 0, 6).up(-0.8f);
		return new Clip()
			.at(6, sign, Clip.Ease.SNAP)
			.at(CLONES_IN + 6, sign.copy().head(10, 0, 0))
			.at(CLONES_IN + 12, stance, Clip.Ease.SNAP)
			.at(48, stance.copy().torso(5, -21, 0))
			.at(CLONES_OUT - 4, stance)
			.at(CLONES_OUT + 2, sign.copy().rightArm(92, 30, 0))
			.at(CLONES_OUT + 10, sign)
			.at(CLONES_OUT + 22, rest())
			.still(44)
			.layer((t, p) -> {
				if (t > 26 && t < CLONES_OUT) p[Pose.TORSO_PITCH] += Mth.sin(t * 0.25f) * 0.8f;
			});
	}

	// ------------------------------------------------------------------ Sun God Laugh

	/**
	 * The burst into the white form, the landing, and the laughing loop's start and length. SUN_BEATS are the drum
	 * beats in the loop (ba-dum ... ba-dum): springy hops on the first two, knee slaps on the others. SUN_HOPS are
	 * the bounces from foot to foot (ticks into the loop).
	 */
	static final float SUN_BURST = 11, SUN_LAND = 22, SUN_LOOP = 28, SUN_LOOP_LENGTH = 48;
	static final float[] SUN_BEATS = {0, 5, 24, 29}, SUN_HOPS = {12, 17};

	/**
	 * Crouch, burst into the air glowing white, land, and laugh: head thrown back with the arms flung wide,
	 * hopping to the drum and swaying from foot to foot, then doubled over slapping a knee, over and over.
	 */
	private static Clip sunGodLaugh() {
		Pose crouch = rest().torso(30, 0, 0).head(10, 0, 0).headFree(0.6f).arms(-20, 0, 26).up(-1.6f).legs(0, 0, 6);
		Pose burst = rest().up(6).arms(6, 0, 152).legs(0, 0, 16).head(-24, 0, 0).headFree(0.8f).torso(-12, 0, 0);
		Pose land = rest().up(-1.4f).arms(24, 0, 64).legs(0, 0, 11).torso(12, 0, 0).head(-8, 0, 0).headFree(0.6f);
		// head back, mouth to the sky, arms thrown wide and up
		Pose back = rest().torso(-14, 0, 0).head(-22, 0, 0).headFree(0.9f).arms(18, -6, 126).legs(0, 0, 10).shoulders(0.5f);
		Pose swayR = back.copy().move(1.8f, 0, 0).lean(0, 5).torso(-15, 0, 9).head(-24, 0, 10).rightArm(16, -6, 146).leftArm(22, -8, 104)
			.rightLeg(0, 0, 3).leftLeg(0, 0, 16);
		Pose swayL = swayR.mirror();
		// doubled over, the right hand coming down on the right knee as it comes up
		Pose wind = rest().torso(14, 0, 0).head(-22, 0, 0).headFree(0.9f).rightArm(118, 0, 42).leftArm(28, -6, 104).legs(0, 0, 9).rightLeg(16, 0, 6)
			.up(-0.4f).shoulders(0.4f);
		Pose slap = rest().torso(28, 0, 0).head(-34, 0, 0).headFree(0.9f).rightArm(30, 12, 8).leftArm(24, -6, 112).leftLeg(0, 0, 9).rightLeg(42, 0, 5)
			.up(-0.2f).shoulders(0.7f);
		Pose bent = rest().torso(24, 0, 0).head(-30, 0, 0).headFree(0.9f).arms(46, 18, 6).legs(0, 0, 10).up(-0.7f).shoulders(0.8f);
		float L = SUN_LOOP;
		return new Clip()
			.at(8, crouch, Clip.Ease.IN)
			.at(SUN_BURST + 2, burst, Clip.Ease.OUT)
			.at(18, burst.copy().up(6.8f).arms(6, 0, 158))
			.at(SUN_LAND, land, Clip.Ease.IN)
			.at(L, back, Clip.Ease.OUT)
			.at(L + 9, back.copy().torso(-16, 0, 0).head(-24, 0, 0).arms(16, -6, 134))
			.at(L + 12, swayR, Clip.Ease.OUT).at(L + 17, swayL, Clip.Ease.SMOOTH).at(L + 21, back)
			.at(L + 23, wind, Clip.Ease.OUT)
			.at(L + 24, slap, Clip.Ease.IN)
			.at(L + 27, wind.copy().rightArm(100, 0, 38))
			.at(L + 29, slap, Clip.Ease.IN)
			.at(L + 33, bent, Clip.Ease.OUT)
			.at(L + 41, bent.copy().torso(22, 0, 0).head(-31, 0, 4))
			.at(L + SUN_LOOP_LENGTH, back)
			.loopFrom(L)
			.still(L + 4)
			.layer((t, p) -> {
				if (t < SUN_LAND) return;
				float k = Math.min(1, (t - SUN_LAND) / 6);
				// belly laughs: quick shakes of the chest, shoulders and head
				float b = Mth.sin(t * 2.2f);
				p[Pose.TORSO_PITCH] += b * 3.2f * k;
				p[Pose.SHOULDERS] += Math.abs(Mth.sin(t * 2.2f + 0.6f)) * 0.6f * k;
				p[Pose.HEAD_PITCH] -= b * 3.5f * k;
				if (t < L) return;
				float u = (t - L) % SUN_LOOP_LENGTH;
				// springy hops on the first two drum beats, and smaller bounces swaying from foot to foot
				for (int i = 0; i < 2; i++) {
					float a = (u - SUN_BEATS[i]) / 5;
					if (a > 0 && a < 1) p[Pose.MOVE_UP] += 3.2f * Mth.sin(a * (float) Math.PI);
				}
				for (float h : SUN_HOPS) {
					float a = (u - h) / 4;
					if (a > 0 && a < 1) p[Pose.MOVE_UP] += 1.4f * Mth.sin(a * (float) Math.PI);
				}
			});
	}

	// ------------------------------------------------------------------ Jelly Time

	/** Arms in the air swaying side to side, then pumping arms and knees, over and over. */
	private static Clip jellyTime() {
		Pose up = rest().arms(8, 0, 162).legs(0, 0, 4).head(-6, 0, 0).headFree(0.3f);
		Pose centre = up.copy().up(-0.9f).arms(6, 0, 146).head(-2, 0, 0);
		Pose leanL = up.copy().lean(0, -9).torso(0, 0, -10).head(-6, 0, -8).arms(8, 0, 168).up(0.3f);
		Pose leanR = leanL.mirror();
		Pose pumpR = rest().rightArm(8, 0, 166).leftArm(60, -6, 40).rightLeg(18, 0, 3).leftLeg(-4, 0, 3).up(1.1f).torso(0, 0, 5)
			.head(-4, 0, -5).headFree(0.3f);
		Pose pumpL = pumpR.mirror();
		Clip clip = new Clip().at(0, centre)
			.at(8, leanL).at(16, centre, Clip.Ease.IN).at(24, leanR).at(32, centre, Clip.Ease.IN);
		float t = 32;
		for (int i = 0; i < 7; i++) clip.at(t += 4, i % 2 == 0 ? pumpR : pumpL, Clip.Ease.OUT);
		return clip.at(64, centre, Clip.Ease.IN)
			.loopFrom(0)
			.still(8)
			.layer((tt, p) -> {
				// the wobble: arms wave out and in, and the head follows the body a moment late
				addArm(p, true, 0, 0, Mth.sin(tt * QUARTER) * 9);
				addArm(p, false, 0, 0, Mth.sin(tt * QUARTER + 1.4f) * 9);
				p[Pose.HEAD_ROLL] += Mth.sin(tt * QUARTER / 2 - 0.9f) * 4;
				p[Pose.TORSO_ROLL] += Mth.sin(tt * QUARTER / 2) * 2;
			});
	}

	// ------------------------------------------------------------------ Dragon Ride

	/**
	 * The dragon's flight, shared by the rider's pose and the dragon (ShowProps). Flight time tau runs from the
	 * moment the rider is lifted (t = {@link #START}): before that the dragon rises out of the ground just in
	 * front, then it sweeps up into a loop round the spot. Positions are in pixels in the author frame from the
	 * player's feet (+x their left, +y up, +z forward).
	 */
	static final class Dragon {
		/** Loop radius and height, and ticks per lap. */
		static final float R = 24, H = 17, LAP = 96;
		/** When the rider is lifted, the ticks the sweep up into the loop takes, and when it starts to rise. */
		static final float START = 14, SWEEP = 26;
		/** Ticks between body segments, and between the head and the rider's seat. */
		static final float SPACING = 2.55f, LEAD = 3 * SPACING;
		/** Where it rises from (just in front of the rider), and how fast. */
		static final float RISE_Z = 5, RISE_SPEED = 1.7f, SEAT_Y = 0;
		private static final float OMEGA = (float) (2 * Math.PI / LAP), THETA0 = (float) (Math.PI / 2);

		private Dragon() {
		}

		/** The path at flight time tau, into out (x, y, z). */
		static float[] at(float tau, float[] out) {
			if (tau <= 0) {
				out[0] = 0;
				out[1] = SEAT_Y + RISE_SPEED * tau;
				out[2] = RISE_Z;
				return out;
			}
			if (tau >= SWEEP) {
				float th = THETA0 + OMEGA * (tau - SWEEP);
				out[0] = R * Mth.cos(th);
				out[1] = H + 4 * Mth.sin(2 * th - (float) Math.PI);
				out[2] = R * Mth.sin(th);
				return out;
			}
			// a smooth sweep (cubic Hermite) from straight up out of the ground into the loop
			float s = tau / SWEEP;
			float h00 = 2 * s * s * s - 3 * s * s + 1, h10 = s * s * s - 2 * s * s + s, h01 = -2 * s * s * s + 3 * s * s, h11 = s * s * s - s * s;
			float th = THETA0;
			float px = R * Mth.cos(th), py = H + 4 * Mth.sin(2 * th - (float) Math.PI), pz = R * Mth.sin(th);
			float tx = -R * Mth.sin(th) * OMEGA * SWEEP, ty = 8 * Mth.cos(2 * th - (float) Math.PI) * OMEGA * SWEEP, tz = R * Mth.cos(th) * OMEGA * SWEEP;
			float ux = 0, uy = RISE_SPEED * SWEEP, uz = 0.6f * SWEEP;
			out[0] = h10 * ux + h01 * px + h11 * tx;
			out[1] = h00 * SEAT_Y + h10 * uy + h01 * py + h11 * ty;
			out[2] = h00 * RISE_Z + h10 * uz + h01 * pz + h11 * tz;
			return out;
		}

		/** Which way the path heads at tau (unit vector, numerically). */
		static float[] heading(float tau, float[] out) {
			float[] a = at(tau - 0.5f, new float[3]), b = at(tau + 0.5f, new float[3]);
			float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
			float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (len < 1e-4f) {
				out[0] = 0;
				out[1] = 1;
				out[2] = 0;
				return out;
			}
			out[0] = dx / len;
			out[1] = dy / len;
			out[2] = dz / len;
			return out;
		}

		/** How far it banks into the turn (degrees, toward its right), from how fast the heading turns. */
		static float bank(float tau) {
			float[] a = heading(tau - 1, new float[3]), b = heading(tau + 1, new float[3]);
			float turn = (float) (Math.atan2(-b[0], b[2]) - Math.atan2(-a[0], a[2]));
			if (turn > Math.PI) turn -= (float) (2 * Math.PI);
			if (turn < -Math.PI) turn += (float) (2 * Math.PI);
			float flat = (float) Math.sqrt(a[0] * a[0] + a[2] * a[2]);
			return Math.max(-24, Math.min(24, turn / 2 * 180 / (float) Math.PI * 9)) * flat;
		}

		/** How fast the loop flies (pixels a tick): body points SPACING ticks apart are this far apart times SPACING. */
		static final float SPEED = R * OMEGA;
		/** How high the rider is carried while you walk. */
		static final float TRAVEL_H = 16;
		/** While walking the body bunches up (its points closer together), so it trails about three and a half blocks. */
		static final float TRAVEL_SQUEEZE = 0.62f;

		/**
		 * While you walk: the dragon carries you along, its body trailing straight back from under you with a
		 * slither, curving round toward the inside of a turn. s is how far along the body (pixels, + ahead of the
		 * rider, - behind); turn is how fast you turn (degrees a tick, + right). Unturned: facing +z. Its slither
		 * repeats every lap, so the rider (drawn from the clip's looping time) and the body stay together.
		 */
		static float[] travel(float s, float raw, float turn, float[] out) {
			float back = Math.max(0, -s);
			float wave = Math.min(1, back / 12);
			float bend = Math.max(-1, Math.min(1, turn / 8));
			// +x is the rider's left: a right turn bends the tail round to the right
			out[0] = Mth.sin(raw * (float) (Math.PI * 8 / LAP) + s * 0.12f) * 2.4f * wave - bend * back * Math.min(back, 36) * 0.011f;
			out[1] = TRAVEL_H + Mth.sin(raw * (float) (Math.PI * 10 / LAP) + s * 0.15f) * 1.4f * (0.4f + 0.6f * wave) - back * 0.04f;
			out[2] = s;
			return out;
		}

		/**
		 * Where a point of the body (flight time `at`) is, and which way it heads, between the loop (motion 0) and
		 * carrying a walking rider (motion 1), turned `heading` degrees to the right. tau is the rider's flight time.
		 */
		static void place(float at, float tau, float raw, float motion, float turn, float heading, float[] pos, float[] dir) {
			at(at, pos);
			heading(at, dir);
			float m = motion * Math.min(1, Math.max(0, tau / 6));
			if (m <= 0.001f) return;
			float s = (at - tau) * SPEED * TRAVEL_SQUEEZE;
			float[] p = travel(s, raw, turn, new float[3]), a = travel(s - 0.5f, raw, turn, new float[3]), b = travel(s + 0.5f, raw, turn, new float[3]);
			float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
			float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			// turn the walking shape to the way you're going (heading is to the right, so toward -x)
			float h = heading * Mth.DEG_TO_RAD, c = Mth.cos(h), sn = Mth.sin(h);
			float px = p[0] * c - p[2] * sn, pz = p[0] * sn + p[2] * c;
			float tx = (dx * c - dz * sn) / len, tz = (dx * sn + dz * c) / len, ty = dy / len;
			pos[0] += (px - pos[0]) * m;
			pos[1] += (p[1] - pos[1]) * m;
			pos[2] += (pz - pos[2]) * m;
			dir[0] += (tx - dir[0]) * m;
			dir[1] += (ty - dir[1]) * m;
			dir[2] += (tz - dir[2]) * m;
			float dl = (float) Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
			if (dl > 1e-4f) {
				dir[0] /= dl;
				dir[1] /= dl;
				dir[2] /= dl;
			}
		}

		/** How far the body banks at `at` (degrees to its right), between the loop and walking. */
		static float bank(float at, float tau, float motion, float turn) {
			float m = motion * Math.min(1, Math.max(0, tau / 6));
			float walking = Math.max(-28, Math.min(28, turn * 2.4f));
			return bank(at) + (walking - bank(at)) * m;
		}
	}

	/** The dragon rises under the rider (who hops up astride it) and carries them round in loops until they move. */
	private static Clip dragonRide() {
		Pose crouch = rest().torso(18, 0, 0).arms(-20, 0, 14).up(-1.2f).legs(0, 0, 6).head(-6, 0, 0);
		Pose astride = rest().legs(74, 0, 26).torso(10, 0, 0).leftArm(62, 12, 8).rightArm(40, -8, 18).head(-6, 0, 0).headFree(0.85f);
		Pose cheer = astride.copy().rightArm(166, 0, -12).torso(4, 0, 0).head(-12, 0, 0);
		return new Clip()
			.at(6, crouch, Clip.Ease.OUT)
			.at(Dragon.START - 2, crouch.copy().up(-1.4f))
			.at(Dragon.START + 4, astride, Clip.Ease.OUT)
			.at(Dragon.START + 30, astride)
			.at(Dragon.START + 38, cheer, Clip.Ease.OUT)
			.at(Dragon.START + 52, cheer)
			.at(Dragon.START + 62, astride)
			.at(Dragon.START + 30 + Dragon.LAP, astride)
			.loopFrom(Dragon.START + 30)
			.still(Dragon.START + 46)
			.layer((t, p) -> {
				float tau = t - Dragon.START;
				// the loop repeats in whole laps, so the flight time follows the clip's wrapped time
				float[] pos = new float[3];
				if (tau < -6) return;
				if (tau < 0) {
					// the hop up onto its back
					float k = smooth((tau + 6) / 6);
					Dragon.at(0, pos);
					p[Pose.MOVE_UP] += pos[1] * k + Mth.sin(k * (float) Math.PI) * 5;
					p[Pose.MOVE_FORWARD] += pos[2] * k;
					seat(p);
					return;
				}
				// round the loop, or carried along while you walk
				float[] dir = new float[3];
				Dragon.place(tau, tau, t, p[Pose.MOTION], p[Pose.TURN], p[Pose.HEADING], pos, dir);
				float flat = (float) Math.sqrt(dir[0] * dir[0] + dir[2] * dir[2]);
				p[Pose.MOVE_RIGHT] -= pos[0];
				p[Pose.MOVE_UP] += pos[1];
				p[Pose.MOVE_FORWARD] += pos[2];
				float k = Math.min(1, tau / 6);
				p[Pose.ROOT_YAW] += (float) Math.toDegrees(Math.atan2(-dir[0], dir[2])) * Math.min(1, flat * 3);
				p[Pose.ROOT_PITCH] -= (float) Math.toDegrees(Math.atan2(dir[1], flat)) * 0.8f * k;
				p[Pose.ROOT_ROLL] -= Dragon.bank(tau, tau, p[Pose.MOTION], p[Pose.TURN]) * k;
				seat(p);
				// sway with the dragon's body
				p[Pose.TORSO_ROLL] += Mth.sin(t * 8 * (float) Math.PI / Dragon.LAP) * 2;
			});
	}

	// ------------------------------------------------------------------ Spaceship Ride

	/** How high (pixels) the ship carries its rider, and when it has risen. */
	static final float SHIP_HOVER = 12, SHIP_UP = 18, SHIP_LOOP = 120;

	/** Sits into a little spaceship that rises and hovers, bobbing and swaying, hands on the controls. */
	static void shipFloat(float t, float[] p) {
		float rise = SHIP_HOVER * smooth((t - 8) / (SHIP_UP - 8));
		float live = smooth((t - 10) / 14);
		// every sway fits its loop (SHIP_LOOP ticks) a whole number of times, so the loop has no seam
		float w = 2 * (float) Math.PI / SHIP_LOOP;
		p[Pose.MOVE_UP] += rise + Mth.sin(t * w * 3) * 1.5f * live;
		// Steered: nose down into the way you go, banking into turns; the idle sway settles while it flies.
		float m = p[Pose.MOTION], calm = 1 - 0.7f * m;
		p[Pose.ROOT_PITCH] += (Mth.sin(t * w * 2) * 3 * calm - 1) * live + 7 * m;
		p[Pose.ROOT_ROLL] += Mth.sin(t * w * 3 + 1) * 4 * calm * live - EmoteClips.bank(p, 2.6f, 26);
		p[Pose.ROOT_YAW] += Mth.sin(t * w) * 9 * calm * live + p[Pose.HEADING];
	}

	private static Clip spaceshipRide() {
		Pose crouch = rest().up(-0.8f).torso(12, 0, 0).arms(16, 0, 10).legs(0, 0, 4);
		Pose seated = rest().legs(84, 6, 4).torso(-2, 0, 0).arms(50, 14, 0).head(-4, 0, 0).headFree(0.4f).cape(80);
		Pose lean = seated.copy().torso(4, 0, 0).arms(58, 12, 0).head(-8, 0, 0);
		return new Clip()
			.at(4, crouch)
			.at(10, seated, Clip.Ease.OUT)
			.at(30, seated)
			.at(60, lean)
			.at(90, seated)
			.at(120, lean.copy().torso(2, -6, 0).head(-6, -10, 0))
			.at(30 + SHIP_LOOP, seated)
			.loopFrom(30)
			.still(40)
			.layer((t, p) -> {
				seat(p);
				shipFloat(t, p);
			});
	}

	// ------------------------------------------------------------------ Doomscrolling

	/** The loop: scrolling, a laugh, more scrolling, a shocked gasp. The screen jumps on each flick of the thumb. */
	static final float SCROLL_IN = 8, SCROLL_LOOP = 160, SCROLL_LAUGH = 52, SCROLL_SHOCK = 114, FLICK = 9;

	/** Is the thumb flicking at clip time t (the screen moves on a little each time)? */
	static boolean scrolling(float t) {
		float u = (t - SCROLL_IN) % SCROLL_LOOP;
		return t > SCROLL_IN + 2 && !(u > SCROLL_LAUGH - SCROLL_IN - 4 && u < 72 - SCROLL_IN) && !(u > SCROLL_SHOCK - SCROLL_IN - 2 && u < 136 - SCROLL_IN);
	}

	/** Hunched over a phone, thumb flicking; now and then a laugh, and a shocked gasp with a hand to the mouth. */
	private static Clip doomscrolling() {
		Pose hunch = rest().torso(18, 0, 0).head(20, 0, 0).headFree(0.95f).shoulders(0.5f).rightArm(78, 34, 0).leftArm(16, 12, 6).up(-0.2f);
		Pose laugh = hunch.copy().torso(14, 0, 0).head(8, 0, 4).shoulders(0.9f).leftArm(34, 30, 0);
		Pose shock = rest().torso(2, 0, 0).head(-8, 0, 0).headFree(0.95f).rightArm(80, 26, 0).leftArm(126, 40, 0).shoulders(1.0f).up(0.3f);
		float base = SCROLL_IN;
		return new Clip()
			.at(base, hunch)
			.at(SCROLL_LAUGH - 2, hunch)
			.at(SCROLL_LAUGH + 2, laugh, Clip.Ease.OUT)
			.at(66, laugh)
			.at(72, hunch)
			.at(SCROLL_SHOCK, hunch)
			.at(SCROLL_SHOCK + 3, shock, Clip.Ease.SNAP)
			.at(128, shock.copy().head(-6, 0, 0))
			.at(136, hunch)
			.at(base + SCROLL_LOOP, hunch)
			.loopFrom(base)
			.still(SCROLL_SHOCK + 6)
			.layer((t, p) -> {
				// the thumb: a quick flick of the hand every few ticks
				if (scrolling(t)) {
					float f = ((t - SCROLL_IN) % FLICK) / 3f;
					if (f < 1) {
						float k = Mth.sin(f * (float) Math.PI);
						addArm(p, true, 3 * k, 2 * k, 0);
					}
				}
				// laughing: the shoulders shake
				if (t > SCROLL_LAUGH && t < 70) {
					float k = Math.min(1, (t - SCROLL_LAUGH) / 3) * Math.min(1, (70 - t) / 4);
					float b = Mth.sin(t * 1.7f);
					p[Pose.SHOULDERS] += Math.abs(b) * 0.9f * k;
					p[Pose.TORSO_PITCH] += b * 2.2f * k;
					p[Pose.HEAD_PITCH] -= b * 2 * k;
				}
				p[Pose.TORSO_PITCH] += Mth.sin(t * 0.11f) * 0.8f;
			});
	}

	// ------------------------------------------------------------------ Popcorn

	/** The loop: two handfuls, then one piece thrown up and caught in the mouth. */
	static final float POP_IN = 12, POP_LOOP = 120, POP_TOSS = 100, POP_CATCH = 109;

	/** Sits down with a bucket of popcorn in the lap; munches handfuls; throws one up and catches it. */
	private static Clip popcorn() {
		Pose seated = rest().legs(90, 10, 0).torso(-4, 0, 0).leftArm(32, 34, 0).rightArm(30, 30, 0).head(4, 0, 0).headFree(0.5f).cape(100);
		Pose reach = seated.copy().rightArm(40, 34, 0).head(10, -4, 0).torso(0, 0, 0);
		Pose mouth = seated.copy().rightArm(136, 42, 0).head(-2, 0, 0);
		Pose chew = seated.copy().rightArm(70, 26, 6).head(2, 0, 0);
		Pose throwUp = seated.copy().rightArm(124, 10, -6).head(-14, 0, 0).torso(-6, 0, 0);
		Pose catching = seated.copy().rightArm(50, 18, 8).head(-36, 0, 0).headFree(0.9f).torso(-12, 0, 0);
		Clip clip = new Clip()
			.at(5, rest().legs(40, 4, 0).torso(12, 0, 0).leftArm(30, 30, 0).rightArm(15, 0, 8).cape(40), Clip.Ease.IN)
			.at(POP_IN, seated, Clip.Ease.OUT);
		float t = POP_IN;
		for (int i = 0; i < 2; i++) {
			clip.at(t + 6, reach).at(t + 10, reach.copy().rightArm(36, 34, 0))
				.at(t + 18, mouth, Clip.Ease.OUT).at(t + 22, mouth)
				.at(t + 28, chew).at(t + 36, seated);
			t += 36;
		}
		return clip
			.at(POP_TOSS - 10, reach).at(POP_TOSS - 6, reach.copy().rightArm(36, 34, 0))
			.at(POP_TOSS, throwUp, Clip.Ease.SNAP)
			.at(POP_CATCH - 2, catching)
			.at(POP_CATCH + 4, catching.copy().head(-30, 0, 0))
			.at(POP_IN + POP_LOOP, seated)
			.loopFrom(POP_IN)
			.still(POP_IN + 20)
			.layer((tt, p) -> {
				seat(p);
				// chewing
				float u = (tt - POP_IN) % 36;
				boolean munch = tt > POP_IN && tt < POP_TOSS - 12 && u > 18 && u < 34 || tt > POP_CATCH && tt < POP_CATCH + 12;
				if (munch) p[Pose.HEAD_PITCH] += Math.abs(Mth.sin(tt * 1.2f)) * 3;
			});
	}
}
