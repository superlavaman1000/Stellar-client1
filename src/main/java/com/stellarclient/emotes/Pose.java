package com.stellarclient.emotes;

/**
 * One full-body pose of the player model for an emote, as a row of numbers so two poses can be blended.
 * Angles are in degrees and distances in skin pixels (a player is 32 tall).
 *
 * <p>The body is a small skeleton: the whole model can move, turn and lean about its feet; the torso bends at
 * the hips and carries the head and both arms with it; the legs hang from the hips. The methods here take
 * angles the way you'd describe them, the same for both sides (an arm raised "out" goes away from the body
 * whichever arm it is), and store them in the model's own terms.
 */
public final class Pose {
	static final int MOVE_RIGHT = 0, MOVE_UP = 1, MOVE_FORWARD = 2;
	static final int ROOT_PITCH = 3, ROOT_YAW = 4, ROOT_ROLL = 5;
	static final int TORSO_PITCH = 6, TORSO_YAW = 7, TORSO_ROLL = 8;
	static final int HEAD_PITCH = 9, HEAD_YAW = 10, HEAD_ROLL = 11;
	static final int RIGHT_ARM = 12, LEFT_ARM = 15, RIGHT_LEG = 18, LEFT_LEG = 21;
	/** Both shoulders lifted by this many pixels (a shrug). */
	static final int SHOULDERS = 24;
	/** Extra swing of the cape away from the back, in the units of the player's cape lean. */
	static final int CAPE = 25;
	/** How much the head still follows where the player looks: 0 (full) to 1 (not at all). */
	static final int HEAD_FREE = 26;
	/**
	 * Not a pose: how the player is moving, for the rides you can steer (written by {@link Emotes}, read by the clip's layer
	 * and the props). MOTION is 0 standing to 1 walking or running, TURN how fast the body turns (degrees a tick, + to
	 * its right), HEADING which way it moves compared with where the body faces (degrees, + to its right).
	 */
	static final int MOTION = 27, TURN = 28, HEADING = 29;
	static final int SIZE = 30;

	final float[] v = new float[SIZE];

	public static Pose rest() {
		return new Pose();
	}

	public Pose copy() {
		Pose p = new Pose();
		System.arraycopy(v, 0, p.v, 0, SIZE);
		return p;
	}

	/** The same pose the other way round: left and right swapped. */
	public Pose mirror() {
		Pose p = copy();
		for (int i : new int[] {MOVE_RIGHT, ROOT_YAW, ROOT_ROLL, TORSO_YAW, TORSO_ROLL, HEAD_YAW, HEAD_ROLL}) p.v[i] = -v[i];
		for (int[] pair : new int[][] {{RIGHT_ARM, LEFT_ARM}, {RIGHT_LEG, LEFT_LEG}}) {
			for (int side = 0; side < 2; side++) {
				int from = pair[side], to = pair[1 - side];
				p.v[to] = v[from];
				p.v[to + 1] = -v[from + 1];
				p.v[to + 2] = -v[from + 2];
			}
		}
		return p;
	}

	/** Moves the whole body: to its right, up and forward. */
	public Pose move(float right, float up, float forward) {
		v[MOVE_RIGHT] = right;
		v[MOVE_UP] = up;
		v[MOVE_FORWARD] = forward;
		return this;
	}

	/** Raises (or with a negative number sinks) the whole body. */
	public Pose up(float up) {
		v[MOVE_UP] = up;
		return this;
	}

	/** Turns the whole body about its feet: clockwise seen from above, so 90 faces its right. */
	public Pose spin(float degrees) {
		v[ROOT_YAW] = degrees;
		return this;
	}

	/** Leans the whole body about its feet: forward, and towards its right side. */
	public Pose lean(float forward, float right) {
		v[ROOT_PITCH] = forward;
		v[ROOT_ROLL] = -right;
		return this;
	}

	/** Bends the torso at the hips: forward, twisted towards its right, and tilted towards its right side. */
	public Pose torso(float forward, float twistRight, float tiltRight) {
		v[TORSO_PITCH] = forward;
		v[TORSO_YAW] = twistRight;
		v[TORSO_ROLL] = -tiltRight;
		return this;
	}

	/** Moves the head on top of where the player looks: nodding down, turned right, tilted to its right. */
	public Pose head(float down, float right, float tiltRight) {
		v[HEAD_PITCH] = down;
		v[HEAD_YAW] = right;
		v[HEAD_ROLL] = -tiltRight;
		return this;
	}

	/** How far the head stops following the player's look and stays with the torso: 0 follows, 1 doesn't. */
	public Pose headFree(float amount) {
		v[HEAD_FREE] = amount;
		return this;
	}

	/**
	 * The right arm: swung forward (180 is straight up, negative is behind), turned in across the body, and
	 * raised out to the side (90 is level, 180 straight up).
	 */
	public Pose rightArm(float forward, float in, float out) {
		v[RIGHT_ARM] = -forward;
		v[RIGHT_ARM + 1] = -in;
		v[RIGHT_ARM + 2] = out;
		return this;
	}

	public Pose leftArm(float forward, float in, float out) {
		v[LEFT_ARM] = -forward;
		v[LEFT_ARM + 1] = in;
		v[LEFT_ARM + 2] = -out;
		return this;
	}

	public Pose arms(float forward, float in, float out) {
		return rightArm(forward, in, out).leftArm(forward, in, out);
	}

	/** The right leg: swung forward (90 is level), toes turned out, and raised out to the side. */
	public Pose rightLeg(float forward, float toesOut, float out) {
		v[RIGHT_LEG] = -forward;
		v[RIGHT_LEG + 1] = toesOut;
		v[RIGHT_LEG + 2] = out;
		return this;
	}

	public Pose leftLeg(float forward, float toesOut, float out) {
		v[LEFT_LEG] = -forward;
		v[LEFT_LEG + 1] = -toesOut;
		v[LEFT_LEG + 2] = -out;
		return this;
	}

	public Pose legs(float forward, float toesOut, float out) {
		return rightLeg(forward, toesOut, out).leftLeg(forward, toesOut, out);
	}

	/** Lifts both shoulders. */
	public Pose shoulders(float up) {
		v[SHOULDERS] = up;
		return this;
	}

	/** Swings the cape out from the back (about 100 lays it level behind a sitting player). */
	public Pose cape(float lean) {
		v[CAPE] = lean;
		return this;
	}
}
