package com.stellarclient.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stellarclient.StellarClient;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Small JSON files Stellar reads from the repo's data folder (badges, server rules), so they can change
 * without a new release. Each file is read from three places, newest last: the copy built into the mod,
 * the copy downloaded last time, and a fresh download from GitHub.
 */
public final class StellarData {
	private static final String BASE = "https://raw.githubusercontent.com/superlavaman1000/Stellar-client1/main/data/";
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("data");
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();

	private StellarData() {
	}

	/** Gives apply the built-in copy and the cached copy now, then the downloaded copy when it arrives (on the client thread). */
	public static void load(String name, Consumer<JsonObject> apply) {
		JsonObject bundled = bundled(name);
		if (bundled != null) apply.accept(bundled);
		JsonObject cached = read(DIR.resolve(name));
		if (cached != null) apply.accept(cached);
		fetch(name, apply);
	}

	/** Downloads only the fresh copy and gives it to apply on the client thread (skips the built-in and cached ones). */
	public static void fetch(String name, Consumer<JsonObject> apply) {
		if (Boolean.getBoolean("stellar.data.offline")) return;
		HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + name)).timeout(Duration.ofSeconds(15))
			.header("User-Agent", "StellarClient/" + StellarClient.VERSION).build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenAccept(res -> {
			if (res.statusCode() != 200) return;
			JsonObject json = parse(res.body());
			if (json == null) return;
			try {
				Files.createDirectories(DIR);
				Files.writeString(DIR.resolve(name), res.body());
			} catch (Exception e) {
				StellarClient.LOGGER.warn("Couldn't cache {}: {}", name, e.toString());
			}
			Minecraft.getInstance().execute(() -> apply.accept(json));
		}).exceptionally(e -> null); // offline: the built-in or cached copy stays
	}

	public static JsonObject bundled(String name) {
		try (InputStream in = StellarData.class.getResourceAsStream("/assets/stellar/data/" + name)) {
			return in == null ? null : parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		} catch (Exception e) {
			return null;
		}
	}

	private static JsonObject read(Path file) {
		try {
			return Files.exists(file) ? parse(Files.readString(file)) : null;
		} catch (Exception e) {
			return null;
		}
	}

	private static JsonObject parse(String text) {
		try {
			return JsonParser.parseString(text).getAsJsonObject();
		} catch (Exception e) {
			return null;
		}
	}
}
