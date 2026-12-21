package com.stellarclient.emotes;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.Stardust;
import com.stellarclient.module.Modules;
import com.stellarclient.social.SocialClient;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;

/**
 * Plays emotes: on your own player (seen in third person), on other Stellar players near you (their emote
 * start arrives through Stellar Social) and on the menu preview. Emotes only change how the model is drawn
 * (and play a few sounds near the player): nothing is sent to the Minecraft server. Any emote stops as soon as
 * its player is hurt, attacks or uses an item, so it can't get in the way of a fight, and all but the rides
 * stop when the player moves. The rides go along with a walking player, who walks at their normal speed.
 */
public final class Emotes {
	/** Ticks to blend into an emote, out of one that finishes, and out of one that is cut short. */
	private static final float FADE_IN = 3, FADE_OUT = 4, STOP = 3;
	/** How far away (blocks) other players' emotes are shown and yours are sent. */
	private static final double RANGE = 48;
	private static final int MAX_RECIPIENTS = 32;
	/** The shortest time between two of your emotes (Stellar Social allows one a second). */
	private static final long COOLDOWN_MS = 1050;

	private static final class Playback {
		final Cosmetic emote;
		final Clip clip;
		final float start;
		/**
		 * Picks anything an emote leaves to chance (rock, paper or scissors): chosen by the player who plays it
		 * and sent along with it, so everyone watching sees the same.
		 */
		final int seed;
		float stopAt = -1;
		/** Where the player stood once it had settled; moving away from here stops the emote. */
		double x, y, z;
		boolean anchored;
		/** A ride's steering (see {@link Pose#MOTION}): this tick's and last tick's, to blend between. */
		float motion, turn, heading, motionO, turnO, headingO;
		/** The time into the emote up to which its sounds have played. */
		float heard = -1;

		Playback(Cosmetic emote, Clip clip, float start, int seed) {
			this.emote = emote;
			this.clip = clip;
			this.start = start;
			this.seed = seed;
		}

		/** Follows how its player moves and turns, smoothed so the ride eases into a turn and out of it. */
		void steer(LivingEntity e) {
			motionO = motion;
			turnO = turn;
			headingO = heading;
			double dx = e.getX() - e.xo, dz = e.getZ() - e.zo;
			double speed = Math.sqrt(dx * dx + dz * dz);
			motion += ((float) Math.min(1, speed / 0.15) - motion) * 0.2f;
			float bodyTurn = net.minecraft.util.Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO);
			turn += (Math.max(-20, Math.min(20, bodyTurn)) - turn) * 0.25f;
			float aim = 0;
			if (speed > 0.03) {
				// Which way it is really going, compared with the body (which only turns part way when strafing).
				float way = (float) Math.toDegrees(Math.atan2(-dx, dz));
				aim = net.minecraft.util.Mth.wrapDegrees(way - e.yBodyRot);
				if (Math.abs(aim) > 110) aim = net.minecraft.util.Mth.wrapDegrees(aim + 180); // backing up: it reverses
				aim = Math.max(-90, Math.min(90, aim));
			}
			heading += (aim - heading) * 0.15f;
		}
	}

	/** Entity id -> the emote it is playing. */
	private static final Map<Integer, Playback> ACTIVE = new HashMap<>();
	private static final Map<UUID, Long> LAST_FROM = new HashMap<>();
	private static Playback preview;
	private static long lastStarted;
	private static CameraType cameraBefore, cameraSet;
	private static final float[] SCRATCH = new float[Pose.SIZE];

	private Emotes() {
	}

	// ------------------------------------------------------------------ drawing

	/** Called for every player model about to be drawn (PlayerModelMixin): poses it if its player is emoting. */
	public static void pose(PlayerModel model, AvatarRenderState state) {
		Playback p = playback(state);
		if (p == null) return;
		float w = sample(p, state.ageInTicks, SCRATCH);
		if (w > 0) EmoteRig.apply(model, SCRATCH, w);
	}

	/** Called when a player's render state is built: lets the emote swing the cape clear (sitting on it otherwise). */
	public static void extract(AvatarRenderState state) {
		Playback p = playback(state);
		if (p == null) return;
		float w = sample(p, state.ageInTicks, SCRATCH);
		if (w > 0) state.capeLean += SCRATCH[Pose.CAPE] * w;
	}

	private static Playback playback(AvatarRenderState state) {
		if (state.id == PreviewAvatar.ID) return preview;
		if (ACTIVE.isEmpty() || state.isSpectator) return null;
		return ACTIVE.get(state.id);
	}

	/**
	 * For an emote's props and effects ({@link EmoteStage}): writes the pose into out and the time into the clip
	 * (ticks) into time[0], and returns the emote; null when this player isn't emoting. weight[0] gets how
	 * strongly the emote applies (0 to 1), which fades props in and out with the pose.
	 */
	static Cosmetic frame(AvatarRenderState state, float[] out, float[] time, float[] weight) {
		Playback p = playback(state);
		if (p == null) return null;
		float w = sample(p, state.ageInTicks, out, time);
		if (w <= 0) return null;
		weight[0] = w;
		return p.emote;
	}
	/** The time into the emote of the last {@link #sample}, and which replay of the preview it was. */
	private static float sampledTime;
	private static int sampledRound;

	/** Writes the pose at this age into out and returns how strongly it applies (0 to 1). */
	private static float sample(Playback p, float age, float[] out) {
		return sample(p, age, out, null);
	}

	private static float sample(Playback p, float age, float[] out, float[] time) {
		float t = age - p.start;
		if (t < 0) return 0;
		float length = p.clip.length();
		float w = smooth(t / FADE_IN);
		sampledRound = 0;
		if (p == preview) {
			// The preview replays a one-off emote after a short rest.
			if (!p.clip.loops()) {
				sampledRound = (int) (t / (length + 14));
				t %= length + 14;
				w = t > length ? 0 : Math.min(smooth(t / FADE_IN), smooth((length - t) / FADE_OUT));
			}
		} else {
			if (!p.clip.loops()) w = Math.min(w, smooth((length - t) / FADE_OUT));
			if (p.stopAt >= 0) w *= smooth(1 - (age - p.stopAt) / STOP);
		}
		sampledTime = t;
		if (w <= 0) return 0;
		// a ride's steering, blended between ticks like everything else drawn
		float f = age - (float) Math.floor(age);
		p.clip.sample(t, out, p.motionO + (p.motion - p.motionO) * f, p.turnO + (p.turn - p.turnO) * f, p.headingO + (p.heading - p.headingO) * f);
		if (time != null) time[0] = t;
		return w;
	}

	/**
	 * Called with a player model that has been posed and is being drawn (CosmeticsLayer): draws the props and
	 * light of the emote its player is playing, if it has any.
	 */
	public static void submitExtras(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light,
		AvatarRenderState state, PlayerModel model) {
		Playback p = playback(state);
		if (p == null) return;
		EmoteExtras.Extras extras = EmoteExtras.of(p.emote);
		if (extras == null) return;
		float w = sample(p, state.ageInTicks, SCRATCH);
		if (w <= 0) return;
		// The preview shows a new throw (rock, paper or scissors...) each time it replays.
		int seed = p == preview ? p.seed + sampledRound : p.seed;
		EmoteExtras.submit(extras, sampledTime, w, seed, SCRATCH, poseStack, collector, light, model.head, model.body, model.rightArm, model.leftArm);
	}

	private static float smooth(float f) {
		f = Math.max(0, Math.min(1, f));
		return f * f * (3 - 2 * f);
	}

	/** The menu preview (wardrobe, store) plays this emote over and over; null stops it. */
	public static void preview(Cosmetic emote, float ageTicks) {
		Clip clip = EmoteClips.of(emote);
		if (clip == null) preview = null;
		else if (preview == null || preview.emote != emote || ageTicks < preview.start) preview = new Playback(emote, clip, ageTicks, 0);
	}

	// ------------------------------------------------------------------ your own emotes

	/** The emote your player is playing, or null. */
	public static Cosmetic playing() {
		LocalPlayer player = Minecraft.getInstance().player;
		Playback p = player == null ? null : ACTIVE.get(player.getId());
		return p == null || p.stopAt >= 0 ? null : p.emote;
	}

	/** True if this entity is in the middle of an emote. */
	public static boolean playing(Entity entity) {
		Playback p = ACTIVE.get(entity.getId());
		return p != null && p.stopAt < 0;
	}

	/** Why you can't emote right now, in a few words, or null if you can. */
	public static String blocked(Cosmetic emote) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || EmoteClips.of(emote) == null) return "Not available";
		if (!Modules.EMOTES.enabled) return "Emotes are turned off";
		if (!com.stellarclient.data.ServerRules.allows(Modules.EMOTES.id())) return "Emotes are off on this server";
		if (!Stardust.owns(emote)) return "You don't own " + emote.displayName;
		if (!player.isAlive() || player.isSpectator()) return "Not available";
		if (busy(player) || moving(player) || !player.onGround()) return "Stand still to emote";
		if (System.currentTimeMillis() - lastStarted < COOLDOWN_MS) return "Wait a moment";
		return null;
	}

	/** Starts an emote on your player and tells Stellar players nearby. Returns why not, or null when it started. */
	public static String play(Cosmetic emote) {
		String why = blocked(emote);
		if (why != null) return why;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		boolean was = playing() != null;
		int seed = nextSeed >= 0 ? nextSeed : java.util.concurrent.ThreadLocalRandom.current().nextInt(SEEDS);
		nextSeed = -1;
		ACTIVE.put(player.getId(), new Playback(emote, EmoteClips.of(emote), player.tickCount, seed));
		lastStarted = System.currentTimeMillis();
		if (!was && Modules.EMOTES.thirdPerson.get() && mc.options.getCameraType().isFirstPerson()) {
			cameraBefore = mc.options.getCameraType();
			cameraSet = CameraType.THIRD_PERSON_FRONT;
			mc.options.setCameraType(cameraSet);
		}
		send(mc, emote, seed);
		return null;
	}

	/** Seeds go from 0 to this (exclusive); Stellar Social passes on any seed in that range with the emote. */
	public static final int SEEDS = 1 << 16;
	private static int nextSeed = -1;

	/** Stops your emote, if one is playing. */
	public static void stop() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || playing() == null) return;
		Playback p = ACTIVE.get(mc.player.getId());
		p.stopAt = mc.player.tickCount;
		send(mc, null, 0);
		restoreCamera(mc);
	}

	private static void restoreCamera(Minecraft mc) {
		if (cameraBefore == null) return;
		// Only if the camera is still where we put it: pressing the perspective key meanwhile wins.
		if (mc.options.getCameraType() == cameraSet) mc.options.setCameraType(cameraBefore);
		cameraBefore = null;
		cameraSet = null;
	}

	/** Tells Stellar Social which players near you should see the emote (null: that it stopped). */
	private static void send(Minecraft mc, Cosmetic emote, int seed) {
		if (!SocialClient.online() || mc.level == null) return;
		JsonArray to = new JsonArray();
		mc.level.players().stream()
			.filter(p -> p != mc.player && p.distanceToSqr(mc.player) <= RANGE * RANGE)
			.sorted((a, b) -> Double.compare(a.distanceToSqr(mc.player), b.distanceToSqr(mc.player)))
			.limit(MAX_RECIPIENTS)
			.forEach(p -> to.add(p.getUUID().toString()));
		if (to.isEmpty()) return;
		if (emote == null) SocialClient.send("emote", "id", JsonNull.INSTANCE, "to", to);
		else SocialClient.send("emote", "id", emote.name(), "to", to, "seed", seed);
	}

	// ------------------------------------------------------------------ other players' emotes

	/** An "emote" message from Stellar Social: a player near you started (or stopped) an emote. */
	public static void receive(JsonObject msg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || !msg.has("from")) return;
		UUID from;
		try {
			from = UUID.fromString(msg.get("from").getAsString());
		} catch (IllegalArgumentException e) {
			return;
		}
		Player player = mc.level.getPlayerByUUID(from);
		if (player == null || player == mc.player) return;
		if (!msg.has("id") || msg.get("id").isJsonNull()) {
			Playback p = ACTIVE.get(player.getId());
			if (p != null && p.stopAt < 0) p.stopAt = player.tickCount;
			return;
		}
		Cosmetic emote;
		try {
			emote = Cosmetic.valueOf(msg.get("id").getAsString());
		} catch (IllegalArgumentException | UnsupportedOperationException e) {
			return; // an emote this version doesn't have
		}
		long now = System.currentTimeMillis();
		Long last = LAST_FROM.get(from);
		if (last != null && now - last < 500) return;
		if (LAST_FROM.size() > 512) LAST_FROM.clear();
		LAST_FROM.put(from, now);
		int seed;
		try {
			seed = msg.has("seed") ? Math.floorMod(msg.get("seed").getAsInt(), SEEDS) : -1;
		} catch (RuntimeException e) {
			seed = -1;
		}
		// From a server that doesn't pass seeds on yet: everyone watching still agrees, as it comes from the player.
		if (seed < 0) seed = Math.floorMod(from.hashCode(), SEEDS);
		showOn(player, emote, seed);
	}

	/** Plays an emote on another player if they're near, standing, and you show other players' emotes. */
	public static boolean showOn(LivingEntity entity, Cosmetic emote) {
		return showOn(entity, emote, 0);
	}

	public static boolean showOn(LivingEntity entity, Cosmetic emote, int seed) {
		Minecraft mc = Minecraft.getInstance();
		Clip clip = EmoteClips.of(emote);
		if (clip == null || mc.player == null) return false;
		if (!Modules.EMOTES.enabled || !Modules.EMOTES.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics()) return false;
		if (entity.distanceToSqr(mc.player) > (RANGE + 16) * (RANGE + 16) || !entity.isAlive() || busy(entity)) return false;
		ACTIVE.put(entity.getId(), new Playback(emote, clip, entity.tickCount, seed));
		return true;
	}

	// ------------------------------------------------------------------ every tick

	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			ACTIVE.clear();
			cameraBefore = null;
			return;
		}
		if (ACTIVE.isEmpty()) return;
		boolean hideOthers = !Modules.EMOTES.enabled || !Modules.EMOTES.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics();
		for (Iterator<Map.Entry<Integer, Playback>> it = ACTIVE.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, Playback> e = it.next();
			Playback p = e.getValue();
			Entity entity = mc.level.getEntity(e.getKey());
			boolean mine = entity == mc.player;
			if (!(entity instanceof LivingEntity living) || !mine && hideOthers) {
				it.remove();
				continue;
			}
			float t = living.tickCount - p.start;
			if (p.stopAt >= 0 ? living.tickCount - p.stopAt >= STOP : !p.clip.loops() && t >= p.clip.length()) {
				it.remove();
				if (mine) restoreCamera(mc);
				continue;
			}
			if (p.stopAt >= 0) continue;
			boolean ride = EmoteClips.steerable(p.emote);
			if (ride) p.steer(living);
			EmoteSounds.play(p.emote, p.clip, p.heard, t, living, p.seed, p.motion);
			p.heard = t;
			boolean cut = !living.isAlive() || busy(living)
				|| mine && (!Modules.EMOTES.enabled || (ride ? fighting(mc.player) : moving(mc.player) || !living.onGround()));
			if (mine && ride && !cut && cameraSet == CameraType.THIRD_PERSON_FRONT && p.motion > 0.3f
				&& mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
				// riding off somewhere: look where you're going, from behind
				cameraSet = CameraType.THIRD_PERSON_BACK;
				mc.options.setCameraType(cameraSet);
			}
			// A player who was walking takes a few ticks to come to rest; after that, any drift ends the emote.
			if (!cut && !ride && t >= 6) {
				if (!p.anchored) {
					p.anchored = true;
					p.x = living.getX();
					p.y = living.getY();
					p.z = living.getZ();
				} else if (living.distanceToSqr(p.x, p.y, p.z) > 0.06 * 0.06) {
					cut = true;
				}
			}
			if (!cut) continue;
			if (mine) stop();
			else p.stopAt = living.tickCount;
		}
	}

	/** Hurt, attacking, using an item, sneaking, riding, swimming, gliding or asleep: no emotes. */
	private static boolean busy(LivingEntity e) {
		//? if >=26.3 {
		return e.hurtTime > 0 || e.isSwinging() || e.isUsingItem()
		//?} else
		/*return e.hurtTime > 0 || e.swinging || e.isUsingItem()*/ || e.isCrouching() || e.isPassenger() || e.isSwimming()
			|| e.isFallFlying() || e.isSleeping() || e.isVisuallySwimming() || e.isAutoSpinAttack();
	}

	/** A movement, attack or use key is down. */
	private static boolean moving(LocalPlayer player) {
		Input in = player.input.keyPresses;
		return in.forward() || in.backward() || in.left() || in.right() || in.jump() || in.shift() || fighting(player);
	}

	/** The attack or use key is down (sneaking ends a ride too: see {@link #busy}). */
	private static boolean fighting(LocalPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		return player.input.keyPresses.shift() || mc.gui.screen() == null && (mc.options.keyAttack.isDown() || mc.options.keyUse.isDown());
	}

	/** Game tests: what an entity is playing, and for how many ticks. */
	public static String stateForTest(Entity entity) {
		Playback p = ACTIVE.get(entity.getId());
		return p == null ? "none" : p.emote.name() + (p.stopAt >= 0 ? " stopping" : "");
	}

	/** Game tests: how much a ride thinks its player is moving (0 to 1), or -1 when it isn't playing one. */
	public static float motionForTest(Entity entity) {
		Playback p = ACTIVE.get(entity.getId());
		return p == null ? -1 : p.motion;
	}

	/** Game tests: whether every emote has sounds, and that sounds in a loop come round again (null if fine). */
	public static String soundsForTest() {
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot == Cosmetic.Slot.EMOTE && EmoteSounds.countForTest(c) == 0) return c + " has no sounds";
		}
		// a sound at 30 in a loop from 14, 80 long: heard at 30, then at 110, not in between
		if (!EmoteSounds.heard(30, 29, 30, 14, 80) || EmoteSounds.heard(30, 30, 109, 14, 80) || !EmoteSounds.heard(30, 109, 110, 14, 80)
			|| EmoteSounds.heard(5, 80, 200, 14, 80)) {
			return "sound timing is off";
		}
		return null;
	}

	/** Game tests: lets the next emote start straight away. */
	public static void clearCooldownForTest() {
		lastStarted = 0;
	}

	/** Game tests: the seed the next emote you play gets (instead of a random one). */
	public static void seedNextForTest(int seed) {
		nextSeed = seed;
	}

	/** Game tests: the seed of what an entity is playing, or -1. */
	public static int seedForTest(Entity entity) {
		Playback p = ACTIVE.get(entity.getId());
		return p == null ? -1 : p.seed;
	}
}
