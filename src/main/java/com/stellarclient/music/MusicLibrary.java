package com.stellarclient.music;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;

/**
 * The player's own music: every .ogg, .mp3 and .wav in "stellar/music" inside the game folder. A subfolder is
 * a playlist; files directly in the folder belong to no playlist and play under "All music" only.
 */
public final class MusicLibrary {
	/** The playlist name that means every track, subfolders included. */
	public static final String ALL = "";
	private static final Set<String> PLAYABLE = Set.of("ogg", "mp3", "wav");
	/** Audio we recognise but cannot decode, so the screen can say why a file is missing from the list. */
	private static final Set<String> OTHER_AUDIO = Set.of("flac", "m4a", "aac", "wma", "opus", "aiff", "aif", "mp4", "mp2", "mka", "alac", "mid", "midi");

	private static volatile List<Track> tracks = List.of();
	private static volatile List<String> playlists = List.of();
	private static volatile int skipped;
	private static volatile String skippedTypes = "";
	private static volatile int version;

	private MusicLibrary() {
	}

	public static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("stellar").resolve("music");
	}

	/** Reads the music folder again (making it first if it isn't there). */
	public static void scan() {
		scan(folder());
	}

	public static void scan(Path dir) {
		List<Track> found = new ArrayList<>();
		Set<String> lists = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		Set<String> other = new TreeSet<>();
		int[] skip = {0};
		try {
			Files.createDirectories(dir);
			for (Path p : list(dir)) {
				if (Files.isDirectory(p)) {
					String name = p.getFileName().toString();
					int before = found.size();
					for (Path q : list(p)) {
						if (!Files.isDirectory(q)) add(q, name, found, other, skip);
					}
					if (found.size() > before) lists.add(name);
				} else {
					add(p, "", found, other, skip);
				}
			}
		} catch (IOException | RuntimeException e) {
			com.stellarclient.StellarClient.LOGGER.warn("Could not read the music folder {}: {}", dir, e.toString());
		}
		found.sort(Comparator.comparing((Track t) -> t.playlist().toLowerCase(Locale.ROOT)).thenComparing(t -> t.title().toLowerCase(Locale.ROOT)));
		tracks = List.copyOf(found);
		playlists = List.copyOf(lists);
		skipped = skip[0];
		skippedTypes = String.join(", ", other);
		version++;
	}

	private static List<Path> list(Path dir) throws IOException {
		try (Stream<Path> s = Files.list(dir)) {
			return s.sorted().toList();
		}
	}

	private static void add(Path file, String playlist, List<Track> out, Set<String> other, int[] skip) {
		String name = file.getFileName().toString();
		int dot = name.lastIndexOf('.');
		if (dot <= 0) return;
		String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
		if (PLAYABLE.contains(ext)) {
			out.add(new Track(file, playlist, name.substring(0, dot).replace('_', ' ').trim()));
		} else if (OTHER_AUDIO.contains(ext)) {
			other.add("." + ext);
			skip[0]++;
		}
	}

	/** Every track, sorted by playlist then name. */
	public static List<Track> tracks() {
		return tracks;
	}

	/** The tracks of one playlist; {@link #ALL} (or a playlist that is gone) gives every track. */
	public static List<Track> tracks(String playlist) {
		List<Track> all = tracks;
		if (playlist == null || playlist.isEmpty()) return all;
		List<Track> out = new ArrayList<>();
		for (Track t : all) if (t.playlist().equalsIgnoreCase(playlist)) out.add(t);
		return out.isEmpty() ? all : out;
	}

	/** Names of the subfolders that hold at least one playable file. */
	public static List<String> playlists() {
		return playlists;
	}

	/** How many audio files were left out because their format can't be played. */
	public static int skipped() {
		return skipped;
	}

	/** The endings of those files, e.g. ".flac, .m4a". */
	public static String skippedTypes() {
		return skippedTypes;
	}

	/** Goes up on every scan, so screens know to rebuild their lists. */
	public static int version() {
		return version;
	}
}
