package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.multiplayer.ClientLevel;

public interface ClientLevelCompat {
	// 26.3 keeps a clock per dimension; on 1.21.5 the level's day time is the overworld clock
	default long getOverworldClockTime() {
		return ((ClientLevel) (Object) this).getDayTime();
	}
}
*///?}
