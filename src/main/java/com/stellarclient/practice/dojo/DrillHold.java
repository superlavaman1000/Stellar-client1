package com.stellarclient.practice.dojo;

/**
 * Holds you still in the air for a drill. Practice runs in the singleplayer server inside the game, so the drill
 * (server thread) and your own player (client thread, practice.DrillHoldClient) share this. Plain Java: nothing
 * here touches Minecraft.
 *
 * The client does the holding: while held, your player skips its movement step (no gravity, no walking, no
 * knockback), so the server never sees you move and nothing has to pull you back. That is what keeps it free of
 * rubber-banding. The server only teleports you into place once per attempt.
 *
 * A hold can end on its own: the drill says which inputs let you go (RELEASE_*). The client watches those keys and
 * lets go the moment one is pressed (a key already down when the hold began counts only once it has been let up),
 * then reports the release; the drill reads it on its next tick (released()).
 *
 * owner is the server the hold belongs to, so a hold can never outlive its world: a different or stopped server
 * means no hold.
 */
public final class DrillHold {
	private DrillHold() {
	}

	/** Movement keys (forward, back, left, right, sneak, sprint). */
	public static final int RELEASE_MOVE = 1;
	/** Jump (also opens an elytra). */
	public static final int RELEASE_JUMP = 2;
	/** Use: a rocket, a wind charge, putting on the elytra or chestplate from the hotbar. */
	public static final int RELEASE_USE = 4;
	/** Attack, which includes a spear jab (Lunge). */
	public static final int RELEASE_ATTACK = 8;
	public static final int RELEASE_ANY = RELEASE_MOVE | RELEASE_JUMP | RELEASE_USE | RELEASE_ATTACK;

	private static volatile Object owner;
	private static volatile boolean held;
	private static volatile int token;
	private static volatile int release;
	/** The token of the hold the client let go of, and the input that did it. */
	private static volatile int releasedToken = -1;
	private static volatile String releasedBy = "";

	/** Starts a new hold for this server's player; returns its token. */
	static synchronized int hold(Object server, int releaseOn) {
		owner = server;
		release = releaseOn;
		token++;
		releasedToken = -1;
		held = true;
		return token;
	}

	/** Ends the hold (the drill lets you go, resets elsewhere or stops). */
	static synchronized void free() {
		held = false;
	}

	/** Forgets everything (a new world, or the drills stopping). */
	static synchronized void clear() {
		held = false;
		owner = null;
		releasedToken = -1;
	}

	static boolean held() {
		return held;
	}

	/** The input that let go of hold `t`, or null when it is still held (or was ended by the drill). */
	static String releasedBy(int t) {
		return releasedToken == t ? releasedBy : null;
	}

	// ------------------------------------------------------------------ the client side

	/** True while the given server's drill holds you. */
	public static boolean holding(Object server) {
		return held && server != null && owner == server;
	}

	/** Which inputs end the current hold (RELEASE_*). */
	public static int releaseMask() {
		return release;
	}

	public static int token() {
		return token;
	}

	/** The client let go of hold t because of the given input ("Jump", "Forward"...). */
	public static synchronized void letGo(int t, String input) {
		if (t != token || !held) return;
		held = false;
		releasedBy = input;
		releasedToken = t;
	}
}
