package com.stellarclient.config;

import com.stellarclient.StellarClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Stellar's own files (settings, waypoints, profiles, kits...). A crash or a power cut in the middle of saving used
 * to leave half a file, and the next start then saved the defaults over it. The new text is written next to the
 * file and swapped in whole, and the last good version stays next to it as "name.bak".
 */
public final class SafeFiles {
	/** Turns a file's text into what it holds; anything it throws means the file is damaged. */
	public interface Parser<T> {
		T parse(String text) throws Exception;
	}

	private SafeFiles() {
	}

	private static Path backup(Path file) {
		return file.resolveSibling(file.getFileName() + ".bak");
	}

	public static void write(Path file, String text) throws IOException {
		Files.createDirectories(file.getParent());
		swapIn(file, text);
		swapIn(backup(file), text);
	}

	private static void swapIn(Path file, String text) throws IOException {
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(tmp, text);
		try {
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			// Windows: another program (a virus scanner) has the old file open. A plain write still works then.
			Files.writeString(file, text);
			Files.deleteIfExists(tmp);
		}
	}

	/** What the file holds, or its backup when the file is damaged. null: neither can be read, or there is no file (deleting one resets it). */
	public static <T> T read(Path file, Parser<T> parser) {
		if (!Files.exists(file)) return null;
		for (Path f : new Path[] {file, backup(file)}) {
			if (!Files.exists(f)) continue;
			try {
				T value = parser.parse(Files.readString(f));
				if (value != null) return value;
				StellarClient.LOGGER.error("{} is empty", f);
			} catch (Exception e) {
				StellarClient.LOGGER.error("Could not read {}", f, e);
			}
		}
		return null;
	}

	public static void delete(Path file) throws IOException {
		Files.deleteIfExists(file);
		Files.deleteIfExists(backup(file));
	}
}
