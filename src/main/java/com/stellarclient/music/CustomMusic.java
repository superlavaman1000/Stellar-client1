package com.stellarclient.music;

import com.stellarclient.StellarClient;
import com.stellarclient.module.Modules;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Plays the player's music folder in place of Minecraft's music. Each track is a {@link MusicSound} on the Music
 * channel, so Minecraft's Music slider, pausing and the sound engine's streaming all work as for vanilla music;
 * its audio comes from the file (Fabric's custom audio stream hook). While Stellar's music is playing for this
 * situation (menus or game), {@code MusicManagerMixin} keeps Minecraft from starting its own.
 */
public final class CustomMusic {
	public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("music");
	public static final List<String> EXTENSIONS = List.of(".ogg", ".oga", ".mp3", ".wav");
	/** Ticks a track may take to start before it counts as one that won't play. */
	private static final int START_TICKS = 60;

	private static List<Path> tracks = List.of();
	private static long scannedAt = Long.MIN_VALUE;
	private static final List<Path> queue = new ArrayList<>();
	private static final Set<Path> broken = new HashSet<>();
	private static MusicSound current;
	private static Path last;
	private static int age;
	private static int wait;
	/** Tracks that failed one after another; when every track has, try again later instead of looping. */
	private static int failures;
	private static boolean tookOver;
	/** Test hook: the last "Now playing" title shown. */
	public static String lastToast;

	private CustomMusic() {
	}

	public static Path folder() {
		try {
			Files.createDirectories(DIR);
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Could not create {}", DIR, e);
		}
		return DIR;
	}

	public static void openFolder() {
		com.stellarclient.compat.Desktop.openPath(folder());
	}

	public static boolean isTrack(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		for (String ext : EXTENSIONS) if (n.endsWith(ext) && n.length() > ext.length()) return true;
		return false;
	}

	/** The music files, A to Z (looked at again every few seconds). */
	public static synchronized List<Path> tracks() {
		if (System.currentTimeMillis() - scannedAt > 5000) rescan();
		return tracks;
	}

	public static synchronized void rescan() {
		scannedAt = System.currentTimeMillis();
		List<Path> out = new ArrayList<>();
		if (Files.isDirectory(DIR)) {
			try (var stream = Files.list(DIR)) {
				stream.filter(Files::isRegularFile).filter(p -> isTrack(p.getFileName().toString())).forEach(out::add);
			} catch (IOException e) {
				StellarClient.LOGGER.warn("Could not list {}", DIR, e);
			}
		}
		out.sort(Comparator.comparing((Path p) -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
		if (!out.equals(tracks)) {
			tracks = List.copyOf(out);
			queue.retainAll(tracks);
			broken.retainAll(tracks);
		}
	}

	/** A track's name for people: the file name without its extension, underscores as spaces. */
	public static String title(Path file) {
		String name = file.getFileName().toString();
		int dot = name.lastIndexOf('.');
		if (dot > 0) name = name.substring(0, dot);
		return name.replace('_', ' ').trim();
	}

	/** The title of the track playing now, or null. */
	public static String playing() {
		MusicSound s = current;
		return s != null && s.opened() ? title(s.file) : null;
	}

	/**
	 * Whether Stellar's music replaces Minecraft's right now: Custom Music is on, the folder has music and this
	 * situation (menus without a world, or in game) is switched on. Read by {@code MusicManagerMixin}.
	 */
	public static boolean replacing() {
		CustomMusicModule m = Modules.CUSTOM_MUSIC;
		if (!m.enabled) return false;
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.level == null ? m.inMenus.get() : m.inGame.get())) return false;
		List<Path> all = tracks();
		return !all.isEmpty() && broken.size() < all.size();
	}

	static void tick(Minecraft mc, CustomMusicModule m) {
		boolean skipPressed = false;
		while (CustomMusicModule.SKIP.consumeClick()) skipPressed = true;
		if (!replacing()) {
			if (current != null) stop(mc);
			if (!m.enabled || tracks().isEmpty()) failures = 0;
			tookOver = false;
			return;
		}
		if (!tookOver) {
			// Minecraft's track (if one is playing) stops; MusicManagerMixin keeps the next one from starting.
			mc.getMusicManager().stopPlaying();
			//? if >=1.21.11 {
			// Minecraft fades the whole Music category in some places; the player's own tracks start at full level.
			mc.getSoundManager().updateCategoryVolume(net.minecraft.sounds.SoundSource.MUSIC, 1.0f);
			//?}
			tookOver = true;
		}
		if (skipPressed) skip();
		if (current != null) {
			age++;
			boolean active = mc.getSoundManager().isActive(current);
			if (active || age < START_TICKS && !current.failed()) return;
			if (!current.opened() || current.failed()) {
				broken.add(current.file);
				failures++;
				StellarClient.LOGGER.warn("Custom Music: {} wouldn't play (OGG Vorbis, MP3 and PCM WAV files work)", current.file.getFileName());
			} else {
				failures = 0;
			}
			current = null;
			wait = Math.round(m.gap.get().floatValue() * 20);
			if (failures >= Math.max(1, tracks().size())) {
				// nothing in the folder plays: look again in a minute
				failures = 0;
				broken.clear();
				wait = 1200;
			}
		}
		if (wait > 0) {
			wait--;
			return;
		}
		Path next = next(m);
		if (next == null) return;
		current = new MusicSound(next, m);
		age = 0;
		last = next;
		mc.getSoundManager().play(current);
	}

	/** The next file to play: the queue, refilled (shuffled or A to Z) when it runs out. Broken files are skipped. */
	private static Path next(CustomMusicModule m) {
		List<Path> all = tracks();
		for (int guard = 0; guard < 2; guard++) {
			while (!queue.isEmpty()) {
				Path p = queue.remove(0);
				if (!broken.contains(p) && Files.isRegularFile(p)) return p;
			}
			List<Path> fill = new ArrayList<>(all);
			fill.removeAll(broken);
			if (fill.isEmpty()) return null;
			if (m.shuffle.get()) {
				Collections.shuffle(fill);
				if (fill.size() > 1 && fill.get(0).equals(last)) Collections.swap(fill, 0, fill.size() - 1);
			} else if (last != null && fill.contains(last)) {
				// A to Z carries on after the last track
				int i = fill.indexOf(last) + 1;
				List<Path> rotated = new ArrayList<>(fill.subList(i % fill.size(), fill.size()));
				rotated.addAll(fill.subList(0, i % fill.size()));
				fill = rotated;
			}
			queue.addAll(fill);
		}
		return null;
	}

	/** The track opened and is starting (called from the stream loader): the "Now playing" toast. */
	static void started(MusicSound sound) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			if (sound != current) return;
			failures = 0;
			String title = title(sound.file);
			lastToast = title;
			if (Modules.CUSTOM_MUSIC.toast.get()) {
				com.stellarclient.social.Notifications.toast("Now playing", "\u266A " + title, com.stellarclient.ui.Tokens.accent());
			}
		});
	}

	/** Stops the track and moves on to the next (no pause between them). */
	public static void skip() {
		Minecraft mc = Minecraft.getInstance();
		if (current != null) {
			mc.getSoundManager().stop(current);
			current = null;
		}
		wait = 0;
	}

	/** Stops Stellar's music (Custom Music switched off, or not wanted here); Minecraft's music comes back by itself. */
	public static void stop(Minecraft mc) {
		if (current != null) {
			mc.getSoundManager().stop(current);
			current = null;
		}
		tookOver = false;
		wait = 0;
	}
}
