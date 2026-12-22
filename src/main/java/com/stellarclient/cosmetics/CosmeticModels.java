package com.stellarclient.cosmetics;

import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.voxel.Model;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The 3D models of hats, back items and pets, built once in the background when the game starts (building
 * them takes a moment, so the first time someone wears one doesn't stutter).
 */
public final class CosmeticModels {
	private static final Map<Cosmetic, Model> MODELS = new EnumMap<>(Cosmetic.class);
	private static CompletableFuture<Void> building;

	private CosmeticModels() {
	}

	/** Starts building every model on a worker thread. */
	public static synchronized void prepare() {
		if (building != null) return;
		building = CompletableFuture.runAsync(() -> {
			long start = System.nanoTime();
			for (Cosmetic c : Cosmetic.values()) {
				if (c.model == null) continue;
				try {
					Model m = c.model.get();
					for (Model.Part part : m.parts) part.distant(); // now, not when the first crowd comes into view
					synchronized (MODELS) {
						MODELS.put(c, m);
					}
				} catch (Exception e) {
					StellarClient.LOGGER.error("Could not build the {} model", c.displayName, e);
				}
			}
			StellarClient.LOGGER.info("Built {} cosmetic models in {} ms", MODELS.size(), (System.nanoTime() - start) / 1_000_000);
		}, CosmeticModels::inBackground);
	}

	/** Runs a task on its own low-priority thread, so the game's own loading gets the processor first. */
	public static void inBackground(Runnable task) {
		Thread thread = new Thread(task, "Stellar models");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
	}

	/** The model, or null while it's still being built (or for capes and auras). */
	public static Model get(Cosmetic c) {
		if (c == null || c.model == null) return null;
		prepare();
		synchronized (MODELS) {
			return MODELS.get(c);
		}
	}

	/** Waits for every model (tests and icon export). */
	public static void await() {
		prepare();
		building.join();
	}
}
