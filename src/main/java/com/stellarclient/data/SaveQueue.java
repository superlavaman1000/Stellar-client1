package com.stellarclient.data;

import com.stellarclient.StellarClient;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

/**
 * Writes Stellar's own files (statistics, fight reports, recent players) in the background, one after the
 * other, so the game never waits for the disk. A file is written next to the old one and then swapped in, so a
 * crash leaves the old or the new one, never half of one. What is still waiting is written when the game stops.
 */
public final class SaveQueue {
	/** What each file should hold next; a newer save of a file that is still waiting replaces the older one. Guarded by itself. */
	private static final Map<Path, Supplier<String>> WAITING = new LinkedHashMap<>();
	private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar file writer");
		t.setDaemon(true);
		return t;
	});
	private static final List<Runnable> BEFORE_STOP = new ArrayList<>();
	/** The longest the game waits for its files when it stops. */
	private static final long STOP_WAIT_MS = 5000;

	private SaveQueue() {
	}

	/**
	 * Writes a file soon. {@code text} runs on the writer thread, so it must only read a snapshot taken by the
	 * caller, never data the game still changes.
	 */
	public static void write(Path file, Supplier<String> text) {
		synchronized (WAITING) {
			if (WAITING.put(file, text) != null) return; // its turn is already queued
		}
		WRITER.execute(SaveQueue::writeNext);
	}

	private static void writeNext() {
		Path file;
		Supplier<String> text;
		synchronized (WAITING) {
			Iterator<Map.Entry<Path, Supplier<String>>> it = WAITING.entrySet().iterator();
			if (!it.hasNext()) return;
			Map.Entry<Path, Supplier<String>> next = it.next();
			file = next.getKey();
			text = next.getValue();
			it.remove();
		}
		try {
			byte[] bytes = text.get().getBytes(StandardCharsets.UTF_8);
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.write(tmp, bytes);
			replace(tmp, file);
		} catch (Exception | OutOfMemoryError e) {
			StellarClient.LOGGER.warn("Couldn't save {}", file.getFileName(), e);
		}
	}

	/** Waits until everything asked for so far is written, at most this long. False when it took longer. */
	public static boolean flush(long maxMs) {
		return waitFor(WRITER, maxMs);
	}

	/** Waits until a one-thread worker has done everything it was given so far, at most this long. */
	public static boolean waitFor(ExecutorService worker, long maxMs) {
		try {
			worker.submit(() -> { }).get(maxMs, TimeUnit.MILLISECONDS);
			return true;
		} catch (TimeoutException e) {
			StellarClient.LOGGER.warn("Stellar's files are still being written after {} ms", maxMs);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception e) {
			StellarClient.LOGGER.warn("Couldn't wait for Stellar's files", e);
		}
		return false;
	}

	/** Swaps a finished temporary file in for the real one. Windows refuses while another program has the file open, so it is tried a few times. */
	public static void replace(Path tmp, Path file) throws IOException {
		for (int attempt = 1; ; attempt++) {
			try {
				Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
				return;
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
				return;
			} catch (IOException e) {
				if (attempt >= 5) throw e;
				try {
					Thread.sleep(40L * attempt);
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					throw e;
				}
			}
		}
	}

	/** Runs this when the game stops, before the last files are written. */
	public static void beforeStop(Runnable save) {
		if (BEFORE_STOP.isEmpty()) {
			ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
				for (Runnable r : BEFORE_STOP) {
					try {
						r.run();
					} catch (RuntimeException e) {
						StellarClient.LOGGER.warn("A save failed while the game stops", e);
					}
				}
				flush(STOP_WAIT_MS);
			});
		}
		BEFORE_STOP.add(save);
	}
}
