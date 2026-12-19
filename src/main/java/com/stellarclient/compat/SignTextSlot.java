package com.stellarclient.compat;

// Before Minecraft 26.3 a sign side is a boolean (true = front). build.gradle points the 26.3 import of
// net.minecraft.world.level.block.entity.SignTextSlot here on those versions, so SignTextSlot.FRONT keeps working.
//? if <26.3 {
/*public final class SignTextSlot {
	public static final boolean FRONT = true;
	public static final boolean BACK = false;

	private SignTextSlot() {
	}
}
*///?}
