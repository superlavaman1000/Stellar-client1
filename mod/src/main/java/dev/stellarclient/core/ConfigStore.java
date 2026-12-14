package dev.stellarclient.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/**
 * Loads and saves {@link StellarConfig}. Serialisation happens on the caller's thread (cheap, and it
 * freezes a consistent snapshot); the disk write happens on a single background thread so the render
 * thread never waits on IO. Writes go to a temp file first and then replace the real file.
 */
public final class ConfigStore implements AutoCloseable {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path file;
	private final Consumer<String> log;
	private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar config IO");
		t.setDaemon(true);
		return t;
	});

	public ConfigStore(Path file, Consumer<String> log) {
		this.file = file;
		this.log = log;
	}

	public Path file() {
		return file;
	}

	/** Never throws: a missing file gives defaults, a corrupt one is set aside and gives defaults. */
	public StellarConfig load() {
		if (!Files.exists(file)) {
			return new StellarConfig();
		}
		try {
			String json = Files.readString(file, StandardCharsets.UTF_8);
			StellarConfig cfg = GSON.fromJson(json, StellarConfig.class);
			if (cfg == null) {
				throw new JsonParseException("empty file");
			}
			if (cfg.schemaVersion > StellarConfig.SCHEMA_VERSION) {
				log.accept("Config " + file.getFileName() + " is from a newer Stellar build (schema "
					+ cfg.schemaVersion + "); reading what this build understands.");
			}
			cfg.schemaVersion = StellarConfig.SCHEMA_VERSION;
			cfg.sanitize();
			return cfg;
		} catch (IOException | RuntimeException e) {
			Path backup = file.resolveSibling(file.getFileName() + ".corrupt-"
				+ LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
			try {
				Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING);
				log.accept("Config could not be read (" + e.getMessage() + "). Kept it as " + backup.getFileName()
					+ " and started from defaults.");
			} catch (IOException moveError) {
				log.accept("Config could not be read or set aside: " + moveError.getMessage());
			}
			return new StellarConfig();
		}
	}

	public static String toJson(StellarConfig cfg) {
		return GSON.toJson(cfg);
	}

	/** Snapshots now, writes in the background. */
	public Future<?> saveAsync(StellarConfig cfg) {
		String json = toJson(cfg);
		return io.submit(() -> write(json));
	}

	public void saveNow(StellarConfig cfg) {
		write(toJson(cfg));
	}

	private void write(String json) {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, json, StandardCharsets.UTF_8);
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			log.accept("Could not save config: " + e.getMessage());
		}
	}

	/** Waits for queued writes. Called on shutdown. */
	@Override
	public void close() {
		io.shutdown();
		try {
			io.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
