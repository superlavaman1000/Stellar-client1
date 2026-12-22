package com.stellarclient.performance;

//? if >=26.2 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.stellarclient.StellarClient;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PreferredGraphicsApi;

/**
 * Vulkan or OpenGL: which one Minecraft runs on now, and what the last benchmark measured on each, so a player can
 * see which is faster on their own PC. Changing it takes a restart, so the results are kept in a file.
 */
public final class GraphicsApi {
	public static final String VULKAN = "Vulkan";
	public static final String OPENGL = "OpenGL";

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("graphics-api.properties");
	private static Properties results;

	private GraphicsApi() {
	}

	/** What the game draws with right now. */
	public static String current() {
		return RenderSystem.getDevice().getDeviceInfo().backendName().toLowerCase(Locale.ROOT).contains("vulkan") ? VULKAN : OPENGL;
	}

	public static String other() {
		return current().equals(VULKAN) ? OPENGL : VULKAN;
	}

	/** The API the game will start with next time, when that isn't the current one; null otherwise. */
	public static String afterRestart(Minecraft mc) {
		PreferredGraphicsApi wanted = mc.options.preferredGraphicsBackend().get();
		String name = wanted == PreferredGraphicsApi.VULKAN ? VULKAN : wanted == PreferredGraphicsApi.OPENGL ? OPENGL : null;
		return name == null || name.equals(current()) ? null : name;
	}

	/** Uses this API from the next start on. */
	public static void choose(Minecraft mc, String api) {
		mc.options.preferredGraphicsBackend().set(api.equals(VULKAN) ? PreferredGraphicsApi.VULKAN : PreferredGraphicsApi.OPENGL);
		mc.options.save();
	}

	/** Average FPS last measured on an API, or 0. */
	public static double fps(String api) {
		try {
			return Double.parseDouble(results().getProperty(api + ".fps", "0"));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** Keeps a finished benchmark. Results with other settings or another window size say nothing about the API, so those go. */
	static void record(Minecraft mc, Benchmark.Result r) {
		if (r.avgFps() <= 0) return;
		Properties p = results();
		String measured = r.renderDistance() + " chunks, " + mc.options.graphicsPreset().get() + ", " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight();
		if (!measured.equals(p.getProperty("measured"))) p.clear();
		p.setProperty("measured", measured);
		p.setProperty(current() + ".fps", String.format(Locale.ROOT, "%.1f", r.avgFps()));
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer w = Files.newBufferedWriter(FILE)) {
				p.store(w, "Stellar Boost: average FPS per graphics API");
			}
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Couldn't save the benchmark for {}", current(), e);
		}
	}

	private static Properties results() {
		if (results == null) {
			results = new Properties();
			if (Files.exists(FILE)) {
				try (Reader r = Files.newBufferedReader(FILE)) {
					results.load(r);
				} catch (IOException | IllegalArgumentException e) {
					StellarClient.LOGGER.warn("Couldn't read {}", FILE, e);
				}
			}
		}
		return results;
	}
}
//?}
