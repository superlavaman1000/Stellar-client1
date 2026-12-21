package com.stellarclient.emotes;

import java.util.ArrayList;
import java.util.List;

/**
 * An emote's animation: poses at moments in time (in ticks, 20 a second), blended smoothly from one to the
 * next. A clip either plays once, or plays an opening and then repeats its last part until it is stopped.
 */
public final class Clip {
	/** How a pose is reached from the one before it. */
	public enum Ease {
		/** Starts and ends gently (the default). */
		SMOOTH,
		/** Constant speed: for motion that carries on through the pose (a spin, a jump's peak). */
		LINEAR,
		/** Starts fast and settles: landing in a pose. */
		OUT,
		/** Starts slow and speeds up: winding up, falling. */
		IN,
		/** Shoots a little past the pose and comes back: a snap. */
		SNAP;

		float apply(float t) {
			return switch (this) {
				case SMOOTH -> t * t * (3 - 2 * t);
				case LINEAR -> t;
				case OUT -> 1 - (1 - t) * (1 - t);
				case IN -> t * t;
				case SNAP -> {
					float u = t - 1;
					yield 1 + u * u * (2.4f * u + 1.4f);
				}
			};
		}
	}

	/** Adds movement on top of the keyed poses (a bounce, a tremble); t is the time within the clip. */
	@FunctionalInterface
	public interface Layer {
		void apply(float t, float[] pose);
	}

	private record Key(float time, float[] pose, Ease ease) {
	}

	private final List<Key> keys = new ArrayList<>();
	private float loopFrom = -1;
	private float still;
	private Layer layer;

	public Clip() {
		keys.add(new Key(0, Pose.rest().v, Ease.SMOOTH));
	}

	/** Adds a pose at a time; times must go up. */
	public Clip at(float time, Pose pose) {
		return at(time, pose, Ease.SMOOTH);
	}

	public Clip at(float time, Pose pose, Ease ease) {
		if (time == 0) {
			keys.set(0, new Key(0, pose.v.clone(), ease));
			return this;
		}
		if (time <= keys.getLast().time) throw new IllegalArgumentException("Emote poses must be in time order");
		keys.add(new Key(time, pose.v.clone(), ease));
		return this;
	}

	/** Repeats everything from this time to the end until the emote is stopped (the pose there should match the last one). */
	public Clip loopFrom(float time) {
		loopFrom = time;
		return this;
	}

	/** The moment that shows the emote best: its picture in the wardrobe and store. */
	public Clip still(float time) {
		still = time;
		return this;
	}

	public Clip layer(Layer layer) {
		this.layer = layer;
		return this;
	}

	public boolean loops() {
		return loopFrom >= 0;
	}

	/** How long the clip is; a looping clip repeats its last part after this. */
	public float length() {
		return keys.getLast().time;
	}

	public float still() {
		return still;
	}

	/** The time within the clip that t (ticks since the emote began) shows: a looping clip's repeats map back onto its loop. */
	public float wrap(float t) {
		float length = length();
		if (loops() && t > length) t = loopFrom + (t - loopFrom) % (length - loopFrom);
		return Math.max(0, Math.min(length, t));
	}

	public float loopStart() {
		return loopFrom;
	}

	/** Writes the pose at time t (ticks since the emote began) into out. */
	public void sample(float t, float[] out) {
		sample(t, out, 0, 0, 0);
	}

	/** The same for a player who is moving (see {@link Pose#MOTION}): the clip's layer can steer the pose by it. */
	public void sample(float t, float[] out, float motion, float turn, float heading) {
		t = wrap(t);
		int i = 1;
		while (i < keys.size() - 1 && keys.get(i).time < t) i++;
		Key a = keys.get(i - 1), b = keys.size() > 1 ? keys.get(i) : a;
		float span = b.time - a.time;
		float f = span <= 0 ? 1 : b.ease.apply(Math.max(0, Math.min(1, (t - a.time) / span)));
		for (int k = 0; k < Pose.SIZE; k++) out[k] = a.pose[k] + (b.pose[k] - a.pose[k]) * f;
		out[Pose.MOTION] = motion;
		out[Pose.TURN] = turn;
		out[Pose.HEADING] = heading;
		if (layer != null) layer.apply(t, out);
	}
}
