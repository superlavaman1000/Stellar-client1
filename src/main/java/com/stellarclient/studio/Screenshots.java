package com.stellarclient.studio;

import com.mojang.blaze3d.Blaze3D;
import com.stellarclient.StellarClient;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/** The screenshots folder: listing, opening, deleting and copying images to the clipboard. */
public final class Screenshots {
	private Screenshots() {
	}

	public static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
	}

	/** Every PNG in the folder, newest first. */
	public static List<File> list() {
		File[] files = folder().toFile().listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
		if (files == null) return List.of();
		List<File> out = new ArrayList<>(Arrays.asList(files));
		out.sort(Comparator.comparingLong(File::lastModified).reversed());
		return out;
	}

	/** A screenshot by file name, only from inside the screenshots folder. */
	public static File byName(String name) {
		Path folder = folder().toAbsolutePath().normalize();
		Path file = folder.resolve(name).normalize();
		if (!file.startsWith(folder) || !Files.isRegularFile(file)) return null;
		return file.toFile();
	}

	public static void open(File file) {
		//? if >=26.3 {
		Blaze3D.openPath(file.toPath());
		//?} else
		/*net.minecraft.util.Util.getPlatform().openPath(file.toPath());*/
	}

	public static void openFolder() {
		try {
			Files.createDirectories(folder());
		} catch (IOException ignored) {
		}
		//? if >=26.3 {
		Blaze3D.openPath(folder());
		//?} else
		/*net.minecraft.util.Util.getPlatform().openPath(folder());*/
	}

	public static boolean delete(File file) {
		return file.delete();
	}

	/**
	 * Copies an image to the system clipboard. Minecraft runs Java without a desktop toolkit, so this asks the
	 * operating system: PowerShell on Windows, AppleScript on macOS, wl-copy or xclip on Linux.
	 */
	public static boolean copy(File file) {
		String path = file.getAbsolutePath();
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		List<List<String>> attempts = new ArrayList<>();
		if (os.contains("win")) {
			String escaped = path.replace("'", "''");
			attempts.add(List.of("powershell", "-NoProfile", "-STA", "-Command",
				"Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $i=[System.Drawing.Image]::FromFile('" + escaped
					+ "'); [System.Windows.Forms.Clipboard]::SetImage($i); $i.Dispose()"));
		} else if (os.contains("mac")) {
			attempts.add(List.of("osascript", "-e", "set the clipboard to (read (POSIX file \"" + path.replace("\"", "\\\"") + "\") as «class PNGf»)"));
		} else {
			attempts.add(List.of("sh", "-c", "wl-copy --type image/png < \"$0\"", path));
			attempts.add(List.of("xclip", "-selection", "clipboard", "-t", "image/png", "-i", path));
		}
		for (List<String> cmd : attempts) {
			try {
				Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
				p.getInputStream().readAllBytes();
				if (p.waitFor() == 0) return true;
			} catch (IOException e) {
				// try the next tool
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return false;
			}
		}
		StellarClient.LOGGER.warn("Couldn't copy {} to the clipboard", file.getName());
		return false;
	}
}
