//? if <1.21.5 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

// ServerChunkCache.addTicketWithRadius (1.21.5+) for 1.21.4, where region tickets also carry a value (the position).
public final class Tickets {
	private Tickets() {
	}

	public static void radius(ServerChunkCache chunks, TicketType<ChunkPos> type, ChunkPos pos, int radius) {
		chunks.addRegionTicket(type, pos, radius, pos);
	}
}
*///?}
