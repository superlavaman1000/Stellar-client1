package com.stellarclient.emotes;

import com.stellarclient.cosmetics.Cosmetic;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * The animation of every emote in {@link Cosmetic} (slot EMOTE). All original, made for a blocky player whose
 * arms and legs don't bend: poses are kept clear of the body so nothing cuts through it.
 *
 * <p>To add an emote: add it to {@link Cosmetic} with {@code Slot.EMOTE}, write its clip here, and run
 * {@code node tools/catalog/sync.js} so the store and Stellar Social know it. Props and light that come with
 * an emote (a sleigh, sparks) are {@link EmoteExtras}; {@link PropEmotes} has examples.
 */
public final class EmoteClips {
	private static final Map<Cosmetic, Clip> CLIPS = new EnumMap<>(Cosmetic.class);

	private EmoteClips() {
	}

	/** The emote's animation, or null if c isn't an emote. */
	public static Clip of(Cosmetic c) {
		return c == null ? null : CLIPS.get(c);
	}

	private static Pose rest() {
		return Pose.rest();
	}

	/**
	 * The rides: they keep going while you walk, run and turn, facing and banking with your movement (only the
	 * picture moves: you walk at your normal speed, on the ground).
	 */
	public static boolean steerable(Cosmetic c) {
		return c == Cosmetic.EMOTE_DRAGON_RIDE || c == Cosmetic.EMOTE_SPACESHIP_RIDE || c == Cosmetic.EMOTE_SLEIGH_RIDE;
	}

	/** How far a ride banks into a turn (degrees, to its right) from a pose's movement channels. */
	static float bank(float[] p, float perDegree, float max) {
		return Math.max(-max, Math.min(max, p[Pose.TURN] * perDegree)) * p[Pose.MOTION];
	}

	static {
		CLIPS.put(Cosmetic.EMOTE_WAVE, wave());
		CLIPS.put(Cosmetic.EMOTE_CLAP, clap());
		CLIPS.put(Cosmetic.EMOTE_GG, gg());
		CLIPS.put(Cosmetic.EMOTE_POINT, point());
		CLIPS.put(Cosmetic.EMOTE_SALUTE, salute());
		CLIPS.put(Cosmetic.EMOTE_BOW, bow());
		CLIPS.put(Cosmetic.EMOTE_SHRUG, shrug());
		CLIPS.put(Cosmetic.EMOTE_SIT, sit());
		CLIPS.put(Cosmetic.EMOTE_FACEPALM, facepalm());
		CLIPS.put(Cosmetic.EMOTE_VICTORY, victory());
		CLIPS.put(Cosmetic.EMOTE_STAR_JUMPS, starJumps());
		CLIPS.put(Cosmetic.EMOTE_STAR_SHUFFLE, starShuffle());
		CLIPS.put(Cosmetic.EMOTE_ORBIT, orbit());
		CLIPS.put(Cosmetic.EMOTE_SUPERNOVA, supernova());
		// the emotes with props and effects of their own
		ShowClips.register(CLIPS);
		PropEmotes.register(CLIPS);
	}

	/** The right arm goes up and swings side to side four times. */
	private static Clip wave() {
		Pose high = rest().rightArm(8, 0, 168).leftArm(0, 0, 4).torso(0, 0, -2).head(0, 0, 6);
		Pose low = high.copy().rightArm(8, 0, 134);
		return new Clip()
			.at(7, high.copy().rightArm(8, 0, 156), Clip.Ease.SNAP)
			.at(12, low).at(17, high).at(22, low).at(27, high).at(32, low)
			.at(37, high.copy().rightArm(8, 0, 152))
			.at(46, rest())
			.still(17);
	}

	/** Both arms come up in front and the hands meet six times. */
	private static Clip clap() {
		Pose apart = rest().arms(62, 5, 0).torso(4, 0, 0).head(3, 0, 0);
		Pose together = rest().arms(65, 23, 0).torso(5, 0, 0).head(4, 0, 0);
		Clip clip = new Clip().at(6, apart);
		float t = 6;
		for (int i = 0; i < 6; i++) {
			clip.at(t += 3, together, Clip.Ease.IN);
			clip.at(t += 4, apart, Clip.Ease.OUT);
		}
		return clip.at(t + 9, rest()).still(9);
	}

	/** A fist held out in front with a couple of small pumps, other hand resting out from the hip. */
	private static Clip gg() {
		Pose out = rest().rightArm(82, -4, 0).leftArm(-8, 0, 14).torso(-3, -8, 0).head(-4, 6, 4);
		Pose pump = out.copy().rightArm(92, -4, 0);
		return new Clip()
			.at(7, pump, Clip.Ease.SNAP)
			.at(11, out).at(15, pump).at(19, out).at(23, pump).at(27, out)
			.at(34, out)
			.at(44, rest())
			.still(15);
	}

	/** Draws the right arm back, then points straight ahead with the shoulder behind it. */
	private static Clip point() {
		Pose back = rest().rightArm(-18, 0, 10).torso(0, 12, 0).leftArm(6, 0, 4);
		Pose aim = rest().rightArm(88, -14, 0).leftArm(-20, 0, 8).torso(4, -14, 0).head(0, 14, 0)
			.rightLeg(10, 0, 0).leftLeg(-10, 0, 0);
		return new Clip()
			.at(5, back)
			.at(10, aim, Clip.Ease.SNAP)
			.at(16, aim.copy().rightArm(93, -14, 0))
			.at(21, aim)
			.at(30, aim)
			.at(40, rest())
			.still(16);
	}

	/** Snaps the right hand up to the brow, holds, and snaps it back down. */
	private static Clip salute() {
		Pose attention = rest().torso(-2, 0, 0).headFree(0.6f);
		Pose hand = attention.copy().rightArm(146, 22, 0).head(-3, 0, 0);
		return new Clip()
			.at(4, attention)
			.at(9, hand, Clip.Ease.SNAP)
			.at(30, hand)
			.at(35, attention, Clip.Ease.IN)
			.at(46, rest())
			.still(14);
	}

	/** One arm across the waist, the other behind the back, and a bend at the hips. */
	private static Clip bow() {
		Pose ready = rest().rightArm(40, 50, 0).leftArm(-25, 30, 0).headFree(0.4f);
		Pose down = rest().torso(40, 0, 0).head(4, 0, 0).headFree(1).rightArm(48, 60, 0).leftArm(-14, 30, 0).move(0, 0, -1f);
		return new Clip()
			.at(6, ready)
			.at(18, down)
			.at(32, down)
			.at(44, ready)
			.at(54, rest())
			.still(22);
	}

	/** Shoulders up, hands out, head to one side; then again to the other. */
	private static Clip shrug() {
		Pose up = rest().arms(18, -25, 34).shoulders(1.6f).head(0, 0, 10).torso(-3, 0, 0);
		Pose between = rest().arms(10, -15, 20).shoulders(0.4f).head(0, 0, 3);
		return new Clip()
			.at(7, up, Clip.Ease.SNAP)
			.at(16, up)
			.at(22, between)
			.at(28, up.copy().head(0, 0, -9), Clip.Ease.SNAP)
			.at(34, up.copy().head(0, 0, -9))
			.at(42, rest())
			.still(12);
	}

	/** Sits down on the ground leaning back on both hands, and stays there breathing until stopped. */
	private static Clip sit() {
		Pose seated = rest().legs(90, 10, 0).torso(-8, 0, 0).arms(-22, 0, 9).cape(100);
		Pose breathe = seated.copy().torso(-6, 0, 0).arms(-24, 0, 10).head(2, 0, 3);
		return new Clip()
			.at(5, rest().legs(40, 4, 0).torso(12, 0, 0).arms(15, 0, 8).cape(40), Clip.Ease.IN)
			.at(12, seated, Clip.Ease.OUT)
			.at(42, breathe)
			.at(72, seated)
			.loopFrom(12)
			.still(30)
			// The legs don't bend, so the hips come down as far as the legs have swung forward: feet stay on the ground.
			.layer((t, p) -> {
				float a = -p[Pose.RIGHT_LEG] * Mth.DEG_TO_RAD;
				p[Pose.MOVE_UP] += 12 * Mth.cos(a) + 2 * Mth.sin(a) - 12;
			});
	}

	/** Hand over the face, head down, a slow shake of the head. */
	private static Clip facepalm() {
		Pose hand = rest().rightArm(124, 36, 0).head(12, 0, 0).headFree(0.85f).torso(7, 0, 0).leftArm(0, 0, 5);
		return new Clip()
			.at(8, hand, Clip.Ease.OUT)
			.at(15, hand.copy().head(14, -6, 0))
			.at(22, hand.copy().head(14, 6, 0))
			.at(29, hand.copy().head(14, -5, 0))
			.at(36, hand.copy().head(15, 0, 0))
			.at(44, hand.copy().head(15, 0, 0))
			.at(56, rest())
			.still(18);
	}

	/** A crouch, a jump with one fist punched at the sky, and the fist held high on landing. */
	private static Clip victory() {
		Pose fist = rest().rightArm(176, 0, 0).leftArm(-14, 0, 24).head(-12, 0, 0);
		return new Clip()
			.at(5, rest().torso(14, 0, 0).arms(-30, 0, 8).head(6, 0, 0))
			.at(9, fist.copy().up(5).torso(-6, 0, 0).rightLeg(20, 0, 3).leftLeg(-16, 0, 3), Clip.Ease.OUT)
			.at(13, fist.copy().up(8).torso(-8, 0, 0).rightLeg(28, 0, 4).leftLeg(-22, 0, 4), Clip.Ease.OUT)
			.at(18, fist.copy().torso(6, 0, 0), Clip.Ease.IN)
			.at(22, fist)
			.at(33, fist)
			.at(44, rest())
			.still(13);
	}

	/** Jumping jacks, over and over. */
	private static Clip starJumps() {
		Pose air = rest().up(3.5f).arms(0, 0, 82).legs(0, 0, 11);
		return new Clip()
			.at(0, rest().arms(0, 0, 4))
			.at(3.5f, air, Clip.Ease.OUT)
			.at(7, rest().up(-0.6f).arms(0, 0, 160).legs(0, 0, 20).head(-5, 0, 0), Clip.Ease.IN)
			.at(10.5f, air, Clip.Ease.OUT)
			.at(14, rest().arms(0, 0, 4), Clip.Ease.IN)
			.loopFrom(0)
			.still(7);
	}

	/** A side-to-side step: two bounces to the right with the right arm punching up, then two to the left. */
	private static Clip starShuffle() {
		Pose centre = rest().arms(30, 16, 6).torso(6, 0, 0).up(-0.3f).legs(0, 0, 3);
		Pose right = rest().move(2.6f, 1.2f, 0).lean(0, 5).torso(0, 18, 4).head(0, -18, -4)
			.rightArm(74, 6, 18).leftArm(-30, 0, 14).rightLeg(0, 0, 16).leftLeg(0, 0, -5);
		Pose rightHigh = right.copy().rightArm(128, 0, 22).leftArm(-38, 0, 18);
		return new Clip()
			.at(0, centre)
			.at(4, right, Clip.Ease.OUT).at(8, centre, Clip.Ease.IN)
			.at(12, rightHigh, Clip.Ease.OUT).at(16, centre, Clip.Ease.IN)
			.at(20, right.mirror(), Clip.Ease.OUT).at(24, centre, Clip.Ease.IN)
			.at(28, rightHigh.mirror(), Clip.Ease.OUT).at(32, centre, Clip.Ease.IN)
			.loopFrom(0)
			.still(12);
	}

	/** Winds up, then spins on the spot with both arms out, banking them like wings. */
	private static Clip orbit() {
		Pose bankRight = rest().rightArm(0, 0, 72).leftArm(0, 0, 104).up(1.2f).rightLeg(0, 0, 3).leftLeg(0, 0, 12).head(-4, 0, 0);
		Pose level = rest().arms(0, 0, 88).up(0.2f).legs(0, 0, 4);
		return new Clip()
			.at(5, rest().spin(-28).torso(4, -24, 0).arms(10, 10, 28).up(-0.3f))
			.at(10, level, Clip.Ease.IN)
			.at(20, bankRight).at(30, level).at(40, bankRight.mirror()).at(50, level)
			.loopFrom(10)
			.still(20)
			// One turn every two seconds, at a steady speed, carried on from the wind-up.
			.layer((t, p) -> {
				if (t > 10) p[Pose.ROOT_YAW] += (t - 10) * 9;
			});
	}

	/** Curls up and trembles while charging, then bursts into the air spinning with arms and legs flung out. */
	private static Clip supernova() {
		Pose charge = rest().torso(28, 0, 0).head(10, 0, 0).headFree(0.7f).arms(55, 46, 0).up(-0.9f).rightLeg(22, 0, 2).leftLeg(-22, 0, 2);
		Pose burst = rest().up(11).arms(0, 0, 124).legs(0, 0, 27).head(-18, 0, 0).headFree(0.7f).torso(-10, 0, 0);
		return new Clip()
			.at(8, charge)
			.at(28, charge.copy().torso(34, 0, 0).up(-1.2f))
			.at(31, rest().up(3).arms(0, 0, 60).legs(0, 0, 10).torso(-6, 0, 0).headFree(0.7f), Clip.Ease.IN)
			.at(36, burst, Clip.Ease.OUT)
			.at(45, burst.copy().up(12))
			.at(52, rest().up(-0.3f).arms(0, 0, 48).legs(0, 0, 12).torso(8, 0, 0), Clip.Ease.IN)
			.at(58, rest().arms(0, 0, 22))
			.at(68, rest())
			.still(42)
			.layer((t, p) -> {
				// Trembling that builds through the charge.
				if (t > 8 && t < 30) {
					float k = (t - 8) / 22f;
					float shake = Mth.sin(t * 2.9f) * 2.6f * k;
					p[Pose.RIGHT_ARM + 1] += shake;
					p[Pose.LEFT_ARM + 1] += shake;
					p[Pose.TORSO_ROLL] += Mth.sin(t * 3.7f) * 1.4f * k;
					p[Pose.HEAD_ROLL] += Mth.sin(t * 3.3f) * 2.0f * k;
				}
				// Two full turns in the air.
				if (t > 31) {
					float f = Math.min(1, (t - 31) / 21f);
					p[Pose.ROOT_YAW] += 720 * f * f * (3 - 2 * f);
				}
			});
	}
}
