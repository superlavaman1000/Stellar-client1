package com.stellarclient.hud.modules;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.TextModule;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.setting.BooleanSetting;
import java.util.Locale;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** A stopwatch on the HUD, started, stopped and reset with keys. It runs on real time, also behind menus. */
public class StopwatchModule extends TextModule {
	public final BooleanSetting tenths = add(new BooleanSetting("tenths", "Show tenths of a second", true));
	public final BooleanSetting hideIdle = add(new BooleanSetting("hide_idle", "Hide while it stands at zero", false));

	/** Unbound until you pick keys, in Controls or on Stellar's Keybinds page. */
	private final KeyMapping toggleKey = KeyMappingHelper.registerKeyMapping(Keybinds.controls("key.stellar.stopwatch_toggle", InputConstants.UNKNOWN.getValue()));
	private final KeyMapping resetKey = KeyMappingHelper.registerKeyMapping(Keybinds.controls("key.stellar.stopwatch_reset", InputConstants.UNKNOWN.getValue()));

	/** Time counted before the last start, and when that start was (nanoTime). */
	private long counted;
	private long startedAt;
	private boolean running;

	public StopwatchModule() {
		super("stopwatch", "Stopwatch", "A stopwatch you start, stop and reset with keys.", Category.HUD, 120, 56, false); // next to the keystrokes
	}

	@Override
	public String description() {
		String toggle = boundKey(toggleKey);
		String reset = boundKey(resetKey);
		if (toggle == null) return "A stopwatch on your HUD. Pick its keys first: \"Stopwatch: start or stop\" and \"Stopwatch: reset\" in Controls, under Stellar Client.";
		return "Press " + toggle + " to start or stop" + (reset == null ? ". The reset key isn't set yet (Controls, Stellar Client)." : " and " + reset + " to reset.");
	}

	@Override
	public void tick(Minecraft mc) {
		// Presses are always taken off the keys, so ones made while the module is off don't count later.
		int toggles = 0;
		while (toggleKey.consumeClick()) toggles++;
		boolean reset = false;
		while (resetKey.consumeClick()) reset = true;
		if (!enabled) return;
		if (toggles % 2 == 1) toggleRunning();
		if (reset) reset();
	}

	private void toggleRunning() {
		long now = System.nanoTime();
		if (running) counted += now - startedAt;
		else startedAt = now;
		running = !running;
	}

	/** Back to zero; a running stopwatch keeps running from there. */
	private void reset() {
		counted = 0;
		startedAt = System.nanoTime();
	}

	private long nanos() {
		return running ? counted + System.nanoTime() - startedAt : counted;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && (!hideIdle.get() || running || counted > 0);
	}

	@Override
	protected String value(Minecraft mc) {
		long t = nanos() / 100_000_000L;
		long s = t / 10;
		String text = s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
		return tenths.get() ? text + "." + t % 10 : text;
	}

	@Override
	protected String label(Minecraft mc) {
		return !running && counted > 0 ? "stopped" : "";
	}
}
