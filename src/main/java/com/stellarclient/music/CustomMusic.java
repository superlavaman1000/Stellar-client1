package com.stellarclient.music;

import com.stellarclient.mixin.SoundEngineAccessor;
import com.stellarclient.mixin.SoundManagerAccessor;
import com.stellarclient.module.Modules;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

/**
 * The Custom Music player: picks the next track, starts it, crossfades, pauses, and tells Minecraft's own
 * music to stay quiet while it covers the place the player is in. Everything runs on the client thread;
 * {@link #tick} is called once a game tick (menus included).
 */
public final class CustomMusic {
	/** The sound event every track plays under (an empty streamed sound; the audio comes from the file). */
	public static final Identifier EVENT = Identifier.fromNamespaceAndPath("stellar", "music.custom");

	/** Where the player is, for the "replace" switches and the playlist rules. */
	public enum Place { MENU, SINGLEPLAYER, MULTIPLAYER }

	private static MusicInstance current;
	private static final List<MusicInstance> leaving = new ArrayList<>();
	private static final ArrayDeque<Track> history = new ArrayDeque<>();
	private static final Set<Path> broken = new HashSet<>();
	private static List<Track> queue = List.of();
	private static int index = -1;
	private static String playlist;
	private static String queueOrder = "";
	private static int queueVersion = -1;
	private static boolean userPaused;
	private static boolean appliedPause;
	private static boolean suppress;
	private static boolean scanned;
	private static double elapsed;
	private static long lastNanos;
	private static int age;
	private static int retryIn;
	private static float lastLevel = -1;

	private CustomMusic() {
	}

	// ------------------------------------------------------------------ state for screens and the HUD

	/** The track that's playing or paused, or null. */
	public static Track nowPlaying() {
		return current == null ? null : current.track;
	}

	public static boolean paused() {
		return current != null && userPaused;
	}

	/** Seconds into the track. */
	public static float elapsed() {
		return (float) elapsed;
	}

	/** Length of the track in seconds, or -1 when the file doesn't say. */
	public static float duration() {
		return current == null ? -1 : current.seconds;
	}

	/** The level the track plays at before Minecraft's Music and Master sliders: Custom Music volume x Stellar volume x fade. */
	public static float level() {
		return current == null ? 0 : current.getVolume();
	}

	/** Whether Minecraft's background music is being held back right now. */
	public static boolean suppressesVanilla() {
		return suppress;
	}

	/** A file that would not open or decode this session (shown struck out in the list). */
	public static boolean isBroken(Track t) {
		return broken.contains(t.file());
	}

	public static Place place(Minecraft mc) {
		if (mc.level == null) return Place.MENU;
		return mc.hasSingleplayerServer() ? Place.SINGLEPLAYER : Place.MULTIPLAYER;
	}

	/** One line on what the player is hearing and why, for the Custom Music screen. */
	public static String status(Minecraft mc) {
		CustomMusicModule m = Modules.CUSTOM_MUSIC;
		if (!m.enabled) return "Custom Music is off. Minecraft's own music plays.";
		if (MusicLibrary.tracks().isEmpty()) return "No music yet. Put .ogg, .mp3 or .wav files in the folder, then press Rescan.";
		Place place = place(mc);
		if (!m.replaces(place)) {
			return place == Place.MENU ? "Minecraft's music plays in menus (\"Replace menu music\" is off)."
				: "Minecraft's music plays in game (\"Replace in-game music\" is off).";
		}
		if (current == null) return "Starting...";
		return userPaused ? "Paused" : "Playing";
	}

	// ------------------------------------------------------------------ controls

	/** Reads the folder again and forgets which files failed. */
	public static void rescan() {
		MusicLibrary.scan();
		broken.clear();
		scanned = true;
	}

	public static void togglePause() {
		if (current == null) return;
		userPaused = !userPaused;
	}

	/** Skips to the next track. */
	public static void next() {
		if (!Modules.CUSTOM_MUSIC.enabled) return;
		Track t = pickNext();
		if (t != null) start(Minecraft.getInstance().getSoundManager(), t, true, true);
	}

	/** Back to the start of the track, or to the one before when it has only just begun. */
	public static void previous() {
		if (!Modules.CUSTOM_MUSIC.enabled) return;
		SoundManager sm = Minecraft.getInstance().getSoundManager();
		Track t = null;
		if (current == null || elapsed < 3) {
			while (t == null && !history.isEmpty()) {
				Track h = history.pop();
				if (MusicLibrary.tracks().contains(h) && !broken.contains(h.file())) t = h;
			}
		}
		if (t == null && current != null) t = current.track;
		if (t == null) return;
		start(sm, t, false, true);
		index = queue.indexOf(t);
	}

	/** Plays one track now (a click in the track list). */
	public static void play(Track t) {
		if (!Modules.CUSTOM_MUSIC.enabled) return;
		start(Minecraft.getInstance().getSoundManager(), t, true, true);
		index = queue.indexOf(t);
	}

	// ------------------------------------------------------------------ the tick

	public static void tick(Minecraft mc) {
		CustomMusicModule m = Modules.CUSTOM_MUSIC;
		boolean toggle = false, next = false, previous = false;
		while (CustomMusicModule.PLAY_PAUSE.consumeClick()) toggle = true;
		while (CustomMusicModule.NEXT.consumeClick()) next = true;
		while (CustomMusicModule.PREVIOUS.consumeClick()) previous = true;
		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0.05f : Math.min(0.25f, (now - lastNanos) / 1e9f);
		lastNanos = now;
		SoundManager sm = mc.getSoundManager();
		if (!m.enabled) {
			suppress = false;
			scanned = false;
			if (current != null || !leaving.isEmpty()) stopAll(sm);
			return;
		}
		if (!scanned) rescan();
		if (toggle) togglePause();
		if (next) next();
		if (previous) previous();

		Place place = place(mc);
		String wantedList = m.playlistFor(place);
		List<Track> pool = playable(MusicLibrary.tracks(wantedList));
		boolean wanted = m.replaces(place) && !pool.isEmpty();
		suppress = wanted;

		float fadeSeconds = m.crossfade.get().floatValue();
		float step = fadeSeconds <= 0.01f ? 1f : dt / fadeSeconds;
		for (Iterator<MusicInstance> it = leaving.iterator(); it.hasNext();) {
			MusicInstance old = it.next();
			old.fade -= step;
			if (old.fade <= 0 || !sm.isActive(old)) {
				sm.stop(old);
				it.remove();
			}
		}
		if (current != null) current.fade = Math.min(1f, current.fade + step);

		if (!wanted) {
			if (current != null) leave(sm);
			playlist = null;
		} else if (retryIn > 0) {
			retryIn--;
		} else if (current == null || !wantedList.equalsIgnoreCase(playlist)) {
			playlist = wantedList;
			rebuild(pool, m.order.get());
			Track t = pickNext();
			if (t != null) start(sm, t, true, true);
		} else {
			age++;
			if (queueVersion != MusicLibrary.version() || !queueOrder.equals(m.order.get())) rebuild(pool, m.order.get());
			boolean paused = pausedNow(mc);
			if (!paused && current.opened) elapsed += dt;
			boolean repeatOne = m.order.is("Repeat one");
			if (age > 2 && !sm.isActive(current)) {
				// The track ran out (or the sound system restarted).
				boolean failed = current.failed;
				if (failed) broken.add(current.track.file());
				Track t = repeatOne && !failed ? current.track : pickNext();
				if (t != null && !broken.contains(t.file())) start(sm, t, !repeatOne, !repeatOne);
				else current = null;
			} else if (!paused && !repeatOne && fadeSeconds > 0.01f && current.seconds > fadeSeconds * 2 && elapsed >= current.seconds - fadeSeconds
				&& queue.size() > 1) {
				Track t = pickNext();
				if (t != null) start(sm, t, true, true);
			}
			if (current != null) {
				if (paused) {
					for (MusicInstance old : leaving) sm.stop(old);
					leaving.clear();
					setPaused(sm, current, true);
				} else if (appliedPause) {
					setPaused(sm, current, false);
				}
				appliedPause = paused;
			}
		}

		float level = current == null ? 0 : current.getVolume();
		for (MusicInstance old : leaving) level += 7 * old.getVolume();
		if (Math.abs(level - lastLevel) > 1e-4f) {
			lastLevel = level;
			sm.refreshCategoryVolume(SoundSource.MUSIC);
		}
	}

	/** Called right after the game un-pauses every sound: a track that should be paused is paused again. */
	public static void afterResume() {
		Minecraft mc = Minecraft.getInstance();
		if (current != null && Modules.CUSTOM_MUSIC.enabled && pausedNow(mc)) setPaused(mc.getSoundManager(), current, true);
	}

	private static boolean pausedNow(Minecraft mc) {
		return userPaused || (Modules.CUSTOM_MUSIC.pauseWithGame.get() && mc.isPaused());
	}

	private static List<Track> playable(List<Track> tracks) {
		if (broken.isEmpty()) return tracks;
		List<Track> out = new ArrayList<>();
		for (Track t : tracks) if (!broken.contains(t.file())) out.add(t);
		return out;
	}

	private static void rebuild(List<Track> pool, String order) {
		List<Track> q = new ArrayList<>(pool);
		if (order.equals("Shuffle")) Collections.shuffle(q);
		queue = q;
		queueOrder = order;
		queueVersion = MusicLibrary.version();
		index = current == null ? -1 : q.indexOf(current.track);
	}

	private static Track pickNext() {
		if (queue.isEmpty()) return null;
		index++;
		if (index >= queue.size()) {
			index = 0;
			if (queueOrder.equals("Shuffle") && queue.size() > 1) {
				Collections.shuffle(queue);
				// Never the same track twice in a row across a reshuffle.
				if (current != null && queue.get(0).equals(current.track)) Collections.swap(queue, 0, queue.size() - 1);
			}
		}
		return queue.get(index);
	}

	private static void start(SoundManager sm, Track t, boolean remember, boolean announce) {
		boolean had = current != null;
		if (had) {
			if (remember && !current.track.equals(t)) {
				history.push(current.track);
				while (history.size() > 64) history.removeLast();
			}
			leave(sm);
		}
		MusicInstance inst = new MusicInstance(t);
		boolean fadeIn = had && !leaving.isEmpty();
		inst.fade = fadeIn ? 0f : 1f;
		userPaused = false;
		appliedPause = false;
		elapsed = 0;
		age = 0;
		if (sm.play(inst) == SoundEngine.PlayResult.NOT_STARTED) {
			// The sound system isn't up (no device, or it is restarting): try again in two seconds.
			retryIn = 40;
			return;
		}
		current = inst;
		lastLevel = -1;
		if (announce && Modules.CUSTOM_MUSIC.toast.get()) {
			com.stellarclient.social.Notifications.toast("Now playing", t.title(), com.stellarclient.ui.Tokens.accent());
		}
	}

	/** Lets the current track go: fading out when a crossfade is set, at once otherwise. */
	private static void leave(SoundManager sm) {
		MusicInstance old = current;
		current = null;
		if (old == null) return;
		if (Modules.CUSTOM_MUSIC.enabled && Modules.CUSTOM_MUSIC.crossfade.get() > 0.01 && !appliedPause && sm.isActive(old)) leaving.add(old);
		else sm.stop(old);
	}

	private static void stopAll(SoundManager sm) {
		if (current != null) sm.stop(current);
		for (MusicInstance old : leaving) sm.stop(old);
		leaving.clear();
		current = null;
		playlist = null;
		userPaused = false;
		appliedPause = false;
		history.clear();
	}

	private static void setPaused(SoundManager sm, MusicInstance inst, boolean paused) {
		try {
			SoundEngine engine = ((SoundManagerAccessor) sm).stellar$engine();
			ChannelAccess.ChannelHandle handle = ((SoundEngineAccessor) engine).stellar$channels().get(inst);
			if (handle != null) handle.execute(paused ? Channel::pause : Channel::unpause);
		} catch (RuntimeException e) {
			// pausing is best effort
		}
	}
}
