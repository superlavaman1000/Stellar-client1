package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// The 26.3 player Input record (which movement keys are down), read from 1.21's player.input fields.
public record Input(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean shift, boolean sprint) {
	public static Input of(net.minecraft.client.player.Input in) {
		return new Input(in.up, in.down, in.left, in.right, in.jumping, in.shiftKeyDown, false);
	}
}
*///?}
