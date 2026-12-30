package com.stellarclient.qol;

import com.stellarclient.hud.ConnectionMonitor;
import com.stellarclient.hud.Remembered;
import com.stellarclient.hud.TextModule;
import com.stellarclient.module.Category;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;

/** Server Lag Warning: says so when the server has gone quiet, so you know it isn't your game that froze. */
public class ServerLagModule extends TextModule {
	public final NumberSetting after = add(new NumberSetting("after", "Warn after", 2, 1, 10, 0.5, " s"));

	private final Remembered.Decimal seconds = new Remembered.Decimal(1, "s");
	/** When the game was last paused (or not in a world): silence before that isn't the server's fault. */
	private long excused = System.nanoTime();

	public ServerLagModule() {
		super("server_lag", "Server Lag Warning", "Tells you when the server stops answering, and for how long.", Category.MULTIPLAYER, 4, 40, false);
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.level == null || mc.getConnection() == null || mc.isPaused()) excused = System.nanoTime();
	}

	/** How long the server has been silent, in ms, not counting pauses. */
	public long silence() {
		return Math.min(ConnectionMonitor.silenceMs(), (System.nanoTime() - excused) / 1_000_000);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.level != null && silence() >= after.get() * 1000;
	}

	@Override
	protected String value(Minecraft mc) {
		return "Server not responding";
	}

	@Override
	protected String label(Minecraft mc) {
		return seconds.of(silence() / 100 / 10.0);
	}
}
