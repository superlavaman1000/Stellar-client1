package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import net.minecraft.client.Minecraft;

/**
 * Minecraft's own chunk border lines (F3+G) as a switch. The player's F3 choice is never changed: ChunkBordersMixin
 * adds the lines on top of it, so switching this off shows again whatever F3+G or the debug options say.
 */
public class ChunkBordersModule extends Module {
	/** What the debug renderer was last told, so its list is only rebuilt when the answer changes. */
	private boolean shown;

	public ChunkBordersModule() {
		super("chunk_borders", "Chunk Borders",
			"Shows the edges of the chunk you're in, with Minecraft's own F3+G lines. Your F3 choice comes back when you switch it off.",
			Category.WORLD, false);
	}

	/** Whether the lines are wanted. Servers with reduced debug info switch them off, as they do for F3+G. */
	public boolean active() {
		return enabled && !Minecraft.getInstance().showOnlyReducedInfo();
	}

	@Override
	public void tick(Minecraft mc) {
		boolean now = active();
		if (now == shown) return;
		shown = now;
		// The debug renderer reads the entries again when their list is rebuilt; nothing is saved by this.
		//? if >=1.21.9
		mc.debugEntries.rebuildCurrentList();
	}
}
