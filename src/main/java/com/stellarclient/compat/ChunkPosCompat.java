package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.world.level.ChunkPos;

// 26.3's ChunkPos is a record (x(), z()); 1.21.5 has the fields.
public interface ChunkPosCompat {
	default int x() {
		return ((ChunkPos) (Object) this).x;
	}

	default int z() {
		return ((ChunkPos) (Object) this).z;
	}
}
*///?}
