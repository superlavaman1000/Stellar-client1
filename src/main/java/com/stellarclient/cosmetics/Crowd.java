package com.stellarclient.cosmetics;

import com.stellarclient.module.Modules;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;

/**
 * How much detail another player's cosmetics get. Every cosmetic is built on the processor each frame, so a lobby full
 * of players costs far more than one friend. Detail goes down with distance, where it is smaller than a screen pixel
 * anyway, and one step earlier for everyone but the nearest players in a crowd.
 */
public final class Crowd {
	/** Full models and the finest cape. */
	public static final int NEAR = 0;
	/** The models' coarser copies, a cape of fewer pieces. */
	public static final int FAR = 1;
	/** The coarsest copies, a cape of a few pieces and no pet. */
	public static final int DISTANT = 2;

	private static final double FAR_BLOCKS = 12;
	private static final double DISTANT_BLOCKS = 48;
	/** In a crowd, players past the nearest ones drop to the coarsest copies from here on. */
	private static final double CROWD_BLOCKS = 16;

	/** Squared distance of the last player who still counts as one of the nearest. */
	private static double nearestSq = Double.MAX_VALUE;
	private static double[] distances = new double[64];

	private Crowd() {
	}

	/** Once a tick: how far the nearest players reach. */
	public static void tick(Minecraft mc) {
		nearestSq = Double.MAX_VALUE;
		if (mc.level == null || mc.player == null) return;
		int most = Modules.COSMETICS.fullDetail.get().intValue();
		var players = mc.level.players();
		if (players.size() - 1 <= most) return;
		if (distances.length < players.size()) distances = new double[players.size() * 2];
		int n = 0;
		for (Player p : players) if (p != mc.player) distances[n++] = p.distanceToSqr(mc.player);
		Arrays.sort(distances, 0, n);
		if (n > most) nearestSq = distances[most - 1];
	}

	/** For tests: the detail every player gets, to look at each one up close; -1 to choose it as usual. */
	public static int forTests = -1;

	/** NEAR, FAR or DISTANT for a player being drawn. You and the menus' previews always get full detail. */
	public static int detail(AvatarRenderState state) {
		if (forTests >= 0) return forTests;
		var you = Minecraft.getInstance().player;
		if (state.id == PreviewAvatar.ID || you != null && state.id == you.getId()) return NEAR;
		return detail(state.distanceToCameraSq);
	}

	static int detail(double distanceSq) {
		if (distanceSq > DISTANT_BLOCKS * DISTANT_BLOCKS) return DISTANT;
		if (distanceSq > nearestSq && distanceSq > CROWD_BLOCKS * CROWD_BLOCKS) return DISTANT;
		return distanceSq > FAR_BLOCKS * FAR_BLOCKS ? FAR : NEAR;
	}
}
