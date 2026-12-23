package com.stellarclient.tiers;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.stellarclient.StellarClient;
import com.stellarclient.data.SaveQueue;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.fabricmc.loader.api.FabricLoader;

/**
 * PvP tiers from MCTiers (mctiers.net, formerly mctiers.com): one lookup per player UUID on
 * {@code GET /api/v2/profile/<uuid>}, which answers 404 for players who aren't ranked.
 *
 * Nothing here ever blocks the render thread: {@link #get} only reads the in-memory cache and queues a lookup.
 * One background thread asks the API for at most a few players a second, backs off on errors and 429s, and
 * keeps results in memory and in config/stellar/tiers-cache.json for six hours.
 */
public final class Tiers {
	/** One gamemode ranking: tier 1 (best) to 5, high or low, and whether the player has retired from it. */
	public record Ranking(int tier, boolean high, boolean retired) {
		/** "HT3", or "RLT2" for a retired one. */
		public String label() {
			return (retired ? "R" : "") + (high ? "HT" : "LT") + tier;
		}

		/** MCTiers' points for this tier, used to pick a player's highest one. */
		public int points() {
			return switch (tier) {
				case 1 -> high ? 60 : 45;
				case 2 -> high ? 30 : 20;
				case 3 -> high ? 10 : 6;
				case 4 -> high ? 4 : 3;
				case 5 -> high ? 2 : 1;
				default -> 0;
			};
		}
	}

	/** A player's rankings by gamemode key (vanilla, sword, ...); empty when they aren't ranked. */
	public record Result(long fetchedAt, Map<String, Ranking> rankings) {
		public boolean ranked() {
			return rankings != null && !rankings.isEmpty();
		}
	}

	public static final String API = "https://mctiers.net/api/v2/profile/";
	public static final long TTL_MS = TimeUnit.HOURS.toMillis(6);
	/** Time between two lookups: about three a second at most. */
	private static final long SPACING_MS = 350;
	private static final int MAX_QUEUE = 200;
	private static final int MAX_CACHE = 5000;
	private static final Gson GSON = new Gson();

	private static final Map<UUID, Result> CACHE = new ConcurrentHashMap<>();
	/** Players waiting for a lookup, oldest first. Guarded by itself. */
	private static final Set<UUID> QUEUE = new LinkedHashSet<>();
	/** The same players as in QUEUE, to look one up without its lock. */
	private static final Set<UUID> WAITING = ConcurrentHashMap.newKeySet();
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NORMAL).build();

	private static ScheduledExecutorService worker;
	/** Set once the worker runs, so {@link #get} only reads a field for it. */
	private static volatile boolean started;
	private static long lastDropped;
	private static volatile long pausedUntil;
	private static long backoffMs;
	private static boolean dirty;
	private static long lastSave;

	private Tiers() {
	}

	/** config/stellar/tiers-cache.json (looked up when needed, so {@link #parse} works outside the game too). */
	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("tiers-cache.json");
	}

	/**
	 * The cached result for this player, or null while it's unknown. A missing or stale entry queues a
	 * lookup (only for real Mojang accounts, whose UUIDs are version 4). Safe to call every frame.
	 */
	public static Result get(UUID uuid) {
		if (uuid == null) return null;
		if (!started) start();
		Result r = CACHE.get(uuid);
		if ((r == null || expired(r)) && uuid.version() == 4 && !WAITING.contains(uuid) && !Boolean.getBoolean("stellar.tiers.offline")) {
			synchronized (QUEUE) {
				if (QUEUE.size() >= MAX_QUEUE) {
					// The oldest request is probably someone who has gone by now. One at a time: with more players in
					// sight than fit, they would push each other out in every frame.
					long now = System.currentTimeMillis();
					if (now - lastDropped < SPACING_MS) return r;
					lastDropped = now;
					Iterator<UUID> it = QUEUE.iterator();
					WAITING.remove(it.next());
					it.remove();
				}
				QUEUE.add(uuid);
				WAITING.add(uuid);
			}
		}
		return r;
	}

	/** Puts a result straight into the cache (used by the game tests, so they never need the network). */
	public static void put(UUID uuid, Result result) {
		CACHE.put(uuid, result);
	}

	public static void forget(UUID uuid) {
		CACHE.remove(uuid);
	}

	/** Reads an MCTiers profile response's rankings. Unknown gamemodes are kept, broken entries skipped. */
	public static Result parse(String body, long now) {
		JsonObject json = JsonParser.parseString(body).getAsJsonObject();
		Map<String, Ranking> rankings = new LinkedHashMap<>();
		if (json.has("rankings") && json.get("rankings").isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("rankings").entrySet()) {
				if (!e.getValue().isJsonObject()) continue;
				JsonObject o = e.getValue().getAsJsonObject();
				if (!o.has("tier") || o.get("tier").isJsonNull()) continue;
				int tier = o.get("tier").getAsInt();
				if (tier < 1 || tier > 5) continue;
				boolean high = o.has("pos") && !o.get("pos").isJsonNull() && o.get("pos").getAsInt() == 0;
				boolean retired = o.has("retired") && !o.get("retired").isJsonNull() && o.get("retired").getAsBoolean();
				rankings.put(e.getKey().toLowerCase(Locale.ROOT), new Ranking(tier, high, retired));
			}
		}
		return new Result(now, Map.copyOf(rankings));
	}

	private static boolean expired(Result r) {
		return System.currentTimeMillis() - r.fetchedAt() > TTL_MS;
	}

	private static synchronized void start() {
		if (worker != null) return;
		worker = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "Stellar Tier Tagger");
			t.setDaemon(true);
			return t;
		});
		worker.execute(Tiers::load);
		worker.scheduleWithFixedDelay(Tiers::pump, 1000, SPACING_MS, TimeUnit.MILLISECONDS);
		started = true;
	}

	/** Worker thread: one lookup per call, unless we're backing off. */
	private static void pump() {
		try {
			long now = System.currentTimeMillis();
			if (dirty && now - lastSave > 30_000) save();
			if (now < pausedUntil) return;
			UUID next;
			synchronized (QUEUE) {
				Iterator<UUID> it = QUEUE.iterator();
				if (!it.hasNext()) return;
				next = it.next();
				it.remove();
				WAITING.remove(next);
			}
			Result cached = CACHE.get(next);
			if (cached != null && !expired(cached)) return;
			fetch(next);
		} catch (Throwable t) {
			StellarClient.LOGGER.warn("Tier Tagger: {}", t.toString());
		}
	}

	private static void fetch(UUID uuid) {
		HttpRequest req = HttpRequest.newBuilder(URI.create(API + uuid.toString().replace("-", "")))
			.timeout(Duration.ofSeconds(10))
			.header("User-Agent", "StellarClient/" + StellarClient.VERSION)
			.header("Accept", "application/json").build();
		HttpResponse<String> res;
		try {
			res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return;
		} catch (Exception e) {
			failed(uuid, 0, null); // offline or timed out
			return;
		}
		long now = System.currentTimeMillis();
		int code = res.statusCode();
		if (code == 200) {
			try {
				CACHE.put(uuid, parse(res.body(), now));
			} catch (RuntimeException e) {
				CACHE.put(uuid, new Result(now, Map.of())); // a body we can't read: treat as unranked until it expires
			}
		} else if (code == 404) {
			CACHE.put(uuid, new Result(now, Map.of())); // not on the tier list
		} else {
			failed(uuid, code, res.headers().firstValue("Retry-After").orElse(null));
			return;
		}
		backoffMs = 0;
		dirty = true;
		trim();
	}

	/** Puts the player back in the queue and pauses all lookups for a while, longer each time it happens again. */
	private static void failed(UUID uuid, int code, String retryAfter) {
		backoffMs = backoffMs == 0 ? 15_000 : Math.min(backoffMs * 2, TimeUnit.MINUTES.toMillis(10));
		long wait = backoffMs;
		if (retryAfter != null) {
			try {
				wait = Math.max(wait, Math.min(TimeUnit.SECONDS.toMillis(Long.parseLong(retryAfter.trim())), TimeUnit.HOURS.toMillis(1)));
			} catch (NumberFormatException ignored) {
				// an HTTP date; the doubling backoff is fine
			}
		}
		pausedUntil = System.currentTimeMillis() + wait;
		synchronized (QUEUE) {
			QUEUE.add(uuid);
			WAITING.add(uuid);
		}
		if (code != 0) StellarClient.LOGGER.info("Tier Tagger: MCTiers answered {}, pausing lookups for {}s", code, wait / 1000);
	}

	private static void trim() {
		if (CACHE.size() <= MAX_CACHE) return;
		List<Map.Entry<UUID, Result>> entries = new ArrayList<>(CACHE.entrySet());
		entries.sort((a, b) -> Long.compare(a.getValue().fetchedAt(), b.getValue().fetchedAt()));
		for (int i = 0; i < entries.size() - MAX_CACHE; i++) CACHE.remove(entries.get(i).getKey());
	}

	/** Worker thread: reads the disk cache, keeping entries that are still fresh. */
	private static void load() {
		Path file = file();
		if (!Files.exists(file)) return;
		try (Reader reader = Files.newBufferedReader(file)) {
			Map<String, Result> saved = GSON.fromJson(reader, new TypeToken<HashMap<String, Result>>() { }.getType());
			if (saved == null) return;
			for (Map.Entry<String, Result> e : saved.entrySet()) {
				Result r = e.getValue();
				if (r == null || r.rankings() == null || expired(r)) continue;
				try {
					CACHE.putIfAbsent(UUID.fromString(e.getKey()), r);
				} catch (IllegalArgumentException ignored) {
					// not a UUID
				}
			}
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Tier Tagger: couldn't read the tier cache: {}", e.toString());
		}
	}

	/** Worker thread: writes fresh entries to disk (through a temporary file, so a crash can't leave half a file). */
	private static void save() {
		dirty = false;
		lastSave = System.currentTimeMillis();
		Map<String, Result> out = new HashMap<>();
		for (Map.Entry<UUID, Result> e : CACHE.entrySet()) {
			if (!expired(e.getValue())) out.put(e.getKey().toString(), e.getValue());
		}
		try {
			Path file = file();
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling("tiers-cache.json.tmp");
			try (Writer writer = Files.newBufferedWriter(tmp)) {
				GSON.toJson(out, writer);
			}
			SaveQueue.replace(tmp, file);
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Tier Tagger: couldn't save the tier cache: {}", e.toString());
		}
	}
}
