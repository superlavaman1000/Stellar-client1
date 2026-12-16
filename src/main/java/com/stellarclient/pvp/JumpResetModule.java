package com.stellarclient.pvp;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.damagesource.DamageSource;

/**
 * Jump Reset indicator: after a hit knocks you back, shows whether your jump landed in the jump-reset window
 * (the tick the knockback arrives, while you're still on the ground) or how many ticks early or late it was,
 * with your success rate. Display only: it watches your jumps and never presses anything for you.
 */
public class JumpResetModule extends HudModule {
	public enum Result {
		/** Jumped on the tick the knockback arrived. */
		PERFECT,
		/** Jumped before the hit, so you were already in the air. */
		EARLY,
		/** Pressed jump after the window had closed. */
		LATE,
		/** Didn't try to jump at all. */
		NO_JUMP
	}

	/** Ticks after the hit a jump still counts: the knockback can arrive a tick after the hurt animation. */
	private static final int WINDOW = 1;
	/** How long after a hit to wait for a late jump press before calling it "no jump". */
	private static final int LATE_LIMIT = 12;
	/** A jump this many ticks before a hit in the air counts as an early jump reset. */
	private static final int EARLY_LIMIT = 8;

	public final BooleanSetting showRate = add(new BooleanSetting("show_rate", "Show success rate", true));
	public final BooleanSetting countNoJump = add(new BooleanSetting("count_no_jump", "Count hits you didn't jump for", false));
	public final BooleanSetting hideIdle = add(new BooleanSetting("hide_idle", "Hide when not fighting", false));

	private static JumpResetModule instance;

	private int ticks;
	private int lastHurt;
	private boolean lastKeyDown;
	private int jumpTick = Integer.MIN_VALUE / 2;
	private int pressTick = Integer.MIN_VALUE / 2;
	/** The tick a hit on the ground happened while we're waiting to see the jump, or -1. */
	private int hitTick = -1;

	private Result last;
	/** Ticks early or late for the last result. */
	private int lastTicks;
	private long lastAt;
	private int attempts, successes;

	public JumpResetModule() {
		super("jump_reset", "Jump Reset Indicator", "After you take knockback, shows whether your jump hit the jump-reset window or "
			+ "how many ticks early or late it was, plus your success rate. Display only.", Category.PVP, false, 4, 150, true, false);
		instance = this;
	}

	/** The indicator (it lives in the HUD module list). */
	public static JumpResetModule get() {
		return instance;
	}

	public static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			if (instance != null) instance.startTick(mc);
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (instance != null) instance.endTick(mc);
		});
	}

	/** Your player just jumped (from the jump mixin). */
	public static void onJump(LocalPlayer player) {
		if (instance != null) instance.jumped();
	}

	// Packets (the hit and its knockback) are handled before the tick starts, so a hit is seen at the start of
	// the tick it arrives on, before your movement, and a jump in that same tick is a jump reset.
	private void startTick(Minecraft mc) {
		ticks++;
		LocalPlayer player = mc.player;
		if (player == null) {
			resetSession();
			return;
		}
		if (!enabled) {
			hitTick = -1;
			lastHurt = player.hurtTime;
			return;
		}
		boolean down = mc.options.keyJump.isDown();
		if (down && !lastKeyDown) pressTick = ticks;
		lastKeyDown = down;

		int hurt = player.hurtTime;
		if (hurt > lastHurt && hurt > 0 && byEntity(player)) {
			if (player.onGround()) {
				hitTick = ticks;
			} else if (ticks - jumpTick <= EARLY_LIMIT) {
				finish(Result.EARLY, ticks - jumpTick);
			}
		}
		lastHurt = hurt;
	}

	private void endTick(Minecraft mc) {
		if (hitTick < 0 || mc.player == null) return;
		int since = ticks - hitTick;
		if (since < WINDOW) return;
		if (pressTick > hitTick) {
			finish(Result.LATE, pressTick - hitTick);
		} else if (since >= LATE_LIMIT) {
			finish(Result.NO_JUMP, 0);
		}
	}

	private void jumped() {
		jumpTick = ticks;
		if (enabled && hitTick >= 0 && ticks - hitTick <= WINDOW) finish(Result.PERFECT, ticks - hitTick);
	}

	/** Hits from a mob, player or projectile push you back; fall damage and fire don't. */
	private static boolean byEntity(LocalPlayer player) {
		DamageSource source = player.getLastDamageSource();
		return source != null && (source.getEntity() != null || source.getDirectEntity() != null);
	}

	private void finish(Result result, int ticksOff) {
		hitTick = -1;
		last = result;
		lastTicks = ticksOff;
		lastAt = System.currentTimeMillis();
		if (result == Result.NO_JUMP && !countNoJump.get()) return;
		attempts++;
		if (result == Result.PERFECT) successes++;
	}

	private void resetSession() {
		hitTick = -1;
		lastHurt = 0;
		last = null;
		attempts = 0;
		successes = 0;
	}

	// ---------- read by the HUD and tests ----------

	public Result lastResult() {
		return last;
	}

	public int lastTicks() {
		return lastTicks;
	}

	public int attempts() {
		return attempts;
	}

	public int successes() {
		return successes;
	}

	/** Test hook: a knockback hit on the ground this tick, as if it had just arrived. */
	public void testHit() {
		hitTick = ticks;
	}

	/** Test hook: clears the results and the success rate. */
	public void testReset() {
		resetSession();
		jumpTick = pressTick = Integer.MIN_VALUE / 2;
	}

	private String resultText() {
		if (last == null) return "Jump reset: waiting for a hit";
		return switch (last) {
			case PERFECT -> "Jump reset ✔";
			case EARLY -> "Early by " + ticks(lastTicks);
			case LATE -> "Late by " + ticks(lastTicks);
			case NO_JUMP -> "No jump";
		};
	}

	private int resultColor() {
		if (last == null) return Theme.TEXT_DIM;
		return switch (last) {
			case PERFECT -> Theme.GOOD;
			case EARLY -> Theme.WARN;
			case LATE -> Theme.BAD;
			case NO_JUMP -> Theme.TEXT_DIM;
		};
	}

	private static String ticks(int n) {
		return n + (n == 1 ? " tick" : " ticks");
	}

	private String rateText() {
		if (!showRate.get() || attempts == 0) return "";
		return String.format(Locale.ROOT, "%d%% (%d/%d)", Math.round(100f * successes / attempts), successes, attempts);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		if (mc.player == null) return false;
		if (hideIdle.get()) return last != null && System.currentTimeMillis() - lastAt < 5000;
		return true;
	}

	@Override
	public int width(Minecraft mc) {
		String rate = rateText();
		return mc.font.width(resultText()) + (rate.isEmpty() ? 0 : mc.font.width("  " + rate)) + 10;
	}

	@Override
	public int height(Minecraft mc) {
		return mc.font.lineHeight + 5;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		accentPanel(g, left, top, width(mc), height(mc));
		String result = resultText();
		// A short pop when a new result comes in.
		float age = (System.currentTimeMillis() - lastAt) / 1000f;
		int color = last != null && age < 0.25f ? Theme.mix(0xFFFFFFFF, resultColor(), age / 0.25f) : resultColor();
		g.text(mc.font, result, left + 5, top + 3, color, true);
		String rate = rateText();
		if (!rate.isEmpty()) g.text(mc.font, rate, left + 5 + mc.font.width(result + "  "), top + 3, accent(), true);
	}
}
