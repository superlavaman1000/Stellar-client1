package com.stellarclient.practice;

import com.stellarclient.practice.dojo.DrillHold;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Your side of a drill's hold in the air (practice.dojo.DrillHold). mixin.DrillHoldMixin asks holds() at the start of
 * your player's movement step each tick; while it says yes the step is skipped, so you stay exactly where the drill
 * put you, with no gravity and nothing that pushes you, and you can still look around and use your hotbar.
 *
 * Letting go: the hold's release inputs (movement keys, jump, use, attack) end it the moment one is pressed, in the
 * same tick (a tap shorter than a tick too), so a jump that opens your elytra or a rocket takes off at once. A key that was already down when the
 * hold began only counts after you let it up, so holding W through a reset doesn't let you go at once. Sneak and
 * sprint never let go (they don't move you, and toggle sneak or sprint would end every hold).
 */
public final class DrillHoldClient {
	private static int token = -1;
	/** Per release key: let up since the hold began. */
	private static final boolean[] armed = new boolean[7];
	/** Per release key: its press count last tick, so a tap that starts and ends between two ticks still counts. */
	private static final int[] clicks = new int[7];
	private static final String[] NAMES = {"Forward", "Back", "Left", "Right", "Jump", "Use", "Attack"};

	private DrillHoldClient() {
	}

	private static KeyMapping key(Minecraft mc, int i) {
		return switch (i) {
			case 0 -> mc.options.keyUp;
			case 1 -> mc.options.keyDown;
			case 2 -> mc.options.keyLeft;
			case 3 -> mc.options.keyRight;
			case 4 -> mc.options.keyJump;
			case 5 -> mc.options.keyUse;
			default -> mc.options.keyAttack;
		};
	}

	private static int bit(int i) {
		return i < 4 ? DrillHold.RELEASE_MOVE : i == 4 ? DrillHold.RELEASE_JUMP : i == 5 ? DrillHold.RELEASE_USE : DrillHold.RELEASE_ATTACK;
	}

	private static int clicks(Minecraft mc, int i) {
		return ((com.stellarclient.mixin.KeyMappingClicksAccessor) key(mc, i)).stellar$clicks();
	}

	/** True while a drill holds this player still (and not after you let go this tick). */
	public static boolean holds(LocalPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player || !DrillHold.holding(mc.getSingleplayerServer()) || !player.isAlive() || player.isPassenger()) return false;
		int t = DrillHold.token();
		if (t != token) {
			token = t;
			for (int i = 0; i < armed.length; i++) {
				armed[i] = !key(mc, i).isDown();
				clicks[i] = clicks(mc, i);
			}
		}
		int mask = DrillHold.releaseMask();
		if (mask == 0) return true;
		boolean free = mc.gui.screen() == null;
		for (int i = 0; i < armed.length; i++) {
			int count = clicks(mc, i);
			boolean tapped = count > clicks[i];
			clicks[i] = count;
			boolean down = free && key(mc, i).isDown();
			// A tap already let up counts; a key still down counts once it was let up since the hold began (its
			// key repeats add presses too, so presses alone don't count while it's down).
			boolean go = down ? armed[i] : free && tapped;
			if (!down) armed[i] = true;
			if (go && (mask & bit(i)) != 0) {
				DrillHold.letGo(t, NAMES[i]);
				return false;
			}
		}
		return true;
	}

	/** Every attack the game takes (mixin.DrillAttackMixin), so a click shorter than a tick still lets go. */
	public static void attacked(Minecraft mc) {
		if (mc.player == null || mc.gui.screen() != null || !DrillHold.holding(mc.getSingleplayerServer())) return;
		if ((DrillHold.releaseMask() & DrillHold.RELEASE_ATTACK) != 0) DrillHold.letGo(DrillHold.token(), "Attack");
	}
}
